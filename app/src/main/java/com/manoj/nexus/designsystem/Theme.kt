package com.manoj.nexus.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.manoj.nexus.R
import com.manoj.nexus.designsystem.NexusPalette as P

/** The five product modes from the AI Nexus concept. Each tints the brand accent. */
enum class NexusMode(val label: String, val description: String) {
    Explore("Explore", "Search and discovery"),
    Work("Work", "Research, automation and productivity"),
    Personal("Personal", "Your memory and assistance"),
    Learn("Learn", "Interactive learning"),
    Creative("Creative", "Ideas, design and content"),
}

/** Mood presets (feature 13). They change density, accent and what the home page shows. */
enum class Mood(val label: String) { Default("Default"), Focus("Focus"), Relax("Relax"), Creative("Creative"), Learning("Learning"), Professional("Professional") }

enum class ThemeChoice(val label: String) { System("Follow system"), Light("Light"), Dark("Dark") }

private val LightScheme = lightColorScheme(
    primary = P.Indigo, onPrimary = Color.White,
    primaryContainer = P.IndigoSoft, onPrimaryContainer = P.Ink,
    secondary = P.InkQuiet, onSecondary = Color.White,
    secondaryContainer = P.IndigoSoft, onSecondaryContainer = P.Ink,
    tertiary = P.AmberInk, onTertiary = Color.White,
    tertiaryContainer = P.AmberSoft, onTertiaryContainer = P.Ink,
    error = P.Red40, onError = Color.White,
    errorContainer = P.Red90, onErrorContainer = P.Red10,
    background = P.Ground, onBackground = P.Ink,
    surface = P.Ground, onSurface = P.Ink,
    surfaceVariant = Color(0xFFDFE1F0), onSurfaceVariant = P.InkQuiet,
    outline = P.Outline, outlineVariant = P.Divider,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF7F8FD),
    surfaceContainerHighest = Color(0xFFDFE1F0),
)

private val DarkScheme = darkColorScheme(
    primary = P.IndigoLight, onPrimary = P.Ink,
    primaryContainer = P.IndigoSoftDark, onPrimaryContainer = P.Moon,
    secondary = P.MoonQuiet, onSecondary = P.Ink,
    secondaryContainer = P.IndigoSoftDark, onSecondaryContainer = P.Moon,
    tertiary = P.Amber, onTertiary = P.Ink,
    tertiaryContainer = P.AmberSoftDark, onTertiaryContainer = P.Moon,
    error = P.Red80, onError = P.Red20,
    errorContainer = P.Red30, onErrorContainer = P.Red90,
    background = P.Night, onBackground = P.Moon,
    surface = P.Night, onSurface = P.Moon,
    surfaceVariant = P.IndigoSoftDark, onSurfaceVariant = P.MoonQuiet,
    outline = P.NightOutline, outlineVariant = P.NightDivider,
    surfaceContainerLowest = Color(0xFF0C0A1C),
    surfaceContainerLow = P.NightSurface,
    surfaceContainer = P.NightSurface,
    surfaceContainerHigh = Color(0xFF29254C),
    surfaceContainerHighest = Color(0xFF332F5C),
)

/** High-contrast variants push secondary text and outlines to AAA levels. */
private fun ColorScheme.highContrast(dark: Boolean): ColorScheme = if (dark) copy(
    primary = P.IndigoSoft, onPrimary = Color.Black,
    onSurfaceVariant = Color.White, outline = Color.White, outlineVariant = Color.White,
    surface = Color.Black, background = Color.Black, onSurface = Color.White, onBackground = Color.White,
    surfaceContainerLow = Color.Black, surfaceContainer = Color.Black, surfaceContainerHigh = Color.Black,
) else copy(
    primary = P.IndigoDeep, onPrimary = Color.White,
    onSurfaceVariant = Color.Black, outline = Color.Black, outlineVariant = Color.Black,
    surface = Color.White, background = Color.White, onSurface = Color.Black, onBackground = Color.Black,
    surfaceContainerLow = Color.White, surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
)

/** Mode accent: a light touch on the tertiary role. Nexus itself is amber in every mode. */
private fun ColorScheme.withMode(mode: NexusMode, dark: Boolean): ColorScheme = when (mode) {
    NexusMode.Explore, NexusMode.Personal, NexusMode.Creative -> this
    NexusMode.Work -> copy(tertiary = if (dark) P.MoonQuiet else P.InkQuiet, onTertiary = if (dark) P.Ink else Color.White)
    NexusMode.Learn -> copy(
        tertiary = if (dark) P.SuccessDark else P.SuccessLight,
        onTertiary = if (dark) Color(0xFF00390F) else Color.White,
    )
}

/**
 * Atkinson Hyperlegible Next, made by the Braille Institute for people with low vision: letters that are
 * easy to mix up (I, l, 1, O, 0) look different. Characters it lacks, such as Tamil or Hindi, come from the
 * phone's own fonts. Licence: docs/licenses/AtkinsonHyperlegibleNext-OFL.txt.
 */
val Hyperlegible = FontFamily(
    Font(R.font.hyperlegible_regular, FontWeight.Normal),
    Font(R.font.hyperlegible_semibold, FontWeight.SemiBold),
    Font(R.font.hyperlegible_bold, FontWeight.Bold),
)

/** Type scale. Every size is in sp so it follows the system font size. */
fun nexusTypography(readingFamily: FontFamily = Hyperlegible): Typography {
    val base = Typography()
    val ui = Hyperlegible
    return base.copy(
        displaySmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 44.sp),
        headlineMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
        headlineSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
        titleSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = readingFamily, fontSize = 16.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontFamily = readingFamily, fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontFamily = ui, fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
        labelSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    )
}

@Composable
fun NexusTheme(
    dark: Boolean,
    highContrast: Boolean = false,
    reducedMotion: Boolean = false,
    mode: NexusMode = NexusMode.Explore,
    dynamicScheme: ColorScheme? = null,
    glass: Boolean = true,
    aiActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    var scheme = dynamicScheme ?: if (dark) DarkScheme else LightScheme
    if (dynamicScheme == null) scheme = scheme.withMode(mode, dark)
    if (highContrast) scheme = scheme.highContrast(dark)
    val radii = Radii()
    val extras = NexusExtraColors(
        success = if (dark) P.SuccessDark else P.SuccessLight,
        warning = if (dark) P.WarningDark else P.WarningLight,
        aiAccent = P.Amber,
        onAiAccent = P.Ink,
        aiText = if (dark) P.Amber else P.AmberInk,
    )
    CompositionLocalProvider(
        LocalSpacing provides Spacing(),
        LocalSizes provides Sizes(),
        LocalRadii provides radii,
        LocalMotion provides Motion(reduced = reducedMotion),
        LocalExtraColors provides extras,
        LocalGlass provides (glass && !highContrast),
        LocalAiActive provides aiActive,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = nexusTypography(),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(radii.xs),
                small = RoundedCornerShape(radii.sm),
                medium = RoundedCornerShape(radii.md),
                large = RoundedCornerShape(radii.lg),
                extraLarge = RoundedCornerShape(radii.xl),
            ),
            content = content,
        )
    }
}

/** Short accessors so screens read `Nexus.spacing.lg`. */
object Nexus {
    val spacing: Spacing @Composable get() = LocalSpacing.current
    val sizes: Sizes @Composable get() = LocalSizes.current
    val radii: Radii @Composable get() = LocalRadii.current
    val motion: Motion @Composable get() = LocalMotion.current
    val extra: NexusExtraColors @Composable get() = LocalExtraColors.current
}
