package com.esqueceu.app

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

const val APP_NAME = "Esqueceu mo fi foi?"

data class ShoppingList(val id: String, val name: String, val iconId: String? = null)

data class ShoppingItem(
    val id: String = UUID.randomUUID().toString(),
    val listId: String,
    val name: String,
    val quantity: BigDecimal = BigDecimal.ONE,
    val unit: String = "un",
    val priceCents: Long? = null,
    val note: String = "",
    val link: String = "",
    val purchased: Boolean = false,
    val iconId: String? = null,
) {
    val totalCents: Long?
        get() = priceCents?.let {
            quantity.multiply(it.toBigDecimal()).setScale(0, RoundingMode.HALF_UP).longValueExact()
        }
}

data class ShoppingData(val lists: List<ShoppingList>, val items: List<ShoppingItem>)

// Input bounds keep a whole list's cent-based calculations comfortably within Long.
fun parseQuantity(text: String): BigDecimal? = text.trim().replace(',', '.')
    .takeIf { it.matches(Regex("\\d{1,5}(\\.\\d{1,3})?")) }
    ?.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal("10000") }

fun parsePrice(text: String): Long? = text.trim().replace(',', '.')
    .takeIf { it.matches(Regex("\\d{1,7}(\\.\\d{1,2})?")) }
    ?.toBigDecimalOrNull()?.takeIf { it <= BigDecimal("1000000") }
    ?.movePointRight(2)?.longValueExact()

fun money(cents: Long): String = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))
    .format(BigDecimal.valueOf(cents, 2))
    .replace('\u00A0', ' ')
    .replace('\u202F', ' ')

fun quantityLabel(item: ShoppingItem): String = item.quantity.stripTrailingZeros().toPlainString()
    .replace('.', ',') + if (item.unit.isBlank()) "" else " ${item.unit}"

fun sampleData(): ShoppingData {
    val lists = listOf(ShoppingList("mercado", "Mercado"), ShoppingList("setup", "Setup"), ShoppingList("casa", "Casa"))
    return ShoppingData(lists, listOf(
        ShoppingItem(id = "banana", listId = "mercado", name = "Banana prata", quantity = BigDecimal("1.5"), unit = "kg", priceCents = 699),
        ShoppingItem(id = "gpu", listId = "setup", name = "Placa de vídeo", priceCents = 329900, note = "Conferir espaço no gabinete e potência da fonte"),
        ShoppingItem(id = "cafe", listId = "mercado", name = "Café em grãos", quantity = BigDecimal("2"), unit = "pacotes", priceCents = 2490),
        ShoppingItem(id = "luminaria", listId = "casa", name = "Luminária de mesa", note = "Luz quente, para o cantinho de leitura"),
        ShoppingItem(id = "leite", listId = "mercado", name = "Leite integral", quantity = BigDecimal("2"), unit = "L", priceCents = 549, purchased = true),
    ))
}
