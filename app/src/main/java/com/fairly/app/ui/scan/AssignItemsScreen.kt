package com.fairly.app.ui.scan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.core.split.SplitCalculator
import com.fairly.app.data.model.ExtrasMode
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.components.Avatar
import com.fairly.app.ui.components.EmptyState
import com.fairly.app.ui.components.Notice
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.ReceiptLine
import com.fairly.app.ui.theme.Spacing

/**
 * Step 3: tap who had what. People are shown as named chips on every item
 * (recognition, not recall) and running totals update live as you tap.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AssignItemsScreen(nav: NavController, vm: ExpensesViewModel = hiltViewModel()) {
    val draft by vm.repo.draft.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val d = draft
    if (d == null) {
        ScreenScaffold("Who had what?", onNav = { nav.popBackStack() }) { p ->
            EmptyState(Icons.Outlined.DocumentScanner, "Nothing to split", "Start by scanning a receipt.", Modifier.padding(p))
        }
        return
    }
    val people = remember(d.groupId, snap) { vm.repo.membersOf(d).ifEmpty { listOf(snap.youId) } }
    val shares = remember(d, people) { SplitCalculator.shares(d, people) }
    val unassigned = d.items.count { it.sharedBy.isEmpty() }

    ScreenScaffold(
        title = "Who had what?",
        onNav = { nav.popBackStack() },
        actions = {
            TextButton(onClick = {
                vm.repo.updateDraft { r -> r.copy(items = r.items.map { it.copy(sharedBy = emptySet()) }) }
            }) { Text("Split evenly") }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 8.dp) {
                Column(Modifier.padding(Spacing.md)) {
                    // Live per-person totals: instant feedback for every tap.
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        people.forEach { id ->
                            snap.people[id]?.let { p ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(p, 24.dp)
                                    Spacer(Modifier.size(Spacing.xs))
                                    Text(shares[id]?.format(snap.currency).orEmpty(), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(Spacing.md))
                    StepIndicator(current = 2)
                    Spacer(Modifier.height(Spacing.sm))
                    PrimaryButton("Next: see the split", onClick = { nav.navigate(Routes.SUMMARY) })
                }
            }
        },
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            if (unassigned > 0) {
                item {
                    Notice(
                        "$unassigned of ${d.items.size} items aren't assigned yet. They'll be shared by everyone.",
                        icon = Icons.Outlined.Info,
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }
            items(d.items, key = { it.id }) { item ->
                Surface(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(Spacing.md)) {
                        Row {
                            Text(
                                item.name + if (item.quantity > 1) "  ×${item.quantity}" else "",
                                style = ReceiptLine, modifier = Modifier.weight(1f),
                            )
                            Text(item.total.format(snap.currency), style = ReceiptLine)
                        }
                        Spacer(Modifier.height(Spacing.sm))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            people.forEach { id ->
                                val on = id in item.sharedBy
                                FilterChip(
                                    selected = on,
                                    onClick = {
                                        vm.repo.updateDraft { r ->
                                            r.copy(items = r.items.map {
                                                if (it.id != item.id) it
                                                else it.copy(sharedBy = if (on) it.sharedBy - id else it.sharedBy + id)
                                            })
                                        }
                                    },
                                    label = { Text(snap.firstName(id)) },
                                    leadingIcon = if (on) {
                                        { Icon(Icons.Outlined.Check, null, Modifier.size(18.dp)) }
                                    } else null,
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Tax & tip", Modifier.padding(horizontal = Spacing.md)) }
            item {
                Column(Modifier.padding(horizontal = Spacing.md)) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        val modes = ExtrasMode.entries
                        modes.forEachIndexed { i, mode ->
                            SegmentedButton(
                                selected = d.extrasMode == mode,
                                onClick = { vm.repo.updateDraft { it.copy(extrasMode = mode) } },
                                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                            ) { Text(if (mode == ExtrasMode.Proportional) "By what they had" else "Equally") }
                        }
                    }
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        if (d.extrasMode == ExtrasMode.Proportional)
                            "Someone who had a €30 main pays more of the tip than someone who had a €5 side."
                        else "Tax and tip are split equally between everyone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { Spacer(Modifier.height(Spacing.xl)) }
        }
    }
}
