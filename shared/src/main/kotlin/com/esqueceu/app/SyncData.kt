package com.esqueceu.app

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.util.UUID

data class SyncStamp(val counter: Long, val deviceId: String)

data class SyncedList(val value: ShoppingList?, val stamp: SyncStamp)

data class SyncedItem(val value: ShoppingItem?, val stamp: SyncStamp)

data class SyncDoc(
    val deviceId: String,
    val clock: Long,
    val lists: Map<String, SyncedList>,
    val items: Map<String, SyncedItem>,
)

const val SYNC_MAX_RECORDS = 10_000
const val SYNC_MAX_ID = 64
const val SYNC_MAX_ITEM_NAME = 120
const val SYNC_MAX_LIST_NAME = 40
const val SYNC_MAX_UNIT = 20
const val SYNC_MAX_NOTE = 500
const val SYNC_MAX_LINK = 2_000
const val SYNC_MAX_PRICE = 100_000_000L

internal fun syncValidId(id: String): Boolean =
    id.isNotBlank() && id.length <= SYNC_MAX_ID && id.none { it.isWhitespace() }

internal fun syncValidIconId(iconId: String?): Boolean = IconCatalog.isValidIconId(iconId)

internal fun syncValidList(list: ShoppingList): Boolean =
    syncValidId(list.id) && list.name.isNotBlank() && list.name.length <= SYNC_MAX_LIST_NAME &&
        syncValidIconId(list.iconId)

internal fun syncValidItem(item: ShoppingItem): Boolean =
    syncValidId(item.id) && syncValidId(item.listId) &&
        item.name.isNotBlank() && item.name.length <= SYNC_MAX_ITEM_NAME &&
        item.unit.length <= SYNC_MAX_UNIT && item.note.length <= SYNC_MAX_NOTE &&
        item.link.length <= SYNC_MAX_LINK &&
        item.quantity > BigDecimal.ZERO && item.quantity <= BigDecimal("10000") &&
        item.quantity.stripTrailingZeros().scale() <= 3 &&
        (item.priceCents == null || item.priceCents in 0..SYNC_MAX_PRICE) &&
        syncValidIconId(item.iconId)

fun validateSyncDoc(doc: SyncDoc) {
    require(syncValidId(doc.deviceId)) { "deviceId inválido" }
    require(doc.clock >= 0 && doc.clock < Long.MAX_VALUE) { "clock exaurido" }
    require(doc.lists.size + doc.items.size <= SYNC_MAX_RECORDS) { "Muitos registros" }
    doc.lists.forEach { (id, rec) ->
        require(syncValidId(id)) { "id de lista inválido" }
        require(rec.stamp.counter in 0..doc.clock) { "carimbo de lista fora do clock" }
        require(syncValidId(rec.stamp.deviceId)) { "deviceId de carimbo inválido" }
        rec.value?.let { v ->
            require(v.id == id) { "chave divergente de lista" }
            require(syncValidList(v)) { "lista inválida" }
        }
    }
    doc.items.forEach { (id, rec) ->
        require(syncValidId(id)) { "id de item inválido" }
        require(rec.stamp.counter in 0..doc.clock) { "carimbo de item fora do clock" }
        require(syncValidId(rec.stamp.deviceId)) { "deviceId de carimbo inválido" }
        rec.value?.let { v ->
            require(v.id == id) { "chave divergente de item" }
            require(syncValidItem(v)) { "item inválido" }
        }
    }
}

internal fun validateShoppingData(data: ShoppingData) {
    require(data.lists.map { it.id }.toSet().size == data.lists.size) { "ids de lista duplicados" }
    require(data.items.map { it.id }.toSet().size == data.items.size) { "ids de item duplicados" }
    val listIds = data.lists.map { it.id }.toSet()
    data.lists.forEach { require(syncValidList(it)) { "lista inválida" } }
    data.items.forEach { item ->
        require(syncValidItem(item)) { "item inválido" }
        require(item.listId in listIds) { "item referencia lista inexistente" }
    }
}

