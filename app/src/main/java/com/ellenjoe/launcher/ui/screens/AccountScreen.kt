package com.ellenjoe.launcher.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.TagChip
import java.net.URLEncoder

@Composable
fun AccountScreen(controller: AppController) {
    val settings = controller.settings
    val context = LocalContext.current
    var clientId by remember(settings.microsoftClientId) { mutableStateOf(settings.microsoftClientId) }
    var offlineName by remember(settings.offlineName) { mutableStateOf(settings.offlineName) }
    var status by remember { mutableStateOf("") }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsCard("Tài khoản Microsoft", modifier = Modifier.weight(1f)) {
            Text(
                "Chơi bản quyền Minecraft Java, lấy đúng skin và thành tựu. App mở trình duyệt đăng nhập an toàn của Microsoft — app không bao giờ lưu mật khẩu của bạn.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("1. Điền Client ID ở ô dưới", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("2. Đăng nhập trên trình duyệt Microsoft", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("3. Tự quay lại app khi đăng nhập xong", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = clientId,
                onValueChange = { clientId = it },
                label = { Text("Microsoft OAuth Client ID (Azure app registration)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = {
                controller.updateSettings { microsoftClientId = clientId.trim() }
                controller.toast("Đã lưu Client ID")
            }) { Text("Lưu Client ID") }
            PinkButton("Đăng nhập bằng Microsoft", onClick = {
                val id = clientId.trim()
                controller.updateSettings { microsoftClientId = id }
                if (id.isBlank()) {
                    status = "Chưa có Client ID nên chưa mở được đăng nhập Microsoft. Hãy tạo app registration trên Azure (miễn phí), bật loại tài khoản Consumers, thêm redirect nativeclient rồi dán ID vào ô trên. Phần đổi token Xbox Live/Minecraft là giai đoạn 2 sau khi có ID thật."
                    controller.log("Thiếu Microsoft Client ID")
                    return@PinkButton
                }
                val redirect = "https://login.microsoftonline.com/common/oauth2/nativeclient"
                val url = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize" +
                    "?client_id=" + URLEncoder.encode(id, "UTF-8") +
                    "&response_type=code" +
                    "&redirect_uri=" + URLEncoder.encode(redirect, "UTF-8") +
                    "&scope=" + URLEncoder.encode("openid profile XboxLive.signin offline_access", "UTF-8") +
                    "&state=ellen-joe-launcher"
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    controller.updateSettings { accountMode = "Microsoft (đang đăng nhập web)" }
                    status = "Đã mở trình duyệt đăng nhập Microsoft. Sau khi Microsoft cấp code, app giai đoạn 2 sẽ đổi token Xbox Live → XSTS → Minecraft Services để lấy skin thật."
                    controller.log("Đã mở đăng nhập Microsoft trên trình duyệt")
                } catch (e: Exception) {
                    status = "Không mở được trình duyệt: ${e.message}"
                }
            }, modifier = Modifier.fillMaxWidth())
            if (status.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(status, fontSize = 12.sp, color = Color(0xFFFFB3C6))
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsCard("Chơi Offline") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkinFace()
                    Spacer(Modifier.width(14.dp))
                    Text(
                        "Chưa có tài khoản bản quyền vẫn chơi được bằng tên tự đặt. Không đồng bộ skin/thành tựu online.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = offlineName,
                    onValueChange = { offlineName = it },
                    label = { Text("Tên người chơi offline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PinkButton("Lưu & dùng tên này", onClick = {
                    val name = offlineName.trim().ifBlank { "EllenPlayer" }
                    offlineName = name
                    controller.updateSettings { offlineName = name; accountMode = "Offline" }
                    controller.toast("Đã dùng tên offline: $name")
                    controller.log("Đặt tên offline: $name")
                }, modifier = Modifier.fillMaxWidth())
            }
            SettingsCard("Tài khoản đã lưu") {
                Text("• ${settings.offlineName} — Offline${if (settings.accountMode.startsWith("Offline")) " (đang dùng)" else ""}", fontSize = 13.sp)
                Text(
                    if (settings.accountMode.startsWith("Microsoft")) "• Microsoft — ${settings.accountMode} (đang dùng)" else "• Microsoft — chưa liên kết",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Mặt skin pixel tự vẽ: tóc sẫm với điểm nhấn hồng, mắt đỏ. */
@Composable
private fun SkinFace(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(72.dp)) {
        val w = size.width; val h = size.height
        val cell = w / 8f
        fun rect(col: Int, row: Int, color: Color) {
            drawRect(color, topLeft = androidx.compose.ui.geometry.Offset(col * cell, row * cell), size = androidx.compose.ui.geometry.Size(cell, cell))
        }
        // Nền da
        for (r in 0..7) for (c in 0..7) rect(c, r, Color(0xFFE8B48C))
        // Tóc trên
        for (c in 0..7) { rect(c, 0, Color(0xFF2B1A22)); rect(c, 1, Color(0xFF2B1A22)) }
        rect(0, 2, Color(0xFF2B1A22)); rect(7, 2, Color(0xFF2B1A22)); rect(0, 3, Color(0xFF2B1A22)); rect(7, 3, Color(0xFF2B1A22))
        // Điểm nhấn hồng trên tóc
        rect(5, 0, Color(0xFFFF3B6B)); rect(6, 1, Color(0xFFFF3B6B))
        // Mắt đỏ/trắng
        rect(1, 3, Color.White); rect(2, 3, Color(0xFFFF2233)); rect(5, 3, Color(0xFFFF2233)); rect(6, 3, Color.White)
        // Miệng
        rect(3, 6, Color(0xFF8A5A44)); rect(4, 6, Color(0xFF8A5A44))
    }
}
