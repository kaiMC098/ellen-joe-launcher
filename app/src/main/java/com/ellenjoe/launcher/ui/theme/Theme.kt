package com.ellenjoe.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

fun accentColors(accent: String): Pair<Color, Color> = when (accent) {
    "Amber Nocturne" -> Color(0xFFF59E0B) to Color(0xFFFBBF24)
    "Amber Alloy" -> Color(0xFFFB923C) to Color(0xFFFDBA74)
    "Tím Ender" -> Color(0xFFA855F7) to Color(0xFFC99AFF)
    "Đỏ TNT" -> Color(0xFFEF4444) to Color(0xFFFF8A7A)
    "Xanh Kim Cương" -> Color(0xFF22D3EE) to Color(0xFF7DE8FF)
    else -> Color(0xFFFF3B6B) to Color(0xFFFF7AA2) // Hồng Ellen mặc định
}

@Composable
fun EllenJoeTheme(accent: String = "Hồng Ellen", content: @Composable () -> Unit) {
    val (primary, secondary) = accentColors(accent)
    val isAmber = accent == "Amber Nocturne" || accent == "Amber Alloy"
    val scheme = darkColorScheme(
        primary = primary,
        // Accent sáng như cyan hoặc amber cần chữ tối để đọc rõ trên nút chính.
        onPrimary = if (accent == "Xanh Kim Cương" || isAmber) Color(0xFF14110B) else Color.White,
        secondary = secondary,
        onSecondary = Color.White,
        background = if (isAmber) Color(0xFF111216) else Color(0xFF171014),
        onBackground = if (isAmber) Color(0xFFF5F5F7) else Color(0xFFFFF5F7),
        surface = if (isAmber) Color(0xFF1A1C22) else Color(0xFF24161D),
        onSurface = if (isAmber) Color(0xFFF5F5F7) else Color(0xFFFFF5F7),
        surfaceVariant = if (isAmber) Color(0xFF23262E) else Color(0xFF2E1B25),
        onSurfaceVariant = if (isAmber) Color(0xFFA1A7B3) else Color(0xFFC9A9B4),
        outline = if (isAmber) Color(0xFF343844) else Color(0xFF4A2B38),
        error = Color(0xFFFF5A5A)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
