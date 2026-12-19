package com.fairly.app.core.parse

import com.fairly.app.core.money.Money
import com.fairly.app.core.ocr.OcrResult
import com.fairly.app.data.model.Category
import java.time.LocalDate

data class ParsedItem(val name: String, val price: Money)

data class ParsedReceipt(
    val merchant: String?,
    val category: Category?,
    val date: LocalDate?,
    val items: List<ParsedItem>,
    val subtotal: Money?,
    /** Only set when tax is charged on top of the item prices (not when VAT is included). */
    val tax: Money?,
    /** Service charge or tip, only when it's part of the printed total. */
    val tip: Money?,
    /** The total printed on the receipt, used to check the parse. */
    val total: Money?,
) {
    val itemsTotal: Money get() = Money(items.sumOf { it.price.cents })

    /** True when the items plus extras add up exactly to the printed total. */
    val reconciles: Boolean
        get() = total != null && itemsTotal.cents + (tax?.cents ?: 0) + (tip?.cents ?: 0) == total.cents
}

/**
 * Turns the text read off a receipt into items, prices, total, tax and the shop name.
 *
 * Deliberately layout-agnostic: it never assumes fixed columns or one shop's format.
 *  1. Rows come from [OcrResult.rows], so a name and its price on the same printed line
 *     are already together, however far apart they sit.
 *  2. A price is recognised by its pattern at the END of a row ("2.15", "€2.15", "2,15",
 *     "2.15 A" with a VAT code), not by its position.
 *  3. Items are the priced rows between the header (shop name, address) and the first
 *     SUBTOTAL / TOTAL / payment line. Everything after that is ignored.
 *  4. A name with no price followed by a row that is only a price is one item split
 *     over two lines. The same goes for "TOTAL" with its amount on the next row.
 *  5. Tax and service charge are only applied when they make the numbers add up to the
 *     printed total; Irish receipts usually show VAT that is already in the prices.
 *
 * Built to survive OCR mistakes on crumpled or blurry receipts:
 *  - keywords are matched on a "look-alike" form, so T0TAL, TOTAI and V1SA still count
 *  - a total whose label wasn't read at all is caught because it equals the sum of the
 *    items above it
 *  - "€" misread as "6" ("62.15" for €2.15) is corrected when the receipt's own
 *    numbers show that's what happened (see [fixEuroMisreads])
 *
 * Quantities ("2 @ 2.49") and discount lines are refined in checklist item 2.4.
 */
object ReceiptParser {

    fun parse(ocr: OcrResult): ParsedReceipt =
        parseRows(ocr.rows().map { row -> row.joinToString("  ") { it.text } })

