package com.esqueceu.app

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardOpenOption
import java.nio.charset.StandardCharsets

/** Argumento que faz o mesmo binário virar host de sincronização (sem janela). */
internal const val SYNC_SERVICE_FLAG = "--sync-service"

/** Classe principal do app: alvo do -cp quando o host é iniciado pelo java da JVM atual. */
internal const val SYNC_MAIN_CLASS = "com.esqueceu.app.MainKt"

/** Nome do log do serviço, em defaultDataFile().parent. */
internal const val SERVICE_LOG_FILE = "sync-service.log"

/** Entrada vazia do serviço: evita que ele leia o terminal do usuário. internal para o teste. */
internal const val SERVICE_INPUT_FILE = "sync-service.stdin"

/** Tempo máximo esperando o host subir antes de trocar a mensagem da UI. */
internal const val HOST_START_TIMEOUT_MS = 10_000L

/** Resultado da tentativa única de subir o host local. */
internal sealed interface HostStart {

    /** Um processo novo foi criado com --sync-service. */
    data object Started : HostStart

    /** Nada foi iniciado e a UI deve mostrar [message]. */
    data class Failed(val message: String) : HostStart

    /** Host já responde ou a tentativa única já aconteceu. */
    data object Ignored : HostStart
}

/**
 * Executáveis candidatos, na ordem de preferência: o launcher do app (distribuição
 * jpackage/AppImage, cujo [ProcessHandle.current().info().command] é o binário nativo)
 * e o java da JVM atual (caso de ./gradlew :desktop:run). Launcher java conhecido é
 * descartado: nesses casos o próprio caminho do java é usado com o classpath.
 */
private fun executableCandidates(launcher: String?, javaHome: String, osName: String): List<String> {
    val candidates = mutableListOf<String>()
    val launcherPath = launcher?.trim().orEmpty()
    if (launcherPath.isNotEmpty() && !isJavaBinary(launcherPath)) candidates += launcherPath
    val java = javaExecutable(javaHome, osName)
    if (java.isNotEmpty()) candidates += java
    return candidates
}

private fun javaExecutable(javaHome: String, osName: String): String {
    val windows = osName.contains("windows", ignoreCase = true)
    val home = javaHome.trim().trim('"').trimEnd('/', '\\')
    if (home.isEmpty()) return ""
    val separator = if (windows) "\\" else "/"
    val name = if (windows) "java.exe" else "java"
    return "$home${separator}bin$separator$name"
}

private fun isJavaBinary(executable: String): Boolean {
    // Corta nos dois separadores: o teste simula Windows rodando no Linux.
    val name = executable.substringAfterLast('/').substringAfterLast('\\').lowercase()
    return name == "java" || name == "java.exe"
}

/**
 * Comando de relançamento sem checagem de disco: launcher quando válido (sem -cp) ou
 * java da JVM atual com -cp e a classe principal. Lista vazia quando não há candidato.
 */
internal fun syncServiceCommand(
    launcher: String?,
    javaHome: String,
    classPath: String,
    osName: String,
): List<String> = commandFor(executableCandidates(launcher, javaHome, osName).firstOrNull().orEmpty(), classPath)

/**
 * Igual a [syncServiceCommand], mas validando em disco na ordem (a) launcher e
 * (b) java do [javaHome]; sem nenhum válido, falha com [IOException] explicando quais
 * caminhos foram testados.
 */
internal fun syncServiceRelaunchCommand(
    launcher: String?,
    javaHome: String,
    classPath: String,
    osName: String,
    exists: (String) -> Boolean = { path -> Files.isExecutable(Paths.get(path)) },
): List<String> {
    val tested = mutableListOf<String>()
    executableCandidates(launcher, javaHome, osName).forEach { candidate ->
        if (exists(candidate)) return commandFor(candidate, classPath)
        tested += candidate
    }
    throw IOException(
        "Nenhum executável válido para o serviço local (testados: ${tested.joinToString(", ")})."
    )
}

private fun commandFor(executable: String, classPath: String): List<String> {
    if (executable.isBlank()) return emptyList()
    val java = isJavaBinary(executable)
    val arguments = if (java) {
        val path = classPath.trim()
        if (path.isEmpty()) emptyList() else listOf("-cp", path, SYNC_MAIN_CLASS)
    } else {
        emptyList()
    }
    return listOf(executable) + arguments + SYNC_SERVICE_FLAG
}

/**
 * Inicia o host local uma única vez por execução do app. O probe roda antes de qualquer
 * spawn: se o host responde, nada é criado. [fetchState] é suspend, então quem conhece o
 * host injeta o probe real (ex.: { runBlocking { runCatching { fetchState() }.isSuccess } });
 * o default assume "ainda não responde" para não acoplar o suspend aqui.
 */
internal class DesktopHostAutostart(
    private val directory: Path = defaultDataFile().parent!!,
    private val probe: () -> Boolean = { false },
    private val spawn: (List<String>) -> Process = { command -> spawnDetachedService(command, directory) },
    private val launcher: String? = ProcessHandle.current().info().command().orElse(null),
    private val javaHome: String = System.getProperty("java.home").orEmpty(),
    private val classPath: String = System.getProperty("java.class.path").orEmpty(),
    private val osName: String = System.getProperty("os.name").orEmpty(),
    private val exists: (String) -> Boolean = { path -> Files.isExecutable(Paths.get(path)) },
) {

    @Volatile
    private var attempted = false

    /** Nunca lança: falha vira [HostStart.Failed] com mensagem para a UI. */
    fun startIfAbsent(): HostStart {
        if (attempted) return HostStart.Ignored
        attempted = true
        return try {
            if (probe()) return HostStart.Ignored
            spawn(syncServiceRelaunchCommand(launcher, javaHome, classPath, osName, exists = exists))
            HostStart.Started
        } catch (failure: Throwable) {
            val detail = failure.message?.takeIf { it.isNotBlank() }
            HostStart.Failed(
                if (detail == null) "Não foi possível iniciar o serviço local."
                else "Não foi possível iniciar o serviço local: $detail"
            )
        }
    }
}

/**
 * Spawn destacado: stdout/stderros em sync-service.log (append), stdin de um arquivo
 * vazio e sem waitFor, para o host sobreviver ao fechamento da janela.
 */
internal fun spawnDetachedService(command: List<String>, directory: Path): Process {
    Files.createDirectories(directory)
    val log = directory.resolve(SERVICE_LOG_FILE)
    val input = directory.resolve(SERVICE_INPUT_FILE)
    runCatching { Files.createFile(input) }
    if (Files.notExists(input)) throw IOException("Entrada vazia ausente: $input")
    runCatching {
        Files.writeString(log, "Iniciando o serviço local: ${command.joinToString(" ")}\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)
    }
    val builder = ProcessBuilder(command)
        .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()))
        .redirectError(ProcessBuilder.Redirect.appendTo(log.toFile()))
        // Redirect.from(File) é aceito por qualquer ProcessBuilder; DISCARD nem sempre.
        .redirectInput(ProcessBuilder.Redirect.from(input.toFile()))
    return builder.start()
}
