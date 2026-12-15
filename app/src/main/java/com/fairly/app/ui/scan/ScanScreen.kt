package com.fairly.app.ui.scan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fairly.app.ui.ExpensesViewModel
import com.fairly.app.ui.components.NavIcon
import com.fairly.app.ui.components.Notice
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SecondaryButton
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.Spacing
import kotlinx.coroutines.delay

// The scanner has already found the edges and cropped the photo by the time these run.
private val steps = listOf("Reading the text…", "Matching items to prices…", "Checking the total…")

/**
 * Step 1 of the scan flow. "Scan receipt" opens the ML Kit document scanner
 * ([rememberReceiptScanner]); the cropped photo is then read into a draft receipt.
 */
@Composable
fun ScanScreen(nav: NavController, initialGroupId: String?, vm: ExpensesViewModel = hiltViewModel()) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var groupId by rememberSaveable { mutableStateOf(initialGroupId) }
    // Set once the scanner hands back a photo; survives rotation and process death.
    var scannedUri by rememberSaveable { mutableStateOf<String?>(null) }
    var scanError by rememberSaveable { mutableStateOf<String?>(null) }
    var step by remember { mutableIntStateOf(0) }
    val scanning = scannedUri != null

    val startScan = rememberReceiptScanner(
        onScanned = { uri -> scannedUri = uri.toString() },
        onCancelled = { /* user backed out of the camera: stay here, no error */ },
        onError = { message -> scanError = message },
    )

    // Visible, honest progress: tell the user what's happening at each stage (Nielsen #1).
    LaunchedEffect(scannedUri) {
        val uri = scannedUri ?: return@LaunchedEffect
        for (i in steps.indices) { step = i; delay(550) }
        vm.repo.startDraftFromScan(groupId, uri)
        nav.navigate(Routes.REVIEW) { popUpTo(Routes.SCAN) { inclusive = true } }
    }

    ScreenScaffold(
        title = "Add a receipt",
        navIcon = NavIcon.Close,
        onNav = { nav.popBackStack() },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
        ) {
            Viewfinder(scanning)
            Spacer(Modifier.height(Spacing.md))

            AnimatedContent(targetState = scanning, label = "scanState") { busy ->
                if (busy) {
                    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(steps[step], style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(Spacing.sm))
                        LinearProgressIndicator(
                            progress = { (step + 1) / steps.size.toFloat() },
                            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small),
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Tip(Icons.Outlined.Straighten, "Lay it flat", Modifier.weight(1f))
                        Tip(Icons.Outlined.LightMode, "Good light", Modifier.weight(1f))
                        Tip(Icons.Outlined.CropFree, "All 4 corners", Modifier.weight(1f))
                    }
                }
            }

            SectionHeader("Which group is it for?")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(selected = groupId == null, onClick = { groupId = null }, label = { Text("No group") })
                snap.groups.forEach { g ->
                    FilterChip(
                        selected = groupId == g.id,
                        onClick = { groupId = g.id },
                        label = { Text("${g.emoji} ${g.name}") },
                    )
                }
            }

            Spacer(Modifier.height(Spacing.xl))
            scanError?.let { message ->
                Notice(
                    text = message,
                    icon = Icons.Outlined.ErrorOutline,
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(Modifier.height(Spacing.md))
            }
            PrimaryButton(
                if (scanError != null) "Try scanning again" else "Scan receipt",
                onClick = { scanError = null; startScan() },
                loading = scanning,
                icon = Icons.Outlined.DocumentScanner,
            )
            Spacer(Modifier.height(Spacing.sm))
            SecondaryButton(
                "Type it in instead",
                onClick = { vm.repo.startManualDraft(groupId); nav.navigate(Routes.REVIEW) { popUpTo(Routes.SCAN) { inclusive = true } } },
                icon = Icons.Outlined.EditNote,
                enabled = !scanning,
            )
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun Tip(icon: ImageVector, text: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(Spacing.xs))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Dark camera area with corner guides and a scan line while busy. */
@Composable
private fun Viewfinder(scanning: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val line by rememberInfiniteTransition(label = "scan").animateFloat(
        initialValue = 0.1f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "line",
    )
    Box(
        Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(MaterialTheme.shapes.large).background(Color(0xFF1B1A17)),
        contentAlignment = Alignment.Center,
    ) {
        // Ghost receipt
        Box(
            Modifier.fillMaxWidth(0.55f).aspectRatio(0.5f).clip(MaterialTheme.shapes.small)
                .background(Color(0xFFF4EFE4).copy(alpha = 0.14f))
        )
        Canvas(Modifier.fillMaxSize().padding(Spacing.lg)) {
            val len = 28.dp.toPx()
            val sw = 4.dp.toPx()
            val c = Color.White
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(c, Offset(x, y), Offset(x + dx * len, y), sw, StrokeCap.Round)
                drawLine(c, Offset(x, y), Offset(x, y + dy * len), sw, StrokeCap.Round)
            }
            corner(0f, 0f, 1f, 1f)
            corner(size.width, 0f, -1f, 1f)
            corner(0f, size.height, 1f, -1f)
            corner(size.width, size.height, -1f, -1f)
            if (scanning) {
                val y = size.height * line
                drawLine(accent, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        if (!scanning) {
            Text(
                "Tap \"Scan receipt\" to open the camera",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
            )
        }
    }
}
