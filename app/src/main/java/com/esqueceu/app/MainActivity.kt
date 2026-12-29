package com.esqueceu.app

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Estado inicial das barras antes do primeiro frame; o SideEffect abaixo
        // mantém em sincronia sempre que o tema efetivo muda.
        applySystemBars(storedDarkTheme() ?: false)

        val loaded = runCatching { (application as EsqueceuApplication).syncManager }
        setContent {
            // null = usuário ainda não escolheu -> usa o tema claro.
            var stored: Boolean? by remember { mutableStateOf(storedDarkTheme()) }
            val darkTheme = stored ?: false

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
                        // A sincronização é exclusivamente manual por sessão: abrir o app
                        // nunca inicia serviço nem retoma uma sessão anterior.
                        SyncedShoppingApp(
                            data = state,
                            onChange = { base, next -> manager.repository.edit(base, next) },
                            syncControls = { SyncControls(manager) },
                            themeControls = { ThemeToggle(darkTheme = darkTheme, onToggle = toggleDarkTheme) },
                            onThemeToggle = toggleDarkTheme,
                        )
                    },
                    onFailure = {
                        Surface(color = MaterialTheme.colorScheme.background) {
                            Text(
                                "Não foi possível abrir suas listas. Os dados foram preservados. Feche e tente novamente.",
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 80.dp),
                            )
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
