package com.esqueceu.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONException
import java.io.IOException
import java.util.UUID

data class AndroidSyncStatus(
    val enabled: Boolean,
    val paired: Boolean,
    val message: String,
    val lastSync: Long = 0L,
)

class EsqueceuApplication : Application() {
    val syncManager: AndroidSyncManager by lazy { AndroidSyncManager(this) }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val manager = try {
            (context.applicationContext as EsqueceuApplication).syncManager
        } catch (failure: Exception) {
            return
        }
        if (!manager.status.value.enabled) return
        try {
            manager.startService()
        } catch (failure: Exception) {
            manager.report("Sync em segundo plano não iniciou.")
        }
    }
}

class AndroidSyncManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("shopping", Context.MODE_PRIVATE)

    private val state = MutableStateFlow(AndroidSyncStatus(false, false, ""))

    @Volatile
    private var message: String = ""

    @Volatile
    private var lastSyncInMemory: Long = prefs.getLong(KEY_LAST_SYNC, 0L)

    private var lastSyncRecordedAt: Long = lastSyncInMemory

    val status: StateFlow<AndroidSyncStatus> = state.asStateFlow()

    private val deviceId: String by lazy { stableDeviceId() }

    private val externalDatabase = ExternalShoppingDatabase(appContext)
    private val externalStorage = MutableStateFlow(prefs.getBoolean(KEY_EXTERNAL_STORAGE, false))
    val usesExternalStorage: StateFlow<Boolean> = externalStorage.asStateFlow()

    val repository: SyncRepository = SyncRepository(loadActiveDoc()) { persist(it) }

    fun useExternalStorage(enabled: Boolean): Boolean = repository.migrateStorage { current ->
        if (enabled == externalStorage.value) return@migrateStorage current
        try {
            val next = if (enabled) {
                val stored = externalDatabase.readOrCreate(current)
                if (!prefs.edit().putBoolean(KEY_EXTERNAL_STORAGE, true).commit()) return@migrateStorage null
                stored
            } else {
                val previous = prefs.getString(KEY_DOC, null)?.let(::decodeSyncDoc)
                val restored = previous?.let { mergeSync(current, it) } ?: current
                val saved = prefs.edit().putString(KEY_DOC, encodeSyncDoc(restored))
                    .putBoolean(KEY_EXTERNAL_STORAGE, false).commit()
                if (!saved) return@migrateStorage null
                restored
            }
            externalStorage.value = enabled
            next
        } catch (error: Exception) {
            null
        }
    }

    val pairingCode: String? get() = prefs.getString(KEY_CODE, null)

    val boundHostId: String? get() = prefs.getString(KEY_HOST_ID, null)

    init { publish() }

    @Synchronized
    fun enable(code: String? = null): Boolean {
        val current = prefs.getString(KEY_CODE, null)
        val normalized = try {
            code?.let { SyncWire.normalizeCode(it) }
        } catch (error: IllegalArgumentException) {
            report("Código inválido. Confira o código de pareamento.")
            return false
        }
        val effective = normalized ?: current
        if (effective == null) {
            report("Informe o código de pareamento do outro aparelho.")
            return false
        }
        val editor = prefs.edit().putBoolean(KEY_ENABLED, true).putString(KEY_CODE, effective)
        if (normalized != null && normalized != current) editor.remove(KEY_HOST_ID)
        if (!editor.commit()) {
            report("Falha ao salvar a configuração de sync.")
            return false
        }
        publish()
        return true
    }

    @Synchronized
    fun disable(): Boolean {
        val saved = prefs.edit().putBoolean(KEY_ENABLED, false).commit()
        publish()
        return saved
    }

    @Synchronized
    fun acceptExchange(code: String, expectedHostId: String?, peerHostId: String, remote: SyncDoc): Boolean {
        if (!prefs.getBoolean(KEY_ENABLED, false)) return false
        val active = prefs.getString(KEY_CODE, null) ?: return false
        val sameCode = try {
            SyncWire.normalizeCode(active) == SyncWire.normalizeCode(code)
        } catch (error: IllegalArgumentException) {
            false
        }
        if (!sameCode) return false
        if (prefs.getString(KEY_HOST_ID, null) != expectedHostId) return false
        val peer = peerHostId.trim()
        if (peer.isEmpty()) return false
        if (expectedHostId != null && expectedHostId != peer) return false
        if (remote.deviceId != peer) return false
        if (peer == repository.snapshot().deviceId) return false
        try {
            repository.merge(remote)
        } catch (error: Exception) {
            report("Resposta de sync inválida. Tente novamente.")
            return false
        }
        return connected(peer)
    }

    @Synchronized
    fun connected(hostId: String): Boolean {
        val id = hostId.trim()
        if (id.isEmpty()) return false
        val now = System.currentTimeMillis()
        lastSyncInMemory = now
        val hostChanged = prefs.getString(KEY_HOST_ID, null) != id
        if (hostChanged || now - lastSyncRecordedAt >= SYNC_THROTTLE_MS) {
            val editor = prefs.edit().putLong(KEY_LAST_SYNC, now)
            if (hostChanged) editor.putString(KEY_HOST_ID, id)
            if (!editor.commit()) {
                report("Falha ao salvar o vínculo de sync.")
                publish()
                return false
            }
            lastSyncRecordedAt = now
        }
        message = "Sincronizado na rede local."
        publish()
        return true
    }

    fun report(text: String) {
        message = text
        publish()
    }

    fun startService() {
        val intent = Intent(appContext, AndroidSyncService::class.java)
        try {
            appContext.startForegroundService(intent)
        } catch (error: Exception) {
            report("Sync em segundo plano não iniciou: ${error.message}")
            stopService()
        }
    }

    fun stopService() {
        try {
            appContext.stopService(Intent(appContext, AndroidSyncService::class.java))
        } catch (error: IllegalStateException) {
            report("Sync já estava parado.")
        }
    }

    private fun publish() {
        state.value = AndroidSyncStatus(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            paired = !prefs.getString(KEY_HOST_ID, null).isNullOrEmpty(),
            message = message,
            lastSync = maxOf(prefs.getLong(KEY_LAST_SYNC, 0L), lastSyncInMemory),
        )
    }

    private fun stableDeviceId(): String {
        val saved = prefs.getString(KEY_DEVICE_ID, null)
        if (!saved.isNullOrBlank()) return saved
        val fresh = UUID.randomUUID().toString()
        if (!prefs.edit().putString(KEY_DEVICE_ID, fresh).commit()) {
            throw IOException("Falha ao salvar o identificador deste aparelho.")
        }
        return fresh
    }

    private fun loadDoc(): SyncDoc {
        val saved = prefs.getString(KEY_DOC, null)
        if (saved != null) {
            return try {
                decodeSyncDoc(saved)
            } catch (error: JSONException) {
                keepCorrupt(saved)
                throw IOException("Dados de sync corrompidos. O conteúdo antigo foi preservado.", error)
            } catch (error: IllegalArgumentException) {
                keepCorrupt(saved)
                throw IOException("Dados de sync inválidos. O conteúdo antigo foi preservado.", error)
            }
        }
        val migrated = migrateSync(ShoppingStore(appContext).load(), deviceId)
        val encoded = try {
            encodeSyncDoc(migrated)
        } catch (error: JSONException) {
            throw IOException("Falha ao codificar os dados de sync.", error)
        }
        if (!prefs.edit().putString(KEY_DOC, encoded).commit()) {
            throw IOException("Falha ao gravar a migração inicial dos dados de sync.")
        }
        return migrated
    }

    private fun loadActiveDoc(): SyncDoc {
        if (!externalStorage.value) return loadDoc()
        return try {
            externalDatabase.read()
        } catch (error: Exception) {
            throw ExternalDatabaseUnavailable(error)
        }
    }

    private fun keepCorrupt(saved: String) {
        runCatching { prefs.edit().putString(KEY_DOC_BROKEN, saved).commit() }
        report("Dados de sync corrompidos. O conteúdo antigo foi preservado.")
    }

    private fun persist(next: SyncDoc): Boolean = try {
        if (externalStorage.value) {
            externalDatabase.write(next)
            true
        } else {
            prefs.edit().putString(KEY_DOC, encodeSyncDoc(next)).commit()
        }
    } catch (error: Exception) {
        report(if (externalStorage.value) "Não foi possível gravar o banco externo." else "Falha ao gravar os dados de sync.")
        false
    }

    private companion object {
        const val KEY_DOC = "syncDoc"
        const val KEY_DOC_BROKEN = "syncDocBroken"
        const val KEY_EXTERNAL_STORAGE = "externalStorage"
        const val KEY_DEVICE_ID = "syncDeviceId"
        const val KEY_ENABLED = "syncEnabled"
        const val KEY_CODE = "syncCode"
        const val KEY_HOST_ID = "syncHostId"
        const val KEY_LAST_SYNC = "syncLastSync"
        const val SYNC_THROTTLE_MS = 60_000L
    }
}
