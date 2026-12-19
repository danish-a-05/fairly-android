package com.fairly.app.ui.home

import com.fairly.app.ui.navigation.navigateToTab
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.core.money.Money
import com.fairly.app.data.model.Debt
import com.fairly.app.data.model.Group
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.Snapshot
import com.fairly.app.ui.components.Avatar
import com.fairly.app.ui.components.EmptyState
import com.fairly.app.ui.components.NavIcon
import com.fairly.app.ui.components.ReceiptRow
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.FairlyTheme
import com.fairly.app.ui.theme.Spacing
import java.time.LocalTime

@Composable
fun HomeScreen(nav: NavController, vm: ExpensesViewModel = hiltViewModel()) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }

    ScreenScaffold(
        title = if (snap.userName.isNotBlank()) "$greeting, ${snap.userName}" else greeting,
        large = true,
        navIcon = NavIcon.None,
        actions = {
            IconButton(onClick = { nav.navigate(Routes.HELP) }) {
                Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = "Help")
            }
        },
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            item { BalanceHero(snap, Modifier.padding(horizontal = Spacing.md)) }

            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    QuickAction(Icons.Outlined.DocumentScanner, "Scan", Modifier.weight(1f)) { nav.navigate(Routes.scan()) }
                    QuickAction(Icons.Outlined.EditNote, "Type it in", Modifier.weight(1f)) {
                        vm.repo.startManualDraft(null); nav.navigate(Routes.REVIEW)
                    }
                    QuickAction(Icons.Outlined.GroupAdd, "New group", Modifier.weight(1f)) { nav.navigate(Routes.NEW_GROUP) }
                }
            }

            item { SectionHeader("Settle up", Modifier.padding(horizontal = Spacing.md)) }
            if (snap.yourDebts.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Outlined.CheckCircle, "You're all square",
                        "Nobody owes anybody. Scan your next receipt and Fairly will keep track.",
                    )
                }
            } else {
                items(snap.yourDebts, key = { (g, d) -> "${g.id}-${d.from}-${d.to}" }) { (group, debt) ->
                    DebtRow(snap, group, debt) { nav.navigate(Routes.group(group.id)) }
                }
            }

            item {
                SectionHeader(
                    "Recent", Modifier.padding(start = Spacing.md, end = Spacing.xs),
                    action = "See all", onAction = { nav.navigateToTab(Routes.ACTIVITY) },
                )
            }
            items(snap.receipts.take(4), key = { it.id }) { r ->
                ReceiptRow(r, snap) { nav.navigate(Routes.receipt(r.id)) }
            }
            item { Spacer(Modifier.height(Spacing.xl)) }
        }
    }
}

@Composable
private fun BalanceHero(snap: Snapshot, modifier: Modifier = Modifier) {
    val extra = FairlyTheme.extra
    val owe = Money(snap.yourDebts.filter { it.second.from == snap.youId }.sumOf { it.second.amount.cents })
    val owed = Money(snap.yourDebts.filter { it.second.to == snap.youId }.sumOf { it.second.amount.cents })
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(
                when {
                    snap.youNet.isZero -> "You're settled up"
                    snap.youNet.isNegative -> "Overall, you owe"
                    else -> "Overall, you're owed"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                snap.youNet.abs().format(snap.currency),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Pill("You owe", owe.format(snap.currency), extra.owe, Modifier.weight(1f))
                Pill("Owed to you", owed.format(snap.currency), extra.owed, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Pill(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent)
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier,
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.padding(vertical = Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(Spacing.xs))
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DebtRow(snap: Snapshot, group: Group, debt: Debt, onClick: () -> Unit) {
    val extra = FairlyTheme.extra
    val youOwe = debt.from == snap.youId
    val otherId = if (youOwe) debt.to else debt.from
    val other = snap.people[otherId] ?: return
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(other, 40.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                if (youOwe) "You owe ${other.name.substringBefore(' ')}" else "${other.name.substringBefore(' ')} owes you",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "${group.emoji} ${group.name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            debt.amount.format(snap.currency),
            style = MaterialTheme.typography.titleMedium,
            color = if (youOwe) extra.owe else extra.owed,
        )
        Spacer(Modifier.size(Spacing.xs))
    }
}
