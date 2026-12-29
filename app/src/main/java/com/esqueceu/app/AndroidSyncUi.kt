package com.esqueceu.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.util.Locale

private const val CODE_LIMIT = 40

@Composable
fun SyncControls(manager: AndroidSyncManager) {
    val status by manager.status.collectAsState()
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    // O código digitado é de uso imediato e não é salvo entre telas/sessões.
    var code by remember { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    // A permissão é pedida só depois de o usuário clicar e informar um código válido.
    val askNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // Só inicia o serviço se esta sessão manual ainda está ativa com código.
        if (manager.status.value.enabled && !manager.pairingCode.isNullOrBlank()) {
            manager.startService()
        }
    }

    fun start() {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            manager.startService()
        }
    }

    fun link(raw: String) {
        if (!manager.enable(raw.ifBlank { null })) {
            error = "Código inválido. Use 16 caracteres, com hifens opcionais."
            return
        }
        error = null
        start()
        code = ""
        open = false
    }

    val tint = if (status.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    IconButton(
        onClick = {
            error = null
            open = true
        },
        modifier = Modifier.semantics {
            contentDescription = "Sincronizar com o PC"
            stateDescription = "Sincronização · ${statusLabel(status)}"
        },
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

    if (!open) return

    if (status.enabled) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Sincronizar com o PC") },
            text = {
                Text("Sessão manual ativa com o PC. Desligar encerra esta sessão e descarta o código; será preciso digitar um código novo na próxima vez.")
            },
            confirmButton = {
                TextButton(onClick = {
                    manager.disable()
                    manager.stopService()
                    code = ""
                    open = false
                }) { Text("Desligar") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("Fechar") }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Sincronizar com o PC") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Digite o código novo mostrado no PC. Ele vale só para esta sessão e não é salvo no aparelho.")
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = sanitizeCode(it) },
                    label = { Text("Código do PC") },
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { link(code) }) { Text("Vincular") }
        },
        dismissButton = {
            TextButton(onClick = { open = false }) { Text("Fechar") }
        },
    )
}

private fun statusLabel(status: AndroidSyncStatus): String {
    val message = status.message.trim()
    if (status.enabled && message.isNotEmpty()) return message
    return when {
        !status.enabled -> "desligada"
        else -> "aguardando código"
    }
}

private fun sanitizeCode(raw: String): String =
    raw.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(CODE_LIMIT)
