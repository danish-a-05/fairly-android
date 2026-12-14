package com.fairly.app.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.navigation.NavController
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.theme.Spacing

private val faqs = listOf(
    "How does scanning work?" to
        "Fairly finds the receipt's edges, reads the text and pairs each item with its price. " +
        "Always give the result a quick check: if the items don't add up to the printed total, Fairly highlights it.",
    "What if an item is shared?" to
        "Tap every person who shared it. The price is split equally between them, to the cent.",
    "What does \"split tax and tip by what they had\" mean?" to
        "People who ordered more pay a bigger part of the tax and tip. Choose \"Equally\" to split them evenly instead.",
    "Why are there fewer payments than receipts?" to
        "Fairly nets everything out. If Aoife owes you €10 and you owe Cian €10, Aoife can just pay Cian.",
    "Where do rounding cents go?" to
        "Leftover cents are handed out one at a time to whoever was closest to the next cent, so the shares always add up exactly to the bill.",
    "Can I undo a mistake?" to
        "Yes. Deleting an item or a receipt shows an Undo button for a few seconds, and you can edit any line before saving.",
    "Is my data safe?" to
        "Passwords are never stored in plain text, the app blocks screenshots on sign-in screens, and you can turn on a fingerprint lock in Settings.",
)

/** Nielsen #10: help is searchable by question, short, and focused on tasks. */
@Composable
fun HelpScreen(nav: NavController) {
    ScreenScaffold(title = "Help & FAQ", onNav = { nav.popBackStack() }) { padding ->
        LazyColumn(contentPadding = padding) {
            item {
                Text(
                    "Quick answers to the things people ask most.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                )
            }
            items(faqs, key = { it.first }) { (q, a) -> FaqItem(q, a) }
        }
    }
}

@Composable
private fun FaqItem(question: String, answer: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = if (open) "Collapse" else "Expand") { open = !open }
            .animateContentSize()
            .padding(horizontal = Spacing.md, vertical = Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(question, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.ExpandMore, null, Modifier.rotate(rotation))
        }
        if (open) {
            Spacer(Modifier.height(Spacing.sm))
            Text(answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun PrivacyScreen(nav: NavController) {
    ScreenScaffold(title = "Privacy", onNav = { nav.popBackStack() }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md)) {
            Text(
                "The short version: Fairly keeps only what it needs to split bills, and never sells your data.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Block(
                "What we store",
                "Your name and email (for your account), the receipts you save, and the names of people in your groups.",
            )
            Block(
                "Receipt photos",
                "Receipts are read on your phone. Photos are not uploaded and are discarded once the text has been read.",
            )
            Block(
                "Passwords",
                "Cloud accounts use Firebase Authentication, which stores only a salted hash of your password. " +
                    "In demo mode, a salted PBKDF2 hash is stored on this phone. Nobody, including us, can read your password.",
            )
            Block(
                "Backups",
                "Fairly opts out of Android cloud backup so your financial data isn't copied anywhere you didn't choose.",
            )
            Block(
                "Deleting your data",
                "Settings → Delete account removes your account and everything linked to it.",
            )
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun Block(title: String, body: String) {
    SectionHeader(title)
    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
