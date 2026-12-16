package com.ellenjoe.launcher.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.MicrosoftLoginPhase
import com.ellenjoe.launcher.ui.StoredAccountListItem
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.TagChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    // Phase 10: mỗi lần vào màn thì nạp lại danh sách tài khoản trong Room
    // (token còn hạn + file skin mới nhất) thay vì chỉ tin cache lúc khởi động.
    LaunchedEffect(Unit) {
        controller.refreshStoredAccounts()
    }

    // Phase 10: tài khoản nào đang dùng — Microsoft theo hồ sơ hiệu lực mà
    // controller/engine chọn (người đã chọn còn hạn thắng, không thì mới
    // nhất còn hạn), Local theo localUniqueUUID đã lưu hoặc theo trùng tên
    // offline khi chưa gắn UUID (tương thích dữ liệu cũ).
    val accounts = controller.storedAccounts
    val isMicrosoftMode = ZalithMappings.isMicrosoftAccountMode(settings.accountMode)
    val activeMicrosoftProfileId = if (isMicrosoftMode) msAccount?.profileId else null
    fun isItemActive(item: StoredAccountListItem): Boolean = when {
        item.isMicrosoft -> isMicrosoftMode && activeMicrosoftProfileId != null &&
            ZalithMappings.profileIdsMatch(item.profileId, activeMicrosoftProfileId)
        item.isLocal -> !isMicrosoftMode && (
            (settings.localUniqueUUID.isNotBlank() && settings.localUniqueUUID == item.uniqueUUID) ||
                (settings.localUniqueUUID.isBlank() &&
                    item.username.equals(settings.offlineName, ignoreCase = true))
            )
        else -> false
    }
    val activeLocalItem = accounts.firstOrNull { it.isLocal && isItemActive(it) }
    val offlinePreviewItem = accounts.firstOrNull {
        it.isLocal && settings.localUniqueUUID.isNotBlank() && it.uniqueUUID == settings.localUniqueUUID
    } ?: accounts.firstOrNull {
        it.isLocal && it.username.equals(settings.offlineName, ignoreCase = true)
    }
    var accountPendingDelete by remember { mutableStateOf<StoredAccountListItem?>(null) }

    // SAF chọn ảnh skin offline: chỉ lọc PNG, không cần quyền thư viện; file
    // được controller chép vào thư mục skin của app sau khi kiểm tra ở IO.
    val skinPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            controller.importOfflineSkin(uri)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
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
                    Text(
                        if (ZalithMappings.isMicrosoftAccountMode(settings.accountMode)) {
                            "Đang dùng để chơi online (chọn đúng hồ sơ này trong danh sách bên dưới)."
                        } else {
                            "Đã lưu trong danh sách bên dưới — hiện đang dùng Offline, hồ sơ vẫn được giữ nguyên."
                        },
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    if (ZalithMappings.isMicrosoftAccountMode(settings.accountMode)) {
                        TextButton(onClick = { controller.activateOfflineDefault() }) {
                            Text("Chỉ chuyển sang Offline, giữ hồ sơ Microsoft")
                        }
                    }
                    Text(
                        "Đăng xuất chỉ xoá hồ sơ Microsoft đang dùng kèm skin/cape của nó; " +
                            "các hồ sơ Microsoft khác vẫn ở danh sách bên dưới.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    // Mặt trước của file skin tài khoản Local đang dùng nếu có
                    // trên đĩa; chưa có/không đọc được thì giữ mặt vẽ sẵn như cũ.
                    SkinFacePreview(
                        skinFilePath = offlinePreviewItem?.takeIf { it.hasSkinFile }?.skinFilePath,
                        skinFileModifiedAt = offlinePreviewItem?.skinFileModifiedAt ?: 0L
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Chưa có tài khoản bản quyền vẫn chơi được bằng tên tự đặt. Không đồng bộ skin/thành tựu online.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (offlinePreviewItem?.hasSkinFile == true) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Đang hiện mặt từ file skin đã lưu của ${offlinePreviewItem.username}.",
                                fontSize = 11.sp, color = Color(0xFFFFB3C6)
                            )
                        }
                    }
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
                    val name = controller.useOfflineName(offlineName)
                    offlineName = name
                    controller.toast("Đã dùng tên offline: $name")
                    controller.log("Đặt tên offline: $name")
                }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val name = ZalithMappings.sanitizeAccountName(offlineName)
                        offlineName = name
                        controller.saveOfflineNameAsLocalAccount(name)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Lưu tên offline thành tài khoản") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        // Gắn tên vừa nhập làm offline đang dùng trước khi chọn
                        // ảnh, để skin nhập vào đúng tài khoản Local của tên đó.
                        val name = controller.useOfflineName(offlineName)
                        offlineName = name
                        skinPicker.launch("image/png")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Chọn ảnh skin offline (PNG)…") }
                if (controller.skinImportMessage.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        controller.skinImportMessage,
                        fontSize = 12.sp, color = Color(0xFFFFB3C6)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Lưu tên offline là chuyển game sang chế độ Offline ngay, kể cả khi đã liên kết Microsoft. " +
                        "Bấm “Lưu tên offline thành tài khoản” để tạo/cập nhật tài khoản Local trong Room cho tên này. " +
                        "Skin chọn ở đây được chép vào thư mục skin của app cho tài khoản Local đó và launcher sẽ nạp qua " +
                        "OfflineYggdrasilServer (authlib-injector) khi chơi bằng đúng tài khoản — ảnh phải là PNG chuẩn " +
                        "Minecraft 64x64 (hoặc 64x32), tối đa 2MB. Skin Microsoft vẫn tự tải khi đăng nhập Microsoft.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // Phase 10: danh sách mọi tài khoản trong Room, thẻ Ellen tự vẽ.
    SettingsCard("Tài khoản của bạn") {
        val activeDescription = when {
            isMicrosoftMode && msAccount != null -> "Microsoft — ${msAccount.username}"
            isMicrosoftMode -> "Microsoft (sẽ chọn hồ sơ còn hạn khi chơi)"
            activeLocalItem != null -> "Offline (Local) — ${activeLocalItem.username}"
            else -> "Offline mặc định — ${settings.offlineName}"
        }
        Text(
            "Đang dùng: $activeDescription",
            fontSize = 13.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Chuyển sang dùng chỉ đổi người đang chơi, không xoá tài khoản nào. " +
                "Xoá sẽ xoá tài khoản đó khỏi app kèm token/file skin/cape của nó.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isMicrosoftMode) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { controller.activateOfflineDefault() },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Chuyển về offline mặc định (giữ hồ sơ Microsoft)") }
        }
        Spacer(Modifier.height(10.dp))
        when {
            !controller.storedAccountsLoaded -> Text(
                "Đang tải danh sách tài khoản…",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            accounts.isEmpty() -> Text(
                "Chưa có tài khoản nào được lưu trong app. Đăng nhập Microsoft ở thẻ trên, " +
                    "hoặc bấm “Lưu tên offline thành tài khoản” ở thẻ Offline để tạo tài khoản Local.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> {
                accounts.forEach { item ->
                    StoredAccountCard(
                        item = item,
                        isActive = isItemActive(item),
                        onActivate = { controller.activateStoredAccount(item.uniqueUUID) },
                        onDeleteRequest = { accountPendingDelete = item }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
    }

    accountPendingDelete?.let { item ->
        val active = isItemActive(item)
        AlertDialog(
            onDismissRequest = { accountPendingDelete = null },
            title = { Text("Xoá tài khoản ${item.username}?") },
            text = {
                Text(
                    "Tài khoản ${if (item.isMicrosoft) "Microsoft" else "offline"} này sẽ bị xoá khỏi app, " +
                        "kèm token (nếu có) và file skin/cape của nó" +
                        (if (active) ". Tài khoản đang dùng sẽ rơi về offline mặc định" else "") +
                        ". Hành động này không hoàn tác được."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    accountPendingDelete = null
                    controller.deleteStoredAccount(item.uniqueUUID)
                }) { Text("Xoá hẳn", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { accountPendingDelete = null }) { Text("Huỷ") }
            }
        )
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

/** Thẻ một tài khoản đã lưu trong danh sách Phase 10 (kiểu Ellen tự vẽ, không bê UI Zalith). */
@Composable
private fun StoredAccountCard(
    item: StoredAccountListItem,
    isActive: Boolean,
    onActivate: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val borderColor = if (isActive) {
        Color(0xFFFF3B6B)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkinFacePreview(
            skinFilePath = item.takeIf { it.hasSkinFile }?.skinFilePath,
            skinFileModifiedAt = item.skinFileModifiedAt,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.username,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TagChip(
                    when {
                        item.isMicrosoft -> "Microsoft"
                        item.isLocal -> "Offline (Local)"
                        else -> item.accountTypeTag.ifBlank { "Khác" }
                    }
                )
                if (isActive) {
                    Spacer(Modifier.width(6.dp))
                    TagChip("Đang dùng", container = Color(0xFF2E7D32))
                }
            }
            Spacer(Modifier.height(2.dp))
            SelectionContainer {
                Text(
                    "UUID: ${shortProfileUuid(item.profileId)}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.isMicrosoft) {
                Text(
                    "Hạn token: ${formatTokenExpiry(item.expiresAt)} • " +
                        if (item.tokenUsableAtLoad) {
                            "còn hạn"
                        } else {
                            "đã hết hạn — app sẽ thử làm mới khi chơi"
                        },
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (item.isLocal) {
                Text(
                    if (item.hasSkinFile) {
                        "Đã có skin offline trên máy" +
                            when (item.skinModelTypeName.uppercase()) {
                                "ALEX" -> " • mẫu tay thon (slim)"
                                "STEVE" -> " • mẫu tay thường"
                                else -> ""
                            }
                    } else {
                        "Chưa có skin offline"
                    },
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onActivate, enabled = !isActive) {
                    Text(if (isActive) "Đang dùng" else "Chuyển sang dùng")
                }
                OutlinedButton(onClick = onDeleteRequest) {
                    Text("Xoá", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** UUID rút gọn cho thẻ tài khoản: 8 ký tự đầu … 4 ký tự cuối sau khi bỏ dấu gạch/ngoặc. */
private fun shortProfileUuid(profileId: String): String {
    val raw = ZalithMappings.normalizeProfileId(profileId).ifBlank { profileId.trim() }
    return if (raw.length >= 12) {
        "${raw.take(8)}…${raw.takeLast(4)}"
    } else {
        raw.ifBlank { "—" }
    }
}

/** Ngày giờ hết hạn token Microsoft để hiện trên thẻ (0/không có hạn -> "không rõ"). */
private fun formatTokenExpiry(expiresAt: Long): String {
    if (expiresAt <= 0L) return "không rõ"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(expiresAt))
}

/**
 * Mặt trước của file skin trên đĩa (crop vùng đầu 8x8 theo đúng hàm thuần
 * [ZalithMappings.skinFaceCrop]) nếu file tồn tại và đúng chuẩn 64x64/64x32
 * trong giới hạn 2MB; ngược lại hiện mặt vẽ sẵn. Giải mã chạy IO bằng
 * BitmapFactory với bounds trước, ảnh hiển thị FilterQuality.None cho sắc nét.
 */
@Composable
private fun SkinFacePreview(
    skinFilePath: String?,
    skinFileModifiedAt: Long = 0L,
    modifier: Modifier = Modifier.size(72.dp)
) {
    val faceBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = skinFilePath,
        key2 = skinFileModifiedAt
    ) {
        value = if (skinFilePath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    val file = File(skinFilePath)
                    if (!file.exists() || file.length() <= 0L) {
                        null
                    } else {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                        val crop = ZalithMappings.skinFaceCrop(bounds.outWidth, bounds.outHeight)
                        val problem = ZalithMappings.skinImageProblem(
                            file.length(), bounds.outWidth, bounds.outHeight
                        )
                        if (crop == null || problem != null) {
                            null
                        } else {
                            val decoded = BitmapFactory.decodeFile(file.absolutePath)
                            if (decoded == null) {
                                null
                            } else {
                                val face = Bitmap.createBitmap(
                                    decoded, crop.x, crop.y, crop.width, crop.height
                                )
                                val result = face.asImageBitmap()
                                if (face !== decoded) decoded.recycle()
                                result
                            }
                        }
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
    if (faceBitmap != null) {
        Image(
            bitmap = faceBitmap!!,
            contentDescription = "Mặt nhân vật từ file skin đã lưu",
            modifier = modifier,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.None
        )
    } else {
        SkinFace(modifier = modifier)
    }
}

/** Mặt skin pixel tự vẽ: tóc sẫm với điểm nhấn hồng, mắt đỏ. */
@Composable
private fun SkinFace(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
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
