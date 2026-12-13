package com.esqueceu.app

import java.math.BigDecimal
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopShoppingStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun newFile(name: String = "shopping.json"): Path = folder.newFile(name).toPath()

    private fun sample(): ShoppingData = ShoppingData(
        lists = listOf(ShoppingList(id = "mercado", name = "Mercado")),
        items = listOf(
            ShoppingItem(
                id = "11111111-1111-1111-1111-111111111111",
                tagIds = setOf("mercado"),
                name = "Arroz",
                quantity = BigDecimal("1.500"),
                unit = "kg",
                priceCents = 1990L,
                note = "",
                link = "",
                purchased = true
            )
        )
    )

    @Test
    fun salvarEReabrirPreservaItemCompleto() {
        val path = newFile()
        assertTrue(DesktopShoppingStore(path).save(sample()))

        val reloaded = DesktopShoppingStore(path).load()

        assertEquals(1, reloaded.lists.size)
        assertEquals("mercado", reloaded.lists[0].id)
        assertEquals("Mercado", reloaded.lists[0].name)
        assertEquals(1, reloaded.items.size)

        val item = reloaded.items[0]
        assertEquals("Arroz", item.name)
        assertEquals(setOf("mercado"), item.tagIds)
        assertEquals(BigDecimal("1.500"), item.quantity)
        assertEquals("kg", item.unit)
        assertEquals(1990L, item.priceCents)
        assertTrue(item.purchased)
    }

    @Test
    fun listasEItensVaziosPersistem() {
        val path = newFile()
        assertTrue(DesktopShoppingStore(path).save(ShoppingData(emptyList(), emptyList())))

        val reloaded = DesktopShoppingStore(path).load()
        assertTrue(reloaded.lists.isEmpty())
        assertTrue(reloaded.items.isEmpty())
    }

    @Test
    fun loadSemArquivoGeraDadosDemo() {
        val path = folder.root.toPath().resolve("ausente.json")
        assertFalse(Files.exists(path))

        val data = DesktopShoppingStore(path).load()
        val demo = sampleData()

        assertEquals(demo.lists.map { it.id }, data.lists.map { it.id })
        assertEquals(demo.items.size, data.items.size)
    }

    @Test
    fun dadoCorrompidoLancaSemSobrescrever() {
        val path = newFile()
        val original = "{ isto nao e json valido"
        Files.writeString(path, original)

        try {
            DesktopShoppingStore(path).load()
            fail("Esperava falha ao carregar dado corrompido")
        } catch (expected: Exception) {
            // esperado: dado inválido é reportado, não silenciosamente substituído
        }

        assertEquals(original, Files.readString(path))
    }

    @Test
    fun falhaDeEscritaRetornaFalseEPreservaArquivoOriginal() {
        val blocker = folder.newFile("bloco.txt")
        Files.writeString(blocker.toPath(), "sou um arquivo")
        val path = blocker.toPath().resolve("shopping.json")

        assertFalse(DesktopShoppingStore(path).save(sample()))

        assertFalse(Files.exists(path))
        assertEquals("sou um arquivo", Files.readString(blocker.toPath()))
    }
}
