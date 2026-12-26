package com.esqueceu.app

import androidx.compose.foundation.isSystemInDarkTheme
import java.util.prefs.Preferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.awt.Dimension
import java.text.SimpleDateFormat
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

private val HELP = """
--sync-service         host de sincronização em segundo plano (sem janela)
--install-sync-service instala o serviço systemd do usuário
--help                 mostra estas opções
""".trimIndent()

fun main(args: Array<String>) {
    when (args.firstOrNull()) {
        "--sync-service" -> runSyncService()
        "--install-sync-service" -> installDesktopSyncService()
        "--help" -> println(HELP)
        else -> application { EsqueceuWindow() }
    }
}

/**
 * Host de sincronização sem AWT (o AppImage traz a própria JVM). O cleanup acontece
 * dentro do shutdown hook, com countDown no finally, para a JVM não encerrar antes.
 */
private fun runSyncService() {
    val host = DesktopSyncHost()
    val closed = AtomicBoolean(false)
    val closeHost: () -> Unit = {
        if (closed.compareAndSet(false, true)) {
            runCatching { host.close() }
                .onFailure { System.err.println("Falha ao encerrar o host: ${it.message}") }
        }
    }
    try {
        host.start()
    } catch (failure: Throwable) {
        closeHost()
        throw failure
    }
    val stopped = CountDownLatch(1)
    val hook = Thread {
        try {
            closeHost()
        } finally {
            stopped.countDown()
        }
    }
    Runtime.getRuntime().addShutdownHook(hook)
    stopped.await()
    runCatching { Runtime.getRuntime().removeShutdownHook(hook) }
    closeHost()
}

@Composable
private fun ApplicationScope.EsqueceuWindow() {
    val windowState = rememberWindowState(width = 500.dp, height = 820.dp)
    // Preferência local do usuário (java.util.prefs). Ausente -> segue o tema do sistema.
    val prefs = remember { runCatching { Preferences.userRoot().node("com/esqueceu/app") }.getOrNull() }
    var stored: Boolean? by remember {
        mutableStateOf(
            runCatching {
                val raw = prefs?.get(DESKTOP_DARK_THEME_KEY, null)
                raw?.toBooleanStrictOrNull()
            }.getOrNull(),
        )
    }
    Window(onCloseRequest = { exitApplication() }, title = APP_NAME, state = windowState) {
        window.minimumSize = Dimension(380, 600)
        val darkTheme = stored ?: isSystemInDarkTheme()
        EsqueceuTheme(darkTheme = darkTheme) {
            SyncScreen(
                themeControls = {
                    ThemeToggle(darkTheme = darkTheme) {
                        val next = !darkTheme
                        stored = next
                        runCatching { prefs?.putBoolean(DESKTOP_DARK_THEME_KEY, next) }
                            .onFailure { System.err.println("Não foi possível salvar o tema: ${it.message}") }
                    }
                },
            )
        }
    }
}

private const val DESKTOP_DARK_THEME_KEY = "darkTheme"

internal data class SyncSnapshot(val config: DesktopSyncConfig, val data: ShoppingData, val lastSync: Long)

private fun peerOf(config: DesktopSyncConfig) = SyncPeer(config.hostId, "127.0.0.1", config.port)

/** Usado pelo autostart do host: um snapshot lido significa que o host responde. */
internal suspend fun fetchState(): SyncSnapshot {
    val config = readDesktopSyncConfig()
    val response = SyncWire.request(peerOf(config), config.code, JSONObject().put("op", "state"))
    val doc = decodeSyncDoc(response.getJSONObject("doc").toString())
    return SyncSnapshot(config, doc.shoppingData(), response.optLong("lastSync"))
}

private fun formatTime(value: Long): String = SimpleDateFormat("dd/MM HH:mm").format(Date(value))

/** Normaliza o código em 16 caracteres e o exibe em quatro grupos de quatro, numa linha só. */
private fun formatCode(raw: String): String {
    val clean = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
    return clean.chunked(4).joinToString("-")
}

/**
 * Estado do auto-início do host: [STARTING] mostra "Iniciando o serviço local...",
 * [FAILED] mostra o motivo da falha no SetupScreen.
 */
internal enum class HostStartup { IDLE, STARTING, FAILED }

/** Prazo (em ms) para o host subir antes de trocar a mensagem; 0 = sem auto-início. */
internal fun startupState(started: Boolean, deadline: Long, now: Long): HostStartup = when {
    !started -> HostStartup.IDLE
    now < deadline -> HostStartup.STARTING
    else -> HostStartup.FAILED
}

/** Mensagem da tela de setup: erro da última ação, falha do auto-início ou o status corrente. */
internal fun setupMessage(error: String?, startupFailure: String?, status: String): String = when {
    error != null -> error
    startupFailure != null -> startupFailure
    else -> status
}

/** Mensagem da barra de status enquanto o host ainda não responde. */
internal fun unavailableMessage(startup: HostStartup): String = when (startup) {
    HostStartup.IDLE -> "Serviço local indisponível"
    HostStartup.STARTING -> "Iniciando o serviço local..."
    HostStartup.FAILED -> "Serviço local indisponível"
}

