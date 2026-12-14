package com.esqueceu.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun rememberExternalDatabaseAccessRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onResult)
    val storageSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        onResult(hasExternalDatabaseAccess(context))
    }
    return {
        when {
            hasExternalDatabaseAccess(context) -> onResult(true)
            Build.VERSION.SDK_INT >= 30 -> {
                val appUri = Uri.fromParts("package", context.packageName, null)
                try {
                    storageSettings.launch(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, appUri))
                } catch (error: ActivityNotFoundException) {
                    onResult(false)
                }
            }
            else -> legacyPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}

@Composable
internal fun ExternalStorageSettings(manager: AndroidSyncManager) {
    val external by manager.usesExternalStorage.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun switchStorage(enabled: Boolean) {
        busy = true
        error = null
        scope.launch {
            val saved = withContext(Dispatchers.IO) { manager.useExternalStorage(enabled) }
            if (!saved) error = "Não foi possível trocar o armazenamento das compras."
            busy = false
        }
    }

    val requestAccess = rememberExternalDatabaseAccessRequest { granted ->
        if (granted) switchStorage(true) else error = "Permita o acesso ao armazenamento para ativar."
    }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = external,
                enabled = !busy,
                role = Role.Switch,
                onValueChange = { enabled -> if (enabled) requestAccess() else switchStorage(false) },
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Usar banco no armazenamento externo")
                Text(EXTERNAL_DATABASE_PATH, style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = external, onCheckedChange = null, enabled = !busy)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
