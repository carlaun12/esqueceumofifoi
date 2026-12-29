package com.esqueceu.app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import java.util.concurrent.ConcurrentHashMap

/** Decodifica os PNGs do catálogo com Skia, via classloader, e mantém cache. */
object PlatformIconLoader : IconBitmapLoader {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    override fun load(iconId: String): ImageBitmap? {
        if (!IconCatalog.isValidId(iconId)) return null
        cache[iconId]?.let { return it }
        val path = "icons/$iconId.png"
        val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
            ?: PlatformIconLoader::class.java.classLoader?.getResourceAsStream(path)
            ?: IconBitmapLoader::class.java.classLoader?.getResourceAsStream(path)
            ?: return null
        val bytes = stream.use { it.readBytes() }
        if (bytes.isEmpty()) return null
        val image = Image.makeFromEncoded(bytes).toComposeImageBitmap()
        cache[iconId] = image
        return image
    }

    override fun clearCache() {
        cache.clear()
    }
}
