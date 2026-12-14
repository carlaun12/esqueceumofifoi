package com.esqueceu.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class SyncCoreTest {
    private fun list(id: String = "l1", name: String = "Lista") = ShoppingList(id, name)

    private fun item(id: String, listId: String = "l1", quantity: String = "1") =
        ShoppingItem(id = id, tagIds = setOf(listId), name = "Item $id", quantity = BigDecimal(quantity))

    private fun data(vararg items: ShoppingItem, lists: List<ShoppingList> = listOf(list())) =
        ShoppingData(lists, items.toList())

    private fun docJson(lists: String, items: String, clock: Long = 0, deviceId: String = "dev") =
        JSONObject().put("version", 2).put("deviceId", deviceId).put("clock", clock)
            .put("lists", JSONArray(lists)).put("items", JSONArray(items)).toString()

    @Test
    fun migrateAndEncodeDecodeRoundTrip() {
        val doc = migrateSync(sampleData(), "dev")
        val back = decodeSyncDoc(encodeSyncDoc(doc))
        assertEquals(doc, back)
        assertEquals(sampleData().items.size, back.shoppingData().items.size)
    }

    @Test
    fun legacyListBecomesTagInLocalAndSyncedData() {
        val legacyItem = """{"id":"a","listId":"l1","name":"Item a","quantity":"1","unit":"un","priceCents":null,"note":"","link":"","purchased":false}"""
        val legacyLists = """[{"id":"l1","name":"Lista"}]"""
        val local = decodeShoppingData("""{"version":1,"lists":$legacyLists,"items":[$legacyItem]}""")
        val synced = decodeSyncDoc(docJson(
            """[{"id":"l1","counter":0,"deviceId":"dev","value":{"id":"l1","name":"Lista"}}]""",
            """[{"id":"a","counter":0,"deviceId":"dev","value":$legacyItem}]""",
        )).shoppingData()

        assertEquals(data(item("a")), local)
        assertEquals(local, synced)
    }

    @Test
    fun multipleAndEmptyTagsSurviveStorageAndSync() {
        val tags = listOf(list(), list("l2", "Outra"))
        val original = data(item("a"), lists = tags)
        val edited = data(item("a").copy(tagIds = setOf("l2", "l1")),
            item("b").copy(tagIds = emptySet()), lists = tags)
        val local = editSync(migrateSync(original, "local"), original, edited)
        val remote = migrateSync(original, "remote")

        assertEquals(edited, decodeShoppingData(encodeShoppingData(edited)))
        assertEquals(edited, mergeSync(remote, decodeSyncDoc(encodeSyncDoc(local))).shoppingData())
    }

    @Test
    fun migrateRejectsDuplicateIds() {
        assertThrows(IllegalArgumentException::class.java) {
            migrateSync(ShoppingData(listOf(list()), listOf(item("a"), item("a"))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            migrateSync(ShoppingData(listOf(list("l1"), list("l1")), emptyList()))
        }
    }

    @Test
    fun migrateRejectsItemWithMissingList() {
        assertThrows(IllegalArgumentException::class.java) {
            migrateSync(ShoppingData(listOf(list("l2")), listOf(item("a", "l1"))))
        }
    }

    @Test
    fun migrateRejectsExcessiveQuantityScale() {
        assertThrows(IllegalArgumentException::class.java) {
            migrateSync(ShoppingData(listOf(list()), listOf(
                ShoppingItem(id = "a", tagIds = setOf("l1"), name = "A", quantity = BigDecimal("1.0001")))))
        }
    }

    @Test
    fun parseQuantityAcceptsUiSerialization() {
        assertEquals(BigDecimal("1.5"), parseQuantity(BigDecimal("1.500").stripTrailingZeros().toPlainString()))
        assertEquals(BigDecimal("2"), parseQuantity(BigDecimal("2.000").stripTrailingZeros().toPlainString()))
    }

    @Test
    fun decodeRejectsDuplicateIds() {
        val json = docJson(
            """[{"id":"a","counter":0,"deviceId":"dev","value":{"id":"a","name":"A"}},{"id":"a","counter":0,"deviceId":"dev","value":{"id":"a","name":"A"}}]""",
            "[]",
        )
        assertThrows(IllegalArgumentException::class.java) { decodeSyncDoc(json) }
    }

    @Test
    fun decodeRejectsKeyMismatch() {
        val json = docJson("""[{"id":"a","counter":0,"deviceId":"dev","value":{"id":"b","name":"A"}}]""", "[]")
        assertThrows(IllegalArgumentException::class.java) { decodeSyncDoc(json) }
    }

    @Test
    fun decodeRejectsCounterAboveClock() {
        val json = docJson("""[{"id":"a","counter":1,"deviceId":"dev","value":{"id":"a","name":"A"}}]""", "[]", clock = 0)
        assertThrows(IllegalArgumentException::class.java) { decodeSyncDoc(json) }
    }

    @Test
    fun decodeEnforcesRecordLimit() {
        val ok = SyncDoc("dev", 0L, emptyMap(),
            (0 until SYNC_MAX_RECORDS).associate { "i$it" to SyncedItem(item("i$it"), SyncStamp(0L, "dev")) })
        assertEquals(SYNC_MAX_RECORDS, decodeSyncDoc(encodeSyncDoc(ok)).items.size)
        val big = SyncDoc("dev", 0L, emptyMap(),
            (0..SYNC_MAX_RECORDS).associate { "i$it" to SyncedItem(item("i$it"), SyncStamp(0L, "dev")) })
        assertThrows(IllegalArgumentException::class.java) { decodeSyncDoc(encodeSyncDoc(big)) }
    }

    @Test
    fun mergePrefersHigherCounter() {
        val local = migrateSync(data(item("x")))
        val remote = SyncDoc("dev2", 5L, emptyMap(),
            mapOf("x" to SyncedItem(item("x", quantity = "2"), SyncStamp(5L, "dev2"))))
        val merged = mergeSync(local, remote)
        assertEquals(BigDecimal("2"), merged.items.getValue("x").value!!.quantity)
        assertEquals(5L, merged.clock)
    }

    @Test
    fun mergeTieBreaksByDeviceId() {
        val local = SyncDoc("aaa", 1L, emptyMap(),
            mapOf("x" to SyncedItem(item("x"), SyncStamp(1L, "aaa"))))
        val remote = SyncDoc("bbb", 1L, emptyMap(),
            mapOf("x" to SyncedItem(item("x", quantity = "3"), SyncStamp(1L, "bbb"))))
        assertEquals(BigDecimal("3"), mergeSync(local, remote).items.getValue("x").value!!.quantity)
    }

    @Test
    fun mergeTombstoneBeatsOlderLive() {
        val local = SyncDoc("dev", 5L, emptyMap(),
            mapOf("x" to SyncedItem(null, SyncStamp(5L, "dev"))))
        val remote = SyncDoc("dev", 2L, emptyMap(),
            mapOf("x" to SyncedItem(item("x"), SyncStamp(2L, "dev"))))
        assertNull(mergeSync(local, remote).items.getValue("x").value)
    }

    @Test
    fun mergeInvalidRemoteThrows() {
        val local = migrateSync(data(item("a")))
        val bad = SyncDoc("dev2", 1L, emptyMap(), mapOf("c" to SyncedItem(
            ShoppingItem(id = "c", tagIds = setOf("l1"), name = "C", quantity = BigDecimal("1.0001")),
            SyncStamp(1L, "dev2"))))
        assertThrows(IllegalArgumentException::class.java) { mergeSync(local, bad) }
    }

    @Test
    fun mergeEnforcesCombinedLimit() {
        val a = migrateSync(data(*Array(6_000) { item("a$it") }))
        val b = migrateSync(data(*Array(6_000) { item("b$it") }), "dev2")
        assertThrows(IllegalArgumentException::class.java) { mergeSync(a, b) }
    }

    @Test
    fun editSyncTombstonesRemovedItemAndBumpsClock() {
        val base = data(item("a"), item("b"))
        val doc = migrateSync(base)
        val updated = editSync(doc, base, data(item("a")))
        assertEquals(1L, updated.clock)
        assertNull(updated.items.getValue("b").value)
        assertEquals("Item a", updated.items.getValue("a").value!!.name)
    }

    @Test
    fun editSyncNoChangeReturnsSameInstance() {
        val base = data(item("a"))
        val doc = migrateSync(base)
        assertSame(doc, editSync(doc, base, data(item("a"))))
    }

    @Test
    fun editSyncInvalidNextThrows() {
        val base = data(item("a"))
        val doc = migrateSync(base)
        assertThrows(IllegalArgumentException::class.java) {
            editSync(doc, base, data(item("a"), item("b"), lists = listOf(list("l2"))))
        }
    }

    @Test
    fun tombstonedTagDoesNotHideItems() {
        val base = data(item("a"))
        val doc = migrateSync(base, "local")
        val remoteBase = data(lists = base.lists)
        val remote = editSync(migrateSync(remoteBase, "remote"), remoteBase, data(lists = emptyList()))
        val view = mergeSync(doc, remote).shoppingData()
        assertTrue(view.lists.isEmpty())
        assertEquals(listOf(item("a").copy(tagIds = emptySet())), view.items)
    }

    @Test
    fun deletingATagPreservesConcurrentItemEdits() {
        val base = data(item("a"))
        val next = data(item("a").copy(tagIds = emptySet()), lists = emptyList())
        val remoteEdit = data(item("a").copy(purchased = true, note = "Comprado na feira"))
        val local = editSync(migrateSync(base, "local"), base, next)
        val remote = editSync(migrateSync(base, "remote"), base, remoteEdit)
        val expected = data(remoteEdit.items.single().copy(tagIds = emptySet()), lists = emptyList())

        assertEquals(expected, mergeSync(local, remote).shoppingData())
        assertEquals(expected, mergeSync(remote, local).shoppingData())
        assertEquals(expected, editSync(remote, base, next).shoppingData())
    }

    @Test
    fun exhaustedClockFailsBeforeOverflow() {
        val doc = SyncDoc("dev", Long.MAX_VALUE, emptyMap(), emptyMap())
        assertThrows(IllegalArgumentException::class.java) {
            editSync(doc, ShoppingData(emptyList(), emptyList()), ShoppingData(emptyList(), emptyList()))
        }
        assertThrows(IllegalArgumentException::class.java) { decodeSyncDoc(encodeSyncDoc(doc)) }
    }

    @Test
    fun repoEditPublishesAndInvalidReturnsFalse() {
        var persisted = 0
        val repo = SyncRepository(migrateSync(data(item("a")))) { persisted++; true }
        val base = repo.state.value
        val next = data(item("a"), item("b"))
        assertTrue(repo.edit(base, next))
        assertEquals(2, repo.state.value.items.size)
        assertEquals(1, persisted)
        val bad = data(item("a"), item("b"), ShoppingItem(id = "c", tagIds = setOf("missing"), name = "C"))
        assertFalse(repo.edit(next, bad))
        assertEquals(2, repo.state.value.items.size)
        assertEquals(1, persisted)
    }

    @Test
    fun storageMigrationPublishesOnlyAfterSuccessfulWrite() {
        val original = migrateSync(data(item("a")), "local")
        val incoming = migrateSync(data(item("b")), "external")
        val repo = SyncRepository(original) { error("A migração grava no destino por conta própria") }
        assertFalse(repo.migrateStorage { null })
        assertEquals(original, repo.snapshot())
        assertEquals(original.shoppingData(), repo.state.value)
        val merged = mergeSync(original, incoming)
        assertTrue(repo.migrateStorage { current ->
            assertEquals(original, current)
            merged
        })
        assertEquals(merged, repo.snapshot())
        assertEquals(merged.shoppingData(), repo.state.value)
    }

    @Test
    fun repoMergePublishesAndInvalidThrows() {
        val repo = SyncRepository(migrateSync(data(item("a")))) { true }
        val remote = SyncDoc("dev2", 3L, emptyMap(),
            mapOf("b" to SyncedItem(item("b"), SyncStamp(3L, "dev2"))))
        repo.merge(remote)
        assertEquals(2, repo.state.value.items.size)
        val bad = SyncDoc("dev3", 1L, emptyMap(), mapOf("c" to SyncedItem(
            ShoppingItem(id = "c", tagIds = setOf("l1"), name = "C", quantity = BigDecimal("1.0001")),
            SyncStamp(1L, "dev3"))))
        assertThrows(IllegalArgumentException::class.java) { repo.merge(bad) }
        assertEquals(2, repo.state.value.items.size)
    }

    @Test
    fun sameStampTombstoneWinsBothDirections() {
        val live = SyncedItem(item("x"), SyncStamp(4L, "dev"))
        val dead = SyncedItem(null, SyncStamp(4L, "dev"))
        val a = SyncDoc("dev", 4L, emptyMap(), mapOf("x" to live))
        val b = SyncDoc("dev", 4L, emptyMap(), mapOf("x" to dead))
        assertNull(mergeSync(a, b).items.getValue("x").value)
        assertNull(mergeSync(b, a).items.getValue("x").value)
    }

    @Test
    fun mergeIsCommutativeAndAssociativeOnRecords() {
        val a = migrateSync(data(item("a")), "devA")
        val b = SyncDoc("devB", 2L, emptyMap(), mapOf("b" to SyncedItem(item("b"), SyncStamp(2L, "devB"))))
        val c = SyncDoc("devC", 3L, emptyMap(), mapOf("c" to SyncedItem(item("c"), SyncStamp(3L, "devC"))))
        assertEquals(mergeSync(a, b).items, mergeSync(b, a).items)
        assertEquals(mergeSync(mergeSync(a, b), c).items, mergeSync(a, mergeSync(b, c)).items)
        assertEquals(setOf("a", "b", "c"), mergeSync(mergeSync(a, b), c).items.keys)
    }

    @Test
    fun editWithStaleBasePreservesRemoteItem() {
        val base = data(item("a"))
        val merged = mergeSync(migrateSync(base), SyncDoc("dev2", 7L, emptyMap(),
            mapOf("b" to SyncedItem(item("b"), SyncStamp(7L, "dev2")))))
        val edited = editSync(merged, base, data(item("a"), item("c")))
        assertEquals("b", edited.items.getValue("b").value!!.id)
        assertEquals("c", edited.items.getValue("c").value!!.id)
        assertEquals(8L, edited.clock)
    }

    @Test
    fun persistFailureDoesNotChangeState() {
        val repo = SyncRepository(migrateSync(data(item("a")))) { false }
        val before = repo.state.value
        assertFalse(repo.edit(before, data(item("a"), item("b"))))
        assertEquals(before, repo.state.value)
        assertEquals(1, repo.state.value.items.size)
    }
}
