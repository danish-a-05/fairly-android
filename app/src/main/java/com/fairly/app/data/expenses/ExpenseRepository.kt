package com.fairly.app.data.expenses

import com.fairly.app.core.parse.ParsedReceipt
import com.fairly.app.core.money.Money
import com.fairly.app.core.ocr.OcrResult
import com.fairly.app.core.split.DebtSimplifier
import com.fairly.app.core.split.SplitCalculator
import com.fairly.app.data.model.Category
import com.fairly.app.data.model.Debt
import com.fairly.app.data.model.Group
import com.fairly.app.data.model.LineItem
import com.fairly.app.data.model.Person
import com.fairly.app.data.model.Receipt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.util.UUID

/**
 * Single source of truth for people, groups and receipts.
 *
 * This base version keeps data in memory, seeded with realistic sample data so every
 * screen has something to show. Swapping in Room later only changes this class;
 * the screens talk to the same StateFlows.
 */
class ExpenseRepository {

    private val _people = MutableStateFlow(SampleData.people)
    val people: StateFlow<List<Person>> = _people.asStateFlow()

    private val _groups = MutableStateFlow(SampleData.groups)
    val groups: StateFlow<List<Group>> = _groups.asStateFlow()

    private val _receipts = MutableStateFlow(SampleData.receipts.sortedByDescending { it.date })
    val receipts: StateFlow<List<Receipt>> = _receipts.asStateFlow()

    /** The receipt currently moving through Scan → Review → Assign → Summary. */
    private val _draft = MutableStateFlow<Receipt?>(null)
    val draft: StateFlow<Receipt?> = _draft.asStateFlow()

    val you: Person get() = _people.value.first { it.isYou }

    fun person(id: String): Person? = _people.value.firstOrNull { it.id == id }
    fun group(id: String): Group? = _groups.value.firstOrNull { it.id == id }
    fun receipt(id: String): Receipt? = _receipts.value.firstOrNull { it.id == id }

    fun createGroup(name: String, emoji: String, memberNames: List<String>): Group {
        val newPeople = memberNames.map { Person(UUID.randomUUID().toString(), it.trim()) }
        _people.update { it + newPeople }
        val group = Group(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            emoji = emoji,
            memberIds = listOf(you.id) + newPeople.map { it.id },
        )
        _groups.update { listOf(group) + it }
        return group
    }

    fun deleteReceipt(id: String): Receipt? {
        val removed = receipt(id) ?: return null
        _receipts.update { list -> list.filterNot { it.id == id } }
        return removed
    }

    fun restoreReceipt(receipt: Receipt) {
        _receipts.update { list -> (list + receipt).sortedByDescending { it.date } }
    }

    // ---- Draft (scan flow) ----

    /**
     * Builds the draft from a scanned and parsed receipt. Anything the parser couldn't
     * find falls back to a sensible default the user can fix on the Review screen.
     */
    fun startDraftFromScan(groupId: String?, imageUri: String?, ocr: OcrResult, parsed: ParsedReceipt) {
        val today = LocalDate.now()
        val items = parsed.items.map { LineItem(UUID.randomUUID().toString(), it.name, it.price) }
        _draft.value = Receipt(
            id = UUID.randomUUID().toString(),
            merchant = parsed.merchant.orEmpty(),
            // A date in the future is a misread, not a real receipt date.
            date = parsed.date?.takeUnless { it.isAfter(today) } ?: today,
            category = parsed.category ?: Category.Other,
            items = items.ifEmpty { listOf(LineItem(UUID.randomUUID().toString(), "", Money.ZERO)) },
            tax = parsed.tax ?: Money.ZERO,
            tip = parsed.tip ?: Money.ZERO,
            printedTotal = parsed.total,
            paidBy = you.id,
            groupId = groupId,
            imageUri = imageUri,
            scannedText = ocr.rowsAsText(),
        )
    }

    fun startManualDraft(groupId: String?) {
        _draft.value = Receipt(
            id = UUID.randomUUID().toString(),
            merchant = "",
            date = LocalDate.now(),
            category = Category.Other,
            items = listOf(LineItem(UUID.randomUUID().toString(), "", Money.ZERO)),
            paidBy = you.id,
            groupId = groupId,
        )
    }

    fun updateDraft(transform: (Receipt) -> Receipt) {
        _draft.update { it?.let(transform) }
    }

    fun saveDraft(): Receipt? {
        val d = _draft.value ?: return null
        _receipts.update { (listOf(d) + it).sortedByDescending { r -> r.date } }
        _draft.value = null
        return d
    }

    fun discardDraft() { _draft.value = null }

    // ---- Balances ----

    fun membersOf(receipt: Receipt): List<String> =
        receipt.groupId?.let { group(it)?.memberIds }
            ?: _people.value.map { it.id } // no group: anyone you know can be on it

    fun groupBalances(groupId: String): Map<String, Money> {
        val g = group(groupId) ?: return emptyMap()
        val perReceipt = _receipts.value.filter { it.groupId == groupId }
            .map { SplitCalculator.balances(it, g.memberIds) }
        val combined = DebtSimplifier.combine(perReceipt)
        return g.memberIds.associateWith { combined[it] ?: Money.ZERO }
    }

    fun groupDebts(groupId: String): List<Debt> = DebtSimplifier.simplify(groupBalances(groupId))

    /** Your net position across every group: positive = you're owed. */
    fun yourNet(): Money = Money(_groups.value.sumOf { (groupBalances(it.id)[you.id] ?: Money.ZERO).cents })

    fun allDebtsInvolvingYou(): List<Pair<Group, Debt>> =
        _groups.value.flatMap { g ->
            groupDebts(g.id).filter { it.from == you.id || it.to == you.id }.map { g to it }
        }
}
