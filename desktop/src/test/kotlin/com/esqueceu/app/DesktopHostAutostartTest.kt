package com.esqueceu.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.math.BigDecimal
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files

/**
 * Regressão do antigo auto-início: a janela desktop abre e edita offline sem
 * serviço, rede ou descoberta. Só a ação manual de sincronizar gera um código
 * novo de sessão; desligar encerra a escuta e preserva o repository local.
 */
class DesktopHostAutostartTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun host(directory: java.nio.file.Path = folder.newFolder().toPath()) =
        DesktopSyncHost(directory, advertise = false)

    private fun list(id: String, name: String) = ShoppingList(id, name)

    private fun item(id: String, listId: String, name: String) = ShoppingItem(
        id = id, listId = listId, name = name, quantity = BigDecimal.ONE,
        unit = "un", priceCents = null, note = "", link = "", purchased = false,
    )

    @Test
    fun abrirOfflineCriaRepositorySemEscutaNemArtefatosDeServico() {
        val directory = folder.newFolder("offline").toPath()
        val host = host(directory)
        try {
            assertFalse("abrir a janela não pode iniciar sessão de rede", host.sessionActive)
            assertEquals("", host.config.code)
            val base = host.repository.state.value
            val next = ShoppingData(
                base.lists + list("lista-off", "Offline"),
                base.items + item("item-off", "lista-off", "Arroz"),
            )
            assertTrue(host.repository.edit(base, next))
            assertTrue(Files.exists(directory.resolve("sync-state.json")))
            assertTrue(decodeSyncDoc(Files.readString(directory.resolve("sync-state.json")))
                .items.containsKey("item-off"))
            assertFalse("não deve haver log de processo de serviço", Files.exists(directory.resolve("sync-service.log")))
            assertFalse("não deve haver stdin de serviço", Files.exists(directory.resolve("sync-service.stdin")))
            assertFalse("código de sessão não deve ser persistido",
                Files.readString(directory.resolve("host.json")).contains("code"))
        } finally {
            host.close()
        }
    }

    @Test
    fun sincronizarSoGeraCodigoAposAcaoManualESegueRenovando() {
        val directory = folder.newFolder("manual").toPath()
        val host = host(directory)
        try {
            assertEquals("", host.config.code)
            host.start()
            assertTrue(host.sessionActive)
            val first = host.config.code
            assertEquals(16, SyncWire.normalizeCode(first).length)
            assertTrue(first.all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" })
            assertFalse(Files.readString(directory.resolve("host.json")).contains(first))

            host.stopSession()
            assertFalse(host.sessionActive)
            assertEquals("", host.config.code)

            host.start()
            assertTrue(host.sessionActive)
            val second = host.config.code
            assertNotEquals("cada sessão manual deve gerar outro código", first, second)
            assertTrue(second.all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" })

            host.stopSession()
            assertFalse(host.sessionActive)
            assertEquals("", host.config.code)
        } finally {
            host.close()
        }
    }

    @Test
    fun desligarFechaAEscutaEMantemEdicaoOfflineSemAutoInicio() {
        val directory = folder.newFolder("stop").toPath()
        val host = host(directory)
        try {
            host.start()
            val port = host.config.port
            host.stopSession()
            assertFalse(host.sessionActive)
            assertThrows(Exception::class.java) {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 500)
                }
            }
            val base = host.repository.state.value
            assertTrue(host.repository.edit(base, ShoppingData(
                base.lists + list("lista-stop", "Depois"),
                base.items + item("item-stop", "lista-stop", "Feijão"),
            )))
            assertFalse("editar offline não pode religar a escuta", host.sessionActive)
            assertEquals("", host.config.code)
        } finally {
            host.close()
        }
    }

    @Test
    fun desligarMantemLockDoHostPreservado() {
        val directory = folder.newFolder("lock").toPath()
        val first = host(directory)
        try {
            first.start()
            first.stopSession()
            assertFalse(first.sessionActive)
            assertThrows(IllegalStateException::class.java) { host(directory) }
        } finally {
            first.close()
        }
        val second = host(directory)
        try {
            assertFalse(second.sessionActive)
            assertEquals("", second.config.code)
        } finally {
            second.close()
        }
    }
}
