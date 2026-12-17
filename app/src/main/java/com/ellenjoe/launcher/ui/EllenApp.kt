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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.ellenjoe.launcher.ui.screens.SettingsSection
import com.ellenjoe.launcher.ui.screens.VersionsScreen
import com.ellenjoe.launcher.ui.theme.accentColors

enum class AppScreen(val label: String, val shortLabel: String, val glyph: String, val subtitle: String) {
    HOME("Chơi ngay", "Chơi", "▶", "Minecraft Java trên Android, tối ưu màn hình ngang — chọn phiên bản, bấm Play."),
    VERSIONS("Phiên bản & Hồ sơ", "Hồ sơ", "▦", "Quản lý bản Java đã tải và từng hồ sơ chơi riêng mod/shader."),
    CONTENT("Tải nội dung", "Nội dung", "⬇", "Mod • Modpack • Thế giới/Map • Resource Pack • Shader — tải đúng phiên bản game."),
    SERVERS("Máy chủ", "Server", "☁", "Chơi chung qua mạng với bạn bè. Đo thời gian phản hồi cổng server thật."),
    DOWNLOADS("Tải xuống", "Tải xuống", "⇩", "Hàng đợi tải của bạn — có thể tạm dừng và chạy lại từ chỗ dở dang."),
    ACCOUNT("Tài khoản", "Tài khoản", "👤", "Microsoft bản quyền hoặc Offline bằng tên tự đặt."),
    SETTINGS("Cài đặt", "Cài đặt", "⚙", "Hình nền, điều khiển, bàn phím, tay cầm, RAM/trình kết xuất, quản lý file.")
}

@Composable
fun EllenApp(controller: AppController) {
    val settings = controller.settings
    val context = LocalContext.current
    var screen by remember { mutableStateOf(AppScreen.HOME) }
    var settingsSection by remember { mutableStateOf(SettingsSection.WALLPAPER) }
    val navigate: (AppScreen, SettingsSection?) -> Unit = { target, section ->
        if (section != null) settingsSection = section
        screen = target
    }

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

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        WallpaperBackground(controller)
        BoxWithConstraints(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            val compact = maxWidth < 900.dp

        if (compact) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopBar(controller, screen) { screen = it }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppScreen.entries.forEach { s ->
                        NavPill(s, selected = screen == s, badge = badgeFor(controller, s)) { screen = s }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    ScreenContent(controller, screen, settingsSection, navigate)
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Sidebar(controller, screen) { screen = it }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TopBar(controller, screen) { screen = it }
                    Box(modifier = Modifier.weight(1f)) {
                        ScreenContent(controller, screen, settingsSection, navigate)
                    }
                }
            }
        }
    }
    }
    }
}

private fun badgeFor(controller: AppController, screen: AppScreen): String? = when (screen) {
    AppScreen.DOWNLOADS -> controller.downloads.count { it.status == "Đang tải" }
        .takeIf { it > 0 }?.toString()
    else -> null
}

@Composable
private fun ScreenContent(
    controller: AppController,
    screen: AppScreen,
    settingsSection: SettingsSection,
    navigate: (AppScreen, SettingsSection?) -> Unit
) {
    // Mỗi màn hình giữ vị trí cuộn riêng, chuyển màn không bị mở giữa trang.
    key(screen, settingsSection) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.38f))
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        when (screen) {
            AppScreen.HOME -> HomeScreen(controller, navigate)
            AppScreen.VERSIONS -> VersionsScreen(controller)
            AppScreen.CONTENT -> ContentScreen(controller)
            AppScreen.SERVERS -> ServersScreen(controller)
            AppScreen.DOWNLOADS -> DownloadsScreen(controller)
            AppScreen.ACCOUNT -> AccountScreen(controller)
            AppScreen.SETTINGS -> SettingsScreen(controller, settingsSection)
        }
        Spacer(Modifier.height(24.dp))
    }
    }
}

@Composable
private fun Sidebar(controller: AppController, screen: AppScreen, onSelect: (AppScreen) -> Unit) {
    val settings = controller.settings
    val (primary) = accentColors(settings.accent)
    Column(
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight()
            .background(Color(0xFF100A0D).copy(alpha = 0.92f))
            .padding(horizontal = 7.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EJLogo(46.dp, primary)
        Spacer(Modifier.height(4.dp))
        Text("ELLEN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("JOE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = primary)
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.14f))
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppScreen.entries.forEach { s ->
                val selected = screen == s
                val badge = badgeFor(controller, s)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) primary.copy(alpha = 0.3f) else Color.Transparent)
                        .border(
                            if (selected) 1.dp else 0.dp,
                            if (selected) primary.copy(alpha = 0.65f) else Color.Transparent,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(s) }
                        .semantics(mergeDescendants = true) { contentDescription = s.label }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Text(s.glyph, fontSize = 20.sp, color = Color.White)
                            if (badge != null) {
                                Surface(shape = RoundedCornerShape(99.dp), color = primary) {
                                    Text(badge, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                }
                            }
                        }
                        Text(
                            s.shortLabel, fontSize = 8.5.sp, lineHeight = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = Color(0xFFF3DBE2), maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
            Spacer(Modifier.height(8.dp))
            // Vùng bấm 48dp chứa avatar tròn 42dp: hình hiển thị giữ nguyên, chạm đạt chuẩn.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onSelect(AppScreen.ACCOUNT) }
                    .semantics(mergeDescendants = true) { contentDescription = "Tài khoản" },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = primary.copy(alpha = 0.6f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("EJ", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(settings.selectedVersion, fontSize = 9.sp, color = Color(0xFFC9A9B4))
            Text("v0.3", fontSize = 8.sp, color = Color(0xFF8F7280))
        }
    }
}

@Composable
private fun NavPill(screen: AppScreen, selected: Boolean, badge: String?, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else Color(0xFF24161D),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clickable { onClick() }
            .semantics(mergeDescendants = true) {
                contentDescription = screen.label + (badge?.let { " ($it)" } ?: "")
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                screen.glyph + " " + screen.label + (badge?.let { " ($it)" } ?: ""),
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun TopBar(controller: AppController, screen: AppScreen, onSelect: (AppScreen) -> Unit) {
    val settings = controller.settings
    val activeDownloads = controller.downloads.count { it.status == "Đang tải" }
    val displayName = if (settings.accountMode.startsWith("Microsoft")) {
        controller.microsoftAccount?.username ?: settings.offlineName
    } else {
        settings.offlineName
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(screen.label, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(screen.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { onSelect(AppScreen.DOWNLOADS) }, modifier = Modifier.semantics { contentDescription = "Tải xuống" }) {
            Box(contentAlignment = Alignment.TopEnd) {
                Text("⬇", fontSize = 19.sp)
                if (activeDownloads > 0) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd)) {
                        Text(activeDownloads.toString(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                }
            }
        }
        IconButton(onClick = { controller.toast("Thông báo: có ${controller.downloads.count { it.status == "Đang tải" }} tiến trình đang tải • RAM đang đặt ${com.ellenjoe.launcher.data.formatRamGB(settings.ramGB)}") }, modifier = Modifier.semantics { contentDescription = "Thông báo" }) {
            Text("🔔", fontSize = 17.sp)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .clickable { onSelect(AppScreen.ACCOUNT) }
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) {
                Text("EJ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(displayName, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(settings.accountMode, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(6.dp))
            Text("Tài khoản", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(6.dp))
        }
    }
}
