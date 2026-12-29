package com.esqueceu.app

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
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
        id = id, listId = listId, name = name, quantity = BigDecimal.ONE,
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
    fun internalLoopbackEditEndpointRequiresCurrentSessionAuthentication() {
        val host = newHost("guards")
        try {
            host.start()
            val base = document(host).shoppingData()
            val next = ShoppingData(base.lists, base.items + item("item-s", base.lists.first().id, "Sal"))
            assertTrue(edit(host, base, next).optBoolean("ok"))

            val old = host.config.code
            host.stopSession()
            host.start()
            assertNotEquals(old, host.config.code)
            val stalePeer = SyncPeer(host.config.hostId, "127.0.0.1", host.config.port)
            assertThrows(Exception::class.java) {
                SyncWire.request(
                    stalePeer, old,
                    JSONObject()
                        .put("op", "edit")
                        .put("base", JSONObject(encodeShoppingData(base)))
                        .put("next", JSONObject(encodeShoppingData(next))),
                )
            }
        } finally {
            host.close()
        }
    }

    @Test
    fun rejectsWrongCodeGetAndOversizedWithoutChangingState() {
        val host = newHost("guards-http")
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
    fun restartPreservesDocumentWithoutReusingSessionCode() {
        val directory = folder.newFolder("persist").toPath()
        val first = newHost("persist", directory)
        val oldCode: String
        val expectedLists: Int
        val expectedPort: Int
        try {
            assertFalse("abrir offline não pode iniciar sessão", first.sessionActive)
            assertEquals("", first.config.code)
            first.start()
            oldCode = first.config.code
            val base = document(first).shoppingData()
            assertTrue(edit(first, base, ShoppingData(base.lists + list("lista-p", "Persistente"), base.items)).optBoolean("ok"))
            expectedLists = document(first).lists.size
            expectedPort = first.config.port
        } finally {
            first.close()
        }
        val restarted = newHost("persist", directory)
        try {
            assertFalse("reabrir não pode herdar sessão", restarted.sessionActive)
            assertEquals("", restarted.config.code)
            restarted.start()
            assertNotEquals(oldCode, restarted.config.code)
            assertEquals(restarted.config.hostId, readDesktopSyncConfig(directory).hostId)
            assertEquals("", readDesktopSyncConfig(directory).code)
            assertFalse(Files.readString(directory.resolve("host.json")).contains(restarted.config.code))
            assertTrue("porta inicial deve ser efetiva", expectedPort > 0)
            assertEquals(expectedPort, restarted.config.port)
            assertEquals(expectedLists, document(restarted).lists.size)
            assertEquals(1, document(restarted).lists.values.count { it.value?.id == "lista-p" })
        } finally {
            restarted.close()
        }
    }

    @Test
    fun offlineOpenMigratesLegacyFileAndLeavesItUntouched() {
        val directory = folder.newFolder("legacy").toPath()
        val legacy = ShoppingData(listOf(list("lista-leg", "Legado")), listOf(item("item-leg", "lista-leg", "Açúcar")))
        Files.writeString(directory.resolve("shopping.json"), encodeShoppingData(legacy))
        val host = newHost("legacy", directory)
        try {
            assertFalse(host.sessionActive)
            assertEquals("", host.config.code)
            assertEquals(setOf("lista-leg"), host.repository.snapshot().lists.keys)
            assertEquals(setOf("item-leg"), host.repository.snapshot().items.keys)
            assertTrue(Files.exists(directory.resolve("sync-state.json")))
        } finally {
            host.close()
        }
        assertEquals(encodeShoppingData(legacy), Files.readString(directory.resolve("shopping.json")))
    }

    @Test
    fun offlineRepositoryIsSharedWithInProcessHostSession() {
        val directory = folder.newFolder("offline-shared").toPath()
        val host = newHost("offline-shared", directory)
        try {
            assertFalse(host.sessionActive)
            val base = host.repository.state.value
            val next = ShoppingData(
                base.lists + list("lista-offline", "Offline"),
                base.items + item("item-offline", "lista-offline", "Leite"),
            )
            assertTrue(host.repository.edit(base, next))
            val saved = decodeSyncDoc(Files.readString(directory.resolve("sync-state.json"))).shoppingData()
            assertTrue(saved.items.any { it.id == "item-offline" })

            host.start()
            assertTrue(document(host).items.containsKey("item-offline"))

            val remote = migrateSync(
                ShoppingData(listOf(list("lista-rem", "Remoto")), listOf(item("item-rem", "lista-rem", "Café"))),
                "zz-device-remote",
            )
            assertTrue(exchange(host, remote).optBoolean("ok"))
            assertTrue(host.repository.state.value.items.any { it.id == "item-rem" })

            host.stopSession()
            val afterStop = host.repository.state.value
            assertTrue(host.repository.edit(afterStop, afterStop.copy(items = afterStop.items + item("item-off2", afterStop.lists.first().id, "Pão"))))
            assertTrue(decodeSyncDoc(Files.readString(directory.resolve("sync-state.json"))).items.containsKey("item-off2"))
        } finally {
            host.close()
        }
    }

    @Test
    fun startCreatesFreshCodePerSessionAndStopInvalidatesIt() {
        val directory = folder.newFolder("sessions").toPath()
        val host = newHost("sessions", directory)
        try {
            assertFalse(host.sessionActive)
            host.start()
            assertTrue(host.sessionActive)
            val first = host.config.code
            assertEquals(16, SyncWire.normalizeCode(first).length)
            assertTrue(document(host).deviceId.isNotBlank())

            host.stopSession()
            assertFalse(host.sessionActive)
            assertEquals("", host.config.code)
            val stoppedPeer = SyncPeer(host.config.hostId, "127.0.0.1", host.config.port)
            assertThrows(Exception::class.java) {
                SyncWire.request(stoppedPeer, first, JSONObject().put("op", "state"))
            }

            host.start()
            assertTrue(host.sessionActive)
            val second = host.config.code
            assertNotEquals(first, second)
            val secondPeer = SyncPeer(host.config.hostId, "127.0.0.1", host.config.port)
            assertThrows(Exception::class.java) {
                SyncWire.request(secondPeer, first, JSONObject().put("op", "state"))
            }
            assertTrue(SyncWire.request(secondPeer, second, JSONObject().put("op", "state")).optBoolean("ok"))
            val hostJson = Files.readString(directory.resolve("host.json"))
            assertFalse(hostJson.contains(first))
            assertFalse(hostJson.contains(second))
        } finally {
            host.close()
        }
    }

    @Test
    fun stopSessionKeepsLockAndOfflineRepositoryUsable() {
        val directory = folder.newFolder("offline-lock").toPath()
        val first = newHost("offline-lock", directory)
        try {
            assertFalse(first.sessionActive)
            assertThrows(IllegalStateException::class.java) { newHost("offline-lock", directory) }
            first.start()
            first.stopSession()
            assertFalse(first.sessionActive)
            assertThrows(IllegalStateException::class.java) { newHost("offline-lock", directory) }
            val base = first.repository.state.value
            assertTrue(first.repository.edit(base, ShoppingData(base.lists + list("lista-lock", "Lock"), base.items)))
        } finally {
            first.close()
        }
        val second = newHost("offline-lock", directory)
        try {
            assertFalse(second.sessionActive)
            assertTrue(second.repository.state.value.lists.any { it.id == "lista-lock" })
        } finally {
            second.close()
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
            assertFalse(retry.sessionActive)
            retry.start()
            assertEquals(readDesktopSyncConfig(directory).hostId, retry.config.hostId)
            assertTrue(retry.config.code.isNotBlank())
            assertTrue(document(retry).lists.isNotEmpty())
        } finally {
            retry.close()
        }
    }

    @Test
    fun exchangeReturnsValidDocAndRoundTripsAfterRestartWithFreshSessionCode() {
        val directory = folder.newFolder("exchange").toPath()
        val peerDoc = migrateSync(
            ShoppingData(
                listOf(list("lista-e", "Troca")),
                listOf(item("item-e", "lista-e", "Café")),
            ),
            "zz-device-peer",
        )
        val firstHost = newHost("exchange", directory)
        val firstCode: String
        try {
            firstHost.start()
            firstCode = firstHost.config.code
            val response = exchange(firstHost, peerDoc)
            assertTrue("exchange deve responder ok", response.optBoolean("ok"))
            assertTrue("exchange deve responder com doc", response.has("doc"))
            val returned = response.getJSONObject("doc")
            assertTrue("doc retornado deve ter deviceId", returned.optString("deviceId").isNotBlank())
            assertTrue(
                "doc retornado deve conter o item remoto",
                decodeSyncDoc(returned.toString()).items.containsKey("item-e"),
            )
        } finally {
            firstHost.close()
        }
        val restarted = newHost("exchange", directory)
        try {
            assertFalse(restarted.sessionActive)
            restarted.start()
            assertNotEquals(firstCode, restarted.config.code)
            assertTrue(document(restarted).items.containsKey("item-e"))
            val restartedPeer = SyncPeer(restarted.config.hostId, "127.0.0.1", restarted.config.port)
            assertThrows(Exception::class.java) {
                SyncWire.request(
                    restartedPeer, firstCode,
                    JSONObject().put("op", "exchange").put("doc", JSONObject(encodeSyncDoc(peerDoc))),
                )
            }
            assertTrue(exchange(restarted, peerDoc).optBoolean("ok"))
            assertTrue(document(restarted).items.containsKey("item-e"))
        } finally {
            restarted.close()
        }
    }
}
