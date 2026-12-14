package com.fairly.app.ui.groups

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.core.money.Money
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.components.Avatar
import com.fairly.app.ui.components.AvatarStack
import com.fairly.app.ui.components.BalanceLabel
import com.fairly.app.ui.components.EmptyState
import com.fairly.app.ui.components.FairlyTextField
import com.fairly.app.ui.components.NavIcon
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.ReceiptRow
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.FairlyTheme
import com.fairly.app.ui.theme.Spacing

// ------------------------------------------------------------------ List

@Composable
fun GroupsScreen(nav: NavController, vm: ExpensesViewModel = hiltViewModel()) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()

    ScreenScaffold(
        title = "Groups",
        large = true,
        navIcon = NavIcon.None,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.NEW_GROUP) },
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("New group") },
            )
        },
    ) { padding ->
        if (snap.groups.isEmpty()) {
            EmptyState(
                Icons.Outlined.Groups, "No groups yet",
                "Make a group for your house, a trip or lunch with classmates. Everyone's balance is tracked in one place.",
                Modifier.padding(padding),
                actionLabel = "Create a group", onAction = { nav.navigate(Routes.NEW_GROUP) },
            )
        } else {
            LazyColumn(contentPadding = padding) {
                items(snap.groups, key = { it.id }) { g ->
                    val members = g.memberIds.mapNotNull { snap.people[it] }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { nav.navigate(Routes.group(g.id)) }
                            .padding(horizontal = Spacing.md, vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GroupEmoji(g.emoji)
                        Spacer(Modifier.width(Spacing.md))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(Spacing.xxs))
                            BalanceLabel(snap.groupBalanceForYou[g.id] ?: Money.ZERO, snap.currency)
                        }
                        AvatarStack(members)
                    }
                }
                item { Spacer(Modifier.height(96.dp)) } // room for the FAB
            }
        }
    }
}

@Composable
private fun GroupEmoji(emoji: String, size: Int = 52) {
    Box(
        Modifier.size(size.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, fontSize = (size / 2).sp) }
}

// ------------------------------------------------------------------ Detail

