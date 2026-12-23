package com.israadev.nuxlauncher.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.multiplayer.MultiplayerResult
import com.israadev.nuxlauncher.core.multiplayer.MultiplayerService
import com.israadev.nuxlauncher.core.multiplayer.MultiplayerServices
import com.israadev.nuxlauncher.core.multiplayer.RoomCode
import com.israadev.nuxlauncher.core.multiplayer.RoomConnectionState
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberField
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.launch

// =============================================================================
// MULTIPEMAIN / ROOM
//   Buat room, gabung dengan kode, salin kode, status koneksi, dan keluar.
//   Transportnya abstrak (MultiplayerService). Bila belum ada, layar tetap
//   tampil tetapi setiap aksi menjawab dengan alasan yang jelas - tidak pernah
//   menampilkan koneksi palsu.
// =============================================================================

/**
 * Layar Room. [service] bisa diganti tes/pratinjau; bawaannya dari
 * [MultiplayerServices] (tidak tersedia sampai ada transport nyata).
 */
@Composable
fun MultiplayerScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    service: MultiplayerService = remember { MultiplayerServices.current() }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by service.status.collectAsState()
    val account by AccountManager.currentAccount.collectAsState()

    var playerName by rememberSaveable { mutableStateOf("") }
    var roomInput by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var localInfo by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // Nama pemain diisi dari akun aktif sekali saja; pengguna tetap bisa mengubahnya.
    LaunchedEffect(account?.username) {
        if (playerName.isBlank()) playerName = account?.username.orEmpty()
    }

    fun start(block: suspend () -> MultiplayerResult) {
        if (busy) return
        localError = null
        localInfo = null
        if (!RoomCode.isValidName(playerName)) {
            localError = "Nama pemain harus 1-${RoomCode.MAX_NAME} karakter."
            return
        }
        busy = true
        scope.launch {
            try {
                when (val result = block()) {
                    is MultiplayerResult.Ok -> localInfo = "Room ${RoomCode.grouped(result.roomCode)} siap."
                    is MultiplayerResult.Error -> localError = result.message
                }
            } catch (t: Throwable) {
                // Transport pihak ketiga tidak boleh menjatuhkan layar.
                localError = t.message ?: "Aksi room gagal."
            } finally {
                busy = false
            }
        }
    }

    val errorMessage = localError ?: status.message.takeIf { status.state == RoomConnectionState.FAILED }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Layar lebar (HP miring/tablet): formulir dan panduan berdampingan.
        val wide = maxWidth >= 720.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .amberGlass(CircleShape)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        description = "Kembali ke Home",
                        onClick = onNavigateBack
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.Groups,
                        contentDescription = null,
                        tint = AmberUi.AccentSoft,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.padding(end = 12.dp)) {
                        Text(
                            text = "Multipemain",
                            color = AmberUi.Text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "Room lewat kode",
                            color = AmberUi.TextDim,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                RoomStatusChip(status.state)
            }

            Spacer(Modifier.height(12.dp))

            if (errorMessage != null) {
                ToolBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    title = "Room belum tersambung",
                    message = errorMessage,
                    accent = AmberUi.Danger,
                    onDismiss = {
                        localError = null
                        localInfo = null
                        // Kembali ke IDLE supaya pesan gagal dari service tidak muncul lagi.
                        scope.launch { service.leaveRoom() }
                    }
                )
                Spacer(Modifier.height(10.dp))
            } else if (localInfo != null) {
                ToolBanner(
                    icon = Icons.Outlined.WifiTethering,
                    title = "Berhasil",
                    message = localInfo.orEmpty(),
                    onDismiss = { localInfo = null }
                )
                Spacer(Modifier.height(10.dp))
            }

            if (status.state == RoomConnectionState.CONNECTING) {
                ToolBusy("Menyambungkan ke room...")
                Spacer(Modifier.height(10.dp))
            }

            if (!service.isAvailable) {
                ToolBanner(
                    icon = Icons.Outlined.Router,
                    title = "Transport room belum tersedia",
                    message = "Launcher ini belum membawa mesin room. Kamu tetap bisa menyiapkan nama dan kode; " +
                        "aksi buat/gabung akan menjelaskan apa yang kurang."
                )
                Spacer(Modifier.height(10.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (status.isConnected) {
                    ConnectedRoomCard(
                        statusCode = status.roomCode.orEmpty(),
                        playerCount = status.playerCount,
                        busy = busy,
                        onCopy = {
                            copyRoomCode(context, status.roomCode.orEmpty())
                            localInfo = "Kode room disalin."
                        },
                        onLeave = {
                            scope.launch {
                                busy = true
                                try {
                                    service.leaveRoom()
                                    localInfo = "Kamu keluar dari room."
                                    localError = null
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    )
                } else {
                    if (wide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            RoomFormCard(
                                playerName = playerName,
                                onNameChange = { playerName = it },
                                roomInput = roomInput,
                                onRoomChange = { roomInput = it },
                                busy = busy,
                                canJoin = RoomCode.isValid(roomInput),
                                onCreate = { start { service.createRoom(RoomCode.normalizeName(playerName)) } },
                                onJoin = {
                                    start { service.joinRoom(roomInput, RoomCode.normalizeName(playerName)) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HowToCard(modifier = Modifier.weight(1f))
                        }
                    } else {
                        RoomFormCard(
                            playerName = playerName,
                            onNameChange = { playerName = it },
                            roomInput = roomInput,
                            onRoomChange = { roomInput = it },
                            busy = busy,
                            canJoin = RoomCode.isValid(roomInput),
                            onCreate = { start { service.createRoom(RoomCode.normalizeName(playerName)) } },
                            onJoin = {
                                start { service.joinRoom(roomInput, RoomCode.normalizeName(playerName)) }
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        HowToCard()
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RoomStatusChip(state: RoomConnectionState) {
    val (label, tone) = when (state) {
        RoomConnectionState.IDLE -> "Belum masuk room" to AmberUi.TextDim
        RoomConnectionState.CONNECTING -> "Menyambungkan..." to AmberUi.AccentSoft
        RoomConnectionState.CONNECTED -> "Tersambung" to AmberUi.AccentSoft
        RoomConnectionState.FAILED -> "Gagal" to AmberUi.Danger
    }
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .amberGlass(CircleShape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(tone, CircleShape)
        )
        Text(text = label, color = AmberUi.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun RoomFormCard(
    playerName: String,
    onNameChange: (String) -> Unit,
    roomInput: String,
    onRoomChange: (String) -> Unit,
    busy: Boolean,
    canJoin: Boolean,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(16.dp)
    ) {
        Text("Nama pemain", color = AmberUi.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        AmberField(
            value = playerName,
            onValueChange = { if (it.length <= RoomCode.MAX_NAME) onNameChange(it) },
            placeholder = "Nama di room",
            icon = Icons.Outlined.Person
        )

        Spacer(Modifier.height(14.dp))
        Text("Gabung dengan kode", color = AmberUi.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        AmberField(
            value = roomInput,
            onValueChange = { onRoomChange(it) },
            placeholder = "ABC-DEF",
            icon = Icons.Outlined.Router
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (roomInput.isBlank()) {
                "${RoomCode.LENGTH} karakter, tanpa huruf I/O/0/1."
            } else if (canJoin) {
                "Kode siap: ${RoomCode.grouped(roomInput)}"
            } else {
                "Kode belum lengkap/valid."
            },
            color = if (roomInput.isNotBlank() && !canJoin) AmberUi.Danger else AmberUi.TextDim,
            fontSize = 11.5.sp
        )

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmberButton(
                text = if (busy) "Menyiapkan..." else "Buat room",
                onClick = onCreate,
                enabled = !busy,
                modifier = Modifier.weight(1f),
                icon = "plus"
            )
            AmberButton(
                text = "Gabung",
                onClick = onJoin,
                enabled = !busy && canJoin,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Ghost,
                icon = "chev_right"
            )
        }
    }
}

@Composable
private fun ConnectedRoomCard(
    statusCode: String,
    playerCount: Int,
    busy: Boolean,
    onCopy: () -> Unit,
    onLeave: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("KODE ROOM", color = AmberUi.TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = RoomCode.grouped(statusCode),
            color = AmberUi.Text,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (playerCount > 1) "$playerCount pemain di room" else "Bagikan kode ini ke temanmu",
            color = AmberUi.TextDim,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmberButton(
                text = "Salin kode",
                onClick = onCopy,
                style = AmberButtonStyle.Ghost,
                icon = "copy",
                modifier = Modifier.weight(1f)
            )
            AmberButton(
                text = "Keluar",
                onClick = onLeave,
                enabled = !busy,
                style = AmberButtonStyle.Danger,
                icon = "close",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HowToCard(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(16.dp)
    ) {
        Text("Cara bermain", color = AmberUi.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        listOf(
            "1. Satu orang menekan Buat room dan mendapat kode.",
            "2. Teman mengetik kode itu lalu menekan Gabung.",
            "3. Kode hanya berlaku selama room-nya hidup."
        ).forEach { line ->
            Text(line, color = AmberUi.TextDim, fontSize = 12.5.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Mode ini memakai transport yang dipasang launcher; tanpa transport, room tidak bisa dibuat.",
            color = AmberUi.TextDim,
            fontSize = 11.5.sp,
            lineHeight = 16.sp
        )
    }
}

/** Menyalin kode room ke papan klip sistem. */
private fun copyRoomCode(context: Context, code: String) {
    if (code.isBlank()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Kode room", RoomCode.grouped(code)))
    Toast.makeText(context, "Kode room disalin", Toast.LENGTH_SHORT).show()
}
