package com.russoviller.cryogenic.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

object CryoPalette {
    val Frost = Color(0xFFF5F3FF)
    val IceCyan = Color(0xFFA855F7)
    val Glacier = Color(0xFF8B5CF6)
    val DeepIce = Color(0xFF6D28D9)
    val Abyss = Color(0xFF0A0812)
    val Polar = Color(0xFFD8B4FE)
    val Aurora = Color(0xFFE9D5FF)

    const val SEED_LIGHT = 0xFF7C3AED
    const val SEED_DARK = 0xFFA855F7
}

internal val cryogenicLight = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFF6366F1),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = Color(0xFFA855F7),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = Color(0xFF3B0764),
    error = Color(0xFFD97706),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEF3C7),
    onErrorContainer = Color(0xFF451A03),
    background = Color(0xFFF7F5FC),
    onBackground = Color(0xFF161126),
    surface = Color(0xFFF7F5FC),
    onSurface = Color(0xFF161126),
    surfaceVariant = Color(0xFFEBE6F7),
    onSurfaceVariant = Color(0xFF4C4363),
    outline = Color(0xFF7E7499),
    outlineVariant = Color(0xFFCFC7E4),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF231D36),
    inverseOnSurface = Color(0xFFF3F0FA),
    inversePrimary = Color(0xFFC4B5FD),
    surfaceDim = Color(0xFFDDD7EC),
    surfaceBright = Color(0xFFFCFaff),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EFFA),
    surfaceContainer = Color(0xFFECE8F6),
    surfaceContainerHigh = Color(0xFFE5E0F2),
    surfaceContainerHighest = Color(0xFFDDD6EE),
)

internal val cryogenicDark = darkColorScheme(
    primary = Color(0xFFA855F7),
    onPrimary = Color(0xFF130524),
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color(0xFF1B1035),
    secondaryContainer = Color(0xFF251B42),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFFD8B4FE),
    onTertiary = Color(0xFF2A0845),
    tertiaryContainer = Color(0xFF3E1C61),
    onTertiaryContainer = Color(0xFFF3E8FF),
    error = Color(0xFFFBBF24),
    onError = Color(0xFF3A2100),
    errorContainer = Color(0xFF5C3A00),
    onErrorContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0A0812),
    onBackground = Color(0xFFF5F3FF),
    surface = Color(0xFF0A0812),
    onSurface = Color(0xFFF5F3FF),
    surfaceVariant = Color(0xFF1B152B),
    onSurfaceVariant = Color(0xFFC8BFE0),
    outline = Color(0xFF5F537A),
    outlineVariant = Color(0xFF2E2546),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFF5F3FF),
    inverseOnSurface = Color(0xFF141022),
    inversePrimary = Color(0xFF7C3AED),
    surfaceDim = Color(0xFF0A0812),
    surfaceBright = Color(0xFF261E3D),
    surfaceContainerLowest = Color(0xFF06050B),
    surfaceContainerLow = Color(0xFF100C1C),
    surfaceContainer = Color(0xFF151024),
    surfaceContainerHigh = Color(0xFF1D1630),
    surfaceContainerHighest = Color(0xFF261D3E),
)
