package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.preferences.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = JadePrimaryLight,
    onPrimary = JadeOnPrimaryLight,
    primaryContainer = JadeContainerLight,
    onPrimaryContainer = JadeOnContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = TealOnSecondaryLight,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = TealOnContainerLight,
    tertiary = TerracottaTertiaryLight,
    onTertiary = TerracottaOnTertiaryLight,
    tertiaryContainer = TerracottaContainerLight,
    onTertiaryContainer = TerracottaOnContainerLight,
    background = AlabasterBgLight,
    onBackground = CharcoalInkLight,
    surface = LinenSurfaceLight,
    onSurface = CharcoalInkLight,
    surfaceVariant = WarmSandVariantLight,
    onSurfaceVariant = StoneMutedLight,
    outline = MistOutlineLight,
    outlineVariant = MistOutlineSubtleLight
)

private val DarkColorScheme = darkColorScheme(
    primary = CeladonPrimaryDark,
    onPrimary = CeladonOnPrimaryDark,
    primaryContainer = CeladonContainerDark,
    onPrimaryContainer = CeladonOnContainerDark,
    secondary = MistTealSecondaryDark,
    onSecondary = MistTealOnSecondaryDark,
    secondaryContainer = MistTealContainerDark,
    onSecondaryContainer = MistTealOnContainerDark,
    tertiary = TerracottaTertiaryDark,
    onTertiary = TerracottaOnTertiaryDark,
    tertiaryContainer = TerracottaContainerDark,
    onTertiaryContainer = TerracottaOnContainerDark,
    background = ObsidianBgDark,
    onBackground = SoftCreamInkDark,
    surface = DarkSlateSurfaceDark,
    onSurface = SoftCreamInkDark,
    surfaceVariant = CharcoalSageVariantDark,
    onSurfaceVariant = PebbleMutedDark,
    outline = MossOutlineDark,
    outlineVariant = MossOutlineSubtleDark
)

val ZenShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

data class ZenSemanticColors(
    val safeGreen: Color,
    val safeGreenBg: Color,
    val cautionAmber: Color,
    val cautionAmberBg: Color,
    val isDark: Boolean
)

val LocalZenColors = staticCompositionLocalOf {
    ZenSemanticColors(
        safeGreen = SafeEmeraldLight,
        safeGreenBg = SafeEmeraldBgLight,
        cautionAmber = AmberGoldLight,
        cautionAmberBg = AmberGoldBgLight,
        isDark = false
    )
}

@Composable
fun ZenLockTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        ZenSemanticColors(
            safeGreen = SafeEmeraldDark,
            safeGreenBg = SafeEmeraldBgDark,
            cautionAmber = AmberGoldDark,
            cautionAmberBg = AmberGoldBgDark,
            isDark = true
        )
    } else {
        ZenSemanticColors(
            safeGreen = SafeEmeraldLight,
            safeGreenBg = SafeEmeraldBgLight,
            cautionAmber = AmberGoldLight,
            cautionAmberBg = AmberGoldBgLight,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalZenColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZenTypography,
            shapes = ZenShapes,
            content = content
        )
    }
}
