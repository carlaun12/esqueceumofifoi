package com.esqueceu.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.security.GeneralSecurityException

class AndroidSyncService : Service() {

    private var manager: AndroidSyncManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val peers = LinkedHashMap<String, SyncPeer>()
    private val networks = LinkedHashSet<Network>()
    private var discovery: AndroidSyncDiscovery? = null
    private var multicast: WifiManager.MulticastLock? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var connectivity: ConnectivityManager? = null
    private var callback: ConnectivityManager.NetworkCallback? = null
    @Volatile
    private var activeNetwork: Network? = null
    @Volatile
    private var closed = false
    @Volatile
    private var runningSession = false
    private var loop: Job? = null
    @Volatile
    private var lastSuccessAt = SystemClock.elapsedRealtime()
    @Volatile
    private var lastDiscoveryRestartAt = SystemClock.elapsedRealtime()

    private val refreshRunnable = Runnable {
        if (closed) return@Runnable
        lastDiscoveryRestartAt = SystemClock.elapsedRealtime()
        discovery?.close()
        discovery = null
        synchronized(lock) { peers.clear() }
        startDiscovery()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val loaded = try {
            (application as EsqueceuApplication).syncManager
        } catch (error: Exception) {
            null
        }
        if (loaded == null) {
            stopSelf()
            return
        }
        manager = loaded
        if (!loaded.status.value.enabled || loaded.pairingCode.isNullOrBlank()) {
            stopSelf()
            return
        }
        runningSession = true
        if (!enterForeground(loaded)) {
            stopSelf()
            return
        }
        if (!acquireWakeLock(loaded)) {
            stopSelf()
            return
        }
        observeStatus()
        registerConnectivity()
        startDiscovery()
        loop = ioScope.launch { runLoop(loaded) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val current = manager
        if (current == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            current.disable()
            stopSelf()
            return START_NOT_STICKY
        }
        // Sem intent/action de início manual (inclui recriação por serviço sticky) ou sem
        // código de sessão válido, a escuta não inicia e a sessão é encerrada.
        if (intent == null || intent.action != ACTION_START ||
            !current.status.value.enabled || current.pairingCode.isNullOrBlank()
        ) {
            if (intent == null) current.disable()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        closed = true
        if (runningSession) {
            runningSession = false
            manager?.disable()
        }
        val heldWakeLock = wakeLock
        wakeLock = null
        try {
            if (heldWakeLock != null && heldWakeLock.isHeld) heldWakeLock.release()
        } finally {
            wakeLock = null
        }
        mainScope.cancel()
        ioScope.cancel()
        loop = null
        mainHandler.removeCallbacksAndMessages(null)
        val pending = callback
        if (pending != null) {
            try {
                connectivity?.unregisterNetworkCallback(pending)
            } catch (error: IllegalArgumentException) {
                manager?.report("Monitor de rede já estava encerrado.")
            }
        }
        callback = null
        connectivity = null
        discovery?.close()
        discovery = null
        releaseMulticast()
        networks.clear()
        activeNetwork = null
        synchronized(lock) { peers.clear() }
        super.onDestroy()
    }

    private fun observeStatus() {
        mainScope.launch {
            manager?.status?.collect { updateNotification() }
        }
    }

    private fun updateNotification() {
        if (closed) return
        val current = manager ?: return
        val notifications = getSystemService(NotificationManager::class.java) ?: return
        notifications.notify(NOTIFICATION_ID, notification(current))
    }

    private fun enterForeground(current: AndroidSyncManager): Boolean {
        val notifications = getSystemService(NotificationManager::class.java)
        if (notifications == null) {
            current.report("Notificações indisponíveis neste aparelho.")
            return false
        }
        val channel = NotificationChannel(CHANNEL_ID, "Sincronização local", NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        notifications.createNotificationChannel(channel)
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification(current), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(NOTIFICATION_ID, notification(current))
            }
            true
        } catch (error: Exception) {
            current.report("Sync em segundo plano bloqueado: ${error.message}")
            false
        }
    }

    private fun notification(current: AndroidSyncManager): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, AndroidSyncService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = current.status.value.message.ifBlank { "Sessão de sincronização ligada" }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Esqueceu")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Desligar", stop)
            .build()
    }

    private fun registerConnectivity() {
        val current = manager
        val cm = getSystemService(ConnectivityManager::class.java)
        if (cm == null || current == null) {
            current?.report("Rede local indisponível neste aparelho.")
            return
        }
        connectivity = cm
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            .build()
        val listener = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (closed) return
                if (cm.getNetworkCapabilities(network) == null) return
                networks.add(network)
                activeNetwork = network
                acquireMulticast()
                refreshDiscovery()
            }

            override fun onLost(network: Network) {
                if (closed) return
                networks.remove(network)
                networks.retainAll { cm.getNetworkCapabilities(it) != null }
                if (networks.isEmpty()) {
                    activeNetwork = null
                    releaseMulticast()
                } else {
                    activeNetwork = networks.first()
                }
                refreshDiscovery()
            }

            override fun onUnavailable() {
                if (closed) return
                networks.clear()
                activeNetwork = null
                releaseMulticast()
                refreshDiscovery()
            }
        }
        callback = listener
        try {
            cm.registerNetworkCallback(request, listener, mainHandler)
        } catch (error: Exception) {
            current.report("Monitor de rede falhou: ${error.message}")
        }
    }

    private fun startDiscovery() {
        if (closed) return
        discovery = AndroidSyncDiscovery(
            applicationContext,
            { peer -> synchronized(lock) { if (!closed) peers[peer.hostId] = peer } },
            { hostId -> synchronized(lock) { peers.remove(hostId) } },
            { error -> manager?.report(error) },
        ).also { it.start() }
    }

    private fun refreshDiscovery() {
        if (closed) return
        mainHandler.removeCallbacks(refreshRunnable)
        mainHandler.post(refreshRunnable)
    }

    private suspend fun runLoop(current: AndroidSyncManager) {
        while (ioScope.isActive) {
            if (!current.status.value.enabled) {
                stopSelf()
                return
            }
            maybeRecoverDiscovery()
            val targets = candidates(current)
            if (targets.isEmpty()) {
                delay(NO_HOST_DELAY_MS)
                continue
            }
            for (peer in targets) {
                if (!ioScope.isActive) return
                if (exchange(peer, current)) {
                    lastSuccessAt = SystemClock.elapsedRealtime()
                    break
                }
            }
            delay(IDLE_DELAY_MS)
        }
    }

    private fun maybeRecoverDiscovery() {
        if (closed) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastSuccessAt < RECOVERY_DELAY_MS) return
        if (now - lastDiscoveryRestartAt < RECOVERY_DELAY_MS) return
        lastDiscoveryRestartAt = now
        mainHandler.post(refreshRunnable)
    }

    private fun candidates(current: AndroidSyncManager): List<SyncPeer> = synchronized(lock) {
        val bound = current.boundHostId
        if (bound != null) {
            val pinned = peers[bound]
            if (pinned != null) listOf(pinned) else emptyList()
        } else {
            peers.values.toList()
        }
    }

    private fun exchange(peer: SyncPeer, current: AndroidSyncManager): Boolean {
        val code: String
        val expected: String?
        synchronized(current) {
            val active = current.pairingCode
            if (active == null) {
                current.report("Confira o código de pareamento.")
                return false
            }
            code = active
            expected = current.boundHostId
        }
        try {
            val payload = JSONObject()
                .put("op", "exchange")
                .put("doc", JSONObject(encodeSyncDoc(current.repository.snapshot())))
            val response = SyncWire.request(peer, code, payload, ::openConnection)
            val remote = decodeSyncDoc(responseDoc(response))
            return current.acceptExchange(code, expected, peer.hostId, remote)
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            current.report("Sem resposta do outro aparelho. Tentando de novo.")
            return false
        } catch (error: IllegalArgumentException) {
            current.report("Par rejeitou o pareamento. Confira o código.")
            return false
        } catch (error: JSONException) {
            current.report("Resposta inválida do par.")
            return false
        } catch (error: GeneralSecurityException) {
            current.report("Falha de criptografia com o par. Tentando de novo.")
            return false
        }
    }

    private fun responseDoc(response: JSONObject): String = when (val doc = response.opt("doc")) {
        is JSONObject -> doc.toString()
        is String -> doc
        else -> throw IOException("Resposta sem documento de sync")
    }

    private fun openConnection(url: URL): HttpURLConnection {
        val network = activeNetwork
        if (network != null) {
            val connection = network.openConnection(url)
            if (connection is HttpURLConnection) return connection
        }
        return url.openConnection(Proxy.NO_PROXY) as HttpURLConnection
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock(current: AndroidSyncManager): Boolean {
        val power = getSystemService(PowerManager::class.java)
        if (power == null) {
            current.report("PowerManager indisponível neste aparelho.")
            return false
        }
        return try {
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "esqueceu:sync").apply {
                setReferenceCounted(false)
                acquire()
            }
            true
        } catch (error: SecurityException) {
            wakeLock = null
            current.report("CPU em repouso não pôde ser mantida: ${error.message}")
            false
        } catch (error: IllegalStateException) {
            wakeLock = null
            current.report("CPU em repouso não pôde ser mantida: ${error.message}")
            false
        }
    }

    private fun acquireMulticast() {
        if (multicast != null) return
        val wifi = getSystemService(WifiManager::class.java) ?: return
        multicast = wifi.createMulticastLock("esqueceu-sync").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseMulticast() {
        val held = multicast ?: return
        multicast = null
        if (held.isHeld) held.release()
    }

    internal companion object {
        const val ACTION_START = "com.esqueceu.app.action.START"
        const val ACTION_STOP = "com.esqueceu.app.action.STOP"
        private const val CHANNEL_ID = "esqueceu-sync"
        private const val NOTIFICATION_ID = 41
        private const val IDLE_DELAY_MS = 4_000L
        private const val NO_HOST_DELAY_MS = 15_000L
        private const val RECOVERY_DELAY_MS = 30_000L
    }
}
