package com.zaswix.dualfiles.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Enum constant names preserved for DataStore compatibility.
enum class MaterialPaletteStyle(val label: String, val forcesAmoledBlack: Boolean) {
    FROSTED_AMOLED("Pill Dark (Deep)", true),
    FROSTED_CHARCOAL("Pill Slate", false),
    AMOLED_SLATE("Pill Dynamic (Wallpaper)", true)
}

@Immutable
data class PillUiColors(
    val canvas: Color,
    val pane: Color,
    val pill: Color,
    val menu: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val accent: Color,
    val onAccent: Color,
    val amberBg: Color,
    val amberFg: Color
)

private val DefaultDarkPillColors = PillUiColors(
    canvas = PillCanvasDark,
    pane = PillPaneDark,
    pill = PillSurfaceDark,
    menu = PillMenuDark,
    borderSubtle = PillBorderSubtleDark,
    borderStrong = PillBorderStrongDark,
    accent = PillAccentDark,
    onAccent = PillOnAccentDark,
    amberBg = PillAmberBgDark,
    amberFg = PillAmberFgDark
)

private val AmoledDarkPillColors = PillUiColors(
    canvas = PillCanvasAmoled,
    pane = PillPaneAmoled,
    pill = PillSurfaceAmoled,
    menu = PillMenuAmoled,
    borderSubtle = PillBorderSubtleAmoled,
    borderStrong = PillBorderStrongAmoled,
    accent = PillAccentDark,
    onAccent = PillOnAccentDark,
    amberBg = PillAmberBgDark,
    amberFg = PillAmberFgDark
)

private val LightPillColors = PillUiColors(
    canvas = PillCanvasLight,
    pane = PillPaneLight,
    pill = PillSurfaceLight,
    menu = PillMenuLight,
    borderSubtle = PillBorderSubtleLight,
    borderStrong = PillBorderStrongLight,
    accent = PillAccentLight,
    onAccent = PillOnAccentLight,
    amberBg = PillAmberBgLight,
    amberFg = PillAmberFgLight
)

val LocalPillUiColors = staticCompositionLocalOf { DefaultDarkPillColors }

private val PillDarkBase = darkColorScheme(
    primary = PillAccentDark,
    onPrimary = PillOnAccentDark,
    primaryContainer = PillPrimaryContainerDark,
    onPrimaryContainer = PillOnPrimaryContainerDark,
    secondary = Color(0xFFB7C2E4),
    onSecondary = Color(0xFF1F2A44),
    secondaryContainer = Color(0xFF283044),
    onSecondaryContainer = Color(0xFFDCE3FA),
    tertiary = PillAmberFgDark,
    onTertiary = Color(0xFF2C1E05),
    tertiaryContainer = PillAmberBgDark,
    onTertiaryContainer = Color(0xFFFFE1A8),
    background = PillCanvasDark,
    surface = PillCanvasDark,
    onBackground = PillTextMainDark,
    onSurface = PillTextMainDark,
    surfaceVariant = PillSurfaceDark,
    onSurfaceVariant = PillTextMutedDark,
    outline = PillBorderStrongDark,
    outlineVariant = PillBorderSubtleDark,
    surfaceContainerLowest = PillCanvasDark,
    surfaceContainerLow = PillPaneDark,
    surfaceContainer = PillMenuDark,
    surfaceContainerHigh = PillSurfaceDark,
    surfaceContainerHighest = Color(0xFF2A303E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val PillAmoledScheme = PillDarkBase.copy(
    background = PillCanvasAmoled,
    surface = PillCanvasAmoled,
    surfaceVariant = PillSurfaceAmoled,
    outline = PillBorderStrongAmoled,
    outlineVariant = PillBorderSubtleAmoled,
    surfaceContainerLowest = PillCanvasAmoled,
    surfaceContainerLow = PillPaneAmoled,
    surfaceContainer = PillMenuAmoled,
    surfaceContainerHigh = PillSurfaceAmoled,
    surfaceContainerHighest = Color(0xFF242937)
)

private val PillLightScheme = lightColorScheme(
    primary = PillAccentLight,
    onPrimary = PillOnAccentLight,
    primaryContainer = PillPrimaryContainerLight,
    onPrimaryContainer = PillOnPrimaryContainerLight,
    secondary = Color(0xFF525E7C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E9F7),
    onSecondaryContainer = Color(0xFF161E34),
    tertiary = PillAmberFgLight,
    onTertiary = Color.White,
    tertiaryContainer = PillAmberBgLight,
    onTertiaryContainer = Color(0xFF422A00),
    background = PillCanvasLight,
    surface = PillCanvasLight,
    onBackground = PillTextMainLight,
    onSurface = PillTextMainLight,
    surfaceVariant = PillSurfaceLight,
    onSurfaceVariant = PillTextMutedLight,
    outline = PillBorderStrongLight,
    outlineVariant = PillBorderSubtleLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PillCanvasLight,
    surfaceContainer = PillSurfaceLight,
    surfaceContainerHigh = Color(0xFFE2E7F2),
    surfaceContainerHighest = Color(0xFFD9E0EE)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun DualFilesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    paletteStyle: MaterialPaletteStyle = MaterialPaletteStyle.FROSTED_AMOLED,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val canUseDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = if (!darkTheme) {
        if (canUseDynamic && paletteStyle == MaterialPaletteStyle.AMOLED_SLATE) {
            dynamicLightColorScheme(context).copy(
                background = PillCanvasLight,
                surface = PillCanvasLight,
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = PillCanvasLight,
                surfaceContainer = PillSurfaceLight,
                outline = PillBorderStrongLight,
                outlineVariant = PillBorderSubtleLight
            )
        } else {
            PillLightScheme
        }
    } else {
        when (paletteStyle) {
            MaterialPaletteStyle.FROSTED_AMOLED -> PillDarkBase
            MaterialPaletteStyle.FROSTED_CHARCOAL -> PillDarkBase
            MaterialPaletteStyle.AMOLED_SLATE ->
                if (canUseDynamic) {
                    dynamicDarkColorScheme(context).copy(
                        background = PillCanvasAmoled,
                        surface = PillCanvasAmoled,
                        surfaceVariant = PillSurfaceAmoled,
                        surfaceContainerLowest = PillCanvasAmoled,
                        surfaceContainerLow = PillPaneAmoled,
                        surfaceContainer = PillMenuAmoled,
                        surfaceContainerHigh = PillSurfaceAmoled,
                        surfaceContainerHighest = Color(0xFF242937),
                        outline = PillBorderStrongAmoled,
                        outlineVariant = PillBorderSubtleAmoled
                    )
                } else {
                    PillAmoledScheme
                }
        }
    }

    val pillColors = if (!darkTheme) {
        LightPillColors.copy(
            accent = colorScheme.primary,
            onAccent = colorScheme.onPrimary
        )
    } else if (paletteStyle == MaterialPaletteStyle.AMOLED_SLATE) {
        AmoledDarkPillColors.copy(
            accent = colorScheme.primary,
            onAccent = colorScheme.onPrimary
        )
    } else {
        DefaultDarkPillColors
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
