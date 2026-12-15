package com.ellenjoe.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

fun accentColors(accent: String): Pair<Color, Color> = when (accent) {
    "Tím Ender" -> Color(0xFFA855F7) to Color(0xFFC99AFF)
    "Đỏ TNT" -> Color(0xFFEF4444) to Color(0xFFFF8A7A)
    "Xanh Kim Cương" -> Color(0xFF22D3EE) to Color(0xFF7DE8FF)
    else -> Color(0xFFFF3B6B) to Color(0xFFFF7AA2) // Hồng Ellen mặc định
}

@Composable
fun EllenJoeTheme(accent: String = "Hồng Ellen", content: @Composable () -> Unit) {
    val (primary, secondary) = accentColors(accent)
    val scheme = darkColorScheme(
        primary = primary,
        // Accent sáng như cyan cần chữ tối mới đọc nổi trên nút chính.
        onPrimary = if (accent == "Xanh Kim Cương") Color(0xFF06222B) else Color.White,
        secondary = secondary,
        onSecondary = Color.White,
        background = Color(0xFF171014),
        onBackground = Color(0xFFFFF5F7),
        surface = Color(0xFF24161D),
        onSurface = Color(0xFFFFF5F7),
        surfaceVariant = Color(0xFF2E1B25),
        onSurfaceVariant = Color(0xFFC9A9B4),
        outline = Color(0xFF4A2B38),
        error = Color(0xFFFF5A5A)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
