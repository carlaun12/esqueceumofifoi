package com.esqueceu.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Auto-início do host local: comando de relançamento, teto de uma tentativa por
 * execução e falha clara sem executável válido. Nenhum teste sobe um host de sync.
 */
class DesktopHostAutostartTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val launcher = "/opt/esqueceu/bin/EsqueceuMoFiFoi"
    private val javaHome = "/opt/jdk-17"
    private val classPath = "/opt/esqueceu/lib/app/*"
    private val mainClass = "com.esqueceu.app.MainKt"

    /** Process sem comportamento: só conta spawns sem criar processo real. */
    private class FakeProcess : Process() {
        private val empty: InputStream = ByteArrayInputStream(ByteArray(0))
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = empty
        override fun getErrorStream(): InputStream = empty
        override fun waitFor(): Int = 0
        override fun exitValue(): Int = 0
        override fun destroy() = Unit
    }

    private fun existsOnly(vararg paths: String): (String) -> Boolean {
        val allowed = paths.toSet()
        return { path -> path in allowed }
    }

    private fun autostart(probe: () -> Boolean, spawn: (List<String>) -> Process, exists: (String) -> Boolean) =
        DesktopHostAutostart(
            directory = folder.root.toPath(),
            probe = probe,
            spawn = spawn,
            launcher = launcher,
            javaHome = javaHome,
            classPath = classPath,
            osName = "Linux",
            exists = exists,
        )

    @Test
    fun launcherJpackageViraComandoSemClasspath() {
        assertEquals(listOf(launcher, SYNC_SERVICE_FLAG), syncServiceCommand(launcher, javaHome, classPath, "Linux"))
    }

    @Test
    fun launcherJavaConhecidoCaiNoJavaDaJvm() {
        val command = syncServiceCommand("/opt/jdk-17/bin/java", javaHome, classPath, "Linux")
        assertEquals(listOf("$javaHome/bin/java", "-cp", classPath, mainClass, SYNC_SERVICE_FLAG), command)
    }

    @Test
    fun windowsUsaJavaExeComClasspath() {
        val command = syncServiceCommand(null, "C:\\Program Files\\Java\\jdk-17", classPath, "Windows 11")
        assertEquals(
            listOf("C:\\Program Files\\Java\\jdk-17\\bin\\java.exe", "-cp", classPath, mainClass, SYNC_SERVICE_FLAG),
            command,
        )
    }

    @Test
    fun linuxUsaJavaSemExtencao() {
        val command = syncServiceCommand(null, "/usr/lib/jvm/java-17-openjdk", classPath, "Linux")
        assertEquals(
            listOf("/usr/lib/jvm/java-17-openjdk/bin/java", "-cp", classPath, mainClass, SYNC_SERVICE_FLAG),
            command,
        )
    }

    @Test
    fun semNenhumCandidatoComandoVazio() {
        assertEquals(emptyList<String>(), syncServiceCommand("", "", "", "Linux"))
        assertEquals(emptyList<String>(), syncServiceCommand(null, " ", " ", "Linux"))
    }

    @Test
    fun relaunchPrefereLauncherValidoEUsaJavaQuandoLauncherSome() {
        val launcherCommand = syncServiceRelaunchCommand(
            launcher, javaHome, classPath, "Linux", exists = existsOnly(launcher),
        )
        assertEquals(listOf(launcher, SYNC_SERVICE_FLAG), launcherCommand)

        val javaCommand = syncServiceRelaunchCommand(
            launcher, javaHome, classPath, "Linux", exists = existsOnly("$javaHome/bin/java"),
        )
        assertEquals(listOf("$javaHome/bin/java", "-cp", classPath, mainClass, SYNC_SERVICE_FLAG), javaCommand)
    }

    @Test
    fun hostRespondenteNaoSpawnaNada() {
        val spawned = AtomicInteger(0)
        val result = autostart(probe = { true }, spawn = { spawned.incrementAndGet(); FakeProcess() }, exists = existsOnly(launcher))
            .startIfAbsent()

        assertEquals(HostStart.Ignored, result)
        assertEquals(0, spawned.get())
    }

    @Test
    fun spawnUnicoPorExecucaoMesmoSemResposta() {
        val spawned = AtomicInteger(0)
        val autostart = autostart(probe = { false }, spawn = { spawned.incrementAndGet(); FakeProcess() }, exists = existsOnly(launcher))

        assertEquals(HostStart.Started, autostart.startIfAbsent())
        // Polls seguintes: nenhum spawn novo, mesmo com o host ainda fora do ar.
        assertEquals(HostStart.Ignored, autostart.startIfAbsent())
        assertEquals(HostStart.Ignored, autostart.startIfAbsent())
        assertEquals(1, spawned.get())
    }

    @Test
    fun semNenhumExecutavelValidoFalhaExplicando() {
        val spawned = AtomicInteger(0)
        val result = autostart(probe = { false }, spawn = { spawned.incrementAndGet(); FakeProcess() }, exists = existsOnly())
            .startIfAbsent() as HostStart.Failed

        assertTrue(result.message.contains("serviço local"))
        assertTrue(result.message.contains(launcher))
        assertTrue(result.message.contains("$javaHome/bin/java"))
        assertEquals(0, spawned.get())
    }

    @Test
    fun probeLancadoViraFalhaSemSpawn() {
        val spawned = AtomicInteger(0)
        val result = autostart(
            probe = { throw IllegalStateException("host.json ausente") },
            spawn = { spawned.incrementAndGet(); FakeProcess() },
            exists = existsOnly(launcher),
        ).startIfAbsent() as HostStart.Failed

        assertTrue(result.message.contains("host.json ausente"))
        assertEquals(0, spawned.get())
    }

    @Test
    fun spawnDestacadoSobreviveEGravaLogEmAppend() {
        assumeTrue("Shell não existe no Windows", !System.getProperty("os.name").contains("Windows", ignoreCase = true))
        val directory = folder.newFolder("dados").toPath()
        val log = directory.resolve(SERVICE_LOG_FILE).toFile()

        val first = spawnDetachedService(listOf("/bin/sh", "-c", "echo primeiro"), directory)
        val second = spawnDetachedService(listOf("/bin/sh", "-c", "echo segundo"), directory)
        try {
            assertEquals(0, first.waitFor())
            assertEquals(0, second.waitFor())
            val text = log.readText()
            assertTrue(text.contains("primeiro"))
            assertTrue(text.contains("segundo"))
            assertTrue("log deve ser acrescentado, não substituído", text.contains("Iniciando o serviço local"))
            assertTrue("entrada do serviço deve existir e ser vazia", Files.size(directory.resolve(SERVICE_INPUT_FILE)) == 0L)
        } finally {
            first.destroyForcibly()
            second.destroyForcibly()
        }
    }

    @Test
    fun spawnDestacadoNaoBloqueia() {
        assumeTrue("Shell não existe no Windows", !System.getProperty("os.name").contains("Windows", ignoreCase = true))
        val directory = folder.newFolder("detached").toPath()

        val process = spawnDetachedService(listOf("/bin/sh", "-c", "sleep 1"), directory)
        try {
            assertTrue("spawn não pode esperar o processo", process.isAlive)
        } finally {
            process.destroyForcibly()
        }
    }

    @Test
    fun mensagensDaUiDuranteAutoInicio() {
        assertEquals(HostStartup.IDLE, startupState(started = false, deadline = 0L, now = 5_000L))
        assertEquals(HostStartup.STARTING, startupState(started = true, deadline = 10_000L, now = 5_000L))
        assertEquals(HostStartup.FAILED, startupState(started = true, deadline = 10_000L, now = 10_000L))

        assertEquals("Iniciando o serviço local...", unavailableMessage(HostStartup.STARTING))
        assertEquals("Serviço local indisponível", unavailableMessage(HostStartup.IDLE))
        assertEquals("Serviço local indisponível", unavailableMessage(HostStartup.FAILED))

        assertEquals("Iniciando o serviço local...", setupMessage(null, null, "Iniciando o serviço local..."))
        assertEquals(
            "Não foi possível iniciar o serviço local: launcher ausente",
            setupMessage(null, "Não foi possível iniciar o serviço local: launcher ausente", "Serviço local indisponível"),
        )
        assertEquals("Falha ao ativar a sincronização", setupMessage("Falha ao ativar a sincronização", null, "Conectando ao serviço local..."))
        assertFalse(startupState(started = false, deadline = 0L, now = 5_000L) == HostStartup.STARTING)
    }
}
