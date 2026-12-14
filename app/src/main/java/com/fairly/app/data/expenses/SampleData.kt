package com.fairly.app.data.expenses

import com.fairly.app.core.money.Money
import com.fairly.app.data.model.Category
import com.fairly.app.data.model.Group
import com.fairly.app.data.model.LineItem
import com.fairly.app.data.model.Person
import com.fairly.app.data.model.Receipt
import java.time.LocalDate
import java.util.UUID

/** Realistic Dublin-flavoured sample data so every screen looks lived-in on first run. */
internal object SampleData {

    private val today: LocalDate = LocalDate.now()

    val people = listOf(
        Person("you", "You", isYou = true),
        Person("aoife", "Aoife Byrne"),
        Person("cian", "Cian Walsh"),
        Person("priya", "Priya Nair"),
        Person("tomas", "Tomás Ryan"),
    )

    val groups = listOf(
        Group("house", "Stoneybatter house", "🏠", listOf("you", "aoife", "cian")),
        Group("galway", "Galway weekend", "🚗", listOf("you", "priya", "tomas", "aoife")),
        Group("lunch", "Lab lunch crew", "🥪", listOf("you", "priya", "cian")),
    )

    private fun item(name: String, euros: Long, cents: Long, vararg who: String, qty: Int = 1) =
        LineItem(UUID.randomUUID().toString(), name, Money.euros(euros, cents), qty, who.toSet())

    val receipts = listOf(
        Receipt(
            id = "r1", merchant = "Tesco Phibsborough", date = today.minusDays(1),
            category = Category.Groceries, paidBy = "you", groupId = "house",
            items = listOf(
                item("Milk 2L", 2, 15), item("Sourdough loaf", 3, 49),
                item("Chicken fillets", 7, 50, "you", "cian"),
                item("Oat milk", 2, 29, "aoife"), item("Washing-up liquid", 1, 99),
            ),
            printedTotal = Money.euros(17, 42),
        ),
        Receipt(
            id = "r2", merchant = "Electric Ireland", date = today.minusDays(4),
            category = Category.Home, paidBy = "aoife", groupId = "house",
            items = listOf(item("Electricity Nov", 96, 60)),
        ),
        Receipt(
            id = "r3", merchant = "The Quays Bar", date = today.minusDays(9),
            category = Category.Eating, paidBy = "priya", groupId = "galway",
            items = listOf(
                item("Fish & chips", 18, 50, "you"), item("Seafood chowder", 9, 95, "priya"),
                item("Burger", 17, 0, "tomas"), item("Caesar salad", 14, 50, "aoife"),
                item("Pint", 6, 80, "you", "tomas", qty = 4),
            ),
            tip = Money.euros(8, 0), printedTotal = Money.euros(95, 15),
        ),
        Receipt(
            id = "r4", merchant = "Circle K Maynooth", date = today.minusDays(10),
            category = Category.Transport, paidBy = "you", groupId = "galway",
            items = listOf(item("Diesel", 58, 40)),
        ),
        Receipt(
            id = "r5", merchant = "Spar Kevin St", date = today.minusDays(2),
            category = Category.Eating, paidBy = "cian", groupId = "lunch",
            items = listOf(
                item("Chicken fillet roll", 5, 50, "you"), item("Wrap", 5, 20, "priya"),
                item("Chicken fillet roll", 5, 50, "cian"),
            ),
        ),
        Receipt(
            id = "r6", merchant = "Cineworld Parnell", date = today.minusDays(18),
            category = Category.Fun, paidBy = "you", groupId = "lunch",
            items = listOf(item("Student ticket", 9, 20, qty = 3), item("Popcorn large", 7, 95, "you", "priya")),
        ),
    )

    /** What a successful OCR pass might produce. One price is deliberately misread so
     *  the "totals don't match" warning can be demonstrated. */
    fun scannedReceipt(paidBy: String, groupId: String?) = Receipt(
        id = UUID.randomUUID().toString(),
        merchant = "Lidl Blanchardstown",
        date = today,
        category = Category.Groceries,
        items = listOf(
            item("Pasta 500g", 0, 89, qty = 2),
            item("Passata", 0, 75),
            item("Cheddar 400g", 3, 79),
            item("Bananas", 1, 29),
            item("Frozen pizza", 2, 49, qty = 2),
            item("Coffee beans", 7, 99), // receipt says 6.99 — OCR misread
        ),
        printedTotal = Money.euros(19, 58),
        paidBy = paidBy,
        groupId = groupId,
    )
}
