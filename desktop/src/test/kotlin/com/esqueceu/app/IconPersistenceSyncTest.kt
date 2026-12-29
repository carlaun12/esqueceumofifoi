package com.esqueceu.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.math.BigDecimal

class IconPersistenceSyncTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun list(id: String = "l1", name: String = "Lista", iconId: String? = null) =
        ShoppingList(id, name, iconId)

    private fun item(id: String, listId: String = "l1", name: String = "Item", iconId: String? = null) =
        ShoppingItem(id = id, listId = listId, name = name, quantity = BigDecimal.ONE, iconId = iconId)

    @Test
    fun shoppingJsonPreservaIconIdsEEhCompativelComLegado() {
        val data = ShoppingData(
            listOf(list(iconId = "mercado")),
            listOf(item("i1", name = "Banana prata", iconId = "banana")),
        )
        val encoded = encodeShoppingData(data)
        assertTrue(encoded.contains("\"iconId\":\"mercado\""))
        assertTrue(encoded.contains("\"iconId\":\"banana\""))
        assertEquals(data, decodeShoppingData(encoded))

        val legacy = JSONObject()
            .put("version", 1)
            .put("lists", JSONArray().put(JSONObject().put("id", "l1").put("name", "Lista")))
            .put("items", JSONArray().put(JSONObject()
                .put("id", "i1").put("listId", "l1").put("name", "Arroz")
                .put("quantity", "1").put("unit", "un").put("priceCents", JSONObject.NULL)
                .put("note", "").put("link", "").put("purchased", false)))
            .toString()
        val decoded = decodeShoppingData(legacy)
        assertNull(decoded.lists.single().iconId)
        assertNull(decoded.items.single().iconId)
    }

    @Test
    fun shoppingJsonRejeitaCaminhosComoIconId() {
        listOf("../fora", "icons/banana", "/etc/passwd", "nao_existe").forEach { bad ->
            val invalid = ShoppingData(listOf(list(iconId = bad)), emptyList())
            assertThrows(IllegalArgumentException::class.java) { encodeShoppingData(invalid) }
            val raw = JSONObject()
                .put("version", 1)
                .put("lists", JSONArray().put(JSONObject().put("id", "l1").put("name", "Lista").put("iconId", bad)))
                .put("items", JSONArray())
                .toString()
            assertThrows(IllegalArgumentException::class.java) { decodeShoppingData(raw) }
        }
        val invalidItem = ShoppingData(listOf(list()), listOf(item("i1", iconId = "../fora")))
        assertThrows(IllegalArgumentException::class.java) { encodeShoppingData(invalidItem) }
    }

    @Test
    fun storeDesktopPersisteIconesEReabre() {
        val path = folder.newFile("shopping-icons.json").toPath()
        val data = ShoppingData(
            listOf(list(name = "Mercado", iconId = "mercado")),
            listOf(item("i1", name = "Café em grãos", iconId = "cafe")),
        )
        assertTrue(DesktopShoppingStore(path).save(data))
        val loaded = DesktopShoppingStore(path).load()
        assertEquals(data, loaded)
    }

    @Test
    fun syncPreservaIconIdsEEditaTrocasDeIcone() {
        val base = ShoppingData(
            listOf(list(iconId = "mercado")),
            listOf(item("i1", name = "Banana", iconId = "banana")),
        )
        val doc = migrateSync(base, "dev")
        val roundTrip = decodeSyncDoc(encodeSyncDoc(doc))
        assertEquals(doc, roundTrip)
        assertEquals("mercado", roundTrip.shoppingData().lists.single().iconId)
        assertEquals("banana", roundTrip.shoppingData().items.single().iconId)

        val changedList = base.copy(lists = listOf(list(iconId = "cesta")))
        val listEdited = editSync(doc, base, changedList)
        assertEquals(1L, listEdited.clock)
        assertEquals("cesta", listEdited.shoppingData().lists.single().iconId)

        val listAndItemChanged = changedList.copy(items = listOf(item("i1", name = "Banana", iconId = "sacolas")))
        val itemEdited = editSync(listEdited, changedList, listAndItemChanged)
        assertEquals(2L, itemEdited.clock)
        assertEquals("sacolas", itemEdited.shoppingData().items.single().iconId)

        val remoteOlder = migrateSync(
            ShoppingData(listOf(list(iconId = "mercado")), listOf(item("i1", name = "Banana", iconId = "banana"))),
            "zz-remote",
        )
        val merged = mergeSync(itemEdited, remoteOlder)
        assertEquals("sacolas", merged.shoppingData().items.single().iconId)
        assertEquals("cesta", merged.shoppingData().lists.single().iconId)
    }

    @Test
    fun syncLegadoSemIconIdDecodificaComoNulo() {
        val legacy = JSONObject()
            .put("version", 2)
            .put("deviceId", "dev")
            .put("clock", 0)
            .put("lists", JSONArray().put(JSONObject()
                .put("id", "l1").put("counter", 0).put("deviceId", "dev")
                .put("value", JSONObject().put("id", "l1").put("name", "Lista"))))
            .put("items", JSONArray().put(JSONObject()
                .put("id", "i1").put("counter", 0).put("deviceId", "dev")
                .put("value", JSONObject()
                    .put("id", "i1").put("listId", "l1").put("name", "Arroz")
                    .put("quantity", "1").put("unit", "un").put("priceCents", JSONObject.NULL)
                    .put("note", "").put("link", "").put("purchased", false))))
            .toString()
        val doc = decodeSyncDoc(legacy)
        assertNull(doc.shoppingData().lists.single().iconId)
        assertNull(doc.shoppingData().items.single().iconId)
    }

    @Test
    fun syncRejeitaIconIdsInvalidos() {
        val badList = ShoppingData(listOf(list(iconId = "../fora")), emptyList())
        assertThrows(IllegalArgumentException::class.java) { migrateSync(badList, "dev") }
        val badItem = ShoppingData(listOf(list()), listOf(item("i1", iconId = "icons/banana")))
        assertThrows(IllegalArgumentException::class.java) { migrateSync(badItem, "dev") }

        val good = migrateSync(ShoppingData(listOf(list()), listOf(item("i1"))), "dev")
        val encoded = JSONObject(encodeSyncDoc(good))
        encoded.getJSONArray("items").getJSONObject(0).getJSONObject("value")
            .put("iconId", "../../etc/passwd")
        assertThrows(IllegalArgumentException::class.java) { decodeSyncDoc(encoded.toString()) }
    }
}
