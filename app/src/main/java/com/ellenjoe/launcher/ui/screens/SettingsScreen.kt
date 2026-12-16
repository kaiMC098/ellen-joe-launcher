package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.screens.settings.FileManagerSettings
import com.ellenjoe.launcher.ui.screens.settings.GamepadSettings
import com.ellenjoe.launcher.ui.screens.settings.GeneralSettings
import com.ellenjoe.launcher.ui.screens.settings.KeyboardSettings
import com.ellenjoe.launcher.ui.screens.settings.RamRenderSettings
import com.ellenjoe.launcher.ui.screens.settings.TouchControlSettings
import com.ellenjoe.launcher.ui.screens.settings.WallpaperSettings

enum class SettingsSection(val label: String, val glyph: String) {
    WALLPAPER("Hình nền", "🖼"),
    CONTROL("Điều khiển cảm ứng", "🎮"),
    KEYBOARD("Bàn phím", "⌨"),
    GAMEPAD("Tay cầm", "🕹"),
    RAM("RAM & Kết xuất", "⚙"),
    FILES("Quản lý file app", "📁"),
    GENERAL("Chung & Hệ thống", "✨")
}

@Composable
fun SettingsScreen(controller: AppController, initialSection: SettingsSection = SettingsSection.WALLPAPER) {
    var section by remember(initialSection) { mutableStateOf(initialSection) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .width(196.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), RoundedCornerShape(14.dp))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsSection.entries.forEach { s ->
                val selected = section == s
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else Color.Transparent)
                        .clickable { section = s }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.glyph + "  ", fontSize = 13.sp)
                    Text(s.label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            when (section) {
                SettingsSection.WALLPAPER -> WallpaperSettings(controller)
                SettingsSection.CONTROL -> TouchControlSettings(controller)
                SettingsSection.KEYBOARD -> KeyboardSettings(controller)
                SettingsSection.GAMEPAD -> GamepadSettings(controller)
                SettingsSection.RAM -> RamRenderSettings(controller)
                SettingsSection.FILES -> FileManagerSettings(controller)
                SettingsSection.GENERAL -> GeneralSettings(controller)
            }
        }
    }
}