fun migrateSync(data: ShoppingData, deviceId: String = UUID.randomUUID().toString()): SyncDoc {
    validateShoppingData(data)
    val stamp = SyncStamp(0L, deviceId)
    val doc = SyncDoc(
        deviceId, 0L,
        data.lists.associate { it.id to SyncedList(it, stamp) },
        data.items.associate { it.id to SyncedItem(it, stamp) },
    )
    validateSyncDoc(doc)
    return doc
}

fun SyncDoc.shoppingData(): ShoppingData {
    val live = lists.filterValues { it.value != null }.keys
    return ShoppingData(
        lists.values.mapNotNull { it.value }.filter { it.id in live }.sortedBy { it.id },
        items.values.mapNotNull { it.value }.filter { it.listId in live }.sortedBy { it.id },
    )
}

private fun SyncStamp.beats(other: SyncStamp): Boolean = when {
    counter != other.counter -> counter > other.counter
    else -> deviceId > other.deviceId
}

private fun <V> pickRecord(av: V?, sa: SyncStamp, bv: V?, sb: SyncStamp): Pair<V?, SyncStamp> = when {
    sa.beats(sb) -> av to sa
    sb.beats(sa) -> bv to sb
    av == null -> null to sa
    bv == null -> null to sa
    av.toString() >= bv.toString() -> av to sa
    else -> bv to sa
}

private fun <R, V> mergeRecords(
    local: Map<String, R>,
    remote: Map<String, R>,
    value: (R) -> V?,
    stamp: (R) -> SyncStamp,
    build: (V?, SyncStamp) -> R,
): Map<String, R> {
    val out = LinkedHashMap<String, R>()
    (local.keys + remote.keys).forEach { id ->
        val a = local[id]
        val b = remote[id]
        out[id] = when {
            a == null -> b!!
            b == null -> a
            else -> {
                val (v, s) = pickRecord(value(a), stamp(a), value(b), stamp(b))
                build(v, s)
            }
        }
    }
    return out
}

fun mergeSync(local: SyncDoc, remote: SyncDoc): SyncDoc {
    validateSyncDoc(local)
    validateSyncDoc(remote)
    val merged = SyncDoc(
        local.deviceId,
        maxOf(local.clock, remote.clock),
        mergeRecords(local.lists, remote.lists, { it.value }, { it.stamp }, ::SyncedList),
        mergeRecords(local.items, remote.items, { it.value }, { it.stamp }, ::SyncedItem),
    )
    validateSyncDoc(merged)
    return merged
}

fun editSync(current: SyncDoc, base: ShoppingData, next: ShoppingData): SyncDoc {
    validateSyncDoc(current)
    validateShoppingData(base)
    validateShoppingData(next)
    require(current.clock < Long.MAX_VALUE) { "clock exaurido" }
    val bl = base.lists.associateBy { it.id }
    val nl = next.lists.associateBy { it.id }
    val bi = base.items.associateBy { it.id }
    val ni = next.items.associateBy { it.id }
    val touched = (bl.keys + nl.keys).any { bl[it] != nl[it] } || (bi.keys + ni.keys).any { bi[it] != ni[it] }
    if (!touched) return current
    val stamp = SyncStamp(current.clock + 1, current.deviceId)
    val lists = current.lists.toMutableMap()
    (bl.keys + nl.keys).forEach { id ->
        val before = bl[id]
        val after = nl[id]
        when {
            after != null && after != before -> lists[id] = SyncedList(after, stamp)
            after == null && before != null -> lists[id] = SyncedList(null, stamp)
        }
    }
    val items = current.items.toMutableMap()
    (bi.keys + ni.keys).forEach { id ->
        val before = bi[id]
        val after = ni[id]
        when {
            after != null && after != before -> items[id] = SyncedItem(after, stamp)
            after == null && before != null -> items[id] = SyncedItem(null, stamp)
        }
    }
    val updated = SyncDoc(current.deviceId, current.clock + 1, lists, items)
    validateSyncDoc(updated)
    return updated
}

