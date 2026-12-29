package com.esqueceu.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.util.prefs.Preferences

private val HELP = """
--help                 mostra estas opções
""".trimIndent()

fun main(args: Array<String>) {
    when (args.firstOrNull()) {
        "--help" -> println(HELP)
        else -> application { EsqueceuWindow() }
    }
}

@Composable
private fun ApplicationScope.EsqueceuWindow() {
    val windowState = rememberWindowState(width = 500.dp, height = 820.dp)
    // Preferência local do usuário (java.util.prefs). Ausente -> usa o tema claro.
    val prefs = remember { runCatching { Preferences.userRoot().node("com/esqueceu/app") }.getOrNull() }
    var stored: Boolean? by remember {
        mutableStateOf(
            runCatching {
                val raw = prefs?.get(DESKTOP_DARK_THEME_KEY, null)
                raw?.toBooleanStrictOrNull()
            }.getOrNull(),
        )
    }
    val hostResult = remember { runCatching { DesktopSyncHost() } }
    val host = hostResult.getOrNull()
    DisposableEffect(host) {
        onDispose { runCatching { host?.close() } }
    }
    Window(onCloseRequest = { exitApplication() }, title = APP_NAME, state = windowState) {
        window.minimumSize = Dimension(380, 600)
        val darkTheme = stored ?: false
        val toggleTheme: () -> Unit = {
            val next = !darkTheme
            stored = next
            runCatching { prefs?.putBoolean(DESKTOP_DARK_THEME_KEY, next) }
                .onFailure { System.err.println("Não foi possível salvar o tema: ${it.message}") }
        }
        EsqueceuTheme(darkTheme = darkTheme) {
            val themeControls: @Composable () -> Unit = { ThemeToggle(darkTheme = darkTheme, onToggle = toggleTheme) }
            if (host == null) {
                LoadFailureScreen()
            } else {
                OfflineShoppingApp(host, themeControls, toggleTheme)
            }
        }
    }
}

private const val DESKTOP_DARK_THEME_KEY = "darkTheme"

/** Normaliza o código em 16 caracteres e o exibe em quatro grupos de quatro, numa linha só. */
private fun formatCode(raw: String): String {
    val clean = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
    return clean.chunked(4).joinToString("-")
}

@Composable
private fun OfflineShoppingApp(
    host: DesktopSyncHost,
    themeControls: @Composable () -> Unit,
    onThemeToggle: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val data by host.repository.state.collectAsState()
    var sessionCode by remember { mutableStateOf<String?>(null) }
    var showCode by remember { mutableStateOf(false) }
    var showSync by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun startSession() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    host.start()
                    host.config.code
                }
            }
            result.onSuccess { code ->
                sessionCode = code
                showSync = false
                showCode = true
            }.onFailure {
                sessionCode = null
                showCode = false
                error = "Não foi possível iniciar a sincronização."
            }
            busy = false
        }
    }

    fun stopSession() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { host.stopSession() }
            }.onFailure {
                error = "Não foi possível desligar a sincronização."
            }
            sessionCode = null
            showCode = false
            busy = false
        }
    }

    SyncedShoppingApp(
        themeControls = themeControls,
        onThemeToggle = onThemeToggle,
        data = data,
        onChange = { base, next -> host.repository.edit(base, next) },
        syncControls = {
            val active = sessionCode != null
            val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            IconButton(
                onClick = { showSync = true },
                modifier = Modifier.semantics { contentDescription = "Sincronizar com o PC" },
            ) {
                Canvas(Modifier.size(22.dp)) {
                    val scale = size.minDimension / 24f
                    val stroke = Stroke(width = 1.8f * scale, cap = StrokeCap.Round)
                    drawArc(
                        color = tint,
                        startAngle = 205f,
                        sweepAngle = 125f,
                        useCenter = false,
                        topLeft = Offset(5f * scale, 5f * scale),
                        size = Size(14f * scale, 14f * scale),
                        style = stroke,
                    )
                    drawArc(
                        color = tint,
                        startAngle = 25f,
                        sweepAngle = 125f,
                        useCenter = false,
                        topLeft = Offset(5f * scale, 5f * scale),
                        size = Size(14f * scale, 14f * scale),
                        style = stroke,
                    )
                    drawLine(tint, Offset(15.5f * scale, 4.2f * scale), Offset(18.8f * scale, 8.4f * scale), stroke.width, StrokeCap.Round)
                    drawLine(tint, Offset(18.8f * scale, 8.4f * scale), Offset(13.6f * scale, 8.7f * scale), stroke.width, StrokeCap.Round)
                    drawLine(tint, Offset(8.5f * scale, 19.8f * scale), Offset(5.2f * scale, 15.6f * scale), stroke.width, StrokeCap.Round)
                    drawLine(tint, Offset(5.2f * scale, 15.6f * scale), Offset(10.4f * scale, 15.3f * scale), stroke.width, StrokeCap.Round)
                }
            }
        },
    )

    if (showSync) {
        val active = sessionCode != null
        val label = when {
            busy && !active -> "Iniciando sincronização..."
            busy && active -> "Desligando sincronização..."
            active -> "Sincronização ligada — aguardando o celular"
            else -> "Sincronização desligada"
        }
        val failure = error
        AlertDialog(
            onDismissRequest = { showSync = false },
            title = { Text("Sincronizar com o PC") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (failure != null) {
                        Text(failure, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { error = null }) { Text("Dispensar aviso") }
                    }
                }
            },
            confirmButton = {
                if (active) {
                    Row {
                        TextButton(onClick = {
                            showSync = false
                            showCode = true
                        }, enabled = !busy) { Text("Mostrar código") }
                        TextButton(onClick = { stopSession() }, enabled = !busy) { Text("Desligar") }
                    }
                } else {
                    TextButton(onClick = { startSession() }, enabled = !busy) { Text("Sincronizar") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSync = false }) { Text("Fechar") }
            },
        )
    }

    val code = sessionCode
    if (showCode && code != null) {
        AlertDialog(
            onDismissRequest = { showCode = false },
            title = { Text("Código de pareamento") },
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
                    Text("No celular, abra Sincronização, toque em Vincular PC e digite este código.")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "O código vale só nesta sessão. O computador fica ouvindo na rede local até você desligar ou fechar o app.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showCode = false }) { Text("Fechar") }
            },
            dismissButton = {
                TextButton(onClick = { stopSession() }, enabled = !busy) { Text("Desligar") }
            },
        )
    }
}

@Composable
private fun LoadFailureScreen() {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Não foi possível abrir suas listas", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Os dados foram preservados. Verifique se outro processo usa o mesmo diretório e tente novamente.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
