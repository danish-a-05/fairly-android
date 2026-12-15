package com.fairly.app.data.model

import androidx.compose.runtime.Immutable
import com.fairly.app.core.money.Money
import java.time.LocalDate

@Immutable
data class Person(
    val id: String,
    val name: String,
    val isYou: Boolean = false,
) {
    val initials: String
        get() = name.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
}

enum class Category(val label: String) {
    Groceries("Groceries"),
    Eating("Eating out"),
    Transport("Transport"),
    Home("Home & bills"),
    Fun("Fun"),
    Other("Other"),
}

@Immutable
data class LineItem(
    val id: String,
    val name: String,
    val price: Money,
    val quantity: Int = 1,
    /** People sharing this item. Empty means "not assigned yet". */
    val sharedBy: Set<String> = emptySet(),
) {
    val total: Money get() = Money(price.cents * quantity)
}

enum class ExtrasMode { Proportional, Evenly }

@Immutable
data class Receipt(
    val id: String,
    val merchant: String,
    val date: LocalDate,
    val category: Category,
    val items: List<LineItem>,
    val tax: Money = Money.ZERO,
    val tip: Money = Money.ZERO,
    /** The total printed on the receipt, used to catch OCR mistakes. */
    val printedTotal: Money? = null,
    val paidBy: String,
    val groupId: String?,
    val extrasMode: ExtrasMode = ExtrasMode.Proportional,
    /** The cropped photo from the document scanner (content:// URI), if scanned. */
    val imageUri: String? = null,
    /** What text recognition read off the photo, one printed row per line. */
    val scannedText: String? = null,
) {
    val itemsTotal: Money get() = Money(items.sumOf { it.total.cents })
    val grandTotal: Money get() = itemsTotal + tax + tip
}

@Immutable
data class Group(
    val id: String,
    val name: String,
    val emoji: String,
    val memberIds: List<String>,
)

/** "from" owes "to" the given amount. */
@Immutable
data class Debt(val from: String, val to: String, val amount: Money)