    /** Works on rows of text already in reading order. Visible for tests. */
    fun parseRows(rows: List<String>): ParsedReceipt {
        val clean = rows.map { it.trim() }.filter { it.isNotEmpty() }

        val header = mutableListOf<String>()
        val items = mutableListOf<RawItem>()
        val taxes = mutableListOf<Money>()
        val tips = mutableListOf<Pair<Money, Boolean>>() // amount, appeared before the total?
        var subtotal: Price? = null
        var total: Price? = null
        var cardPayment: Price? = null
        var pendingName: String? = null // a name-only row waiting for its price
        var awaiting: Awaiting? = null // "TOTAL" read on its own, amount on the next row
        var section = Section.Header

        for (row in clean) {
            val price = trailingPrice(row)
            val label = price?.label ?: row
            val key = lookAlike(label)

            // Amount for a TOTAL / SUBTOTAL label that was read on the row above.
            if (awaiting != null && price != null && !hasWords(label)) {
                if (awaiting == Awaiting.Total && total == null) total = price
                if (awaiting == Awaiting.Subtotal && subtotal == null) subtotal = price
                awaiting = null
                continue
            }
            awaiting = null

            when {
                SUBTOTAL.containsMatchIn(key) -> {
                    if (price != null) { if (subtotal == null) subtotal = price } else awaiting = Awaiting.Subtotal
                    section = Section.Footer
                    pendingName = null
                }
                isTotal(key) && plausibleTotal(label, price, items) -> {
                    if (price != null) { if (total == null) total = price } else awaiting = Awaiting.Total
                    section = Section.Footer
                    pendingName = null
                }
                isPayment(key) -> {
                    // Payment lines only ever come after the items.
                    if (price != null && cardPayment == null && !CASH.containsMatchIn(key)) cardPayment = price
                    section = Section.Footer
                    pendingName = null
                }
                TAX.containsMatchIn(key) -> {
                    if (price != null) taxes += price.amount
                }
                TIP.containsMatchIn(key) -> {
                    if (price != null) tips += price.amount to (total == null)
                }
                section == Section.Footer -> Unit // card details, change, thank you...
                SKIP.containsMatchIn(key) -> Unit // savings, vouchers: handled in 2.4
                price != null && price.amount.isNegative -> Unit // discount line: 2.4
                price != null && looksLikeUnlabelledTotal(label, price, items) -> {
                    // The TOTAL label was too smudged to read, but the amount is exactly
                    // the sum of everything above it: that's the total, not an item.
                    total = price
                    section = Section.Footer
                    pendingName = null
                }
                price != null && hasWords(label) -> {
                    items += RawItem(label, price)
                    section = Section.Items
                    pendingName = null
                }
                price != null && pendingName != null -> {
                    // "CHEDDAR 400G" on one row, "3.79" (or "2 @ 3.79  7.58") on the next.
                    items += RawItem(pendingName, price)
                    section = Section.Items
                    pendingName = null
                }
                price == null && hasWords(row) && !META.containsMatchIn(key) -> {
                    if (section == Section.Header) header += row
                    pendingName = row
                }
                else -> if (section == Section.Header) header += row
            }
        }

        // A card payment equals the total, so it stands in when no total line was found.
        if (total == null && cardPayment != null) total = cardPayment

        val tipSum = tips.sumOf { it.first.cents }
        val taxSum = taxes.sumOf { it.cents }
        val (fixedItems, fixedTotal) = fixEuroMisreads(items, total, tipSum, taxSum)

        val parsedItems = fixedItems.map { ParsedItem(prettify(it.label), it.price.amount) }
        val totalMoney = fixedTotal?.amount
        val (tax, tip) = reconcile(parsedItems, totalMoney, taxes, tips)
        val chain = findChain(clean.take(8))
        return ParsedReceipt(
            merchant = chain?.name ?: guessMerchant(header),
            category = chain?.category,
            date = findDate(clean),
            items = parsedItems,
            subtotal = subtotal?.amount,
            tax = tax,
            tip = tip,
            total = totalMoney,
        )
    }

    // ------------------------------------------------------------------ prices

    private class RawItem(val label: String, val price: Price)

    private class Price(
        val amount: Money,
        val label: String,
        /** The digits before the decimal point, exactly as read ("62" in "62.15"). */
        val wholeDigits: String,
        /** True when a real "€" or "EUR" was read in front of the number. */
        val hasEuroSign: Boolean,
    )

    // Optional minus, optional € / EUR, digits, . or , then exactly 2 decimals,
    // optional trailing minus, optional VAT code (1-2 capitals or *), end of row.
    private val PRICE_AT_END = Regex(
        """(^|\s)(-?)\s?(€|EUR)?\s?(\d{1,5})[.,](\d{2})(-?)(?:\s{0,3}(?:[A-Z]{1,2}|\*))?\s*$"""
    )

    private fun trailingPrice(row: String): Price? {
        val m = PRICE_AT_END.find(row) ?: return null
        val whole = m.groupValues[4]
        val cents = whole.toLong() * 100 + m.groupValues[5].toLong()
        val negative = m.groupValues[2] == "-" || m.groupValues[6] == "-"
        val label = row.substring(0, m.range.first).trim().trimEnd('€').trim()
        return Price(Money(if (negative) -cents else cents), label, whole, m.groupValues[3].isNotEmpty())
    }

    private fun Price.withAmount(newCents: Long, newLabel: String = label) =
        Price(Money(newCents), newLabel, wholeDigits.drop(1), true)

