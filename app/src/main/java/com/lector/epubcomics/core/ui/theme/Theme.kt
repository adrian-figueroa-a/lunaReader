package com.lector.epubcomics.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class AppColorPalette(val label: String, val previewColor: Color) {
    DYNAMIC("Dinámico", Color(0xFF6750A4)),
    LUNA_INDIGO("Luna Índigo", Color(0xFF4F6AF0)),
    EMERALD("Esmeralda", Color(0xFF1B8A5A)),
    AMBER("Ámbar", Color(0xFFD97706)),
    ROSE("Rosa", Color(0xFFD8436A)),
    OCEAN("Océano", Color(0xFF0284C7)),
    VIOLET("Violeta", Color(0xFF7C3AED))
}

@Composable
fun LectorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoledBlack: Boolean = false,
    eInkMode: Boolean = false,
    colorPalette: AppColorPalette = AppColorPalette.DYNAMIC,
    content: @Composable () -> Unit
) {
    val colorScheme = if (eInkMode) {
        eInkColorScheme()
    } else {
        val useDark = darkTheme || amoledBlack
        val baseScheme: ColorScheme = when {
            colorPalette == AppColorPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            else -> paletteColorScheme(colorPalette, useDark)
        }
        if (amoledBlack) {
            baseScheme.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceDim = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0A0A),
                surfaceContainer = Color(0xFF111111),
                surfaceContainerHigh = Color(0xFF181818),
                surfaceContainerHighest = Color(0xFF202020)
            )
        } else {
            baseScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

private fun eInkColorScheme(): ColorScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E6E6),
    onPrimaryContainer = Color.Black,
    secondary = Color.Black,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDEDED),
    onSecondaryContainer = Color.Black,
    tertiary = Color.Black,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6E6E6),
    onTertiaryContainer = Color.Black,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF222222),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF7F7F7),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEDEDED),
    outline = Color.Black,
    outlineVariant = Color(0xFF444444)
)

private fun paletteColorScheme(palette: AppColorPalette, dark: Boolean): ColorScheme {
    return when (palette) {
        AppColorPalette.LUNA_INDIGO, AppColorPalette.DYNAMIC -> if (dark) {
            darkColorScheme(
                primary = Color(0xFFAAB8FF),
                onPrimary = Color(0xFF061142),
                primaryContainer = Color(0xFF3349B8),
                onPrimaryContainer = Color(0xFFFFFFFF),
                secondary = Color(0xFFFFD57E),
                onSecondary = Color(0xFF3A2800),
                secondaryContainer = Color(0xFF6B4F10),
                onSecondaryContainer = Color(0xFFFFFFFF),
                tertiary = Color(0xFF93DFFF),
                tertiaryContainer = Color(0xFF155175),
                onTertiaryContainer = Color(0xFFFFFFFF)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF2842C2),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD6E0FF),
                onPrimaryContainer = Color(0xFF071554),
                secondary = Color(0xFF7A5300),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFFE099),
                onSecondaryContainer = Color(0xFF2B1C00),
                tertiary = Color(0xFF005B8F),
                tertiaryContainer = Color(0xFFCDEEFF),
                onTertiaryContainer = Color(0xFF00243D)
            )
        }
        AppColorPalette.EMERALD -> if (dark) {
            darkColorScheme(
                primary = Color(0xFF5CF2B8),
                onPrimary = Color(0xFF002E1C),
                primaryContainer = Color(0xFF006B47),
                onPrimaryContainer = Color(0xFFFFFFFF),
                secondary = Color(0xFF9EEFD0),
                secondaryContainer = Color(0xFF115E42),
                onSecondaryContainer = Color(0xFFFFFFFF)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF006D48),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFC2F5E1),
                onPrimaryContainer = Color(0xFF002E1C),
                secondary = Color(0xFF1B5DA8),
                secondaryContainer = Color(0xFFCFE6FF),
                onSecondaryContainer = Color(0xFF002247)
            )
        }
        AppColorPalette.AMBER -> if (dark) {
            darkColorScheme(
                primary = Color(0xFFFFCC4D),
                onPrimary = Color(0xFF381D00),
                primaryContainer = Color(0xFF8C4600),
                onPrimaryContainer = Color(0xFFFFFFFF),
                secondary = Color(0xFFFFBC75),
                secondaryContainer = Color(0xFF6E350A),
                onSecondaryContainer = Color(0xFFFFFFFF)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFA84900),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE4B8),
                onPrimaryContainer = Color(0xFF3A1600),
                secondary = Color(0xFF8C2D08),
                secondaryContainer = Color(0xFFFFE1CC),
                onSecondaryContainer = Color(0xFF360D00)
            )
        }
        AppColorPalette.ROSE -> if (dark) {
            darkColorScheme(
                primary = Color(0xFFFF9DB0),
                onPrimary = Color(0xFF4D001A),
                primaryContainer = Color(0xFF9E1740),
                onPrimaryContainer = Color(0xFFFFFFFF),
                secondary = Color(0xFFFFB0DA),
                secondaryContainer = Color(0xFF7D1950),
                onSecondaryContainer = Color(0xFFFFFFFF)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFB50E3A),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFD9E1),
                onPrimaryContainer = Color(0xFF450014),
                secondary = Color(0xFF94114A),
                secondaryContainer = Color(0xFFFFD8EC),
                onSecondaryContainer = Color(0xFF3D001D)
            )
        }
        AppColorPalette.OCEAN -> if (dark) {
            darkColorScheme(
                primary = Color(0xFF56CCFF),
                onPrimary = Color(0xFF002B3D),
                primaryContainer = Color(0xFF006296),
                onPrimaryContainer = Color(0xFFFFFFFF),
                secondary = Color(0xFF5AF0D8),
                secondaryContainer = Color(0xFF0A665D),
                onSecondaryContainer = Color(0xFFFFFFFF)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF005F99),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFCDEEFF),
                onPrimaryContainer = Color(0xFF00253E),
                secondary = Color(0xFF006B61),
                secondaryContainer = Color(0xFFC2F5EE),
                onSecondaryContainer = Color(0xFF002B26)
            )
        }
        AppColorPalette.VIOLET -> if (dark) {
            darkColorScheme(
                primary = Color(0xFFD2C0FF),
                onPrimary = Color(0xFF260061),
                primaryContainer = Color(0xFF6624D4),
                onPrimaryContainer = Color(0xFFFFFFFF),
                secondary = Color(0xFFF5AFFF),
                secondaryContainer = Color(0xFF7E1B85),
                onSecondaryContainer = Color(0xFFFFFFFF)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF5E1FD1),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE7DEFF),
                onPrimaryContainer = Color(0xFF24005E),
                secondary = Color(0xFF9615B3),
                secondaryContainer = Color(0xFFFAD8FF),
                onSecondaryContainer = Color(0xFF3B0047)
            )
        }
    }
}
