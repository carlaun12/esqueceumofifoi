package com.esqueceu.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap

/** Carregador de PNGs 72x72 do catálogo; cada plataforma usa classloader + decoder nativo. */
interface IconBitmapLoader {
    fun load(iconId: String): ImageBitmap?
    fun clearCache()
}

/**
 * Recursos ficam em `shared/src/main/resources/icons/<iconId>.png` e são lidos pelo
 * classloader. O objeto `PlatformIconLoader` é implementado em `:app` (BitmapFactory)
 * e em `:desktop` (Skia), com cache em memória próprio.
 */
fun loadIconBitmap(iconId: String): ImageBitmap? {
    if (!IconCatalog.isValidId(iconId)) return null
    return runCatching { PlatformIconLoader.load(iconId) }.getOrNull()
}

@Composable
fun rememberIconBitmap(iconId: String): ImageBitmap? {
    val safeId = iconId.takeIf { IconCatalog.isValidId(it) } ?: IconCatalog.FALLBACK_ID
    return remember(safeId) { loadIconBitmap(safeId) }
}
