package com.fairly.app.ui.scan

import android.content.Intent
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
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.core.split.DebtSimplifier
import com.fairly.app.core.split.SplitCalculator
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.components.Avatar
import com.fairly.app.ui.components.EmptyState
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.ReceiptSurface
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SecondaryButton
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.navigation.LocalMessenger
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.FairlyTheme
import com.fairly.app.ui.theme.ReceiptLine
import com.fairly.app.ui.theme.Spacing

/** Step 4: the result, laid out like the bottom of a till receipt. */
@Composable
fun SplitSummaryScreen(nav: NavController, vm: ExpensesViewModel = hiltViewModel()) {
    val draft by vm.repo.draft.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val d = draft
    if (d == null) {
        ScreenScaffold("The split", onNav = { nav.popBackStack() }) { p ->
            EmptyState(Icons.Outlined.DocumentScanner, "Nothing to split", "Start by scanning a receipt.", Modifier.padding(p))
        }
        return
    }
    val people = remember(d, snap) { vm.repo.membersOf(d).ifEmpty { listOf(snap.youId) } }
    val shares = remember(d, people) { SplitCalculator.shares(d, people) }
    val payments = remember(d, people) { DebtSimplifier.simplify(SplitCalculator.balances(d, people)) }
    val shareText = buildString {
        appendLine("${d.merchant.ifBlank { "Receipt" }} — ${d.grandTotal.format(snap.currency)}, paid by ${snap.name(d.paidBy)}")
        people.forEach { appendLine("• ${snap.name(it)}: ${shares[it]?.format(snap.currency)}") }
        appendLine("Split with Fairly")
    }

    ScreenScaffold(
        title = "The split",
        onNav = { nav.popBackStack() },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 8.dp) {
                Column(Modifier.padding(Spacing.md)) {
                    StepIndicator(current = 3)
                    Spacer(Modifier.height(Spacing.sm))
                    PrimaryButton("Save receipt", onClick = {
                        val saved = vm.repo.saveDraft()
                        val target = saved?.groupId?.let { Routes.group(it) } ?: Routes.HOME
                        nav.navigate(target) { popUpTo(Routes.HOME) { inclusive = target == Routes.HOME } }
                        messenger.show("Receipt saved. Balances updated.")
                    })
                    Spacer(Modifier.height(Spacing.sm))
                    SecondaryButton("Share the split", icon = Icons.Outlined.Share, onClick = {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText),
                                "Share the split",
                            )
                        )
                    })
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
        ) {
            ReceiptSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = Spacing.md)) {
                    Text(
                        d.merchant.ifBlank { "Receipt" }.uppercase(),
                        style = ReceiptLine.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = Spacing.md),
                    )
                    Text(
                        "Paid by ${snap.name(d.paidBy)} · ${d.grandTotal.format(snap.currency)}",
                        style = ReceiptLine,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.md),
                    )
                    DashedDivider()
                    people.forEach { id ->
                        val p = snap.people[id] ?: return@forEach
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(p, 28.dp)
                            Spacer(Modifier.width(Spacing.sm))
                            Text(snap.name(id), style = ReceiptLine, modifier = Modifier.weight(1f))
                            Text(shares[id]?.format(snap.currency).orEmpty(), style = ReceiptLine.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                    DashedDivider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md)) {
                        Text("TOTAL", style = ReceiptLine, modifier = Modifier.weight(1f))
                        Text(d.grandTotal.format(snap.currency), style = ReceiptLine.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.height(Spacing.sm))
                }
            }

            SectionHeader("To settle this receipt")
            if (payments.isEmpty()) {
                Text("Nothing to pay — it's all on ${snap.name(d.paidBy)}.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            payments.forEach { pay ->
                Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                    Text(
                        "${snap.name(pay.from)} → ${snap.name(pay.to)}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        pay.amount.format(snap.currency),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (pay.from == snap.youId) FairlyTheme.extra.owe else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}
