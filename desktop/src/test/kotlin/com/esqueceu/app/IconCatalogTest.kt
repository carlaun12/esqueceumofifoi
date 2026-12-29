package com.esqueceu.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class IconCatalogTest {

    private fun resource(path: String): ByteArray? =
        Thread.currentThread().contextClassLoader?.getResourceAsStream(path)?.use { it.readBytes() }
            ?: IconCatalog::class.java.classLoader?.getResourceAsStream(path)?.use { it.readBytes() }

    @Test
    fun catalogoTemCercaDeDuzentosIconesReaisEDistintos() {
        assertTrue("catálogo deve ter cerca de 200 ícones", IconCatalog.size in 190..220)
        assertEquals(IconCatalog.size, IconCatalog.entries.map { it.id }.toSet().size)
        assertEquals(IconCatalog.size, IconCatalog.entries.map { it.name }.toSet().size)
        val hashes = HashSet<String>()
        IconCatalog.entries.forEach { entry ->
            assertTrue("id seguro: ${entry.id}", IconCatalog.isValidId(entry.id))
            assertFalse(entry.id.contains('/'))
            assertFalse(entry.id.contains(".."))
            assertTrue(entry.name.isNotBlank())
            val bytes = resource("icons/${entry.id}.png")
            assertNotNull("PNG ausente: ${entry.id}", bytes)
            val png = bytes!!
            assertTrue(png.size > 100)
            assertEquals(0x89.toByte(), png[0])
            assertEquals('P'.code.toByte(), png[1])
            assertEquals('N'.code.toByte(), png[2])
            assertEquals('G'.code.toByte(), png[3])
            val width = ((png[16].toInt() and 0xff) shl 24) or ((png[17].toInt() and 0xff) shl 16) or
                ((png[18].toInt() and 0xff) shl 8) or (png[19].toInt() and 0xff)
            val height = ((png[20].toInt() and 0xff) shl 24) or ((png[21].toInt() and 0xff) shl 16) or
                ((png[22].toInt() and 0xff) shl 8) or (png[23].toInt() and 0xff)
            assertEquals("largura 72 de ${entry.id}", 72, width)
            assertEquals("altura 72 de ${entry.id}", 72, height)
            val digest = MessageDigest.getInstance("SHA-256").digest(png).joinToString("") { "%02x".format(it) }
            assertTrue("ícone duplicado: ${entry.id}", hashes.add(digest))
        }
    }

    @Test
    fun correspondenciaIgnoraAcentosECasaPalavrasEFrases() {
        val cases = mapOf(
            "banana prata" to "banana",
            "CAFÉ EM GRÃOS" to "cafe",
            "cafe em graos" to "cafe",
            "RTX 5070" to "gpu",
            "iPhone 17" to "celular",
            "ração para cachorro" to "cachorro",
            "DIPIRONA 500mg" to "remedio",
            "detergente neutro" to "detergente",
            "pacote desconhecido" to "pacote",
            "desconhecido pacote" to "pacote",
            "  Banana, PRATA! " to "banana",
            "Luminária de mesa" to "lampada",
        )
        cases.forEach { (text, expected) ->
            assertEquals("texto: $text", expected, IconCatalog.matchId(text))
        }
        assertNull(IconCatalog.match("xyzzy produto sem correspondencia"))
        assertEquals(IconCatalog.FALLBACK_ID, IconCatalog.matchId("xyzzy produto sem correspondencia"))
        assertEquals("pacote", IconCatalog.matchId(""))
    }

    @Test
    fun buscaManualEncontraPorNomeESinonimoSemAcento() {
        assertEquals("remedio", IconCatalog.search("dipirona").first().id)
        assertEquals("cafe", IconCatalog.search("cafe").first().id)
        assertEquals("gpu", IconCatalog.search("rtx 5070").first().id)
        assertEquals(IconCatalog.size, IconCatalog.search("").size)
        assertTrue(IconCatalog.search("zzzzzz").isEmpty())
    }

    @Test
    fun idsInvalidosNaoAceitamCaminhosLivres() {
        listOf("../banana", "icons/banana", "banana.png", "/etc/passwd", "..", "", "desconhecido", "a\\b", "banana ").forEach {
            assertFalse("deveria rejeitar $it", IconCatalog.isValidId(it))
            assertNull(loadIconBitmap(it))
        }
        assertTrue(IconCatalog.isValidId("banana"))
        assertNull(IconCatalog.resolveId("../banana", "Banana prata").takeIf { it == "../banana" })
        assertEquals("banana", IconCatalog.resolveId("../banana", "Banana prata"))
    }

    @Test
    fun loaderEspecificoDecodifica72x72EMantemCache() {
        PlatformIconLoader.clearCache()
        val first = PlatformIconLoader.load("banana")
        assertNotNull(first)
        assertEquals(72, first!!.width)
        assertEquals(72, first.height)
        val second = PlatformIconLoader.load("banana")
        assertSame(first, second)
        assertNull(PlatformIconLoader.load("../banana"))
        IconCatalog.entries.forEach { entry ->
            val image = PlatformIconLoader.load(entry.id)
            assertNotNull("não carregou ${entry.id}", image)
            assertEquals(72, image!!.width)
        }
    }

    @Test
    fun atribuicaoELicencaAcompanhamOsRecursos() {
        val attribution = resource("icons/ATTRIBUTION.md")?.toString(Charsets.UTF_8)
        assertNotNull(attribution)
        assertTrue(attribution!!.contains("Twemoji"))
        assertTrue(attribution.contains("CC-BY 4.0"))
        assertTrue(attribution.contains("jdecked/twemoji"))
        val license = resource("icons/LICENSE.txt")?.toString(Charsets.UTF_8)
        assertNotNull(license)
        assertTrue(license!!.contains("Attribution 4.0 International"))
        assertTrue(license.contains("Creative Commons"))
    }
}
