package com.zaswix.dualfiles.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Seven non-neon theme systems including MP Pure Black (default).
 * Legacy v1.x persisted enum names are mapped in [fromPersisted].
 */
enum class MaterialPaletteStyle(
    val label: String,
    val isLight: Boolean,
    val forcesAmoledBlack: Boolean = false,
    val previewColor: Color = Color.Unspecified
) {
    MP_OLED_DARK("MP Pure Black", isLight = false, forcesAmoledBlack = true, previewColor = MpBlackTextPrimary),
    TONAL_SLATE_DARK("Tonal Slate Dark", isLight = false, previewColor = SlateAccentDark),
    FROSTED_OBSIDIAN("Frosted Obsidian", isLight = false, previewColor = ObsidianGlassAccent),
    DAYLIGHT_NEUMORPH("Daylight Neumorph", isLight = true, previewColor = DaylightNeuAccent),
    OBSIDIAN_NEUMORPH("Obsidian Neumorph", isLight = false, previewColor = ObsidianNeuAccent),
    WARM_ESPRESSO("Warm Espresso", isLight = false, previewColor = EspressoAccent),
    AMOLED_MONOLITH("AMOLED Monolith", isLight = false, forcesAmoledBlack = true, previewColor = AmoledMonoAccent);

    companion object {
        fun fromPersisted(raw: String?): MaterialPaletteStyle {
            if (raw.isNullOrBlank()) return MP_OLED_DARK
            return when (raw) {
                "FROSTED_AMOLED" -> AMOLED_MONOLITH
                "FROSTED_CHARCOAL" -> TONAL_SLATE_DARK
                "AMOLED_SLATE" -> FROSTED_OBSIDIAN
                else -> entries.firstOrNull { it.name == raw } ?: MP_OLED_DARK
            }
        }
    }
}

@Immutable
data class PillUiColors(
    val canvas: Color,
    val pane: Color,
    val pill: Color,
    val inset: Color,
    val menu: Color,
    val dockSurface: Color,
    val dockBtnBg: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val accent: Color,
    val onAccent: Color,
    val amberBg: Color,
    val amberFg: Color,
    val textMuted: Color,
    val isLightTheme: Boolean = false,
    val hasAmbientMesh: Boolean = false,
    val useNeuElevation: Boolean = false
)

private val SlateDarkPillColors = PillUiColors(
    canvas = SlateCanvasDark,
    pane = SlatePaneDark,
    pill = SlateCardDark,
    inset = SlateInsetDark,
    menu = SlateCardHoverDark,
    dockSurface = SlateDockSurfaceDark,
    dockBtnBg = SlateDockBtnDark,
    borderSubtle = SlateBorderSubtleDark,
    borderStrong = SlateBorderStrongDark,
    accent = SlateAccentDark,
    onAccent = SlateAccentInkDark,
    amberBg = SlateFolderBgDark,
    amberFg = SlateFolderInkDark,
    textMuted = SlateTextMutedDark
)

private val FrostedObsidianPillColors = PillUiColors(
    canvas = ObsidianGlassCanvas,
    pane = ObsidianGlassPane,
    pill = ObsidianGlassCard,
    inset = ObsidianGlassInset,
    menu = ObsidianGlassMenu,
    dockSurface = ObsidianGlassDock,
    dockBtnBg = ObsidianGlassDockBtn,
    borderSubtle = ObsidianGlassBorderSubtle,
    borderStrong = ObsidianGlassBorderStrong,
    accent = ObsidianGlassAccent,
    onAccent = ObsidianGlassAccentInk,
    amberBg = ObsidianGlassFolderBg,
    amberFg = ObsidianGlassFolderInk,
    textMuted = ObsidianGlassTextMuted,
    hasAmbientMesh = true
)

private val DaylightNeuPillColors = PillUiColors(
    canvas = DaylightNeuCanvas,
    pane = DaylightNeuPane,
    pill = DaylightNeuCard,
    inset = DaylightNeuInset,
    menu = DaylightNeuMenu,
    dockSurface = DaylightNeuDock,
    dockBtnBg = DaylightNeuDockBtn,
    borderSubtle = DaylightNeuBorderSubtle,
    borderStrong = DaylightNeuBorderStrong,
    accent = DaylightNeuAccent,
    onAccent = DaylightNeuAccentInk,
    amberBg = DaylightNeuFolderBg,
    amberFg = DaylightNeuFolderInk,
    textMuted = DaylightNeuTextMuted,
    isLightTheme = true,
    useNeuElevation = true
)

private val ObsidianNeuPillColors = PillUiColors(
    canvas = ObsidianNeuCanvas,
    pane = ObsidianNeuPane,
    pill = ObsidianNeuCard,
    inset = ObsidianNeuInset,
    menu = Color(0xFF1F242F),
    dockSurface = ObsidianNeuDock,
    dockBtnBg = ObsidianNeuDockBtn,
    borderSubtle = ObsidianNeuBorderSubtle,
    borderStrong = ObsidianNeuBorderStrong,
    accent = ObsidianNeuAccent,
    onAccent = ObsidianNeuAccentInk,
    amberBg = ObsidianNeuFolderBg,
    amberFg = ObsidianNeuFolderInk,
    textMuted = ObsidianNeuTextMuted,
    useNeuElevation = true
)

