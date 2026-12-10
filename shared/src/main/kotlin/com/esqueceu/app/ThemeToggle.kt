package com.esqueceu.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun ThemeToggle(darkTheme: Boolean, onToggle: () -> Unit) {
    val tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
    val accent: Color = MaterialTheme.colorScheme.primary
    val backdrop: Color = MaterialTheme.colorScheme.surface
    val description = if (darkTheme) "Usar tema claro" else "Usar tema escuro"

    IconButton(
        onClick = onToggle,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val w = size.width
            val cx = w / 2f
            val cy = size.height / 2f
            val center = Offset(cx, cy)
            val radius = w * 0.28f
            if (!darkTheme) {
                // Lua: disco com um recorte deslocado na cor do cabeçalho.
                drawCircle(color = tint, radius = radius, center = center)
                drawCircle(
                    color = backdrop,
                    radius = radius * 0.88f,
                    center = Offset(cx + radius * 0.55f, cy - radius * 0.36f),
                )
                // Dois brilhos para reforçar a leitura de "noite".
                val spark = w * 0.045f
                drawCircle(color = accent, radius = spark, center = Offset(cx - radius * 1.05f, cy - radius * 0.85f))
                drawCircle(color = accent, radius = spark * 0.7f, center = Offset(cx - radius * 1.25f, cy + radius * 0.35f))
            } else {
                // Sol: disco com oito raios.
                drawCircle(color = accent, radius = radius * 0.62f, center = center)
                val inner = radius * 0.95f
                val outer = radius * 1.35f
                val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
                for (index in 0 until 8) {
                    val angle = Math.toRadians(index * 45.0)
                    drawLine(
                        color = accent,
                        start = Offset(cx + (inner * Math.cos(angle)).toFloat(), cy + (inner * Math.sin(angle)).toFloat()),
                        end = Offset(cx + (outer * Math.cos(angle)).toFloat(), cy + (outer * Math.sin(angle)).toFloat()),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
