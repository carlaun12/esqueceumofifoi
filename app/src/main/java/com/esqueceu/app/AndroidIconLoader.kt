package com.esqueceu.app

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

/** Decodifica os PNGs do catálogo com BitmapFactory, via classloader, e mantém cache. */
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
        val bitmap = stream.use { BitmapFactory.decodeStream(it) } ?: return null
        val image = bitmap.asImageBitmap()
        cache[iconId] = image
        return image
    }

    override fun clearCache() {
        cache.clear()
    }
}
