package com.fairly.app.ui.scan

import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.core.money.Money
import com.fairly.app.data.model.Category
import com.fairly.app.data.model.LineItem
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.components.ConfirmDialog
import com.fairly.app.ui.components.EmptyState
import com.fairly.app.ui.components.FairlyTextField
import com.fairly.app.ui.components.NavIcon
import com.fairly.app.ui.components.Notice
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.ReceiptSurface
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.components.icon
import com.fairly.app.ui.navigation.LocalMessenger
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.ReceiptLine
import com.fairly.app.ui.theme.Spacing
import java.util.UUID

/**
 * Step 2: check what the scanner read. OCR is never perfect, so every field is editable,
 * and the app compares the items against the printed total to catch misreads before
 * anyone is charged the wrong amount (Nielsen #5, error prevention).
 */
@Composable
fun ReviewReceiptScreen(nav: NavController, vm: ExpensesViewModel = hiltViewModel()) {
    val draft by vm.repo.draft.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    var confirmDiscard by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }

    val d = draft
    if (d == null) {
        ScreenScaffold("Check the receipt", onNav = { nav.popBackStack() }) { p ->
            EmptyState(
                Icons.Outlined.DocumentScanner, "Nothing to review",
                "Scan or type in a receipt to get started.", Modifier.padding(p),
                actionLabel = "Go back", onAction = { nav.popBackStack() },
            )
        }
        return
    }

    val diff = d.printedTotal?.let { it - d.grandTotal }
    val hasBadItems = d.items.isEmpty() || d.items.any { it.price.cents <= 0 || it.name.isBlank() }

    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard this receipt?",
            body = "Anything you've scanned or typed here will be lost.",
            confirmLabel = "Discard",
            onConfirm = { vm.repo.discardDraft(); nav.popBackStack() },
            onDismiss = { confirmDiscard = false },
        )
    }

    ScreenScaffold(
        title = "Check the receipt",
        navIcon = NavIcon.Close,
        onNav = { confirmDiscard = true },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 8.dp) {
                Column(Modifier.padding(Spacing.md)) {
                    StepIndicator(current = 1)
                    Spacer(Modifier.height(Spacing.sm))
                    PrimaryButton(
                        "Next: who had what",
                        onClick = {
                            tried = true
                            if (!hasBadItems) nav.navigate(Routes.ASSIGN)
                        },
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(Modifier.imePadding(), contentPadding = padding) {
            item {
                Column(Modifier.padding(horizontal = Spacing.md)) {
                    FairlyTextField(
                        value = d.merchant,
                        onValueChange = { v -> vm.repo.updateDraft { it.copy(merchant = v) } },
                        label = "Shop or restaurant",
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Category.entries.forEach { c ->
                            FilterChip(
                                selected = d.category == c,
                                onClick = { vm.repo.updateDraft { it.copy(category = c) } },
                                label = { Text(c.label) },
                                leadingIcon = { Icon(c.icon, null) },
                            )
                        }
                    }
                    SectionHeader("Paid by")
                    val payers = vm.repo.membersOf(d).ifEmpty { listOf(snap.youId) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        payers.forEach { id ->
                            FilterChip(
                                selected = d.paidBy == id,
                                onClick = { vm.repo.updateDraft { it.copy(paidBy = id) } },
                                label = { Text(snap.name(id)) },
                            )
                        }
                    }
                }
            }

            if (diff != null && !diff.isZero) {
                item {
                    Notice(
                        text = "These items add up to ${d.grandTotal.format(snap.currency)} but the receipt says " +
                            "${d.printedTotal!!.format(snap.currency)} (${diff.abs().format(snap.currency)} " +
                            "${if (diff.isNegative) "too much" else "too little"}). Check the prices below.",
                        icon = Icons.Outlined.WarningAmber,
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }
            val nothingFound = d.scannedText != null && d.items.all { it.name.isBlank() && it.price.isZero }
            if (nothingFound && !tried) {
                item {
                    Notice(
                        "We couldn't pick out the items on this receipt. Add them below. " +
                            "The text we scanned is at the bottom of the page to help.",
                        icon = Icons.Outlined.DocumentScanner,
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }
            if (tried && hasBadItems) {
                item {
                    Notice(
                        "Every item needs a name and a price above zero.",
                        icon = Icons.Outlined.WarningAmber,
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }

            item { SectionHeader("Items", Modifier.padding(horizontal = Spacing.md)) }
            item {
                ReceiptSurface(Modifier.padding(horizontal = Spacing.md).fillMaxWidth()) {
                    Column(Modifier.padding(vertical = Spacing.sm)) {
                        d.items.forEach { item ->
                            key(item.id) {
                                ItemEditor(
                                    item = item,
                                    showErrors = tried,
                                    onChange = { updated ->
                                        vm.repo.updateDraft { r -> r.copy(items = r.items.map { if (it.id == updated.id) updated else it }) }
                                    },
                                    onDelete = {
                                        val index = d.items.indexOf(item)
                                        vm.repo.updateDraft { r -> r.copy(items = r.items.filterNot { it.id == item.id }) }
                                        messenger.show("Removed \"${item.name.ifBlank { "item" }}\"", "Undo") {
                                            vm.repo.updateDraft { r ->
                                                r.copy(items = r.items.toMutableList().apply { add(index.coerceIn(0, size), item) })
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                vm.repo.updateDraft { it.copy(items = it.items + LineItem(UUID.randomUUID().toString(), "", Money.ZERO)) }
                            },
                            modifier = Modifier.padding(horizontal = Spacing.sm),
                        ) {
                            Icon(Icons.Outlined.Add, null)
                            Spacer(Modifier.width(Spacing.xs))
                            Text("Add an item")
                        }
                        DashedDivider()
                        ExtraRow("Tax", d.tax) { m -> vm.repo.updateDraft { it.copy(tax = m) } }
                        ExtraRow("Tip / service", d.tip) { m -> vm.repo.updateDraft { it.copy(tip = m) } }
                        DashedDivider()
                        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                            Text("TOTAL", style = ReceiptLine, modifier = Modifier.weight(1f))
                            Text(d.grandTotal.format(snap.currency), style = ReceiptLine.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                        }
                    }
                }
            }
            d.scannedText?.let { text -> item { ScannedTextPanel(text) } }
            item { Spacer(Modifier.height(Spacing.xl)) }
        }
    }
}

@Composable
private fun ItemEditor(item: LineItem, showErrors: Boolean, onChange: (LineItem) -> Unit, onDelete: () -> Unit) {
    // Keep the raw text so typing "4." isn't reformatted under the user's thumb.
    var priceText by remember(item.id) { mutableStateOf(if (item.price.isZero) "" else "%.2f".format(item.price.cents / 100.0)) }
    val priceInvalid = priceText.isNotEmpty() && Money.parse(priceText) == null

    Row(
        Modifier.fillMaxWidth().padding(start = Spacing.md, end = Spacing.xs, top = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = item.name,
            onValueChange = { onChange(item.copy(name = it)) },
            placeholder = { Text("Item") },
            textStyle = ReceiptLine,
            singleLine = true,
            isError = showErrors && item.name.isBlank(),
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.small,
        )
        if (item.quantity > 1) {
            Text("×${item.quantity}", style = ReceiptLine, modifier = Modifier.padding(horizontal = Spacing.xs))
        }
        Spacer(Modifier.width(Spacing.xs))
        OutlinedTextField(
            value = priceText,
            onValueChange = { t ->
                priceText = t
                Money.parse(t)?.let { onChange(item.copy(price = it)) }
            },
            placeholder = { Text("0.00") },
            textStyle = ReceiptLine.copy(textAlign = TextAlign.End),
            singleLine = true,
            isError = priceInvalid || (showErrors && item.price.cents <= 0),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.width(96.dp),
            shape = MaterialTheme.shapes.small,
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${item.name}")
        }
    }
}

@Composable
private fun ExtraRow(label: String, value: Money, onChange: (Money) -> Unit) {
    var text by remember { mutableStateOf(if (value.isZero) "" else "%.2f".format(value.cents / 100.0)) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = ReceiptLine, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = text,
            onValueChange = { t ->
                text = t
                if (t.isBlank()) onChange(Money.ZERO) else Money.parse(t)?.let(onChange)
            },
            placeholder = { Text("0.00") },
            textStyle = ReceiptLine.copy(textAlign = TextAlign.End),
            singleLine = true,
            isError = text.isNotBlank() && Money.parse(text) == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(96.dp),
            shape = MaterialTheme.shapes.small,
        )
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
fun DashedDivider() {
    Text(
        "- ".repeat(80),
        maxLines = 1,
        style = ReceiptLine,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
        softWrap = false,
    )
}

/** "Step 1 of 3" made visible, so the user knows how long the flow is. */
@Composable
fun StepIndicator(current: Int, total: Int = 3) {
    val labels = listOf("Check", "Assign", "Split")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        repeat(total) { i ->
            Column(Modifier.weight(1f)) {
                Spacer(
                    Modifier.fillMaxWidth().height(4.dp).background(
                        if (i < current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.shapes.extraSmall,
                    )
                )
                Spacer(Modifier.height(Spacing.xxs))
                Text(
                    "${i + 1}. ${labels.getOrElse(i) { "" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i < current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Collapsible view of the raw text the scanner read. Lets people (and you, while
 * building the parser) check a misread price against what was actually on the paper.
 */
@Composable
private fun ScannedTextPanel(text: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.md)
            .animateContentSize(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (open) "Hide scanned text" else "Show scanned text") { open = !open }
                .padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("What the scanner read", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                Icons.Outlined.ExpandMore, contentDescription = null,
                modifier = Modifier.rotate(rotation),
            )
        }
        if (open) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text,
                    style = ReceiptLine,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.md),
                )
            }
        }
    }
}