private fun itemJson(item: ShoppingItem) = putIconId(JSONObject()
    .put("id", item.id).put("listId", item.listId).put("name", item.name)
    .put("quantity", item.quantity.toPlainString()).put("unit", item.unit)
    .put("priceCents", item.priceCents ?: JSONObject.NULL).put("note", item.note)
    .put("link", item.link).put("purchased", item.purchased), item.iconId)

fun encodeSyncDoc(doc: SyncDoc): String {
    val root = JSONObject().put("version", 2).put("deviceId", doc.deviceId).put("clock", doc.clock)
    root.put("lists", JSONArray().apply {
        doc.lists.toSortedMap().forEach { (id, rec) ->
            put(JSONObject().put("id", id).put("counter", rec.stamp.counter).put("deviceId", rec.stamp.deviceId)
                .put("value", rec.value?.let { putIconId(JSONObject().put("id", it.id).put("name", it.name), it.iconId) } ?: JSONObject.NULL))
        }
    })
    root.put("items", JSONArray().apply {
        doc.items.toSortedMap().forEach { (id, rec) ->
            put(JSONObject().put("id", id).put("counter", rec.stamp.counter).put("deviceId", rec.stamp.deviceId)
                .put("value", rec.value?.let { itemJson(it) } ?: JSONObject.NULL))
        }
    })
    return root.toString()
}

private fun stampOf(obj: JSONObject, clock: Long): SyncStamp {
    val counter = obj.getLong("counter")
    val deviceId = obj.getString("deviceId")
    require(counter in 0..clock && syncValidId(deviceId)) { "Carimbo inválido" }
    return SyncStamp(counter, deviceId)
}

fun decodeSyncDoc(saved: String): SyncDoc {
    val root = JSONObject(saved)
    require(root.optInt("version") == 2) { "Versão de sync não suportada" }
    val deviceId = root.getString("deviceId")
    require(syncValidId(deviceId)) { "deviceId inválido" }
    val clock = root.getLong("clock")
    require(clock >= 0 && clock < Long.MAX_VALUE) { "clock exaurido" }
    val lists = LinkedHashMap<String, SyncedList>()
    val listArray = root.getJSONArray("lists")
    for (i in 0 until listArray.length()) {
        val obj = listArray.getJSONObject(i)
        val id = obj.getString("id")
        require(syncValidId(id) && !lists.containsKey(id)) { "id de lista inválido" }
        val stamp = stampOf(obj, clock)
        val value = if (obj.isNull("value")) null else obj.getJSONObject("value").let {
            ShoppingList(it.getString("id"), it.getString("name"), readIconId(it))
        }
        value?.let { require(it.id == id) { "chave divergente de lista" } }
        lists[id] = SyncedList(value, stamp)
    }
    val items = LinkedHashMap<String, SyncedItem>()
    val itemArray = root.getJSONArray("items")
    for (i in 0 until itemArray.length()) {
        val obj = itemArray.getJSONObject(i)
        val id = obj.getString("id")
        require(syncValidId(id) && !items.containsKey(id)) { "id de item inválido" }
        val stamp = stampOf(obj, clock)
        val value = if (obj.isNull("value")) null else obj.getJSONObject("value").let { o ->
            ShoppingItem(
                id = o.getString("id"), listId = o.getString("listId"), name = o.getString("name"),
                quantity = requireNotNull(parseQuantity(o.getString("quantity"))),
                unit = o.getString("unit"),
                priceCents = if (o.isNull("priceCents")) null else o.getLong("priceCents"),
                note = o.getString("note"), link = o.getString("link"), purchased = o.getBoolean("purchased"),
                iconId = readIconId(o),
            )
        }
        value?.let { require(it.id == id) { "chave divergente de item" } }
        items[id] = SyncedItem(value, stamp)
    }
    val doc = SyncDoc(deviceId, clock, lists, items)
    validateSyncDoc(doc)
    return doc
}
