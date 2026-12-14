package com.fairly.app

import com.fairly.app.core.money.Money
import com.fairly.app.core.split.DebtSimplifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtSimplifierTest {

    private fun m(vararg pairs: Pair<String, Long>) = pairs.associate { it.first to Money(it.second) }

    /** Applies the payments and checks everyone ends on zero. */
    private fun assertSettles(balances: Map<String, Money>) {
        val payments = DebtSimplifier.simplify(balances)
        val after = balances.mapValues { it.value.cents }.toMutableMap()
        payments.forEach {
            after[it.from] = after.getValue(it.from) + it.amount.cents
            after[it.to] = after.getValue(it.to) - it.amount.cents
        }
        assertTrue("Not settled: $after", after.values.all { it == 0L })
        assertTrue("Too many payments", payments.size <= (balances.count { it.value.cents != 0L } - 1).coerceAtLeast(0))
    }

    @Test fun `chain collapses to one payment`() {
        // A owes B 10, B owes C 10  ->  A pays C 10
        val payments = DebtSimplifier.simplify(m("a" to -1000, "b" to 0, "c" to 1000))
        assertEquals(1, payments.size)
        assertEquals("a", payments[0].from)
        assertEquals("c", payments[0].to)
        assertEquals(1000L, payments[0].amount.cents)
    }

    @Test fun `nobody owes anything`() {
        assertEquals(emptyList<Any>(), DebtSimplifier.simplify(m("a" to 0, "b" to 0)))
    }

    @Test fun `mixed group settles`() {
        assertSettles(m("a" to 4500, "b" to -1200, "c" to -2100, "d" to -1200))
        assertSettles(m("a" to -1, "b" to -1, "c" to 2))
        assertSettles(m("a" to 7333, "b" to -3333, "c" to -2000, "d" to -2000, "e" to 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects balances that do not sum to zero`() {
        DebtSimplifier.simplify(m("a" to 100, "b" to -50))
    }
}
