package com.fairly.app.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.ReceiptSurface
import com.fairly.app.ui.theme.FairlyTheme
import com.fairly.app.ui.theme.Spacing
import kotlinx.coroutines.launch

private data class Page(val icon: ImageVector, val title: String, val body: String)

private val pages = listOf(
    Page(
        Icons.Outlined.DocumentScanner,
        "Snap the receipt",
        "Point your camera at any receipt. Fairly reads every line so nobody has to type prices into a group chat.",
    ),
    Page(
        Icons.Outlined.Groups,
        "Tap who had what",
        "Assign items to people, share the starters, and let tax and tip split themselves fairly.",
    ),
    Page(
        Icons.Outlined.Handshake,
        "Settle in fewer payments",
        "Fairly works out the smallest number of transfers to square everyone up across all your bills.",
    ),
)

/**
 * Three short screens, always skippable (Nielsen #3, user control) and never shown again.
 * Each page names one job the app does, in plain words (Nielsen #2).
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = Spacing.lg),
    ) {
        Row(Modifier.fillMaxWidth().height(Spacing.touch), verticalAlignment = Alignment.CenterVertically) {
            Text("Fairly", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f))
            if (!last) TextButton(onClick = onFinish) { Text("Skip") }
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Illustration(page.icon)
                Spacer(Modifier.height(Spacing.xl))
                Text(page.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    page.body,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.md),
                )
            }
        }

        // Progress dots: where am I, how much is left (Nielsen #1).
        Row(
            Modifier.fillMaxWidth().padding(vertical = Spacing.lg)
                .semantics { contentDescription = "Page ${pager.currentPage + 1} of ${pages.size}" },
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(pages.size) { i ->
                val selected = i == pager.currentPage
                val w by animateDpAsState(if (selected) 24.dp else 8.dp, label = "dot")
                val c by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    label = "dotColor",
                )
                Box(Modifier.padding(horizontal = 4.dp).height(8.dp).width(w).clip(CircleShape).background(c))
            }
        }

        PrimaryButton(
            text = if (last) "Get started" else "Next",
            onClick = {
                if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
        )
        Spacer(Modifier.height(Spacing.lg))
    }
}

/** A little receipt with the page's icon "printed" on it: on-brand, no image assets needed. */
@Composable
private fun Illustration(icon: ImageVector) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(220.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
        )
        ReceiptSurface(Modifier.width(150.dp)) {
            Column(Modifier.padding(Spacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(Spacing.md))
                repeat(3) { i ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Box(
                            Modifier.height(6.dp).weight(1f).clip(CircleShape)
                                .background(
                                    if (i == 1) FairlyTheme.extra.highlighter
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                        Spacer(Modifier.width(Spacing.md))
                        Box(
                            Modifier.height(6.dp).width(24.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.sm))
            }
        }
    }
}
