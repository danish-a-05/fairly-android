package com.fairly.app.core.split

import com.fairly.app.core.money.Money
import com.fairly.app.data.model.Debt
import java.util.PriorityQueue

/**
 * Turns a set of net balances into a short list of payments that settles everyone.
 *
 * Greedy approach: repeatedly match the person who is owed the most with the person
 * who owes the most. With n people this needs at most n - 1 payments, which is
 * what users care about: "A owes B and B owes C" becomes "A pays C".
 * O(n log n) using two priority queues.
 */
object DebtSimplifier {

    fun simplify(balances: Map<String, Money>): List<Debt> {
        require(balances.values.sumOf { it.cents } == 0L) {
            "Balances must sum to zero, got ${balances.values.sumOf { it.cents }}"
        }
        val creditors = PriorityQueue<Pair<String, Long>>(compareByDescending { it.second })
        val debtors = PriorityQueue<Pair<String, Long>>(compareByDescending { it.second })
        balances.forEach { (id, m) ->
            when {
                m.cents > 0 -> creditors += id to m.cents
                m.cents < 0 -> debtors += id to -m.cents
            }
        }

        val result = mutableListOf<Debt>()
        while (creditors.isNotEmpty() && debtors.isNotEmpty()) {
            val (cId, cAmt) = creditors.poll()!!
            val (dId, dAmt) = debtors.poll()!!
            val pay = minOf(cAmt, dAmt)
            result += Debt(from = dId, to = cId, amount = Money(pay))
            if (cAmt > pay) creditors += cId to (cAmt - pay)
            if (dAmt > pay) debtors += dId to (dAmt - pay)
        }
        return result
    }

    /** Adds several balance maps together (e.g. every receipt in a group). */
    fun combine(all: List<Map<String, Money>>): Map<String, Money> {
        val out = LinkedHashMap<String, Long>()
        all.forEach { m -> m.forEach { (id, v) -> out[id] = (out[id] ?: 0L) + v.cents } }
        return out.mapValues { Money(it.value) }
    }
}
