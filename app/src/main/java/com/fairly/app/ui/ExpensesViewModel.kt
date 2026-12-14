package com.fairly.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fairly.app.core.money.Money
import com.fairly.app.data.auth.AuthRepository
import com.fairly.app.data.expenses.ExpenseRepository
import com.fairly.app.data.model.Debt
import com.fairly.app.data.model.Group
import com.fairly.app.data.model.Person
import com.fairly.app.data.model.Receipt
import com.fairly.app.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Everything the main screens read, recomputed whenever any source changes. */
data class Snapshot(
    val userName: String = "",
    val youId: String = "you",
    val currency: String = "EUR",
    val people: Map<String, Person> = emptyMap(),
    val groups: List<Group> = emptyList(),
    val receipts: List<Receipt> = emptyList(),
    val youNet: Money = Money.ZERO,
    val yourDebts: List<Pair<Group, Debt>> = emptyList(),
    val groupBalanceForYou: Map<String, Money> = emptyMap(),
) {
    fun name(id: String): String = people[id]?.let { if (it.isYou) "You" else it.name } ?: "Someone"
    fun firstName(id: String): String = name(id).substringBefore(' ')
}

@HiltViewModel
class ExpensesViewModel @Inject constructor(
    val repo: ExpenseRepository,
    auth: AuthRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val snapshot: StateFlow<Snapshot> = combine(
        repo.people, repo.groups, repo.receipts, settings.settings, auth.currentUser,
    ) { people, groups, receipts, s, user ->
        val youId = people.first { it.isYou }.id
        Snapshot(
            userName = user?.displayName?.substringBefore(' ').orEmpty(),
            youId = youId,
            currency = s.currency,
            people = people.associateBy { it.id },
            groups = groups,
            receipts = receipts,
            youNet = repo.yourNet(),
            yourDebts = repo.allDebtsInvolvingYou(),
            groupBalanceForYou = groups.associate { g -> g.id to (repo.groupBalances(g.id)[youId] ?: Money.ZERO) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Snapshot())
}
