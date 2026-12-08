package com.esqueceu.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension

fun main() = application {
    val store = remember { DesktopShoppingStore() }
    var loaded by remember { mutableStateOf(runCatching { store.load() }) }
    val windowState = rememberWindowState(width = 500.dp, height = 820.dp)

    Window(onCloseRequest = ::exitApplication, title = APP_NAME, state = windowState) {
        window.minimumSize = Dimension(380, 600)
        EsqueceuTheme {
            val result = loaded
            if (result.isSuccess) {
                ShoppingApp(initial = result.getOrThrow(), persist = { store.save(it) })
            } else {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Não foi possível abrir sua lista.", fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold, color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(8.dp))
                        Text(result.exceptionOrNull()?.message ?: "Erro desconhecido.",
                            fontSize = 14.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { loaded = runCatching { store.load() } },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
                            Text("Tentar novamente")
                        }
                    }
                }
            }
        }
    }
}
