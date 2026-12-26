package com.russoviller.cryogenic.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

object CryoPalette {
    val Frost = Color(0xFFF3F5FA)
    val IceCyan = Color(0xFFFF5270)
    val Glacier = Color(0xFFE63946)
    val DeepIce = Color(0xFFB81D38)
    val Abyss = Color(0xFF0A0B0F)
    val Polar = Color(0xFFFFA3B5)
    val Aurora = Color(0xFFD8DEE9)

    const val SEED_LIGHT = 0xFFC81D3A
    const val SEED_DARK = 0xFFFF5270
}

internal val cryogenicLight = lightColorScheme(
    primary = Color(0xFFC81D3A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9E0),
    onPrimaryContainer = Color(0xFF3E0011),
    secondary = Color(0xFF565E6E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE2EE),
    onSecondaryContainer = Color(0xFF161C26),
    tertiary = Color(0xFF8C3D4E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9DF),
    onTertiaryContainer = Color(0xFF380715),
    error = Color(0xFFB26A00),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDDB3),
    onErrorContainer = Color(0xFF2B1700),
    background = Color(0xFFF8F8FB),
    onBackground = Color(0xFF14161D),
    surface = Color(0xFFF8F8FB),
    onSurface = Color(0xFF14161D),
    surfaceVariant = Color(0xFFE6E8F0),
    onSurfaceVariant = Color(0xFF454956),
    outline = Color(0xFF767B8A),
    outlineVariant = Color(0xFFC7CCD8),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF262934),
    inverseOnSurface = Color(0xFFF1F3F9),
    inversePrimary = Color(0xFFFF8FA3),
    surfaceDim = Color(0xFFD9DCE5),
    surfaceBright = Color(0xFFFCFCFE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F3F8),
    surfaceContainer = Color(0xFFECEEF4),
    surfaceContainerHigh = Color(0xFFE5E7EF),
    surfaceContainerHighest = Color(0xFFDFE1EA),
)

internal val cryogenicDark = darkColorScheme(
    primary = Color(0xFFFF5270),
    onPrimary = Color(0xFF160409),
    primaryContainer = Color(0xFF6B1024),
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = Color(0xFFD0D6E2),
    onSecondary = Color(0xFF181C24),
    secondaryContainer = Color(0xFF252A36),
    onSecondaryContainer = Color(0xFFE5E9F2),
    tertiary = Color(0xFFFFA3B5),
    onTertiary = Color(0xFF2B0710),
    tertiaryContainer = Color(0xFF521B29),
    onTertiaryContainer = Color(0xFFFFDCE3),
    error = Color(0xFFFFB74D),
    onError = Color(0xFF3A2100),
    errorContainer = Color(0xFF5C3A00),
    onErrorContainer = Color(0xFFFFDDB3),
    background = Color(0xFF0A0B0F),
    onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF0A0B0F),
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF1D202B),
    onSurfaceVariant = Color(0xFFC2C7D4),
    outline = Color(0xFF5A6072),
    outlineVariant = Color(0xFF2C3040),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFF2F4F8),
    inverseOnSurface = Color(0xFF161820),
    inversePrimary = Color(0xFFC81D3A),
    surfaceDim = Color(0xFF0A0B0F),
    surfaceBright = Color(0xFF262A38),
    surfaceContainerLowest = Color(0xFF06070A),
    surfaceContainerLow = Color(0xFF101218),
    surfaceContainer = Color(0xFF151821),
    surfaceContainerHigh = Color(0xFF1C202C),
    surfaceContainerHighest = Color(0xFF242938),
)
