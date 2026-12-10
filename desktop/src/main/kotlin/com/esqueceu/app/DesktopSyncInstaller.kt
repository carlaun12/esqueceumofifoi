package com.esqueceu.app

import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.TimeUnit

private const val SERVICE_UNIT = "esqueceu-sync.service"
private const val BINARY_NAME = "EsqueceuMoFiFoi.AppImage"
private const val TIMEOUT_SECONDS = 30L
private const val OUTPUT_LIMIT_BYTES = 8192

/** Copia o AppImage (com JVM embutida) para o diretório do usuário e ativa o serviço systemd de usuário. */
fun installDesktopSyncService(source: Path? = null) {
    val appImage = resolveSource(source)
    val dataHome = xdgDirectory("XDG_DATA_HOME", ".local/share")
    val configHome = xdgDirectory("XDG_CONFIG_HOME", ".config")
    val binary = dataHome.resolve("esqueceu-mo-fi-foi/bin").resolve(BINARY_NAME)
    Files.createDirectories(binary.parent)
    val replaced = copyBinary(appImage, binary)
    val unit = configHome.resolve("systemd/user").resolve(SERVICE_UNIT)
    Files.createDirectories(unit.parent)
    Files.writeString(unit, unitFile(binary, dataHome, configHome))
    val active = isServiceActive()
    systemctl("--user", "daemon-reload")
    systemctl("--user", "enable", "--now", SERVICE_UNIT)
    if (replaced && active) systemctl("--user", "restart", SERVICE_UNIT)
}

private fun resolveSource(source: Path?): Path {
    val candidate = source
        ?: System.getenv("APPIMAGE")?.takeIf { it.isNotBlank() }?.let { Paths.get(it) }
        ?: throw IOException("AppImage nao informado: passe o caminho ou defina APPIMAGE.")
    val absolute = candidate.toAbsolutePath().normalize()
    if (!Files.isRegularFile(absolute)) throw IOException("AppImage ausente: $absolute")
    return absolute
}

/**
 * Usa a variável XDG somente quando é absoluta e não vazia; caso contrário cai no
 * diretório do usuário, exatamente como defaultDataFile() (evita apontar para o cwd).
 */
private fun xdgDirectory(name: String, fallback: String): Path {
    val configured = System.getenv(name)?.trim().orEmpty()
    val base = if (configured.isNotEmpty() && Paths.get(configured).isAbsolute) {
        Paths.get(configured)
    } else {
        Paths.get(System.getProperty("user.home")).resolve(fallback)
    }
    val path = base.toAbsolutePath().normalize()
    Files.createDirectories(path)
    return path
}

private fun copyBinary(source: Path, target: Path): Boolean {
    val existed = Files.exists(target)
    val temporary = Files.createTempFile(target.parent, target.fileName.toString(), ".tmp")
    try {
        Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING)
        Files.setPosixFilePermissions(temporary, PosixFilePermissions.fromString("rwxr-xr-x"))
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (failure: AtomicMoveNotSupportedException) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        runCatching { Files.deleteIfExists(temporary) }
    }
    return existed
}

private fun unitFile(binary: Path, dataHome: Path, configHome: Path): String = buildString {
    appendLine("[Unit]")
    appendLine("Description=Esqueceu mo fi foi? sincronizacao")
    appendLine("After=network-online.target")
    appendLine()
    appendLine("[Service]")
    appendLine("Type=simple")
    appendLine("Environment=\"XDG_DATA_HOME=${escape(dataHome.toString())}\"")
    appendLine("Environment=\"XDG_CONFIG_HOME=${escape(configHome.toString())}\"")
    appendLine("ExecStart=\"${escape(binary.toString())}\" --sync-service")
    appendLine("Restart=on-failure")
    appendLine("RestartSec=5")
    appendLine("SuccessExitStatus=143")
    appendLine("KillMode=mixed")
    appendLine("TimeoutStopSec=30")
    appendLine()
    appendLine("[Install]")
    appendLine("WantedBy=default.target")
}

private fun escape(value: String): String =
    value.replace("\\", "\\\\").replace("%", "%%").replace("\"", "\\\"")

/**
 * Helper único de systemctl. A saída vai para um arquivo temporário removido no finally:
 * ler o pipe antes do waitFor segura o processo e impede o timeout de acontecer.
 */
private fun systemctl(vararg arguments: String, tolerateFailure: Boolean = false): String {
    val command = listOf("systemctl") + arguments
    val log = Files.createTempFile("esqueceu-systemctl", ".log")
    try {
        val process = ProcessBuilder(command)
            .redirectOutput(log.toFile())
            .redirectErrorStream(true)
            .start()
        if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            process.waitFor(5, TimeUnit.SECONDS)
            throw IOException("systemctl ${arguments.joinToString(" ")} excedeu ${TIMEOUT_SECONDS}s")
        }
        val text = readLimited(log)
        val code = process.exitValue()
        if (code != 0 && !tolerateFailure) {
            throw IOException(
                "systemctl ${arguments.joinToString(" ")} falhou (código $code): ${text.ifBlank { "sem saída" }}"
            )
        }
        return text
    } finally {
        runCatching { Files.deleteIfExists(log) }
    }
}

private fun readLimited(log: Path): String =
    Files.newInputStream(log).use { input ->
        val buffer = ByteArray(OUTPUT_LIMIT_BYTES)
        val size = input.readNBytes(buffer, 0, OUTPUT_LIMIT_BYTES)
        String(buffer, 0, size, StandardCharsets.UTF_8).trim()
    }

private fun isServiceActive(): Boolean =
    runCatching { systemctl("--user", "is-active", SERVICE_UNIT, tolerateFailure = true) }
        .getOrNull()
        .equals("active", ignoreCase = true)
