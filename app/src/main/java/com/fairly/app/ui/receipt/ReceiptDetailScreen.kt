package com.fairly.app.ui.receipt

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.core.split.SplitCalculator
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.components.Avatar
import com.fairly.app.ui.components.CategoryBadge
import com.fairly.app.ui.components.ConfirmDialog
import com.fairly.app.ui.components.EmptyState
import com.fairly.app.ui.components.ReceiptSurface
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.components.friendly
import com.fairly.app.ui.navigation.LocalMessenger
import com.fairly.app.ui.scan.DashedDivider
import com.fairly.app.ui.theme.ReceiptLine
import com.fairly.app.ui.theme.Spacing

@Composable
fun ReceiptDetailScreen(nav: NavController, receiptId: String, vm: ExpensesViewModel = hiltViewModel()) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    var confirmDelete by remember { mutableStateOf(false) }
    val r = snap.receipts.firstOrNull { it.id == receiptId }

    if (r == null) {
        ScreenScaffold("Receipt", onNav = { nav.popBackStack() }) { p ->
            EmptyState(Icons.Outlined.DocumentScanner, "Receipt not found", "It may have been deleted.", Modifier.padding(p))
        }
        return
    }
    val people = remember(r, snap) { vm.repo.membersOf(r) }
    val shares = remember(r, people) { SplitCalculator.shares(r, people) }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this receipt?",
            body = "${r.merchant} (${r.grandTotal.format(snap.currency)}) will be removed and everyone's balances updated.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                val removed = vm.repo.deleteReceipt(r.id)
                nav.popBackStack()
                // Undo instead of "are you really sure?" twice (Nielsen #3).
                if (removed != null) messenger.show("Receipt deleted", "Undo") { vm.repo.restoreReceipt(removed) }
            },
            onDismiss = { confirmDelete = false },
        )
    }

    ScreenScaffold(
        title = r.merchant.ifBlank { "Receipt" },
        onNav = { nav.popBackStack() },
        actions = {
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete receipt")
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(r.category)
                Spacer(Modifier.width(Spacing.md))
                Column {
                    Text("${r.category.label} · ${r.date.friendly()}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Paid by ${snap.name(r.paidBy)}" + (snap.groups.firstOrNull { it.id == r.groupId }?.let { " · ${it.emoji} ${it.name}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.md))
            ReceiptSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = Spacing.md)) {
                    r.items.forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xxs)) {
                            Text(
                                item.name + if (item.quantity > 1) " ×${item.quantity}" else "",
                                style = ReceiptLine, modifier = Modifier.weight(1f),
                            )
                            Text(item.total.format(snap.currency), style = ReceiptLine)
                        }
                        if (item.sharedBy.isNotEmpty()) {
                            Text(
                                "  " + item.sharedBy.joinToString(", ") { snap.firstName(it) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.md),
                            )
                        }
                    }
                    DashedDivider()
                    if (!r.tax.isZero) Line("Tax", r.tax.format(snap.currency))
                    if (!r.tip.isZero) Line("Tip", r.tip.format(snap.currency))
                    Line("TOTAL", r.grandTotal.format(snap.currency), bold = true)
                }
            }

            SectionHeader("Each person's share")
            people.forEach { id ->
                val p = snap.people[id] ?: return@forEach
                Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p, 32.dp)
                    Spacer(Modifier.width(Spacing.md))
                    Text(snap.name(id), Modifier.weight(1f))
                    Text(shares[id]?.format(snap.currency).orEmpty(), style = MaterialTheme.typography.titleSmall)
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) ReceiptLine.copy(fontWeight = FontWeight.Bold) else ReceiptLine
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xxs)) {
        Text(label, style = style, modifier = Modifier.weight(1f))
        Text(value, style = style)
    }
}
