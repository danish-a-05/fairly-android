package com.fairly.app.ui.activity

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.core.money.Money
import com.fairly.app.data.model.Category
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.Snapshot
import com.fairly.app.ui.components.EmptyState
import com.fairly.app.ui.components.NavIcon
import com.fairly.app.ui.components.ReceiptRow
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.components.icon
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.Spacing
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(nav: NavController, vm: ExpensesViewModel = hiltViewModel()) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }

    ScreenScaffold(title = "Activity", large = true, navIcon = NavIcon.None) { padding ->
        Column(Modifier.padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("History") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Insights") })
            }
            if (tab == 0) History(nav, snap) else Insights(snap)
        }
    }
}

// ------------------------------------------------------------------ History

@Composable
private fun History(nav: NavController, snap: Snapshot) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }

    val filtered = snap.receipts.filter { r ->
        (category == null || r.category == category) &&
            (query.isBlank() || r.merchant.contains(query, ignoreCase = true) ||
                r.items.any { it.name.contains(query, ignoreCase = true) })
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search shops or items") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            )
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
                Category.entries.forEach { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = if (category == c) null else c },
                        label = { Text(c.label) },
                        leadingIcon = { Icon(c.icon, null) },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.sm))
        }
        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    Icons.Outlined.SearchOff, "No matching receipts",
                    "Try a different word or clear the filters.",
                    actionLabel = "Clear filters", onAction = { query = ""; category = null },
                )
            }
        }
        // Grouped by month, like a bank statement.
        filtered.groupBy { YearMonth.from(it.date) }.forEach { (month, receipts) ->
            item(key = "h-$month") {
                SectionHeader(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    Modifier.padding(horizontal = Spacing.md),
                )
            }
            items(receipts, key = { it.id }) { r -> ReceiptRow(r, snap) { nav.navigate(Routes.receipt(r.id)) } }
        }
        item { Spacer(Modifier.height(Spacing.xl)) }
    }
}

// ------------------------------------------------------------------ Insights

@Composable
private fun Insights(snap: Snapshot) {
    val now = YearMonth.now()
    val months = (5 downTo 0).map { now.minusMonths(it.toLong()) }

    /** Your share of each receipt, not the whole bill — what *you* actually spent. */
    fun yourShare(r: com.fairly.app.data.model.Receipt): Long {
        val people = r.groupId?.let { id -> snap.groups.firstOrNull { it.id == id }?.memberIds } ?: listOf(snap.youId)
        return com.fairly.app.core.split.SplitCalculator.shares(r, people)[snap.youId]?.cents ?: 0L
    }
    val byMonth = remember(snap) {
        months.associateWith { m -> snap.receipts.filter { YearMonth.from(it.date) == m }.sumOf { yourShare(it) } }
    }
    val thisMonth = remember(snap) {
        snap.receipts.filter { YearMonth.from(it.date) == now }
            .groupBy { it.category }
            .mapValues { (_, rs) -> rs.sumOf { yourShare(it) } }
            .toList().sortedByDescending { it.second }
    }
    val monthTotal = thisMonth.sumOf { it.second }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md)) {
        SectionHeader("Your spending this month")
        Text(Money(monthTotal).format(snap.currency), style = MaterialTheme.typography.displaySmall)
        Text(
            "Your share only, across ${snap.receipts.count { YearMonth.from(it.date) == now }} receipts",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionHeader("Last 6 months")
        BarChart(months.map { it.format(DateTimeFormatter.ofPattern("MMM")) to (byMonth[it] ?: 0L) }, snap.currency)

        SectionHeader("By category")
        if (thisMonth.isEmpty()) {
            Text("No spending yet this month.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        thisMonth.forEach { (cat, cents) ->
            val fraction = if (monthTotal == 0L) 0f else cents.toFloat() / monthTotal
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Icon(cat.icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(cat.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(Money(cents).format(snap.currency), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(Spacing.xs))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        drawStopIndicator = {},
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

@Composable
private fun BarChart(data: List<Pair<String, Long>>, currency: String) {
    val max = (data.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val bar = MaterialTheme.colorScheme.primary
    val barSoft = MaterialTheme.colorScheme.primaryContainer
    val grow by animateFloatAsState(1f, label = "bars")
    val description = data.joinToString { "${it.first}: ${Money(it.second).format(currency)}" }

    Column(Modifier.semantics { contentDescription = "Monthly spending. $description" }) {
        Box(Modifier.fillMaxWidth().height(140.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val slot = size.width / data.size
                val w = slot * 0.56f
                data.forEachIndexed { i, (_, v) ->
                    val h = size.height * (v.toFloat() / max) * grow
                    val x = slot * i + (slot - w) / 2
                    drawRoundRect(
                        color = if (i == data.lastIndex) bar else barSoft,
                        topLeft = Offset(x, size.height - h),
                        size = Size(w, h.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(8.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        Row(Modifier.fillMaxWidth()) {
            data.forEach { (label, _) ->
                Text(
                    label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}
