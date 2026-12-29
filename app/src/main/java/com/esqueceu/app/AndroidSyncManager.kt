package com.esqueceu.app

import android.app.Application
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

    // Sessão manual: código e vínculo existem só em memória e terminam ao desligar ou
    // quando o processo/serviço termina. Nada disso é retomado em uma nova abertura.
    @Volatile
    private var sessionActive: Boolean = false

    @Volatile
    private var sessionCode: String? = null

    @Volatile
    private var sessionHostId: String? = null

    val status: StateFlow<AndroidSyncStatus> = state.asStateFlow()

    private val deviceId: String by lazy { stableDeviceId() }

    val repository: SyncRepository = SyncRepository(loadDoc()) { persist(it) }

    val pairingCode: String? get() = if (sessionActive) sessionCode else null

    val boundHostId: String? get() = if (sessionActive) sessionHostId else null

    init {
        // Remove apenas estado de sessão persistido por versões antigas. Compras,
        // documento de sync e tema não são tocados.
        runCatching {
            prefs.edit().remove(KEY_ENABLED).remove(KEY_CODE).remove(KEY_HOST_ID).commit()
        }
        publish()
    }

    @Synchronized
    fun enable(code: String?): Boolean {
        if (code.isNullOrBlank()) {
            report("Informe o código de pareamento do PC.")
            return false
        }
        val normalized = try {
            SyncWire.normalizeCode(code)
        } catch (error: IllegalArgumentException) {
            report("Código inválido. Confira o código de pareamento.")
            return false
        }
        sessionCode = normalized
        sessionHostId = null
        sessionActive = true
        message = "Aguardando o PC na rede local."
        publish()
        return true
    }

    @Synchronized
    fun disable(): Boolean {
        sessionActive = false
        sessionCode = null
        sessionHostId = null
        message = "Sincronização desligada."
        runCatching {
            prefs.edit().remove(KEY_ENABLED).remove(KEY_CODE).remove(KEY_HOST_ID).commit()
        }
        publish()
        return true
    }

    @Synchronized
    fun acceptExchange(code: String, expectedHostId: String?, peerHostId: String, remote: SyncDoc): Boolean {
        if (!sessionActive) return false
        val active = sessionCode ?: return false
        val sameCode = try {
            SyncWire.normalizeCode(active) == SyncWire.normalizeCode(code)
        } catch (error: IllegalArgumentException) {
            false
        }
        if (!sameCode) return false
        if (sessionHostId != expectedHostId) return false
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
        if (!sessionActive || sessionCode == null) return false
        val id = hostId.trim()
        if (id.isEmpty()) return false
        val now = System.currentTimeMillis()
        lastSyncInMemory = now
        val hostChanged = sessionHostId != id
        if (hostChanged || now - lastSyncRecordedAt >= SYNC_THROTTLE_MS) {
            if (!prefs.edit().putLong(KEY_LAST_SYNC, now).commit()) {
                report("Falha ao salvar o vínculo de sync.")
                return false
            }
            lastSyncRecordedAt = now
        }
        if (hostChanged) sessionHostId = id
        message = "Sincronizado na rede local."
        publish()
        return true
    }

    @Synchronized
    fun report(text: String) {
        message = text
        publish()
    }

    fun startService() {
        if (!sessionActive || sessionCode.isNullOrBlank()) {
            report("Informe o código de pareamento para sincronizar.")
            return
        }
        val intent = Intent(appContext, AndroidSyncService::class.java)
            .setAction(AndroidSyncService.ACTION_START)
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
            enabled = sessionActive && sessionCode != null,
            paired = sessionActive && sessionHostId != null,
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

    private fun keepCorrupt(saved: String) {
        runCatching { prefs.edit().putString(KEY_DOC_BROKEN, saved).commit() }
        report("Dados de sync corrompidos. O conteúdo antigo foi preservado.")
    }

    private fun persist(next: SyncDoc): Boolean = try {
        prefs.edit().putString(KEY_DOC, encodeSyncDoc(next)).commit()
    } catch (error: IOException) {
        report("Falha ao gravar os dados de sync.")
        false
    } catch (error: JSONException) {
        report("Falha ao codificar os dados de sync.")
        false
    }

    private companion object {
        const val KEY_DOC = "syncDoc"
        const val KEY_DOC_BROKEN = "syncDocBroken"
        const val KEY_DEVICE_ID = "syncDeviceId"
        const val KEY_ENABLED = "syncEnabled"
        const val KEY_CODE = "syncCode"
        const val KEY_HOST_ID = "syncHostId"
        const val KEY_LAST_SYNC = "syncLastSync"
        const val SYNC_THROTTLE_MS = 60_000L
    }
}
