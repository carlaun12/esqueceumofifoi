package com.esqueceu.app

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

class DesktopSyncHostTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun newHost(name: String, directory: Path? = null) =
        DesktopSyncHost(directory ?: folder.newFolder(name).toPath(), advertise = false)

    private fun peer(host: DesktopSyncHost) = SyncPeer(host.config.hostId, "127.0.0.1", host.config.port)

    private fun document(host: DesktopSyncHost): SyncDoc =
        decodeSyncDoc(
            SyncWire.request(peer(host), host.config.code, JSONObject().put("op", "state")).getJSONObject("doc").toString()
        )

    private fun exchange(host: DesktopSyncHost, doc: SyncDoc): JSONObject =
        SyncWire.request(
            peer(host), host.config.code,
            JSONObject().put("op", "exchange").put("doc", JSONObject(encodeSyncDoc(doc))),
        )

    private fun edit(host: DesktopSyncHost, base: ShoppingData, next: ShoppingData): JSONObject =
        SyncWire.request(
            peer(host), host.config.code,
            JSONObject()
                .put("op", "edit")
                .put("base", JSONObject(encodeShoppingData(base)))
                .put("next", JSONObject(encodeShoppingData(next))),
        )

    private fun list(id: String, name: String) = ShoppingList(id, name)

    private fun item(id: String, listId: String, name: String) = ShoppingItem(
        id = id, tagIds = setOf(listId), name = name, quantity = BigDecimal.ONE,
        unit = "un", priceCents = null, note = "", link = "", purchased = false,
    )

    private fun post(url: URL, body: ByteArray): Int {
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.getOutputStream().use { it.write(body) }
        val status = connection.responseCode
        connection.disconnect()
        return status
    }

    private fun get(url: URL): Int {
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        val status = connection.responseCode
        connection.disconnect()
        return status
    }

    @Test
    fun stateAndEditRoundTripOverHttp() {
        val host = newHost("roundtrip")
        try {
            host.start()
            val base = document(host).shoppingData()
            val next = ShoppingData(
                base.lists + list("lista-2", "Mercado"),
                base.items + item("item-2", "lista-2", "Arroz"),
            )
            val edited = edit(host, base, next)
            assertTrue(edited.optBoolean("ok"))
            val after = decodeSyncDoc(edited.getJSONObject("doc").toString()).shoppingData()
            assertEquals(next.lists.map { it.id }.toSet(), after.lists.map { it.id }.toSet())
            assertEquals(next.items.map { it.id }.toSet(), after.items.map { it.id }.toSet())
            assertEquals(after, document(host).shoppingData())
        } finally {
            host.close()
        }
    }

    @Test
    fun offlineClientsConvergeIncludingDelete() {
        val first = newHost("client-a")
        val second = newHost("client-b")
        try {
            first.start()
            second.start()
            val base = document(first).shoppingData()
            val added = ShoppingData(
                base.lists + list("lista-x", "Compras"),
                base.items + item("item-x", "lista-x", "Feijão"),
            )
            assertTrue(edit(first, base, added).optBoolean("ok"))

            val seed = document(first).shoppingData()
            val clientA = editSync(
                migrateSync(seed, "zz-device-a"), seed,
                ShoppingData(seed.lists, emptyList()),
            )
            val clientB = editSync(
                migrateSync(seed, "zz-device-b"), seed,
                ShoppingData(
                    seed.lists + list("lista-y", "Outra"),
                    seed.items + item("item-y", "lista-y", "Farina"),
                ),
            )

            assertTrue(exchange(second, clientA).optBoolean("ok"))
            assertTrue(exchange(first, clientB).optBoolean("ok"))
            assertTrue(exchange(first, document(second)).optBoolean("ok"))
            assertTrue(exchange(second, document(first)).optBoolean("ok"))

            val fromFirst = document(first)
            val fromSecond = document(second)
            assertEquals(fromFirst.lists.keys, fromSecond.lists.keys)
            assertEquals(fromFirst.items.keys, fromSecond.items.keys)
            assertTrue(fromFirst.items["item-x"]?.value == null)
            assertTrue(fromSecond.items["item-x"]?.value == null)
            assertTrue(fromFirst.lists.values.any { it.value?.id == "lista-y" })
            assertTrue(fromSecond.lists.values.any { it.value?.id == "lista-y" })
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun rejectsWrongCodeGetAndOversizedWithoutChangingState() {
        val host = newHost("guards")
        try {
            host.start()
            val before = document(host)
            val url = URL("http://127.0.0.1:${host.config.port}${SyncWire.PATH}")

            val wrongCode = generateSequence { SyncWire.newCode() }.first { it != host.config.code }
            assertEquals(16, SyncWire.normalizeCode(wrongCode).length)
            val wrong = SyncWire.seal(
                wrongCode, host.config.hostId,
                JSONObject().put("requestId", UUID.randomUUID().toString()).put("op", "state"), "request",
            )
            assertTrue(post(url, wrong) >= 400)
            assertTrue(get(url) >= 400)
            assertEquals(413, post(url, ByteArray(SyncWire.MAX_BODY + 16) { 'x'.code.toByte() }))

            assertEquals(before, document(host))
        } finally {
            host.close()
        }
    }

    @Test
    fun restartPreservesDocumentAndCodeWithoutDuplicating() {
        val directory = folder.newFolder("persist").toPath()
        val code = newHost("persist", directory).let { host ->
            try {
                host.start()
                val base = document(host).shoppingData()
                assertTrue(edit(host, base, ShoppingData(base.lists + list("lista-p", "Persistente"), base.items)).optBoolean("ok"))
                val before = document(host)
                Triple(host.config.code, before.lists.size, host.config.port)
            } finally {
                host.close()
            }
        }
        val (expectedCode, expectedLists, expectedPort) = code
        val restarted = newHost("persist", directory)
        try {
            restarted.start()
            assertEquals(expectedCode, restarted.config.code)
            assertEquals(expectedCode, readDesktopSyncConfig(directory).code)
            assertTrue("porta inicial deve ser efetiva", expectedPort > 0)
            assertEquals(expectedPort, restarted.config.port)
            assertEquals(expectedPort, readDesktopSyncConfig(directory).port)
            assertEquals(expectedLists, document(restarted).lists.size)
            assertEquals(1, document(restarted).lists.values.count { it.value?.id == "lista-p" })
        } finally {
            restarted.close()
        }
    }

    @Test
    fun migratesLegacyFileOnceAndLeavesItUntouched() {
        val directory = folder.newFolder("legacy").toPath()
        val legacy = ShoppingData(listOf(list("lista-leg", "Legado")), listOf(item("item-leg", "lista-leg", "Açúcar")))
        Files.writeString(directory.resolve("shopping.json"), encodeShoppingData(legacy))
        val host = newHost("legacy", directory)
        try {
            host.start()
            val doc = document(host)
            assertEquals(setOf("lista-leg"), doc.lists.keys)
            assertEquals(setOf("item-leg"), doc.items.keys)
        } finally {
            host.close()
        }
        assertEquals(encodeShoppingData(legacy), Files.readString(directory.resolve("shopping.json")))
    }

    @Test
    fun secondHostOnSameDirectoryRefusesLock() {
        val directory = folder.newFolder("locked").toPath()
        val first = newHost("locked", directory)
        try {
            first.start()
            try {
                newHost("locked", directory).start()
                fail("Segundo host deveria falhar pelo lock")
            } catch (expected: IllegalStateException) {
                assertTrue(expected.message.orEmpty().contains("sync-service.lock"))
            }
        } finally {
            first.close()
        }
    }

    @Test
    fun corruptConfigReleasesLockAndAllowsRetry() {
        val directory = folder.newFolder("corrupt").toPath()
        val original = newHost("corrupt", directory).let { host ->
            try {
                host.start()
                document(host)
                Files.readString(directory.resolve("host.json"))
            } finally {
                host.close()
            }
        }
        Files.writeString(directory.resolve("host.json"), "{ quebrado")
        try {
            newHost("corrupt", directory)
            fail("Host deveria falhar com host.json corrompido")
        } catch (expected: JSONException) {
            assertTrue(expected.message.orEmpty().isNotEmpty())
        }
        Files.writeString(directory.resolve("host.json"), original)
        val retry = newHost("corrupt", directory)
        try {
            retry.start()
            assertEquals(readDesktopSyncConfig(directory).code, retry.config.code)
        } finally {
            retry.close()
        }
    }

    @Test
    fun exchangeReturnsValidDocAndRoundTripsAfterRestartWithSameSecret() {
        val directory = folder.newFolder("exchange").toPath()
        val peerDoc = migrateSync(
            ShoppingData(
                listOf(list("lista-e", "Troca")),
                listOf(item("item-e", "lista-e", "Café")),
            ),
            "zz-device-peer",
        )
        val secret = newHost("exchange", directory).let { host ->
            try {
                host.start()
                val response = exchange(host, peerDoc)
                assertTrue("exchange deve responder ok", response.optBoolean("ok"))
                assertTrue("exchange deve responder com doc", response.has("doc"))
                val returned = response.getJSONObject("doc")
                assertTrue("doc retornado deve ter deviceId", returned.optString("deviceId").isNotBlank())
                assertTrue(
                    "doc retornado deve conter o item remoto",
                    decodeSyncDoc(returned.toString()).items.containsKey("item-e"),
                )
                host.config.code
            } finally {
                host.close()
            }
        }
        val restarted = newHost("exchange", directory)
        try {
            restarted.start()
            assertEquals(secret, restarted.config.code)
            assertEquals(secret, readDesktopSyncConfig(directory).code)
            assertTrue(document(restarted).items.containsKey("item-e"))
            assertTrue(exchange(restarted, peerDoc).optBoolean("ok"))
            assertTrue(document(restarted).items.containsKey("item-e"))
        } finally {
            restarted.close()
        }
    }
}
