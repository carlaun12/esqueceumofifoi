package com.esqueceu.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

private const val CODE_LIMIT = 40

@Composable
fun SyncControls(manager: AndroidSyncManager) {
    val status by manager.status.collectAsState()
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    // A permissão é pedida só quando o usuário ativa a sincronização; negar não
    // impede o serviço de primeiro plano de continuar.
    val askNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // Só inicia o serviço se a sincronização está habilitada.
        if (manager.status.value.enabled) manager.startService()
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
        open = false
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "Sincronização · ${statusLabel(status)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { open = true }) {
            Text(if (status.paired) "Configurar" else "Vincular PC")
        }
    }

    if (!open) return

    if (status.paired && status.enabled) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Sincronizar com o PC") },
            text = { Text("Sincronização ativa com o PC vinculado. Pausar mantém as compras e o código para retomar depois.") },
            confirmButton = {
                TextButton(onClick = {
                    manager.disable()
                    manager.stopService()
                    open = false
                }) { Text("Pausar") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("Fechar") }
            },
        )
        return
    }

    if (status.paired) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Sincronizar com o PC") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("O PC já está vinculado e o código foi salvo. Retomar volta a sincronizar sem digitar o código de novo.")
                    error?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (manager.enable(null)) {
                        error = null
                        start()
                        open = false
                    } else {
                        error = "Não foi possível retomar. Vincule o PC com um código novo."
                    }
                }) { Text("Retomar") }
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
                Text("Cole o código mostrado no PC. Ele é usado uma vez; depois a descoberta é automática na rede local.")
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
        status.paired -> "ativa"
        else -> "aguardando código"
    }
}

private fun sanitizeCode(raw: String): String =
    raw.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(CODE_LIMIT)
