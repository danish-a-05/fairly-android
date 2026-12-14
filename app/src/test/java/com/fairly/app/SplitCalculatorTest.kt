package com.fairly.app

import com.fairly.app.core.money.Money
import com.fairly.app.core.split.SplitCalculator
import com.fairly.app.data.model.Category
import com.fairly.app.data.model.ExtrasMode
import com.fairly.app.data.model.LineItem
import com.fairly.app.data.model.Receipt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SplitCalculatorTest {

    private fun receipt(
        items: List<LineItem>,
        tax: Long = 0,
        tip: Long = 0,
        mode: ExtrasMode = ExtrasMode.Proportional,
        paidBy: String = "a",
    ) = Receipt(
        id = "r", merchant = "Test", date = LocalDate.of(2026, 1, 1), category = Category.Other,
        items = items, tax = Money(tax), tip = Money(tip), paidBy = paidBy, groupId = null, extrasMode = mode,
    )

    private fun item(cents: Long, vararg who: String, qty: Int = 1) =
        LineItem(id = "i$cents${who.joinToString("")}", name = "x", price = Money(cents), quantity = qty, sharedBy = who.toSet())

    @Test fun `ten euro split three ways never loses a cent`() {
        val shares = SplitCalculator.shares(receipt(listOf(item(1000))), listOf("a", "b", "c"))
        assertEquals(1000L, shares.values.sumOf { it.cents })
        assertEquals(listOf(334L, 333L, 333L), shares.values.map { it.cents })
    }

    @Test fun `assigned items only charge the people who had them`() {
        val shares = SplitCalculator.shares(
            receipt(listOf(item(1200, "a"), item(800, "b", "c"))),
            listOf("a", "b", "c"),
        )
        assertEquals(1200L, shares.getValue("a").cents)
        assertEquals(400L, shares.getValue("b").cents)
        assertEquals(400L, shares.getValue("c").cents)
    }

    @Test fun `unassigned items are shared by everyone`() {
        val shares = SplitCalculator.shares(receipt(listOf(item(900))), listOf("a", "b", "c"))
        shares.values.forEach { assertEquals(300L, it.cents) }
    }

    @Test fun `quantity multiplies price`() {
        val shares = SplitCalculator.shares(receipt(listOf(item(250, "a", qty = 4))), listOf("a", "b"))
        assertEquals(1000L, shares.getValue("a").cents)
        assertEquals(0L, shares.getValue("b").cents)
    }

    @Test fun `tip split in proportion to what each person ordered`() {
        // a ordered 30, b ordered 10, tip 4 -> a pays 3, b pays 1
        val shares = SplitCalculator.shares(
            receipt(listOf(item(3000, "a"), item(1000, "b")), tip = 400),
            listOf("a", "b"),
        )
        assertEquals(3300L, shares.getValue("a").cents)
        assertEquals(1100L, shares.getValue("b").cents)
    }

    @Test fun `tip split evenly when asked`() {
        val shares = SplitCalculator.shares(
            receipt(listOf(item(3000, "a"), item(1000, "b")), tip = 400, mode = ExtrasMode.Evenly),
            listOf("a", "b"),
        )
        assertEquals(3200L, shares.getValue("a").cents)
        assertEquals(1200L, shares.getValue("b").cents)
    }

    @Test fun `shares always sum to the grand total`() {
        val r = receipt(
            listOf(item(333, "a", "b"), item(1001, "b", "c"), item(77), item(1999, "c")),
            tax = 123, tip = 451,
        )
        val shares = SplitCalculator.shares(r, listOf("a", "b", "c"))
        assertEquals(r.grandTotal.cents, shares.values.sumOf { it.cents })
    }

    @Test fun `balances net to zero and payer is owed`() {
        val r = receipt(listOf(item(1500, "b"), item(500, "a")), paidBy = "a")
        val b = SplitCalculator.balances(r, listOf("a", "b"))
        assertEquals(0L, b.values.sumOf { it.cents })
        assertEquals(1500L, b.getValue("a").cents)
        assertEquals(-1500L, b.getValue("b").cents)
    }

    @Test fun `allocate largest remainder`() {
        val parts = SplitCalculator.allocate(100, mapOf("a" to 1L, "b" to 1L, "c" to 1L))
        assertEquals(mapOf("a" to 34L, "b" to 33L, "c" to 33L), parts)
    }
}
