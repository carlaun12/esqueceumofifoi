package com.esqueceu.app

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class ShoppingTest {
    @Test fun `fractional quantities round each item in cents`() {
        assertEquals(100L, ShoppingItem(tagIds = setOf("a"), name = "Banana", quantity = BigDecimal("0.5"), priceCents = 199).totalCents)
        assertEquals(101L, ShoppingItem(tagIds = setOf("a"), name = "Banana", quantity = BigDecimal("1.005"), priceCents = 100).totalCents)
    }

    @Test fun `unknown price differs from a known zero price`() {
        assertNull(ShoppingItem(tagIds = setOf("a"), name = "GPU").totalCents)
        assertEquals(0L, ShoppingItem(tagIds = setOf("a"), name = "GPU", priceCents = 0).totalCents)
    }

    @Test fun `Brazilian input accepts fractional quantities and cents`() {
        assertEquals(BigDecimal("1.500"), parseQuantity("1,500"))
        assertEquals(329990L, parsePrice("3299,90"))
        assertEquals(0L, parsePrice("0"))
    }

    @Test fun `invalid and excessive inputs are rejected`() {
        listOf("", "0", "-1", "1,0001", "10001", "NaN").forEach { assertNull(parseQuantity(it)) }
        listOf("-1", "1,001", "1000001", "NaN").forEach { assertNull(parsePrice(it)) }
    }

    @Test fun `purchased totals exclude pending and unpriced items`() {
        val items = listOf(
            ShoppingItem(tagIds = setOf("a"), name = "Comprado", priceCents = 1000, purchased = true),
            ShoppingItem(tagIds = setOf("a"), name = "Pendente", priceCents = 250),
            ShoppingItem(tagIds = setOf("a"), name = "Sem preço", purchased = true),
        )
        assertEquals(1250L, items.sumOf { it.totalCents ?: 0 })
        assertEquals(1000L, items.filter { it.purchased }.sumOf { it.totalCents ?: 0 })
    }
}
