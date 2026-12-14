package com.esqueceu.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val PREFS_NAME = "shopping"
private const val KEY_DARK_THEME = "darkTheme"

class MainActivity : ComponentActivity() {

    /**
     * Preferência local do usuário (mesmo arquivo "shopping" usado pelas listas).
     * Nunca toca em dados de compras nem na sincronização.
     */
    private fun darkPrefs() = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** true/false gravado pelo usuário; null quando ainda não houve escolha. */
    private fun storedDarkTheme(): Boolean? = runCatching {
        val prefs = darkPrefs()
        if (prefs.contains(KEY_DARK_THEME)) prefs.getBoolean(KEY_DARK_THEME, false) else null
    }.getOrNull()

    private fun systemDarkTheme(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Estado inicial das barras antes do primeiro frame; o SideEffect abaixo
        // mantém em sincronia sempre que o tema efetivo muda.
        applySystemBars(storedDarkTheme() ?: systemDarkTheme())

        fun openManager() = runCatching { (application as EsqueceuApplication).syncManager }
        setContent {
            var loaded by remember { mutableStateOf(openManager()) }
            // null = usuário ainda não escolheu -> segue o tema do sistema.
            var stored: Boolean? by remember { mutableStateOf(storedDarkTheme()) }
            val darkTheme = stored ?: isSystemInDarkTheme()

            val toggleDarkTheme: () -> Unit = {
                val next = !darkTheme
                stored = next
                darkPrefs().edit().putBoolean(KEY_DARK_THEME, next).apply()
            }

            SideEffect { applySystemBars(darkTheme) }

            EsqueceuTheme(darkTheme = darkTheme) {
                loaded.fold(
                    onSuccess = { manager ->
                        val state by manager.repository.state.collectAsState()
                        // Ao abrir a Activity o app está em primeiro plano: retoma o
                        // serviço de sincronização se ele já estava habilitado.
                        LaunchedEffect(Unit) {
                            if (manager.status.value.enabled) manager.startService()
                        }
                        SyncedShoppingApp(
                            data = state,
                            onChange = { base, next -> manager.repository.edit(base, next) },
                            syncControls = { SyncControls(manager) },
                            settingsControls = {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ThemeToggle(darkTheme = darkTheme, onToggle = toggleDarkTheme)
                                    ExternalStorageSettings(manager)
                                }
                            },
                        )
                    },
                    onFailure = { failure ->
                        Surface(color = MaterialTheme.colorScheme.background) {
                            Column(Modifier.padding(horizontal = 24.dp, vertical = 80.dp)) {
                                if (failure is ExternalDatabaseUnavailable) {
                                    Text("Banco externo indisponível. Confira o acesso e o arquivo $EXTERNAL_DATABASE_PATH.")
                                    val requestAccess = rememberExternalDatabaseAccessRequest { granted ->
                                        if (granted) loaded = openManager()
                                    }
                                    TextButton(onClick = requestAccess) { Text("Verificar acesso") }
                                } else {
                                    Text("Não foi possível abrir suas listas. Os dados foram preservados. Feche e tente novamente.")
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    private fun applySystemBars(dark: Boolean) {
        val statusBar = if (dark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = statusBar, navigationBarStyle = statusBar)
    }
}
