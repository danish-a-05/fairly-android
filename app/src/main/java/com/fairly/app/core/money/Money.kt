package com.fairly.app.core.money

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale


/**
 * Money is always held as a whole number of minor units (cents).
 * Floating point is never used for amounts: 0.1 + 0.2 != 0.3 in binary floats,
 * and a bill-splitting app that loses a cent is a bill-splitting app nobody trusts.
 */
@JvmInline
value class Money(val cents: Long) : Comparable<Money> {
    operator fun plus(other: Money) = Money(cents + other.cents)
    operator fun minus(other: Money) = Money(cents - other.cents)
    operator fun unaryMinus() = Money(-cents)
    override fun compareTo(other: Money) = cents.compareTo(other.cents)

    val isZero get() = cents == 0L
    val isNegative get() = cents < 0L
    fun abs() = Money(kotlin.math.abs(cents))

    fun format(currencyCode: String = "EUR", locale: Locale = Locale.getDefault()): String {
        val nf = NumberFormat.getCurrencyInstance(locale)
        nf.currency = Currency.getInstance(currencyCode)
        return nf.format(cents / 100.0)
    }

    companion object {
        val ZERO = Money(0)
        fun euros(whole: Long, cents: Long = 0) = Money(whole * 100 + cents)

        /** Parses user input like "12", "12.5", "12,50" or "€12.50". Returns null if invalid. */
        fun parse(input: String): Money? {
            val cleaned = input.trim()
                .replace("€", "").replace("$", "").replace("£", "")
                .replace(" ", "").replace(',', '.')
            if (cleaned.isEmpty()) return null
            if (!Regex("""^-?\d+(\.\d{0,2})?$""").matches(cleaned)) return null
            val negative = cleaned.startsWith("-")
            val unsigned = cleaned.removePrefix("-")
            val parts = unsigned.split('.')
            val whole = parts[0].toLongOrNull() ?: return null
            val frac = parts.getOrNull(1).orEmpty().padEnd(2, '0').take(2).toLong()
            val total = whole * 100 + frac
            return Money(if (negative) -total else total)
        }
    }
}

fun Iterable<Money>.sum(): Money = Money(sumOf { it.cents })
