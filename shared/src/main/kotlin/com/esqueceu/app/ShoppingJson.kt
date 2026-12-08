package com.esqueceu.app

import org.json.JSONArray
import org.json.JSONObject

fun encodeShoppingData(data: ShoppingData): String {
    val root = JSONObject().put("version", 1)
    root.put("lists", JSONArray().apply {
        data.lists.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
    })
    root.put("items", JSONArray().apply {
        data.items.forEach { item ->
            put(JSONObject().put("id", item.id).put("listId", item.listId).put("name", item.name)
                .put("quantity", item.quantity.toPlainString()).put("unit", item.unit)
                .put("priceCents", item.priceCents ?: JSONObject.NULL).put("note", item.note)
                .put("link", item.link).put("purchased", item.purchased))
        }
    })
    return root.toString()
}

fun decodeShoppingData(saved: String): ShoppingData {
    val root = JSONObject(saved)
    require(root.getInt("version") == 1) { "Versão de dados não suportada" }
    val lists = root.getJSONArray("lists").let { array ->
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            ShoppingList(obj.getString("id"), obj.getString("name"))
        }
    }
    val items = root.getJSONArray("items").let { array ->
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            ShoppingItem(
                id = obj.getString("id"), listId = obj.getString("listId"), name = obj.getString("name"),
                quantity = requireNotNull(parseQuantity(obj.getString("quantity"))),
                unit = obj.getString("unit"),
                priceCents = if (obj.isNull("priceCents")) null else obj.getLong("priceCents").also {
                    require(it in 0..100000000L)
                },
                note = obj.getString("note"), link = obj.getString("link"), purchased = obj.getBoolean("purchased"),
            ).also { require(lists.any { list -> list.id == it.listId }) }
        }
    }
    return ShoppingData(lists, items)
}
