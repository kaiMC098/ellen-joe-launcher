package com.ellenjoe.launcher.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.MicrosoftLoginPhase
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.TagChip

@Composable
fun AccountScreen(controller: AppController) {
    val settings = controller.settings
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var clientId by remember(settings.microsoftClientId) { mutableStateOf(settings.microsoftClientId) }
    var offlineName by remember(settings.offlineName) { mutableStateOf(settings.offlineName) }

    val msState = controller.microsoftLoginState
    val msAccount = controller.microsoftAccount
    val msInProgress = msState.phase in listOf(
        MicrosoftLoginPhase.FETCHING_CODE,
        MicrosoftLoginPhase.WAITING_APPROVAL,
        MicrosoftLoginPhase.AUTHENTICATING
    )

    // Rời màn Tài khoản là dừng polling device-code còn dang dở (job nằm
    // trong controller scope nên phải huỷ tường minh khi dispose).
    DisposableEffect(Unit) {
        onDispose { controller.cancelMicrosoftLogin() }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsCard("Tài khoản Microsoft", modifier = Modifier.weight(1f)) {
            Text(
                "Chơi bản quyền Minecraft Java, lấy đúng skin và vào được máy chủ online. " +
                    "Đăng nhập bằng mã thiết bị của Microsoft: app không bao giờ thấy mật khẩu của bạn.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("1. Điền Client ID ở ô dưới (Azure app registration loại Consumers)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("2. Bấm Đăng nhập, app hiện mã thiết bị — nhập mã đó trên trang Microsoft", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("3. Duyệt xong app tự lấy tên + UUID Minecraft và tự đăng nhập hẳn", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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

            when {
                msInProgress -> {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            msState.message.ifBlank { "Đang đăng nhập Microsoft…" },
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (msState.phase == MicrosoftLoginPhase.WAITING_APPROVAL) {
                        Spacer(Modifier.height(12.dp))
                        Text("Mã thiết bị cần nhập trên trang Microsoft:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        SelectionContainer {
                            Text(
                                msState.userCode,
                                fontSize = 26.sp, fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFB3C6)
                            )
                        }
                        if (msState.verificationUrl.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                msState.verificationUrl,
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (msState.expiresInSeconds > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Mã hết hạn sau khoảng ${msState.expiresInSeconds / 60} phút nếu chưa duyệt.",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                clipboard.setText(AnnotatedString(msState.userCode))
                                controller.toast("Đã chép mã ${msState.userCode}")
                            }) { Text("Sao chép mã") }
                            if (msState.verificationUrl.isNotBlank()) {
                                OutlinedButton(onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(msState.verificationUrl))
                                        )
                                    }.onFailure {
                                        controller.toast("Không mở được trình duyệt: ${it.message}")
                                    }
                                }) { Text("Mở trang Microsoft") }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { controller.cancelMicrosoftLogin() }) {
                        Text("Huỷ đăng nhập")
                    }
                }

                msAccount != null -> {
                    Spacer(Modifier.height(8.dp))
                    Text("Đã đăng nhập Microsoft", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Tên Minecraft: ${msAccount.username}", fontSize = 13.sp)
                    Spacer(Modifier.height(2.dp))
                    SelectionContainer {
                        Text(
                            "UUID: ${formatProfileUuid(msAccount.profileId)}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val tokenValid = ZalithMappings.usableMicrosoftAccount(
                        "Microsoft", msAccount, System.currentTimeMillis()
                    ) != null
                    Text(
                        if (tokenValid) {
                            "Token bản quyền còn hạn — game sẽ chơi online bằng tài khoản này. " +
                                "Hết hạn token thì app tự làm mới bằng refresh token khi bấm Chơi."
                        } else {
                            "Token đã hết hạn — app sẽ thử làm mới khi bấm Chơi; " +
                                "nếu làm mới thất bại game sẽ rơi về Offline, khi đó hãy Đăng nhập lại."
                        },
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { controller.logoutMicrosoft() }) {
                            Text("Đăng xuất Microsoft")
                        }
                        TextButton(onClick = { controller.startMicrosoftLogin(clientId) }) {
                            Text("Đăng nhập lại")
                        }
                    }
                }

                else -> {
                    Spacer(Modifier.height(8.dp))
                    PinkButton(
                        if (msState.phase == MicrosoftLoginPhase.FAILED) {
                            "Thử đăng nhập lại bằng Microsoft"
                        } else {
                            "Đăng nhập bằng Microsoft"
                        },
                        onClick = { controller.startMicrosoftLogin(clientId) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (msState.phase == MicrosoftLoginPhase.SUCCESS) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            msState.message.ifBlank { "Đã đăng nhập Microsoft." },
                            fontSize = 12.sp, color = Color(0xFFFFB3C6)
                        )
                    }
                    if (msState.phase == MicrosoftLoginPhase.FAILED ||
                        msState.phase == MicrosoftLoginPhase.CANCELLED
                    ) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            msState.message,
                            fontSize = 12.sp, color = Color(0xFFFFB3C6)
                        )
                    }
                }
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
                Spacer(Modifier.height(4.dp))
                Text(
                    "Lưu tên offline là chuyển game sang chế độ Offline ngay, kể cả khi đã liên kết Microsoft.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SettingsCard("Tài khoản đã lưu") {
                Text("• ${settings.offlineName} — Offline${if (settings.accountMode.startsWith("Offline")) " (đang dùng)" else ""}", fontSize = 13.sp)
                Text(
                    when {
                        msAccount != null && settings.accountMode.startsWith("Microsoft") ->
                            "• Microsoft — ${msAccount.username} (đang dùng)"
                        msAccount != null ->
                            "• Microsoft — ${msAccount.username} (đã lưu, đang dùng Offline)"
                        msInProgress ->
                            "• Microsoft — đang đăng nhập…"
                        else ->
                            "• Microsoft — chưa liên kết"
                    },
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** UUID hồ sơ Minecraft: chèn dấu gạch cho dễ đọc nếu đang ở dạng 32 hex liền. */
private fun formatProfileUuid(profileId: String): String {
    val raw = profileId.trim().removePrefix("{").removeSuffix("}")
    if (raw.contains('-')) return raw
    if (Regex("""[0-9a-fA-F]{32}""").matches(raw)) {
        return "${raw.substring(0, 8)}-${raw.substring(8, 12)}-${raw.substring(12, 16)}-" +
            "${raw.substring(16, 20)}-${raw.substring(20, 32)}"
    }
    return raw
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