private val WarmEspressoPillColors = PillUiColors(
    canvas = EspressoCanvas,
    pane = EspressoPane,
    pill = EspressoCard,
    inset = EspressoInset,
    menu = Color(0xFF26211D),
    dockSurface = EspressoDock,
    dockBtnBg = EspressoDockBtn,
    borderSubtle = EspressoBorderSubtle,
    borderStrong = EspressoBorderStrong,
    accent = EspressoAccent,
    onAccent = EspressoAccentInk,
    amberBg = EspressoFolderBg,
    amberFg = EspressoFolderInk,
    textMuted = EspressoTextMuted
)

private val AmoledMonolithPillColors = PillUiColors(
    canvas = AmoledMonoCanvas,
    pane = AmoledMonoPane,
    pill = AmoledMonoCard,
    inset = AmoledMonoInset,
    menu = Color(0xFF161920),
    dockSurface = AmoledMonoDock,
    dockBtnBg = AmoledMonoDockBtn,
    borderSubtle = AmoledMonoBorderSubtle,
    borderStrong = AmoledMonoBorderStrong,
    accent = AmoledMonoAccent,
    onAccent = AmoledMonoAccentInk,
    amberBg = AmoledMonoFolderBg,
    amberFg = AmoledMonoFolderInk,
    textMuted = AmoledMonoTextMuted
)

private val MpOledDarkPillColors = PillUiColors(
    canvas = MpBlackCanvas,
    pane = MpBlackPane,
    pill = MpBlackCard,
    inset = MpBlackInset,
    menu = MpBlackCard,
    dockSurface = MpBlackBar,
    dockBtnBg = MpBlackDockBtn,
    borderSubtle = MpBlackBorderSubtle,
    borderStrong = MpBlackBorderStrong,
    accent = MpBlackAccent,
    onAccent = MpBlackAccentInk,
    amberBg = MpBlackFolderBg,
    amberFg = MpBlackFolderInk,
    textMuted = MpBlackTextMuted
)

val LocalPillUiColors = staticCompositionLocalOf { MpOledDarkPillColors }

private fun buildDarkScheme(
    canvas: Color,
    pane: Color,
    card: Color,
    menu: Color,
    inset: Color,
    borderSubtle: Color,
    borderStrong: Color,
    accent: Color,
    onAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    folderBg: Color,
    folderInk: Color
): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = onAccent,
    primaryContainer = accent.copy(alpha = 0.20f),
    onPrimaryContainer = textPrimary,
    secondary = textSecondary,
    onSecondary = onAccent,
    secondaryContainer = card,
    onSecondaryContainer = textPrimary,
    tertiary = folderInk,
    onTertiary = onAccent,
    tertiaryContainer = folderBg,
    onTertiaryContainer = folderInk,
    background = canvas,
    surface = canvas,
    onBackground = textPrimary,
    onSurface = textPrimary,
    surfaceVariant = card,
    onSurfaceVariant = textSecondary,
    outline = borderStrong,
    outlineVariant = borderSubtle,
    surfaceContainerLowest = canvas,
    surfaceContainerLow = pane,
    surfaceContainer = menu,
    surfaceContainerHigh = card,
    surfaceContainerHighest = inset,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val SlateDarkScheme = buildDarkScheme(
    canvas = SlateCanvasDark,
    pane = SlatePaneDark,
    card = SlateCardDark,
    menu = SlateCardHoverDark,
    inset = SlateInsetDark,
    borderSubtle = SlateBorderSubtleDark,
    borderStrong = SlateBorderStrongDark,
    accent = SlateAccentDark,
    onAccent = SlateAccentInkDark,
    textPrimary = SlateTextPrimaryDark,
    textSecondary = SlateTextSecondaryDark,
    folderBg = SlateFolderBgDark,
    folderInk = SlateFolderInkDark
)

private val FrostedObsidianScheme = buildDarkScheme(
    canvas = ObsidianGlassCanvas,
    pane = Color(0xFF13171F),
    card = Color(0xFF1B212C),
    menu = ObsidianGlassMenu,
    inset = Color(0xFF0D1016),
    borderSubtle = ObsidianGlassBorderSubtle,
    borderStrong = ObsidianGlassBorderStrong,
    accent = ObsidianGlassAccent,
    onAccent = ObsidianGlassAccentInk,
    textPrimary = ObsidianGlassTextPrimary,
    textSecondary = ObsidianGlassTextSecondary,
    folderBg = ObsidianGlassFolderBg,
    folderInk = ObsidianGlassFolderInk
)

