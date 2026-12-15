@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.ToggleRow

@Composable
fun GeneralSettings(controller: AppController) {
    val settings = controller.settings
    val context = LocalContext.current

    SettingsCard("Chung & Hệ thống") {
        // --- Chẩn đoán máy (số liệu thật từ Android, đọc ở luồng nền) ---
        val snap by androidx.compose.runtime.produceState(
            initialValue = com.ellenjoe.launcher.ui.DeviceSnapshot("", "", "", "", "", "", 0.0)
        ) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                controller.deviceSnapshot()
            }
        }
        Text("Máy & Chẩn đoán", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        DiagRow("Thiết bị", snap.model)
        DiagRow("Hệ điều hành", snap.androidVersion)
        DiagRow("RAM máy", "${snap.totalRamText} • đang trống ${snap.availRamText}")
        DiagRow("Bộ nhớ trống", snap.freeStorageText)
        DiagRow("Nhân Rust ejcore", if (com.ellenjoe.launcher.data.NativeCore.isAvailable) "Đã nạp (.so arm64)" else "Chưa có .so — đang dùng Kotlin dự phòng")
        DiagRow("Hồ sơ đang dùng", controller.selectedProfile?.name ?: "—")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PinkButton("Tự tối ưu theo máy", onClick = { controller.applyAutoOptimize() })
            OutlinedButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("ellen-joe-log", controller.logLines.joinToString("\n")))
                controller.toast("Đã sao chép nhật ký vào bộ nhớ tạm")
            }) { Text("Sao chép nhật ký") }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))

        Text("Màu nhấn giao diện", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            listOf("Hồng Ellen" to "Hồng", "Tím Ender" to "Tím Ender", "Đỏ TNT" to "Đỏ TNT", "Xanh Kim Cương" to "Kim Cương").forEach { (accent, label) ->
                FilterChip(
                    selected = settings.accent == accent,
                    onClick = { controller.updateSettings { this.accent = accent } },
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }

        ToggleRow("Khoá màn hình ngang khi chơi", "Giữ 16:9, không bị xoay ngang/dọc lúc đang chơi", settings.lockLandscape) { v ->
            controller.updateSettings { lockLandscape = v }
        }
        ToggleRow("Giữ màn hình luôn sáng khi chơi", "Không tự tắt màn hình giữa trận", settings.keepScreenOn) { v ->
            controller.updateSettings { keepScreenOn = v }
        }
        ToggleRow("Tiết kiệm pin", "Gợi ý game giảm FPS khi pin dưới 20% (áp dụng ở engine giai đoạn 2)", settings.batterySaver) { v ->
            controller.updateSettings { batterySaver = v }
        }
        ToggleRow("Chỉ tải qua Wi-Fi", "Tránh tốn dữ liệu di động khi tải phiên bản lớn", settings.wifiOnly) { v ->
            controller.updateSettings { wifiOnly = v }
        }
        ToggleRow("Tự động cập nhật app & bản game", "Thông báo trước khi tải bản mới", settings.autoUpdate) { v ->
            controller.updateSettings { autoUpdate = v }
        }
        ToggleRow("Sao lưu tự động mỗi tuần", "Hồ sơ phiên bản + cài đặt (không gồm mật khẩu)", settings.autoBackup) { v ->
            controller.updateSettings { autoBackup = v }
        }

        Spacer(Modifier.height(14.dp))
        Text("Nhật ký (Log) gần nhất", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 170.dp)
                .background(Color(0xFF0B0608), RoundedCornerShape(10.dp))
                .verticalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            Text(
                controller.logLines.takeLast(14).joinToString("\n").ifBlank { "Chưa có nhật ký." },
                fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFF3C3D2)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PinkButton("Đọc lại nhật ký", onClick = {
                controller.readLogTail()
                controller.toast("Đã tải lại nhật ký")
            })
            OutlinedButton(onClick = {
                val f = controller.backupConfig()
                controller.toast(if (f != null) "Đã xuất sao lưu kèm log: ${f.name}" else "Không xuất được sao lưu")
            }) { Text("Xuất sao lưu + log") }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))
        Text("Về Ellen Joe Launcher", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text("Phiên bản 0.3.3 • Package com.ellenjoe.launcher", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Thư mục dữ liệu: ${context.filesDir.absolutePath}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Bản này là app thật chạy được với giao diện ngang, tải nội dung/phiên bản thật từ Modrinth và Mojang, lưu cài đặt thật. Phần lõi vào game (Java Runtime nhúng + LWJGL/OpenGL) và đăng nhập Xbox Live đầy đủ thuộc giai đoạn 2 — giao diện đã chừa sẵn vị trí nối vào, xem README trong mã nguồn dự án.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(150.dp))
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
