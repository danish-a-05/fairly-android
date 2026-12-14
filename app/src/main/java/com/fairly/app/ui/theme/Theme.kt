package com.fairly.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fairly.app.data.settings.ThemeMode

/*
 * DESIGN TOKENS
 * -------------
 * Concept: "the receipt, made calm". Warm paper backgrounds, near-black ink text,
 * one confident evergreen for actions, and a matched pair of colours for money:
 * green = owed to you, terracotta = you owe. Money colours are never the only
 * signal (every amount also says "you owe" / "owes you") so the app works for
 * colour-blind users. See DESIGN.md for the full rationale.
 */

// Light palette
private val Paper = Color(0xFFFAF6EE)
private val ReceiptWhite = Color(0xFFFFFDF8)
private val Ink = Color(0xFF1C1B19)
private val InkMuted = Color(0xFF5F5B53)
private val Evergreen = Color(0xFF1F6F5C)
private val EvergreenSoft = Color(0xFFD3EBE2)
private val EvergreenDeep = Color(0xFF0B3D31)
private val Terracotta = Color(0xFFB5482F)
private val TerracottaSoft = Color(0xFFF8DED5)
private val Sand = Color(0xFFF0EADF)
private val Line = Color(0xFFDCD3C4)
private val LineSoft = Color(0xFFEAE3D6)
private val OwedGreen = Color(0xFF1E7A4C)
private val Highlighter = Color(0xFFF6E7A6)

// Dark palette ("receipt under a desk lamp")
private val Night = Color(0xFF151513)
private val NightSurface = Color(0xFF1F1E1B)
private val NightRaised = Color(0xFF292824)
private val InkLight = Color(0xFFEDE8DE)
private val InkLightMuted = Color(0xFFADA79B)
private val Mint = Color(0xFF86D5BC)
private val MintDeep = Color(0xFF0F4F40)
private val Peach = Color(0xFFF2A48E)
private val PeachDeep = Color(0xFF5C2214)
private val NightLine = Color(0xFF3A3833)
private val OwedMint = Color(0xFF8FD9AE)
private val HighlighterNight = Color(0xFF5A5126)

private val LightColors = lightColorScheme(
    primary = Evergreen,
    onPrimary = Color.White,
    primaryContainer = EvergreenSoft,
    onPrimaryContainer = EvergreenDeep,
    secondary = InkMuted,
    onSecondary = Color.White,
    secondaryContainer = Sand,
    onSecondaryContainer = Ink,
    tertiary = Terracotta,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaSoft,
    onTertiaryContainer = Color(0xFF4A1609),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Sand,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ReceiptWhite,
    surfaceContainerLow = ReceiptWhite,
    surfaceContainer = Color(0xFFF5F0E6),
    surfaceContainerHigh = Sand,
    surfaceContainerHighest = Color(0xFFE9E2D5),
    outline = Line,
    outlineVariant = LineSoft,
    error = Color(0xFFB3261E),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF00382B),
    primaryContainer = MintDeep,
    onPrimaryContainer = Color(0xFFC6F1E2),
    secondary = InkLightMuted,
    onSecondary = Night,
    secondaryContainer = NightRaised,
    onSecondaryContainer = InkLight,
    tertiary = Peach,
    onTertiary = PeachDeep,
    tertiaryContainer = PeachDeep,
    onTertiaryContainer = Color(0xFFFFDBD1),
    background = Night,
    onBackground = InkLight,
    surface = Night,
    onSurface = InkLight,
    surfaceVariant = NightRaised,
    onSurfaceVariant = InkLightMuted,
    surfaceContainerLowest = NightSurface,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightRaised,
    surfaceContainerHighest = Color(0xFF33322D),
    outline = NightLine,
    outlineVariant = Color(0xFF2E2D29),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
)

/** Colours Material doesn't have names for. */
@Immutable
data class FairlyExtraColors(
    val owed: Color,
    val owe: Color,
    val receipt: Color,
    val highlighter: Color,
)

private val LightExtras = FairlyExtraColors(OwedGreen, Terracotta, ReceiptWhite, Highlighter)
private val DarkExtras = FairlyExtraColors(OwedMint, Peach, NightSurface, HighlighterNight)

val LocalFairlyColors = staticCompositionLocalOf { LightExtras }

/** 4-point spacing scale. Every gap in the app is one of these. */
object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    /** Minimum touch target (Material + WCAG 2.5.8). */
    val touch = 48.dp
}

/** Tabular figures make columns of prices line up like a printed receipt. */
private const val TABULAR = "tnum"

private val base = Typography()
val FairlyTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.copy(lineHeight = 20.sp),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp),
)

/** Monospace line items: the one place the app openly looks like a till receipt. */
val ReceiptLine = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    fontFeatureSettings = TABULAR,
)

val FairlyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FairlyTheme(
    themeMode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    CompositionLocalProvider(LocalFairlyColors provides if (dark) DarkExtras else LightExtras) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = FairlyTypography,
            shapes = FairlyShapes,
            content = content,
        )
    }
}

object FairlyTheme {
    val extra: FairlyExtraColors
        @Composable get() = LocalFairlyColors.current
}
