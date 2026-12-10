package com.esqueceu.app

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Descoberta DNS-SD de pares na rede local. Resolve um serviço por vez para
 * evitar FAILURE_ALREADY_ACTIVE e descarta qualquer callback após close().
 * Somente IPv4 privado/link-local é aceito; nenhum DNS de nomes é consultado.
 */
class AndroidSyncDiscovery(
    context: Context,
    private val onPeer: (SyncPeer) -> Unit,
    private val onLost: (String) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val handler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val queue = ArrayDeque<NsdServiceInfo>()
    private val hosts = LinkedHashMap<String, String>()
    private val present = LinkedHashMap<String, NsdServiceInfo>()
    private val retries = HashMap<String, Int>()
    private var discovery: NsdManager.DiscoveryListener? = null
    private var generation = 0
    private var resolving = false
    private var closed = false

    fun start() {
        val token = synchronized(lock) {
            if (closed || discovery != null) return
            generation += 1
            generation
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onDiscoveryStopped(serviceType: String) {
                synchronized(lock) {
                    if (generation == token && discovery === this) discovery = null
                }
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                val open = synchronized(lock) {
                    if (closed || generation != token) return
                    if (discovery === this) discovery = null
                    true
                }
                onError("Descoberta de pares falhou (código $errorCode).")
                if (open) {
                    handler.postDelayed({
                        val again = synchronized(lock) { !closed && discovery == null }
                        if (again) start()
                    }, DISCOVERY_RETRY_MS)
                }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

            override fun onServiceFound(service: NsdServiceInfo) {
                if (synchronized(lock) { closed || generation != token }) return
                if (!matches(service.serviceType)) return
                enqueue(service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                val name = service.serviceName ?: return
                val hostId = synchronized(lock) {
                    if (closed || generation != token) return
                    present.remove(name)
                    queue.removeAll { it.serviceName == name }
                    retries.remove(name)
                    hosts.remove(name)
                }
                if (hostId != null) onLost(hostId)
            }
        }
        synchronized(lock) { discovery = listener }
        try {
            nsd.discoverServices(ANDROID_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (error: IllegalArgumentException) {
            synchronized(lock) { if (discovery === listener) discovery = null }
            onError("Descoberta de pares já em andamento.")
        }
    }

    fun close() {
        val listener = synchronized(lock) {
            closed = true
            resolving = false
            queue.clear()
            hosts.clear()
            present.clear()
            retries.clear()
            val current = discovery
            discovery = null
            current
        }
        handler.removeCallbacksAndMessages(null)
        if (listener != null) {
            try {
                nsd.stopServiceDiscovery(listener)
            } catch (error: IllegalArgumentException) {
                // descoberta já encerrada pelo sistema
            }
        }
    }

    private fun enqueue(service: NsdServiceInfo) {
        val name = service.serviceName ?: return
        synchronized(lock) {
            if (closed) return
            present[name] = service
            if (queue.none { it.serviceName == name }) queue.addLast(service)
        }
        pump()
    }

    private fun pump() {
        val next = synchronized(lock) {
            if (closed || resolving) {
                null
            } else {
                val item = queue.removeFirstOrNull()
                if (item != null) resolving = true
                item
            }
        } ?: return
        try {
            nsd.resolveService(next, ResolveListener(next))
        } catch (error: IllegalArgumentException) {
            synchronized(lock) { resolving = false }
            retry(next)
            pump()
        }
    }

    private fun retry(info: NsdServiceInfo) {
        val name = info.serviceName ?: return
        val wait = synchronized(lock) {
            if (closed || present[name] !== info) return
            val count = (retries[name] ?: 0) + 1
            retries[name] = count
            minOf(RETRY_MAX_MS, RETRY_MIN_MS shl (count - 1).coerceAtMost(4))
        }
        handler.postDelayed({
            val active = synchronized(lock) { !closed && present[name] === info }
            if (active) enqueue(info)
        }, wait)
    }

    private inner class ResolveListener(private val info: NsdServiceInfo) : NsdManager.ResolveListener {

        override fun onServiceResolved(resolved: NsdServiceInfo) {
            val hostId = text(resolved, "hostId")
            val version = text(resolved, "v")
            val port = resolved.port
            val address = addressOf(resolved)
            val name = info.serviceName
            val valid = hostId.length in 1..HOST_ID_MAX && hostId.none { it.isWhitespace() } &&
                version == "1" && address != null && port in 1..65535
            val peer = if (valid && address != null) SyncPeer(hostId, address, port) else null
            val active = synchronized(lock) {
                resolving = false
                if (closed || name == null || present[name] !== info) {
                    false
                } else {
                    if (valid) {
                        hosts[name] = hostId
                        retries.remove(name)
                    }
                    true
                }
            }
            if (peer != null && active) onPeer(peer)
            pump()
        }

        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
            val active = synchronized(lock) {
                resolving = false
                !closed && info.serviceName != null && present[info.serviceName] === info
            }
            if (active) retry(info)
            pump()
        }
    }

    private fun matches(serviceType: String?): Boolean {
        if (serviceType == null) return false
        return normalizeType(serviceType) == normalizeType(ANDROID_TYPE)
    }

    private fun normalizeType(value: String): String {
        val trimmed = value.trim()
        val withoutLocal = if (trimmed.endsWith(".local.", ignoreCase = true)) {
            trimmed.substring(0, trimmed.length - ".local.".length)
        } else {
            trimmed
        }
        return withoutLocal.removeSuffix(".")
    }

    private fun text(info: NsdServiceInfo, key: String): String {
        val raw = info.attributes.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value ?: return ""
        return String(raw, Charsets.UTF_8).trim()
    }

    private fun addressOf(info: NsdServiceInfo): String? {
        if (Build.VERSION.SDK_INT >= 34) {
            info.hostAddresses?.forEach { candidate ->
                val value = candidate.hostAddress ?: return@forEach
                if (isLocalIpv4(value)) return value
            }
        }
        @Suppress("DEPRECATION")
        info.host?.hostAddress?.let { value -> if (isLocalIpv4(value)) return value }
        return null
    }

    private fun isLocalIpv4(address: String): Boolean {
        val match = IPV4.matchEntire(address.trim()) ?: return false
        val octets = match.groupValues.drop(1).map { it.toInt() }
        if (octets.any { it > 255 }) return false
        val first = octets[0]
        val second = octets[1]
        return first == 10 ||
            (first == 172 && second in 16..31) ||
            (first == 192 && second == 168) ||
            (first == 169 && second == 254)
    }

    private companion object {
        const val RETRY_MIN_MS = 5_000L
        const val RETRY_MAX_MS = 15_000L
        const val DISCOVERY_RETRY_MS = 5_000L
        const val HOST_ID_MAX = 64
        const val ANDROID_TYPE = "_esqueceu._tcp."
        val IPV4 = Regex("^([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})$")
    }
}