@Composable
fun GroupDetailScreen(nav: NavController, groupId: String, vm: ExpensesViewModel = hiltViewModel()) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val group = snap.groups.firstOrNull { it.id == groupId }
    if (group == null) {
        ScreenScaffold("Group", onNav = { nav.popBackStack() }) { p ->
            EmptyState(Icons.Outlined.Groups, "This group no longer exists", "It may have been deleted.", Modifier.padding(p))
        }
        return
    }
    // Recomputed whenever receipts change (snap is a new object then).
    val balances = remember(snap) { vm.repo.groupBalances(groupId) }
    val debts = remember(snap) { vm.repo.groupDebts(groupId) }
    val receipts = snap.receipts.filter { it.groupId == groupId }
    val members = group.memberIds.mapNotNull { snap.people[it] }

    ScreenScaffold(
        title = "${group.emoji} ${group.name}",
        onNav = { nav.popBackStack() },
        actions = {
            IconButton(onClick = {
                val text = buildString {
                    appendLine("${group.name} — who owes who (via Fairly)")
                    if (debts.isEmpty()) appendLine("Everyone's settled up 🎉")
                    debts.forEach { appendLine("• ${snap.firstName(it.from)} → ${snap.firstName(it.to)}: ${it.amount.format(snap.currency)}") }
                }
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                        "Share balances",
                    )
                )
            }) { Icon(Icons.Outlined.Share, contentDescription = "Share balances") }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.scan(groupId)) },
                icon = { Icon(Icons.Outlined.DocumentScanner, null) },
                text = { Text("Add receipt") },
            )
        },
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            item {
                Column(Modifier.padding(horizontal = Spacing.md)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        members.forEach { Avatar(it, 36.dp) }
                    }
                    Spacer(Modifier.height(Spacing.sm))
                    BalanceLabel(balances[snap.youId] ?: Money.ZERO, snap.currency)
                }
            }

            item { SectionHeader("Fewest payments to settle", Modifier.padding(horizontal = Spacing.md)) }
            if (debts.isEmpty()) {
                item {
                    Text(
                        "Everyone's square. Nothing to pay.",
                        Modifier.padding(horizontal = Spacing.md),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(debts, key = { "${it.from}-${it.to}" }) { d ->
                val from = snap.people[d.from]
                val to = snap.people[d.to]
                if (from != null && to != null) {
                    Surface(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            Modifier.padding(Spacing.md).semantics(mergeDescendants = true) {
                                contentDescription = "${snap.name(d.from)} pays ${snap.name(d.to)} ${d.amount.format(snap.currency)}"
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(from, 32.dp)
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowForward, null,
                                Modifier.padding(horizontal = Spacing.sm).size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Avatar(to, 32.dp)
                            Spacer(Modifier.width(Spacing.md))
                            Text(
                                "${snap.firstName(d.from)} pays ${snap.firstName(d.to)}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                d.amount.format(snap.currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (d.from == snap.youId) FairlyTheme.extra.owe else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            item { SectionHeader("Everyone's balance", Modifier.padding(horizontal = Spacing.md)) }
            items(members, key = { "bal-${it.id}" }) { p ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(p, 32.dp)
                    Spacer(Modifier.width(Spacing.md))
                    Text(snap.name(p.id), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    BalanceLabel(balances[p.id] ?: Money.ZERO, snap.currency, youPerspective = p.isYou)
                }
            }

            item { SectionHeader("Receipts", Modifier.padding(horizontal = Spacing.md)) }
            if (receipts.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Outlined.DocumentScanner, "No receipts in this group",
                        "Tap \"Add receipt\" to scan the first one.",
                    )
                }
            }
            items(receipts, key = { it.id }) { r -> ReceiptRow(r, snap) { nav.navigate(Routes.receipt(r.id)) } }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
}

// ------------------------------------------------------------------ Create

private val emojis = listOf("🏠", "✈️", "🚗", "🍕", "🎉", "🥪", "⚽", "🎓", "🏕️", "💼")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateGroupScreen(nav: NavController, vm: ExpensesViewModel = hiltViewModel()) {
    var name by rememberSaveable { mutableStateOf("") }
    var emoji by rememberSaveable { mutableStateOf(emojis.first()) }
    var newMember by rememberSaveable { mutableStateOf("") }
    val members = remember { mutableStateListOf<String>() }
    var tried by remember { mutableStateOf(false) }

    fun addMember() {
        val n = newMember.trim()
        if (n.isNotEmpty() && members.none { it.equals(n, ignoreCase = true) }) members += n
        newMember = ""
    }

    val valid = name.isNotBlank() && members.isNotEmpty()

    ScreenScaffold(
        title = "New group",
        navIcon = NavIcon.Close,
        onNav = { nav.popBackStack() },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                PrimaryButton(
                    "Create group",
                    onClick = {
                        tried = true
                        if (valid) {
                            val g = vm.repo.createGroup(name, emoji, members.toList())
                            nav.popBackStack()
                            nav.navigate(Routes.group(g.id))
                        }
                    },
                    modifier = Modifier.padding(Spacing.md),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md),
        ) {
            FairlyTextField(
                value = name, onValueChange = { name = it }, label = "Group name",
                supporting = "e.g. \"Stoneybatter house\" or \"Galway weekend\"",
                error = if (tried && name.isBlank()) "Give the group a name" else null,
            )

            SectionHeader("Icon")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                emojis.forEach { e ->
                    val selected = e == emoji
                    Box(
                        Modifier
                            .size(Spacing.touch)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { emoji = e }
                            .semantics { this.selected = selected },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 22.sp) }
                }
            }

            SectionHeader("Who's in it")
            Row(verticalAlignment = Alignment.CenterVertically) {
                FairlyTextField(
                    value = newMember, onValueChange = { newMember = it }, label = "Add a person by name",
                    modifier = Modifier.weight(1f), imeAction = ImeAction.Done, onImeAction = ::addMember,
                    leadingIcon = Icons.Outlined.PersonAdd,
                    error = if (tried && members.isEmpty()) "Add at least one other person" else null,
                )
                Spacer(Modifier.width(Spacing.sm))
                IconButton(onClick = ::addMember, enabled = newMember.isNotBlank()) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add person")
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                InputChip(selected = true, onClick = {}, label = { Text("You") }, enabled = false)
                members.forEach { m ->
                    InputChip(
                        selected = false,
                        onClick = { members.remove(m) },
                        label = { Text(m) },
                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = "Remove $m", Modifier.size(18.dp)) },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}