private val DaylightNeuScheme = lightColorScheme(
    primary = DaylightNeuAccent,
    onPrimary = DaylightNeuAccentInk,
    primaryContainer = DaylightNeuAccent.copy(alpha = 0.16f),
    onPrimaryContainer = DaylightNeuTextPrimary,
    secondary = DaylightNeuTextSecondary,
    onSecondary = Color.White,
    secondaryContainer = DaylightNeuCard,
    onSecondaryContainer = DaylightNeuTextPrimary,
    tertiary = DaylightNeuFolderInk,
    onTertiary = Color.White,
    tertiaryContainer = DaylightNeuFolderBg,
    onTertiaryContainer = DaylightNeuTextPrimary,
    background = DaylightNeuCanvas,
    surface = DaylightNeuCanvas,
    onBackground = DaylightNeuTextPrimary,
    onSurface = DaylightNeuTextPrimary,
    surfaceVariant = DaylightNeuCard,
    onSurfaceVariant = DaylightNeuTextSecondary,
    outline = DaylightNeuBorderStrong,
    outlineVariant = DaylightNeuBorderSubtle,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = DaylightNeuPane,
    surfaceContainer = DaylightNeuMenu,
    surfaceContainerHigh = DaylightNeuCard,
    surfaceContainerHighest = DaylightNeuInset
)

private val ObsidianNeuScheme = buildDarkScheme(
    canvas = ObsidianNeuCanvas,
    pane = ObsidianNeuPane,
    card = ObsidianNeuCard,
    menu = Color(0xFF1F242F),
    inset = ObsidianNeuInset,
    borderSubtle = ObsidianNeuBorderSubtle,
    borderStrong = ObsidianNeuBorderStrong,
    accent = ObsidianNeuAccent,
    onAccent = ObsidianNeuAccentInk,
    textPrimary = ObsidianNeuTextPrimary,
    textSecondary = ObsidianNeuTextSecondary,
    folderBg = ObsidianNeuFolderBg,
    folderInk = ObsidianNeuFolderInk
)

private val WarmEspressoScheme = buildDarkScheme(
    canvas = EspressoCanvas,
    pane = EspressoPane,
    card = EspressoCard,
    menu = Color(0xFF26211D),
    inset = EspressoInset,
    borderSubtle = EspressoBorderSubtle,
    borderStrong = EspressoBorderStrong,
    accent = EspressoAccent,
    onAccent = EspressoAccentInk,
    textPrimary = EspressoTextPrimary,
    textSecondary = EspressoTextSecondary,
    folderBg = EspressoFolderBg,
    folderInk = EspressoFolderInk
)

private val AmoledMonolithScheme = buildDarkScheme(
    canvas = AmoledMonoCanvas,
    pane = AmoledMonoPane,
    card = AmoledMonoCard,
    menu = Color(0xFF161920),
    inset = AmoledMonoInset,
    borderSubtle = AmoledMonoBorderSubtle,
    borderStrong = AmoledMonoBorderStrong,
    accent = AmoledMonoAccent,
    onAccent = AmoledMonoAccentInk,
    textPrimary = AmoledMonoTextPrimary,
    textSecondary = AmoledMonoTextSecondary,
    folderBg = AmoledMonoFolderBg,
    folderInk = AmoledMonoFolderInk
)

private val MpOledDarkScheme = buildDarkScheme(
    canvas = MpBlackCanvas,
    pane = MpBlackPane,
    card = MpBlackCard,
    menu = MpBlackBar,
    inset = MpBlackInset,
    borderSubtle = MpBlackBorderSubtle,
    borderStrong = MpBlackBorderStrong,
    accent = MpBlackAccent,
    onAccent = MpBlackAccentInk,
    textPrimary = MpBlackTextPrimary,
    textSecondary = MpBlackTextSecondary,
    folderBg = MpBlackFolderBg,
    folderInk = MpBlackFolderInk
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun DualFilesTheme(
    darkTheme: Boolean = !paletteStyle.isLight,
    paletteStyle: MaterialPaletteStyle = MaterialPaletteStyle.MP_OLED_DARK,
    content: @Composable () -> Unit
) {
    val resolvedStyle = when {
        !darkTheme && !paletteStyle.isLight -> MaterialPaletteStyle.DAYLIGHT_NEUMORPH
        else -> paletteStyle
    }

    val (colorScheme, pillColors) = when (resolvedStyle) {
        MaterialPaletteStyle.MP_OLED_DARK -> MpOledDarkScheme to MpOledDarkPillColors
        MaterialPaletteStyle.TONAL_SLATE_DARK -> SlateDarkScheme to SlateDarkPillColors
        MaterialPaletteStyle.FROSTED_OBSIDIAN -> FrostedObsidianScheme to FrostedObsidianPillColors
        MaterialPaletteStyle.DAYLIGHT_NEUMORPH -> DaylightNeuScheme to DaylightNeuPillColors
        MaterialPaletteStyle.OBSIDIAN_NEUMORPH -> ObsidianNeuScheme to ObsidianNeuPillColors
        MaterialPaletteStyle.WARM_ESPRESSO -> WarmEspressoScheme to WarmEspressoPillColors
        MaterialPaletteStyle.AMOLED_MONOLITH -> AmoledMonolithScheme to AmoledMonolithPillColors
    }

    CompositionLocalProvider(LocalPillUiColors provides pillColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
