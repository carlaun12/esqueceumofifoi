package com.esqueceu.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

@Composable
fun ThemeToggle(darkTheme: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(
            value = darkTheme,
            role = Role.Switch,
            onValueChange = { onToggle() },
        ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Tema escuro", modifier = Modifier.weight(1f))
        Switch(checked = darkTheme, onCheckedChange = null)
    }
}
