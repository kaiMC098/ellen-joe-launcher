package com.ellenjoe.launcher.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.components.EJLogo
import com.ellenjoe.launcher.ui.components.WallpaperBackground
import com.ellenjoe.launcher.ui.screens.AccountScreen
import com.ellenjoe.launcher.ui.screens.ContentScreen
import com.ellenjoe.launcher.ui.screens.DownloadsScreen
import com.ellenjoe.launcher.ui.screens.HomeScreen
import com.ellenjoe.launcher.ui.screens.ServersScreen
import com.ellenjoe.launcher.ui.screens.SettingsScreen
import com.ellenjoe.launcher.ui.screens.VersionsScreen
import com.ellenjoe.launcher.ui.theme.accentColors

enum class AppScreen(val label: String, val glyph: String, val subtitle: String) {
    HOME("Chơi ngay", "▶", "Minecraft Java trên Android, tối ưu màn hình ngang — chọn phiên bản, bấm Play."),
    VERSIONS("Phiên bản & Hồ sơ", "▦", "Quản lý bản Java đã tải và từng hồ sơ chơi riêng mod/shader."),
    CONTENT("Tải nội dung", "⬇", "Mod • Modpack • Thế giới/Map • Resource Pack • Shader — tải đúng phiên bản game."),
    SERVERS("Máy chủ", "☁", "Chơi chung qua mạng với bạn bè. Đo thời gian phản hồi cổng server thật."),
    DOWNLOADS("Tải xuống", "⇩", "Hàng đợi tải của bạn — có thể tạm dừng và chạy lại từ chỗ dở dang."),
    ACCOUNT("Tài khoản", "👤", "Microsoft bản quyền hoặc Offline bằng tên tự đặt."),
    SETTINGS("Cài đặt", "⚙", "Hình nền, điều khiển, bàn phím, tay cầm, RAM/trình kết xuất, quản lý file.")
}

@Composable
fun EllenApp(controller: AppController) {
    val settings = controller.settings
    val context = LocalContext.current
    var screen by remember { mutableStateOf(AppScreen.HOME) }

    // Khoá xoay ngang + giữ sáng màn hình theo cài đặt.
    LaunchedEffect(settings.lockLandscape, settings.keepScreenOn) {
        val activity = context as? Activity ?: return@LaunchedEffect
        activity.requestedOrientation = if (settings.lockLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (settings.keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        WallpaperBackground(controller)
        val compact = maxWidth < 640.dp

        if (compact) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopBar(controller, screen) { screen = it }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppScreen.entries.forEach { s ->
                        NavPill(s, selected = screen == s, badge = badgeFor(controller, s)) { screen = s }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    ScreenContent(controller, screen)
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Sidebar(controller, screen) { screen = it }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TopBar(controller, screen) { screen = it }
                    Box(modifier = Modifier.weight(1f)) {
                        ScreenContent(controller, screen)
                    }
                }
            }
        }
    }
}

private fun badgeFor(controller: AppController, screen: AppScreen): String? = when (screen) {
    AppScreen.DOWNLOADS -> controller.downloads.count { it.status == "Đang tải" }
        .takeIf { it > 0 }?.toString()
    AppScreen.CONTENT -> "Real"
    else -> null
}

@Composable
private fun ScreenContent(controller: AppController, screen: AppScreen) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        when (screen) {
            AppScreen.HOME -> HomeScreen(controller)
            AppScreen.VERSIONS -> VersionsScreen(controller)
            AppScreen.CONTENT -> ContentScreen(controller)
            AppScreen.SERVERS -> ServersScreen(controller)
            AppScreen.DOWNLOADS -> DownloadsScreen(controller)
            AppScreen.ACCOUNT -> AccountScreen(controller)
            AppScreen.SETTINGS -> SettingsScreen(controller)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Sidebar(controller: AppController, screen: AppScreen, onSelect: (AppScreen) -> Unit) {
    val settings = controller.settings
    val (primary) = accentColors(settings.accent)
    Column(
        modifier = Modifier
            .width(224.dp)
            .fillMaxHeight()
            .background(Color(0xFF100A0D).copy(alpha = 0.9f))
            .border(0.dp, Color.Transparent)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EJLogo(50.dp, primary)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Ellen Joe", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                Text("Launcher", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = primary)
                Text("ellen-joe-launcher", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFC9A9B4))
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.14f))
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppScreen.entries.forEach { s ->
                val selected = screen == s
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) primary.copy(alpha = 0.26f) else Color.Transparent)
                        .border(
                            if (selected) 1.dp else 0.dp,
                            if (selected) primary.copy(alpha = 0.6f) else Color.Transparent,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(s) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.glyph, fontSize = 15.sp, color = Color.White, modifier = Modifier.width(24.dp))
                    Text(s.label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = Color(0xFFF3DBE2))
                    badgeFor(controller, s)?.let { badge ->
                        Spacer(Modifier.weight(1f))
                        Surface(shape = RoundedCornerShape(99.dp), color = primary) {
                            Text(badge, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }
        Column {
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
            Spacer(Modifier.height(8.dp))
            Text("Đang dùng: ${settings.selectedVersion}", fontSize = 11.sp, color = Color(0xFFC9A9B4))
            Text("${settings.renderer} • RAM ${settings.ramGB}GB", fontSize = 11.sp, color = Color(0xFFC9A9B4))
            LinearProgressIndicator(
                progress = { 0.34f },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                color = primary
            )
            Text("Bản 0.1 — khung app thật, engine game ở giai đoạn 2", fontSize = 10.sp, color = Color(0xFF8F7280), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun NavPill(screen: AppScreen, selected: Boolean, badge: String?, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else Color(0xFF24161D),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            screen.glyph + " " + screen.label + (badge?.let { " ($it)" } ?: ""),
            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TopBar(controller: AppController, screen: AppScreen, onSelect: (AppScreen) -> Unit) {
    val settings = controller.settings
    val activeDownloads = controller.downloads.count { it.status == "Đang tải" }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(screen.label, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(screen.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { onSelect(AppScreen.DOWNLOADS) }) {
            Box(contentAlignment = Alignment.TopEnd) {
                Text("⬇", fontSize = 19.sp)
                if (activeDownloads > 0) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd)) {
                        Text(activeDownloads.toString(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                }
            }
        }
        IconButton(onClick = { controller.toast("Thông báo: có ${controller.downloads.count { it.status == "Đang tải" }} tiến trình đang tải • RAM đang đặt ${settings.ramGB}GB") }) {
            Text("🔔", fontSize = 17.sp)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .clickable { onSelect(AppScreen.ACCOUNT) }
                .padding(6.dp)
        ) {
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) {
                Text("EJ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(settings.offlineName, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(settings.accountMode, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(6.dp))
            Text("Tài khoản", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(6.dp))
        }
    }
}