    /**
     * On a faded or blurry receipt "€2.15" is often read as "62.15" (or "6 2.15").
     * We can't tell from one price alone (6.49 and 62.15 are both real prices), so we let
     * the receipt decide:
     *  - if the numbers add up as read, nothing changes
     *  - if they only add up with the leading 6s removed, remove them
     *  - if nothing adds up but most prices start with a stray 6, it's the € sign: remove
     */
    private fun fixEuroMisreads(
        items: List<RawItem>,
        total: Price?,
        tipCents: Long,
        taxCents: Long,
    ): Pair<List<RawItem>, Price?> {
        fun glued(p: Price) = !p.hasEuroSign && p.wholeDigits.length >= 2 && p.wholeDigits[0] == '6'
        fun spaced(label: String) = SPACED_SIX.containsMatchIn(label)
        fun strip(p: Price): Price {
            val whole = p.wholeDigits.drop(1).toLong()
            val sign = if (p.amount.isNegative) -1 else 1
            return p.withAmount(sign * (whole * 100 + kotlin.math.abs(p.amount.cents) % 100))
        }

        // A stray "6" at the end of several names is the € sign, whatever the prices say.
        val spacedCount = items.count { spaced(it.label) }
        val labelled = if (spacedCount >= 2) {
            items.map { RawItem(it.label.replace(SPACED_SIX, "").trim(), it.price) }
        } else items

        val candidates = items.count { glued(it.price) } + (if (total != null && glued(total)) 1 else 0)
        if (candidates == 0) return labelled to total

        val fixedItems = labelled.map { item ->
            RawItem(item.label, if (glued(item.price)) strip(item.price) else item.price)
        }
        val fixedTotal = total?.let { if (glued(it)) strip(it) else it }

        fun addsUp(list: List<RawItem>, t: Price?): Boolean {
            if (t == null) return false
            val sum = list.sumOf { it.price.amount.cents }
            return listOf(sum, sum + tipCents, sum + taxCents, sum + tipCents + taxCents).any { it == t.amount.cents }
        }

        val priced = items.size + (if (total != null) 1 else 0)
        return when {
            addsUp(items, total) -> labelled to total
            addsUp(fixedItems, fixedTotal) -> fixedItems to fixedTotal
            candidates >= 2 && candidates * 2 >= priced -> fixedItems to fixedTotal
            else -> labelled to total
        }
    }

    /** A lone "6" left where the € sign was, at the end of the name: "MILK 2L 6". */
    private val SPACED_SIX = Regex("""\s6$""")

    // ------------------------------------------------------------------ classification

    private enum class Section { Header, Items, Footer }
    private enum class Awaiting { Total, Subtotal }

    /**
     * Folds characters OCR often confuses into one form, so "T0TAL", "TOTAI", "TOTAL"
     * and "VI5A" all match the same keyword. Used for matching only, never for output.
     */
    fun lookAlike(text: String): String = buildString(text.length) {
        for (c in text.uppercase()) append(
            when (c) {
                '0' -> 'O'
                '1', 'L', '|', '!' -> 'I'
                '5' -> 'S'
                '8' -> 'B'
                else -> c
            }
        )
    }

    /** Builds a whole-word regex from plain keywords, folded the same way as the text. */
    private fun keywords(vararg words: String) =
        Regex(words.joinToString("|") { """\b""" + Regex.escape(lookAlike(it)) + """\b""" })

    private val SUBTOTAL = Regex("""\bSUB[\s\-]?TOTAI\b""") // lookAlike("SUB TOTAL")
    private val TOTAL_WORDS = keywords("TOTAL", "BALANCE DUE", "AMOUNT DUE", "TO PAY", "TOTAL DUE")
    private val NOT_TOTAL = keywords("SAVING", "SAVINGS", "DISCOUNT", "ITEMS", "QTY", "POINTS", "VAT", "TAX")
    private val TAX = keywords("VAT", "TAX")
    private val TIP = keywords("SERVICE", "SERVICE CHARGE", "TIP", "GRATUITY")
    private val SKIP = keywords(
        "SAVING", "SAVINGS", "DISCOUNT", "CLUBCARD PRICE", "VOUCHER", "COUPON", "PROMO", "MULTIBUY", "OFFER",
    )
    private val PAYMENT_ANYWHERE = keywords(
        "VISA", "MASTERCARD", "MASTER CARD", "MAESTRO", "AMEX", "AMERICAN EXPRESS", "CONTACTLESS",
        "TENDERED", "CHANGE DUE", "PAID BY", "APPLE PAY", "GOOGLE PAY",
        "DEBIT CARD", "CREDIT CARD", "CARD PAYMENT", "AUTH CODE", "CARD NO", "PAN SEQ",
    )
    // Only at the start, so "BIRTHDAY CARD", "CASHEW NUTS" or "SMALL CHANGE PURSE" are still items.
    private val PAYMENT_START = Regex(
        """^(?:""" + listOf("CARD", "CASH", "CHANGE", "DEBIT", "CREDIT", "PAYMENT", "PAID")
            .joinToString("|") { lookAlike(it) } + """)\b"""
    )
    private val CASH = keywords("CASH", "CASH TENDERED", "CHANGE")
    // Whole words only, so "VEGETABLE SOUP" isn't mistaken for a "TABLE 12" header line.
    private val META = Regex(
        keywords("TEL", "PHONE", "RECEIPT", "INVOICE", "TABLE", "SERVER", "COVERS", "CASHIER",
            "OPERATOR", "STORE", "TILL", "TRANS", "TRANSACTION", "VAT NO", "VAT REG").pattern +
            """|WWW\.|\.IE\b|\.COM\b"""
    )

