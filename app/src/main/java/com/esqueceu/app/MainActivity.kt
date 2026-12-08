package com.esqueceu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(
            android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
        ))
        val store = ShoppingStore(this)
        val loaded = runCatching { store.load() }
        setContent {
            EsqueceuTheme {
                loaded.fold(
                    onSuccess = { ShoppingApp(it, store::save) },
                    onFailure = {
                        Surface(color = MaterialTheme.colorScheme.background) {
                            Text("Não foi possível abrir suas listas. Os dados foram preservados. Feche e tente novamente.",
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 80.dp))
                        }
                    },
                )
            }
        }
    }
}
