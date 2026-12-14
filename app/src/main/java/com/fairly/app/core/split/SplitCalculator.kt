package com.fairly.app.core.split

import com.fairly.app.core.money.Money
import com.fairly.app.data.model.ExtrasMode
import com.fairly.app.data.model.Receipt

/**
 * Works out what each person's share of a receipt is.
 *
 * Guarantee: the shares always add up to exactly the receipt's grand total.
 * Leftover cents from uneven division are handed out one at a time using the
 * largest-remainder method, so nobody is ever over- or under-charged by more than 1c
 * and no money appears or disappears.
 */
object SplitCalculator {

    fun shares(receipt: Receipt, everyone: List<String>): Map<String, Money> {
        require(everyone.isNotEmpty()) { "Need at least one person to split between" }

        // 1. Item shares. Unassigned items are split between everyone.
        val itemShares = LinkedHashMap<String, Long>().apply { everyone.forEach { put(it, 0L) } }
        for (item in receipt.items) {
            val sharers = item.sharedBy.filter { it in itemShares }.ifEmpty { everyone }
            allocate(item.total.cents, sharers.associateWith { 1L }).forEach { (id, c) ->
                itemShares[id] = itemShares.getValue(id) + c
            }
        }

        // 2. Tax and tip, either in proportion to what each person ordered or evenly.
        val extras = receipt.tax.cents + receipt.tip.cents
        val extrasShares = if (extras == 0L) {
            emptyMap()
        } else {
            val weights = when (receipt.extrasMode) {
                ExtrasMode.Evenly -> everyone.associateWith { 1L }
                ExtrasMode.Proportional -> {
                    val w = itemShares.filterValues { it > 0 }
                    if (w.isEmpty()) everyone.associateWith { 1L } else w
                }
            }
            allocate(extras, weights)
        }

        return everyone.associateWith { id ->
            Money(itemShares.getValue(id) + (extrasShares[id] ?: 0L))
        }
    }

    /**
     * Splits [totalCents] across [weights] so the parts sum exactly to the total.
     * Visible for tests.
     */
    internal fun allocate(totalCents: Long, weights: Map<String, Long>): Map<String, Long> {
        require(weights.isNotEmpty())
        require(weights.values.all { it >= 0 })
        val weightSum = weights.values.sum()
        if (weightSum == 0L) return allocate(totalCents, weights.mapValues { 1L })

        val base = LinkedHashMap<String, Long>()
        val remainders = ArrayList<Pair<String, Long>>()
        for ((id, w) in weights) {
            val exact = totalCents * w
            base[id] = Math.floorDiv(exact, weightSum)
            remainders += id to Math.floorMod(exact, weightSum)
        }
        var leftover = totalCents - base.values.sum()
        // Biggest remainder first; ties broken by original order so results are stable.
        val order = remainders.withIndex()
            .sortedWith(compareByDescending<IndexedValue<Pair<String, Long>>> { it.value.second }.thenBy { it.index })
            .map { it.value.first }
        var i = 0
        while (leftover > 0) {
            val id = order[i % order.size]
            base[id] = base.getValue(id) + 1
            leftover--
            i++
        }
        return base
    }

    /**
     * Net balance per person from a receipt: positive means they are owed money,
     * negative means they owe money.
     */
    fun balances(receipt: Receipt, everyone: List<String>): Map<String, Money> {
        val shares = shares(receipt, everyone)
        return everyone.associateWith { id ->
            val paid = if (id == receipt.paidBy) receipt.grandTotal else Money.ZERO
            paid - shares.getValue(id)
        }
    }
}