    private fun isTotal(key: String) = TOTAL_WORDS.containsMatchIn(key) && !NOT_TOTAL.containsMatchIn(key)
    private fun isPayment(key: String) = PAYMENT_ANYWHERE.containsMatchIn(key) || PAYMENT_START.containsMatchIn(key)

    /**
     * Guards against product names containing "total" ("FAGE TOTAL GREEK YOGHURT"):
     * a real total line is short, and is never much less than the items before it.
     */
    private fun plausibleTotal(label: String, price: Price?, items: List<RawItem>): Boolean {
        val words = label.split(Regex("""\s+""")).count { w -> w.any { it.isLetter() } }
        if (words > 3) return false
        // A label that is nothing but "TOTAL" (or "BALANCE DUE", "TOTAL EUR"...) is always
        // the total, even if misread prices above it make the amount look too small.
        if (PURE_TOTAL.matches(lookAlike(label).replace("€", "").trim())) return true
        if (price == null || items.isEmpty()) return true
        return price.amount.cents * 2 >= items.sumOf { it.price.amount.cents }
    }

    private val PURE_TOTAL = Regex(
        """(?:""" + listOf("TOTAL", "TOTAL DUE", "TOTAL TO PAY", "BALANCE DUE", "AMOUNT DUE", "TO PAY")
            .joinToString("|") { Regex.escape(lookAlike(it)) } + """)(?:\s+(?:EUR|6))?"""
    )

    /** At least two items above, a short label, and the amount is exactly their sum. */
    private fun looksLikeUnlabelledTotal(label: String, price: Price, items: List<RawItem>): Boolean {
        if (items.size < 2) return false
        val words = label.split(Regex("""\s+""")).count { w -> w.any { it.isLetter() } }
        return words <= 2 && price.amount.cents == items.sumOf { it.price.amount.cents }
    }

    private fun hasWords(text: String) = text.count { it.isLetter() } >= 2

    /**
     * Picks the tax / tip combination that makes the receipt add up. If nothing adds up,
     * tax is assumed to be included in the prices (normal in Ireland) and a service charge
     * printed before the total is kept, so the Review screen can flag the difference.
     */
    private fun reconcile(
        items: List<ParsedItem>,
        total: Money?,
        taxes: List<Money>,
        tips: List<Pair<Money, Boolean>>,
    ): Pair<Money?, Money?> {
        val itemSum = items.sumOf { it.price.cents }
        val tax = taxes.takeIf { it.isNotEmpty() }?.let { Money(it.sumOf { m -> m.cents }) }
        val tip = tips.takeIf { it.isNotEmpty() }?.let { Money(it.sumOf { p -> p.first.cents }) }
        if (total != null) {
            val options = listOf(null to tip, null to null, tax to tip, tax to null)
            options.firstOrNull { (tx, tp) ->
                itemSum + (tx?.cents ?: 0) + (tp?.cents ?: 0) == total.cents
            }?.let { return it }
        }
        val tipBeforeTotal = tips.filter { it.second }.takeIf { it.isNotEmpty() }
            ?.let { Money(it.sumOf { p -> p.first.cents }) }
        return null to tipBeforeTotal
    }

    // ------------------------------------------------------------------ shop and date