@Composable
private fun SyncScreen(themeControls: @Composable () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val lock = remember { Mutex() }
    // Auto-início do host local: probe antes de qualquer spawn, no máximo um spawn por execução.
    // fetchState é suspend: o probe real é injetado aqui (startIfAbsent roda em Dispatchers.IO).
    val autostart = remember {
        DesktopHostAutostart(probe = { runBlocking { runCatching { fetchState() }.isSuccess } })
    }
    var data by remember { mutableStateOf<ShoppingData?>(null) }
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Conectando ao serviço local...") }
    var error by remember { mutableStateOf<String?>(null) }
    var lastSync by remember { mutableStateOf(0L) }
    var saving by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var showCode by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    var startup by remember { mutableStateOf(HostStartup.IDLE) }
    var startupFailure by remember { mutableStateOf<String?>(null) }
    var startupDeadline by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        // Primeira leitura: se o host não responde, tenta subir um processo destacado (uma única vez).
        when (val attempt = runCatching { withContext(Dispatchers.IO) { autostart.startIfAbsent() } }.getOrNull()) {
            HostStart.Started -> {
                startup = HostStartup.STARTING
                startupDeadline = System.currentTimeMillis() + HOST_START_TIMEOUT_MS
            }
            is HostStart.Failed -> {
                startup = HostStartup.FAILED
                startupFailure = attempt.message
            }
            else -> Unit // host já responde: nenhum processo novo
        }
        while (true) {
            delay(1000)
            if (!saving) {
                val seen = revision
                val result = runCatching { withContext(Dispatchers.IO) { lock.withLock { fetchState() } } }
                // Só aplica se nenhuma edição otimista ocorreu durante a ida ao host.
                if (revision == seen && !saving) {
                    result.onSuccess { snapshot ->
                        code = snapshot.config.code
                        data = snapshot.data
                        lastSync = snapshot.lastSync
                        status = "Sincronizado"
                        startup = HostStartup.IDLE
                    }.onFailure {
                        if (startup == HostStartup.STARTING) {
                            startup = startupState(true, startupDeadline, System.currentTimeMillis())
                        }
                        status = unavailableMessage(startup)
                    }
                }
            }
        }
    }

    val current = data
    if (current == null) {
        SetupScreen(installing, setupMessage(error, startupFailure, status)) {
            installing = true
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { installDesktopSyncService() } }
                    .onSuccess { status = "Sincronização ativada" }
                    .onFailure { error = it.message?.takeIf { message -> message.isNotBlank() }
                        ?: "Falha ao ativar a sincronização" }
                installing = false
            }
        }
        return
    }

    fun submit(base: ShoppingData, next: ShoppingData): Boolean {
        if (pending) return false
        pending = true
        saving = true
        revision += 1
        val confirmed = current
        data = next
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    lock.withLock {
                        val config = readDesktopSyncConfig()
                        val request = JSONObject()
                            .put("op", "edit")
                            .put("base", JSONObject(encodeShoppingData(base)))
                            .put("next", JSONObject(encodeShoppingData(next)))
                        val response = SyncWire.request(peerOf(config), config.code, request)
                        val doc = decodeSyncDoc(response.getJSONObject("doc").toString())
                        SyncSnapshot(config, doc.shoppingData(), response.optLong("lastSync"))
                    }
                }
            }.onSuccess { snapshot ->
                data = snapshot.data
                lastSync = snapshot.lastSync
                status = "Sincronizado"
                error = null
            }.onFailure {
                data = confirmed
                status = "Não sincronizado"
                error = "Não foi possível salvar; tente novamente."
            }
            saving = false
            pending = false
        }
        return true
    }

    SyncedShoppingApp(
        themeControls = themeControls,
        data = current,
        onChange = { base, next -> submit(base, next) },
        syncControls = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                val label = if (saving) "Salvando..."
                else if (lastSync > 0) "$status — ${formatTime(lastSync)}" else status
                Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val failure = error
                if (failure != null) {
                    Text(failure, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { error = null }) { Text("Dispensar aviso") }
                }
                TextButton(onClick = { showCode = true }) { Text("Vincular celular") }
            }
        },
    )

    if (showCode) {
        AlertDialog(
            onDismissRequest = { showCode = false },
            confirmButton = { TextButton(onClick = { showCode = false }) { Text("Fechar") } },
            title = { Text("Vincular celular") },
            text = {
                Column {
                    Text(
                        formatCode(code),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("No celular, abra Sincronizacao e digite este codigo uma vez.")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "O servico roda neste computador; o celular precisa estar na mesma rede.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun SetupScreen(busy: Boolean, message: String, onActivate: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Sincronização desativada", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Ative o serviço para salvar suas compras e sincronizar com o celular.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(message, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onActivate, enabled = !busy) {
                Text(if (busy) "Ativando..." else "Ativar sincronização")
            }
        }
    }
}
