package com.esqueceu.app

import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class DesktopShoppingStore(target: Path = defaultDataFile()) {

    private val path: Path = target.toAbsolutePath()

    fun load(): ShoppingData {
        // A missing file means first launch. A saved empty list must stay empty.
        // An inaccessible path is not "missing": readString reports that error.
        if (Files.notExists(path)) return sampleData()
        return decodeShoppingData(Files.readString(path, StandardCharsets.UTF_8))
    }

    fun save(data: ShoppingData): Boolean {
        val encoded = encodeShoppingData(data)
        val directory = path.parent
        var temporary: Path? = null
        return try {
            if (directory != null) Files.createDirectories(directory)
            temporary = Files.createTempFile(directory, "shopping", ".json.tmp")
            Files.writeString(temporary, encoded, StandardCharsets.UTF_8)
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (failure: AtomicMoveNotSupportedException) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
            }
            true
        } catch (failure: IOException) {
            System.err.println("Não foi possível salvar em $path: ${failure.message}")
            false
        } finally {
            temporary?.let { candidate ->
                try {
                    Files.deleteIfExists(candidate)
                } catch (failure: IOException) {
                    System.err.println("Não foi possível remover o temporário $candidate: ${failure.message}")
                }
            }
        }
    }
}

fun defaultDataFile(): Path {
    val configured = System.getenv("XDG_DATA_HOME")?.trim().orEmpty()
    val base = if (configured.isNotEmpty() && Path.of(configured).isAbsolute) {
        Path.of(configured)
    } else {
        Path.of(System.getProperty("user.home"), ".local", "share")
    }
    return base.resolve("esqueceu-mo-fi-foi").resolve("shopping.json").toAbsolutePath()
}