    private class Chain(val name: String, val category: Category, val pattern: Regex)

    private fun chain(name: String, category: Category, vararg words: String) =
        Chain(name, category, keywords(*words))

    private val CHAINS = listOf(
        chain("Tesco", Category.Groceries, "TESCO"),
        chain("Lidl", Category.Groceries, "LIDL"),
        chain("Aldi", Category.Groceries, "ALDI"),
        chain("Dunnes Stores", Category.Groceries, "DUNNES"),
        chain("SuperValu", Category.Groceries, "SUPERVALU", "SUPER VALU"),
        chain("Eurospar", Category.Groceries, "EUROSPAR"),
        chain("Spar", Category.Groceries, "SPAR"),
        chain("Centra", Category.Groceries, "CENTRA"),
        chain("Londis", Category.Groceries, "LONDIS"),
        chain("Mace", Category.Groceries, "MACE"),
        chain("Iceland", Category.Groceries, "ICELAND"),
        chain("Marks & Spencer", Category.Groceries, "MARKS & SPENCER", "MARKS AND SPENCER", "M&S"),
        chain("Circle K", Category.Transport, "CIRCLE K"),
        chain("Applegreen", Category.Transport, "APPLEGREEN"),
        chain("Maxol", Category.Transport, "MAXOL"),
        chain("Texaco", Category.Transport, "TEXACO"),
        chain("Boots", Category.Other, "BOOTS"),
        chain("Penneys", Category.Other, "PENNEYS", "PRIMARK"),
        chain("Dealz", Category.Other, "DEALZ"),
        chain("Eason", Category.Other, "EASON", "EASONS"),
        chain("McDonald's", Category.Eating, "MCDONALD'S", "MCDONALDS"),
        chain("Supermac's", Category.Eating, "SUPERMAC'S", "SUPERMACS"),
        chain("Subway", Category.Eating, "SUBWAY"),
        chain("Insomnia", Category.Eating, "INSOMNIA"),
        chain("Costa", Category.Eating, "COSTA"),
        chain("Starbucks", Category.Eating, "STARBUCKS"),
        chain("Nando's", Category.Eating, "NANDO'S", "NANDOS"),
        chain("Cineworld", Category.Fun, "CINEWORLD"),
        chain("Omniplex", Category.Fun, "OMNIPLEX"),
    )

    private fun findChain(rows: List<String>): Chain? =
        rows.asSequence().map(::lookAlike)
            .firstNotNullOfOrNull { row -> CHAINS.firstOrNull { it.pattern.containsMatchIn(row) } }

    private fun guessMerchant(header: List<String>): String? =
        header.firstOrNull { row ->
            val letters = row.count { it.isLetter() }
            letters >= 3 && row.length <= 32 &&
                letters.toFloat() / row.count { !it.isWhitespace() } > 0.7f &&
                !META.containsMatchIn(lookAlike(row)) && !row.uppercase().contains("WELCOME")
        }?.let(::prettify)

    // Day first, as on Irish receipts: 18/12/2026, 18-12-26, 18.12.2026
    private val DATE = Regex("""\b(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{2}|\d{4})\b""")

    private fun findDate(rows: List<String>): LocalDate? {
        for (row in rows) for (m in DATE.findAll(row)) {
            val (d, mo, y) = m.destructured
            val year = y.toInt().let { if (it < 100) 2000 + it else it }
            val date = runCatching { LocalDate.of(year, mo.toInt(), d.toInt()) }.getOrNull() ?: continue
            if (date.year in 2000..2100) return date
        }
        return null
    }

    // ------------------------------------------------------------------ tidy names

    /** "CHICKEN FILLETS 2L" -> "Chicken Fillets 2L": readable, units with digits kept. */
    fun prettify(raw: String): String {
        val text = raw.replace(Regex("""\s{2,}"""), " ").trim().trim('*', '-', '.', ':').trim()
        if (text.any { it.isLowerCase() }) return text // already mixed case: leave it
        return text.split(' ').joinToString(" ") { word ->
            when {
                word.any { it.isDigit() } -> word
                word in KEEP_UPPER -> word
                else -> word.lowercase().replaceFirstChar { it.uppercase() }
            }
        }
    }

    private val KEEP_UPPER = setOf("M&S", "XL", "UK", "IE")
}
