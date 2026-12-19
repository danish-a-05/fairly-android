package com.fairly.app

import com.fairly.app.core.ocr.OcrLine
import com.fairly.app.core.ocr.OcrResult
import com.fairly.app.core.parse.ReceiptParser
import com.fairly.app.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReceiptParserTest {

    private fun parse(vararg rows: String) = ReceiptParser.parseRows(rows.toList())
    private fun names(r: com.fairly.app.core.parse.ParsedReceipt) = r.items.map { it.name }
    private fun cents(r: com.fairly.app.core.parse.ParsedReceipt) = r.items.map { it.price.cents }

    @Test fun `tesco style receipt`() {
        val r = parse(
            "TESCO",
            "Tesco Ireland Ltd",
            "Phibsborough Dublin 7",
            "VAT No IE8F52965T",
            "MILK 2L                €2.15",
            "SOURDOUGH LOAF         €3.49",
            "CHICKEN FILLETS        €7.50",
            "OAT MILK               €2.29",
            "WASHING UP LIQUID      €1.99",
            "TOTAL                 €17.42",
            "VISA                  €17.42",
            "CHANGE DUE             €0.00",
            "18/12/2026 14:32  STORE 4521",
            "THANK YOU FOR SHOPPING AT TESCO",
        )
        assertEquals("Tesco", r.merchant)
        assertEquals(Category.Groceries, r.category)
        assertEquals(listOf("Milk 2L", "Sourdough Loaf", "Chicken Fillets", "Oat Milk", "Washing Up Liquid"), names(r))
        assertEquals(listOf(215L, 349L, 750L, 229L, 199L), cents(r))
        assertEquals(1742L, r.total?.cents)
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
        assertNull(r.tax)
        assertTrue(r.reconciles)
    }

    @Test fun `lidl style with VAT codes, subtotal and VAT breakdown`() {
        val r = parse(
            "LIDL",
            "Blanchardstown",
            "EUR",
            "Pasta 500g            1.78 A",
            "Passata               0.75 A",
            "Cheddar 400g          3.79 B",
            "Bananas               1.29 A",
            "Frozen Pizza          4.98 B",
            "Coffee Beans          6.99 B",
            "SUBTOTAL             19.58",
            "TOTAL                19.58",
            "VAT A 0%   0.00",
            "VAT B 13.5%   1.83",
            "Card                 19.58",
        )
        assertEquals("Lidl", r.merchant)
        assertEquals(6, r.items.size)
        assertEquals("Pasta 500g", r.items[0].name) // mixed case left alone
        assertEquals(1958L, r.subtotal?.cents)
        assertEquals(1958L, r.total?.cents)
        assertNull("VAT is already in the prices", r.tax)
        assertTrue(r.reconciles)
    }

    @Test fun `restaurant with service charge and included VAT`() {
        val r = parse(
            "The Quays Bar",
            "Quay Street, Galway",
            "Table 12   Server: Niamh",
            "Fish & Chips           18.50",
            "Seafood Chowder         9.95",
            "Burger                 17.00",
            "Caesar Salad           14.50",
            "4 Pint Guinness        27.20",
            "Service Charge 10%      8.00",
            "TOTAL                  95.15",
            "VAT @13.5% incl         9.94",
            "Mastercard             95.15",
        )
        assertEquals("The Quays Bar", r.merchant)
        assertEquals(5, r.items.size)
        assertEquals(800L, r.tip?.cents)
        assertNull(r.tax)
        assertEquals(9515L, r.total?.cents)
        assertTrue(r.reconciles)
    }

    @Test fun `item name and price split over two lines`() {
        val r = parse(
            "DUNNES STORES",
            "CHEDDAR CHEESE MATURE 400G",
            "                      3.79",
            "BREAD                 2.10",
            "TOTAL                 5.89",
        )
        assertEquals("Dunnes Stores", r.merchant)
        assertEquals(listOf("Cheddar Cheese Mature 400G", "Bread"), names(r))
        assertEquals(listOf(379L, 210L), cents(r))
    }

    @Test fun `comma decimals and trailing star code`() {
        val r = parse("SPAR", "Crisps   1,50 *", "Coke 500ml   2,20", "TOTAL   3,70")
        assertEquals("Spar", r.merchant)
        assertEquals(listOf(150L, 220L), cents(r))
        assertEquals(370L, r.total?.cents)
    }

    @Test fun `savings and discount lines are not items`() {
        val r = parse(
            "TESCO",
            "BANANAS            1.29",
            "CLUBCARD PRICE    -0.30",
            "BREAD              2.00",
            "TOTAL SAVINGS      0.30",
            "TOTAL              2.99",
        )
        assertEquals(listOf("Bananas", "Bread"), names(r))
        assertEquals(299L, r.total?.cents)
    }

    @Test fun `unknown shop uses first sensible header line`() {
        val r = parse(
            "Tel: 01 234 5678",
            "Kavanagh's Corner Shop",
            "12 Main Street",
            "Milk   1.20",
            "TOTAL   1.20",
        )
        assertEquals("Kavanagh's Corner Shop", r.merchant)
        assertNull(r.category)
    }

    @Test fun `tax added on top is applied when it makes the total add up`() {
        val r = parse("Some Cafe", "Coffee   3.00", "Cake   4.00", "SUBTOTAL   7.00", "TAX   0.70", "TOTAL   7.70")
        assertEquals(70L, r.tax?.cents)
        assertTrue(r.reconciles)
    }

    @Test fun `rows without prices, dates and phone numbers are not items`() {
        val r = parse("CENTRA", "Opening hours 7am-11pm", "Tel 01 555 1234", "18-12-26 09:15", "Roll   4.50", "TOTAL   4.50")
        assertEquals(listOf("Roll"), names(r))
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
    }

    @Test fun `nothing recognisable gives an empty result, not a crash`() {
        val r = parse("asdf", "1234", "")
        assertTrue(r.items.isEmpty())
        assertNull(r.total)
    }

    @Test fun `works end to end from positioned OCR lines`() {
        fun line(t: String, left: Int, top: Int) = OcrLine(t, left, top, left + t.length * 10, top + 20)
        val ocr = OcrResult(
            listOf(
                line("ALDI", 150, 10),
                line("Milk", 10, 100), line("1.15", 400, 101),
                line("Eggs", 10, 130), line("2.49", 400, 129),
                line("TOTAL", 10, 170), line("3.64", 400, 171),
            ),
            500, 400,
        )
        val r = ReceiptParser.parse(ocr)
        assertEquals("Aldi", r.merchant)
        assertEquals(listOf("Milk", "Eggs"), names(r))
        assertTrue(r.reconciles)
    }

    @Test fun `product names containing total or table are still items`() {
        val r = parse(
            "SUPERVALU",
            "BREAD                       2.10",
            "FAGE TOTAL GREEK YOGHURT    4.49",
            "VEGETABLE SOUP",
            "                            2.80",
            "TOTAL                       9.39",
        )
        assertEquals("SuperValu", r.merchant)
        assertEquals(listOf("Bread", "Fage Total Greek Yoghurt", "Vegetable Soup"), names(r))
        assertEquals(939L, r.total?.cents)
        assertTrue(r.reconciles)
    }

    // ---------------------------------------------------------------- OCR damage

    @Test fun `smudged TOTAL label is still recognised`() {
        for (smudged in listOf("T0TAL", "TOTAI", "TOT4L".replace('4', 'A'), "BALANCE DUE", "8ALANCE DUE")) {
            val r = parse("TESCO", "MILK   2.15", "BREAD   3.49", "$smudged   5.64", "VISA   5.64")
            assertEquals(smudged, listOf("Milk", "Bread"), names(r))
            assertEquals(smudged, 564L, r.total?.cents)
        }
    }

    @Test fun `TOTAL label and amount on separate rows`() {
        val r = parse("TESCO", "MILK   2.15", "BREAD   3.49", "TOTAL", "5.64", "VISA   5.64")
        assertEquals(listOf("Milk", "Bread"), names(r))
        assertEquals(564L, r.total?.cents)
    }

    @Test fun `unreadable total label is caught because it equals the item sum`() {
        val r = parse("TESCO", "MILK   2.15", "BREAD   3.49", "EGGS   2.00", "#~   7.64", "CARD   7.64")
        assertEquals(listOf("Milk", "Bread", "Eggs"), names(r))
        assertEquals(764L, r.total?.cents)
    }

    @Test fun `payment lines are never items, even without a total line`() {
        val r = parse(
            "SPAR",
            "ROLL   4.50",
            "COFFEE   2.80",
            "V1SA CONTACTLESS   7.30",
            "AUTH CODE 123456",
            "CHANGE   0.00",
        )
        assertEquals(listOf("Roll", "Coffee"), names(r))
        assertEquals("card payment stands in for the total", 730L, r.total?.cents)
    }

    @Test fun `cash tendered is not used as the total`() {
        val r = parse("SPAR", "ROLL   4.50", "CASH   10.00", "CHANGE   5.50")
        assertEquals(listOf("Roll"), names(r))
        assertNull(r.total)
    }

    @Test fun `product names that contain payment words stay items`() {
        val r = parse("EASONS", "BIRTHDAY CARD   3.99", "CASHEW NUTS   2.49", "TENDER STEM BROCCOLI   1.99", "TOTAL   8.47")
        assertEquals(listOf("Birthday Card", "Cashew Nuts", "Tender Stem Broccoli"), names(r))
    }

    @Test fun `euro sign read as 6 is corrected when the total confirms it`() {
        // €2.15 + €3.49 = €5.64, but every € came out as a 6.
        val r = parse("TESCO", "MILK   62.15", "BREAD   63.49", "TOTAL   65.64")
        assertEquals(listOf(215L, 349L), cents(r))
        assertEquals(564L, r.total?.cents)
        assertTrue(r.reconciles)
    }

    @Test fun `euro read as 6 on only some prices`() {
        val r = parse("TESCO", "MILK   €2.15", "BREAD   63.49", "EGGS   €2.00", "TOTAL   €7.64")
        assertEquals(listOf(215L, 349L, 200L), cents(r))
        assertTrue(r.reconciles)
    }

    @Test fun `euro read as a separate 6 is removed from the name`() {
        val r = parse("TESCO", "MILK 2L 6   2.15", "BREAD 6   3.49", "TOTAL 6   5.64")
        assertEquals(listOf("Milk 2L", "Bread"), names(r))
        assertTrue(r.reconciles)
    }

    @Test fun `real prices starting with 6 are left alone`() {
        val r = parse("CIRCLE K", "DIESEL   65.00", "COFFEE   3.20", "TOTAL   68.20")
        assertEquals(listOf(6500L, 320L), cents(r))
        assertTrue(r.reconciles)
    }

    @Test fun `euro misreads fixed without a total when most prices show it`() {
        val r = parse("LIDL", "Pasta   61.78", "Passata   60.75", "Bananas   61.29")
        assertEquals(listOf(178L, 75L, 129L), cents(r))
    }
}
