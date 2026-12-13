package com.esqueceu.app

import org.json.JSONArray
import org.json.JSONObject

internal const val SHOPPING_DATA_VERSION = 2

internal fun encodeShoppingItem(item: ShoppingItem): JSONObject = JSONObject()
    .put("id", item.id).put("tagIds", JSONArray(item.tagIds.sorted())).put("name", item.name)
    .put("quantity", item.quantity.toPlainString()).put("unit", item.unit)
    .put("priceCents", item.priceCents ?: JSONObject.NULL).put("note", item.note)
    .put("link", item.link).put("purchased", item.purchased)

internal fun decodeShoppingItem(obj: JSONObject, legacy: Boolean): ShoppingItem {
    val tagIds = if (legacy) setOf(obj.getString("listId")) else {
        val array = obj.getJSONArray("tagIds")
        require(array.length() <= SYNC_MAX_RECORDS) { "Muitas tags no item" }
        buildSet {
            for (i in 0 until array.length()) {
                val tagId = array.get(i)
                require(tagId is String && add(tagId)) { "Tag de item inválida ou duplicada" }
            }
        }
    }
    return ShoppingItem(
        id = obj.getString("id"), tagIds = tagIds, name = obj.getString("name"),
        quantity = requireNotNull(parseQuantity(obj.getString("quantity"))),
        unit = obj.getString("unit"),
        priceCents = if (obj.isNull("priceCents")) null else obj.getLong("priceCents").also {
            require(it in 0..SYNC_MAX_PRICE)
        },
        note = obj.getString("note"), link = obj.getString("link"), purchased = obj.getBoolean("purchased"),
    )
}

fun encodeShoppingData(data: ShoppingData): String {
    val root = JSONObject().put("version", SHOPPING_DATA_VERSION)
    root.put("lists", JSONArray().apply {
        data.lists.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
    })
    root.put("items", JSONArray().apply {
        data.items.forEach { put(encodeShoppingItem(it)) }
    })
    return root.toString()
}

fun decodeShoppingData(saved: String, allowLegacy: Boolean = true): ShoppingData {
    val root = JSONObject(saved)
    val version = root.getInt("version")
    require(version == SHOPPING_DATA_VERSION || (allowLegacy && version == 1)) { "Versão de dados não suportada" }
    val lists = root.getJSONArray("lists").let { array ->
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            ShoppingList(obj.getString("id"), obj.getString("name"))
        }
    }
    val liveTagIds = lists.mapTo(mutableSetOf()) { it.id }
    val items = root.getJSONArray("items").let { array ->
        List(array.length()) { i ->
            decodeShoppingItem(array.getJSONObject(i), legacy = version == 1).also {
                require(liveTagIds.containsAll(it.tagIds)) { "Item referencia tag inexistente" }
            }
        }
    }
    return ShoppingData(lists, items)
}
