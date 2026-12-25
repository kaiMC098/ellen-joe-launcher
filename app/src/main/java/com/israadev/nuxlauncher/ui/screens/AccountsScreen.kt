package com.israadev.nuxlauncher.ui.screens

import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.cos
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlin.math.roundToInt
import okhttp3.Request
import okhttp3.OkHttpClient
import com.israadev.nuxlauncher.core.network.HttpClients
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import com.israadev.nuxlauncher.ui.theme.amberGlass
import com.israadev.nuxlauncher.ui.theme.AmberUi
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import android.graphics.BitmapFactory
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import android.graphics.Bitmap
import com.israadev.nuxlauncher.core.skin.SkinUtils
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.core.account.elyby.ElyByAuthService
import com.israadev.nuxlauncher.core.account.elyby.ElyByTwoFactorRequiredException
import com.israadev.nuxlauncher.core.account.microsoft.MicrosoftAuthService
import com.israadev.nuxlauncher.core.account.microsoft.MicrosoftDeviceCode
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.wardrobe.SavedSkin
import com.israadev.nuxlauncher.core.wardrobe.SkinModel
import com.israadev.nuxlauncher.core.wardrobe.WardrobeState
import com.israadev.nuxlauncher.core.wardrobe.WardrobeStorage
import com.israadev.nuxlauncher.core.wardrobe.WardrobeStore
import com.israadev.nuxlauncher.core.wardrobe.WardrobeStore.AddSkinResult
import com.israadev.nuxlauncher.ui.components.*
import com.israadev.nuxlauncher.ui.dialogs.NuxMicrosoftAuthDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxWardrobeDialog
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import com.israadev.nuxlauncher.ui.components.AmberSpinner

/**
 * Layar Akun gaya baru: kiri daftar akun berupa kartu panjang (ketuk untuk berganti, akun aktif
 * diberi lencana "Aktif"), kanan detail akun terpilih dengan pratinjau skin 3D yang ringan (diam, bisa diputar manual).
 * Tombol tambah akun ada di kanan atas, navigasi di pil kiri atas yang sama dengan layar lain.
 */
@Composable
fun AccountsScreen(
    onNavigateBack: () -> Unit,
    onOpenMods: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val accounts by AccountManager.accounts.collectAsState()
    val currentAccount by AccountManager.currentAccount.collectAsState()

    var showAddAccountDialog by remember { mutableStateOf(false) }
    var accountToDelete by remember { mutableStateOf<UserAccount?>(null) }
    var accountForWardrobe by remember { mutableStateOf<UserAccount?>(null) }
    var refreshing by remember { mutableStateOf(false) }

    // Wardrobe lokal: daftar skin tersimpan dan jubah terpilih disimpan lewat WardrobeStore murni Kotlin.
    // Daftar dimuat di thread IO supaya layar tidak menunggu, dengan keadaan memuat/gagal yang terlihat.
    val wardrobeStore = remember(context) {
        WardrobeStore(
            storage = PrefsWardrobeStorage(context),
            allowedCapeIds = SkinUtils.PRESET_CAPES.map { it.id }.toSet()
        )
    }
    var wardrobeUi by remember { mutableStateOf<WardrobeUi>(WardrobeUi.Loading) }
    var wardrobeReloadKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(wardrobeStore, wardrobeReloadKey) {
        wardrobeUi = WardrobeUi.Loading
        wardrobeUi = withContext(Dispatchers.IO) {
            runCatching { wardrobeStore.load() }.fold(
                onSuccess = { WardrobeUi.Ready(it) },
                onFailure = { WardrobeUi.Failed(it.message ?: "Gagal memuat wardrobe") }
            )
        }
    }

    fun persistWardrobe(next: WardrobeState) {
        if (wardrobeStore.save(next)) {
            wardrobeUi = WardrobeUi.Ready(next)
        } else {
            Toast.makeText(context, "Gagal menyimpan wardrobe", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Menyimpan skin akun ke daftar wardrobe (berkasnya tetap di tempatnya).
     * [silent] dipakai saat menyinkronkan hasil dialog Wardrobe lama agar skin impor otomatis
     * muncul di daftar tanpa Toast berulang bila berkas yang sama sudah tersimpan.
     */
    fun syncCurrentSkin(acc: UserAccount, silent: Boolean = false) {
        val ready = wardrobeUi as? WardrobeUi.Ready
        if (ready == null) {
            if (!silent) Toast.makeText(context, "Wardrobe belum siap", Toast.LENGTH_SHORT).show()
            return
        }
        val file = SkinUtils.resolveSkinFile(context, acc)
        if (file == null) {
            if (!silent) Toast.makeText(context, "Belum ada berkas skin untuk disimpan", Toast.LENGTH_SHORT).show()
            return
        }
        if (ready.state.savedSkins.any { it.filePath == file.absolutePath }) {
            if (!silent) Toast.makeText(context, "Skin ini sudah ada di wardrobe", Toast.LENGTH_SHORT).show()
            return
        }
        val now = System.currentTimeMillis()
        val entry = SavedSkin(
            id = "skin_$now",
            name = acc.username.ifBlank { "Skin" }.take(WardrobeStore.MAX_NAME_CHARS),
            model = SkinModel.fromId(acc.safeSkinModel) ?: SkinModel.CLASSIC,
            filePath = file.absolutePath,
            savedAt = now
        )
        when (val result = wardrobeStore.addSkin(ready.state, entry)) {
            is AddSkinResult.Added -> {
                persistWardrobe(result.state)
                if (!silent) Toast.makeText(context, "Skin disimpan ke wardrobe", Toast.LENGTH_SHORT).show()
            }

            is AddSkinResult.Rejected -> {
                if (!silent) Toast.makeText(context, wardrobeRejectMessage(result.reason), Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Memakai skin tersimpan ke akun. Akun Microsoft hanya melihatnya sebagai pratinjau lokal. */
    fun applySavedSkin(acc: UserAccount, skin: SavedSkin) {
        if (!File(skin.filePath).exists()) {
            Toast.makeText(context, "Berkas skin tidak ditemukan lagi", Toast.LENGTH_SHORT).show()
            return
        }
        if (acc.safeAccountType == "elyby") {
            Toast.makeText(context, "Skin Ely.by dikelola di account.ely.by", Toast.LENGTH_SHORT).show()
            return
        }
        val updated = acc.copy(customSkinPath = skin.filePath, skinModel = skin.model.id)
        SkinUtils.invalidateHeadCache(acc.id)
        AccountManager.updateAccount(context, updated)
        AccountManager.selectAccount(updated)
        Toast.makeText(context, "Skin \"${skin.name}\" diterapkan", Toast.LENGTH_SHORT).show()
    }

    fun deleteSavedSkin(skinId: String) {
        // Akun Ely.by tidak mengelola skin/jubah lokal, jadi tidak boleh menghapus entri bersama.
        if (currentAccount?.safeAccountType == "elyby") {
            Toast.makeText(context, "Skin Ely.by dikelola di account.ely.by", Toast.LENGTH_SHORT).show()
            return
        }
        val ready = wardrobeUi as? WardrobeUi.Ready ?: return
        persistWardrobe(wardrobeStore.removeSkin(ready.state, skinId))
    }

    fun selectWardrobeCape(acc: UserAccount, capeId: String) {
        val ready = wardrobeUi as? WardrobeUi.Ready ?: return
        val next = wardrobeStore.selectCape(ready.state, capeId)
        if (next == null) {
            Toast.makeText(context, "Áo choàng tidak dikenal", Toast.LENGTH_SHORT).show()
            return
        }
        persistWardrobe(next)
        when (acc.safeAccountType) {
            // Hanya akun offline yang memakai berkas jubah lokal; akun resmi memakai sistem penyedianya.
            "offline" -> coroutineScope.launch {
                val file = SkinUtils.applyPresetCape(context, acc.id, capeId)
                val updated = acc.copy(customCapePath = file?.absolutePath)
                AccountManager.updateAccount(context, updated)
                if (currentAccount?.id == updated.id) AccountManager.selectAccount(updated)
            }

            "microsoft" -> Toast.makeText(
                context,
                "Áo choàng resmi Microsoft diatur lewat Wardrobe (Minecraft.net)",
                Toast.LENGTH_SHORT
            ).show()

            "elyby" -> Toast.makeText(
                context,
                "Áo choàng Ely.by diatur di account.ely.by",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openWardrobe(acc: UserAccount) {
        val allowed = acc.safeAccountType == "microsoft" || acc.safeAccountType == "offline"
        if (allowed) {
            accountForWardrobe = acc
        } else {
            Toast.makeText(
                context,
                "Skin & Áo choàng akun Ely.by dikelola langsung di https://account.ely.by",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /** Panel detail akun dipakai ulang pada tata letak sempit (bertumpuk) dan lebar (berdampingan). */
    @Composable
    fun DetailPanel(acc: UserAccount, panelModifier: Modifier = Modifier) {
        AccountDetailCard(
            account = acc,
            refreshing = refreshing,
            wardrobe = wardrobeUi,
            onRetryWardrobe = { wardrobeReloadKey++ },
            onOpenWardrobe = { openWardrobe(acc) },
            onSaveSkin = { syncCurrentSkin(acc) },
            onApplySkin = { applySavedSkin(acc, it) },
            onDeleteSkin = { deleteSavedSkin(it.id) },
            onSelectCape = { selectWardrobeCape(acc, it) },
            onEdit = { openWardrobe(acc) },
            onOpenSkin = { openWardrobe(acc) },
            onRefresh = {
                val accType = acc.safeAccountType
                if (accType != "microsoft" && accType != "elyby") return@AccountDetailCard
                coroutineScope.launch {
                    refreshing = true
                    val refreshResult = if (accType == "elyby") {
                        ElyByAuthService.refreshElyByAccount(acc)
                    } else {
                        MicrosoftAuthService.refreshMicrosoftAccount(acc)
                    }
                    refreshResult
                        .onSuccess { fresh ->
                            AccountManager.updateAccount(context, fresh)
                            if (accType == "microsoft") SkinUtils.refreshMojangTextures(fresh.uuid)
                            Toast.makeText(context, "Login berhasil disegarkan", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { e ->
                            Toast.makeText(
                                context,
                                e.message ?: "Gagal menyegarkan login",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    refreshing = false
                }
            },
            onDelete = { accountToDelete = acc },
            modifier = panelModifier
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)
    ) {
        // Baris atas: navigasi di kiri, tambah akun di kanan
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmberNavPill(
                active = "accounts",
                activeLabel = "Akun",
                onBack = onNavigateBack,
                onMods = onOpenMods,
                onAccounts = {},
                onSettings = onOpenSettings
            )
            Spacer(modifier = Modifier.weight(1f))
            AmberPillButton(
                text = "Tambah akun",
                icon = Icons.Outlined.Add,
                onClick = { showAddAccountDialog = true }
            )
        }

        if (accounts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        tint = AmberUi.TextDim,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Belum ada akun",
                        color = AmberUi.Text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tambahkan akun Offline, Microsoft, atau Ely.by.",
                        color = AmberUi.TextDim,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // HP: daftar akun mendatar di atas, detail/wardrobe memakai lebar penuh di bawah.
                // Layar lebar: daftar di kiri, detail di kanan.
                val narrow = maxWidth < 620.dp
                if (narrow) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 2.dp)
                        ) {
                            items(accounts, key = { it.id }) { acc ->
                                Box(modifier = Modifier.width(200.dp)) {
                                    AccountListCard(
                                        account = acc,
                                        isCurrent = acc.id == currentAccount?.id,
                                        onClick = { AccountManager.selectAccount(acc) }
                                    )
                                }
                            }
                        }
                        val acc = currentAccount
                        if (acc != null) {
                            DetailPanel(acc, Modifier.weight(1f).fillMaxWidth())
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(accounts, key = { it.id }) { acc ->
                                AccountListCard(
                                    account = acc,
                                    isCurrent = acc.id == currentAccount?.id,
                                    onClick = { AccountManager.selectAccount(acc) }
                                )
                            }
                        }
                        val acc = currentAccount
                        if (acc != null) {
                            DetailPanel(acc, Modifier.weight(1.7f).fillMaxHeight())
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1.7f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Pilih akun untuk bermain",
                                    color = AmberUi.TextDim,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // DIALOG: SKIN & JUBAH
    if (accountForWardrobe != null) {
        NuxWardrobeDialog(
            account = accountForWardrobe!!,
            onDismissRequest = { accountForWardrobe = null },
            onSaved = {
                val saved = accountForWardrobe
                accountForWardrobe = null
                if (saved != null) syncCurrentSkin(saved, silent = true)
            }
        )
    }

    // DIALOG: TAMBAH AKUN
    if (showAddAccountDialog) {
        AddAccountModal(
            onDismiss = { showAddAccountDialog = false },
            onAccountAdded = { newAcc ->
                AccountManager.addAccount(context, newAcc)
                Toast.makeText(context, "Akun ${newAcc.username} berhasil ditambahkan!", Toast.LENGTH_SHORT).show()
                showAddAccountDialog = false
            }
        )
    }

    // DIALOG: KONFIRMASI HAPUS
    if (accountToDelete != null) {
        DeleteAccountDialog(
            target = accountToDelete!!,
            onDismiss = { accountToDelete = null }
        )
    }
}

/** Kartu satu akun di daftar kiri: avatar bulat, nama, jenis akun, dan lencana "Aktif". */
@Composable
private fun AccountListCard(
    account: UserAccount,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (isCurrent) {
                    Modifier
                        .background(AmberUi.SurfaceRaised, shape)
                        .border(1.5.dp, AmberUi.OutlineStrong, shape)
                } else {
                    Modifier.amberGlass(shape)
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NuxAccountAvatar(
            account = account,
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account.username,
                color = AmberUi.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = acctTypeLabel(account.safeAccountType),
                color = AmberUi.TextDim,
                fontSize = 14.sp,
                maxLines = 1
            )
        }
        if (isCurrent) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(CircleShape)
                    .background(AmberUi.AccentBrush, CircleShape)
                    .border(1.dp, AmberUi.AccentEdge, CircleShape)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = AmberUi.Text,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Aktif",
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/** Kartu detail akun aktif: pratinjau skin di kiri, info/aksi atau wardrobe di kanan. */
@Composable
private fun AccountDetailCard(
    account: UserAccount,
    refreshing: Boolean,
    wardrobe: WardrobeUi,
    onRetryWardrobe: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onSaveSkin: () -> Unit,
    onApplySkin: (SavedSkin) -> Unit,
    onDeleteSkin: (SavedSkin) -> Unit,
    onSelectCape: (String) -> Unit,
    onEdit: () -> Unit,
    onOpenSkin: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val launcherSettings by SettingsManager.settings.collectAsState()
    val shape = RoundedCornerShape(30.dp)
    val type = account.safeAccountType
    val needsRefresh = type == "microsoft" && MicrosoftAuthService.needsRefresh(account)
    val (statusText, statusColor) = when {
        type == "offline" -> "Offline" to AmberUi.TextDim
        needsRefresh -> "Perlu disegarkan" to NuxColors.Amber
        else -> "Tersambung" to AmberUi.AccentSoft
    }
    // Tab kanan: profil akun (info & aksi) atau wardrobe (skin tersimpan & jubah).
    var detailTab by rememberSaveable(account.id) { mutableStateOf(AccountDetailTab.PROFILE) }

    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .amberGlass(shape)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        val stacked = maxWidth < 620.dp

        // Pratinjau skin: gambar diam, tanpa animasi dan tanpa WebView supaya ringan.
        // Ini juga pratinjau skin akun yang dipakai bagian wardrobe.
        @Composable
        fun PreviewBox(previewModifier: Modifier) {
            Box(
                modifier = previewModifier,
                contentAlignment = Alignment.Center
            ) {
                AccountSkinPreview(
                    account = account,
                    animationEnabled = launcherSettings.skinAnimationEnabled,
                    animationPose = launcherSettings.skinAnimationPose,
                    uiAnimations = launcherSettings.uiAnimations,
                    lowEndMode = launcherSettings.lowEndMode,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        @Composable
        fun DetailColumn(colModifier: Modifier) {
            Column(modifier = colModifier) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.username,
                        color = AmberUi.Text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Akun aktif untuk bermain",
                        color = AmberUi.TextDim,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AmberRoundIcon(
                    icon = Icons.Outlined.Edit,
                    description = "Ubah skin & jubah",
                    onClick = onEdit
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingChip(
                    text = "Profil",
                    selected = detailTab == AccountDetailTab.PROFILE,
                    onClick = { detailTab = AccountDetailTab.PROFILE }
                )
                SettingChip(
                    text = "Wardrobe",
                    selected = detailTab == AccountDetailTab.WARDROBE,
                    onClick = { detailTab = AccountDetailTab.WARDROBE }
                )
            }

            if (detailTab == AccountDetailTab.PROFILE) {
                Spacer(modifier = Modifier.height(6.dp))
                AccountInfoRow(label = "Jenis akun") {
                    Text(
                        text = acctTypeLabel(type),
                        color = AmberUi.Text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
                AccountInfoRow(label = "Status login") {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(statusColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusText,
                        color = AmberUi.Text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
                AccountInfoRow(label = "Skin", onClick = onOpenSkin) {
                    Text(
                        text = if (account.safeSkinModel == "slim") "Slim" else "Klasik",
                        color = AmberUi.Text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = AmberUi.TextDim,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AmberPillButton(
                        text = if (refreshing) "Menyegarkan..." else "Segarkan login",
                        icon = Icons.Outlined.Refresh,
                        filled = false,
                        enabled = (type == "microsoft" || type == "elyby") && !refreshing,
                        onClick = onRefresh
                    )
                    AmberPillButton(
                        text = "Hapus akun",
                        icon = Icons.Outlined.Delete,
                        filled = false,
                        danger = true,
                        onClick = onDelete
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                WardrobeDetailSection(
                    account = account,
                    wardrobe = wardrobe,
                    onRetry = onRetryWardrobe,
                    onOpenWardrobe = onOpenWardrobe,
                    onSaveSkin = onSaveSkin,
                    onApplySkin = onApplySkin,
                    onDeleteSkin = onDeleteSkin,
                    onSelectCape = onSelectCape,
                    modifier = Modifier.weight(1f)
                )
            }
            }
        }

        if (stacked) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PreviewBox(Modifier.fillMaxWidth().height(140.dp))
                DetailColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PreviewBox(Modifier.weight(0.85f).fillMaxHeight())
                DetailColumn(
                    Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}

/**
 * Bagian wardrobe di kartu akun: daftar skin tersimpan (dengan keadaan memuat/kosong/gagal),
 * pemilihan jubah preset, dan catatan jujur bahwa jubah pihak ketiga tidak selalu tampil di game.
 * Pratinjau skin akun tampil di sebelah kiri kartu.
 */
@Composable
private fun WardrobeDetailSection(
    account: UserAccount,
    wardrobe: WardrobeUi,
    onRetry: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onSaveSkin: () -> Unit,
    onApplySkin: (SavedSkin) -> Unit,
    onDeleteSkin: (SavedSkin) -> Unit,
    onSelectCape: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val canEdit = account.safeAccountType == "microsoft" || account.safeAccountType == "offline"
    val selectedCape = (wardrobe as? WardrobeUi.Ready)?.state?.selectedCapeId

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Wardrobe",
                color = AmberUi.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            val count = (wardrobe as? WardrobeUi.Ready)?.state?.savedSkins?.size
            if (count != null) {
                Text(
                    text = "$count tersimpan",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingChip(
                text = Tr.t("Nhập skin"),
                selected = false,
                onClick = onOpenWardrobe,
                modifier = if (canEdit) Modifier.weight(1f) else Modifier.fillMaxWidth()
            )
            if (canEdit) {
                SettingChip(
                    text = Tr.t("Simpan skin"),
                    selected = false,
                    onClick = onSaveSkin,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (wardrobe) {
                WardrobeUi.Loading -> Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AmberSpinner(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = AmberUi.AccentSoft
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = Tr.t("Memuat wardrobe..."), color = AmberUi.TextDim, fontSize = 12.sp, maxLines = 1)
                }

                is WardrobeUi.Failed -> Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = wardrobe.message,
                        color = AmberUi.TextDim,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SettingChip(text = Tr.t("Coba lagi"), selected = false, onClick = onRetry)
                }

                is WardrobeUi.Ready -> if (wardrobe.state.savedSkins.isEmpty()) {
                    Text(
                        text = Tr.t("Belum ada skin tersimpan. Tekan Simpan skin untuk menyimpan skin akun ini."),
                        color = AmberUi.TextDim,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(wardrobe.state.savedSkins, key = { it.id }) { saved ->
                            SavedSkinRow(
                                skin = saved,
                                enabled = canEdit,
                                onApply = { onApplySkin(saved) },
                                onDelete = { onDeleteSkin(saved) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(text = Tr.t("Áo choàng"), color = AmberUi.TextDim, fontSize = 11.sp, maxLines = 1)
        Spacer(modifier = Modifier.height(4.dp))
        // Dua kolom terbungkus: semua preset terlihat tanpa geser buta di layar sempit.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkinUtils.PRESET_CAPES.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEach { preset ->
                        SettingChip(
                            text = preset.name,
                            selected = selectedCape == preset.id,
                            onClick = { onSelectCape(preset.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Áo choàng preset hanya pratinjau lokal. Di server, jubah pihak ketiga tampil hanya bila akun atau proxy/server mendukungnya (mis. Ely.by atau skin proxy). Akun Microsoft resmi memakai jubah Minecraft.net lewat Wardrobe.",
            color = AmberUi.TextDim,
            fontSize = 10.5.sp,
            lineHeight = 14.sp
        )
    }
}

/** Satu baris skin tersimpan: ketuk untuk memakai, ikon tempat sampah untuk menghapus. */
@Composable
private fun SavedSkinRow(
    skin: SavedSkin,
    enabled: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .clickable(enabled = enabled) { onApply() }
            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            tint = AmberUi.AccentSoft,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = skin.name,
            color = AmberUi.Text,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = skin.model.label,
            color = AmberUi.TextDim,
            fontSize = 10.sp,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled) { onDelete() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = "Hapus skin tersimpan",
                tint = AmberUi.TextDim,
                modifier = Modifier.size(15.dp).alpha(if (enabled) 1f else 0.35f)
            )
        }
    }
}

/** Satu baris info (label redup di kiri, nilai di kanan) dengan garis pemisah di atasnya. */
@Composable
private fun AccountInfoRow(
    label: String,
    onClick: (() -> Unit)? = null,
    value: @Composable RowScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AmberUi.Border)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = AmberUi.TextDim,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f)
        )
        value()
    }
}

/** Hasil memuat skin untuk pratinjau: gambar, model lengan dari server (bila diketahui), dan perlu dicoba lagi. */
private class PreviewSkin(val image: ImageBitmap?, val slim: Boolean?, val retry: Boolean)

// Jeda antar percobaan ulang selama pratinjau masih tampil (Session Server bisa menolak sementara)
private val PREVIEW_RETRY_DELAYS_MS = longArrayOf(10_000L, 20_000L, 45_000L, 90_000L)

private fun steveBitmap(context: android.content.Context): ImageBitmap? = runCatching {
    context.assets.open("steve.png").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
}.getOrNull()

private suspend fun loadPreviewSkin(
    context: android.content.Context,
    account: UserAccount,
    forHome: Boolean
): PreviewSkin = withContext(Dispatchers.IO) {
    var slim: Boolean? = null
    var retry = false
    val loaded = runCatching {
        val updated = SkinUtils.ensureSkinAndCapeCached(context, account)
        val local = SkinUtils.resolveSkinFile(context, updated)
        var bmp: Bitmap? = if (local != null) BitmapFactory.decodeFile(local.absolutePath) else null
        if (bmp == null && account.safeAccountType == "microsoft" && account.uuid.isNotBlank()) {
            // Skin resmi dari Mojang, disimpan di perangkat sehingga tidak hilang saat jaringan bermasalah
            val textures = SkinUtils.ensureMojangTextures(context, account)
            slim = textures.slim
            retry = !textures.complete
            bmp = textures.skin?.let { BitmapFactory.decodeFile(it.absolutePath) }
            if (bmp == null) {
                // Cadangan terakhir: layanan pihak ketiga
                val req = Request.Builder().url("https://mc-heads.net/skin/${account.uuid}").build()
                bmp = HttpClients.base.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        resp.body?.bytes()?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    } else null
                }
            }
        }
        bmp?.asImageBitmap()
    }.getOrNull()
    // Di Home skin yang tidak ada (belum diunduh / tanpa jaringan) diganti Steve bawaan, supaya figurnya tetap tampil
    PreviewSkin(loaded ?: if (forHome) steveBitmap(context) else null, slim, retry)
}

/**
 * Pratinjau skin 3D yang ringan: enam kotak (kepala, badan, dua tangan, dua kaki) digambar langsung
 * dari berkas skin di Canvas, lengkap dengan lapisan luarnya. Diam saja (tanpa putar otomatis dan
 * tanpa animasi), tetapi bisa diputar dengan menggeser ke kiri atau kanan. Tanpa WebView.
 * Akun Microsoft yang belum punya berkas lokal mengunduh skinnya sekali dari mc-heads.net.
 * Áo choàng ikut digambar di punggung (geser untuk melihatnya dari belakang). Akun Microsoft memakai jubah
 * aktifnya di server Mojang, yaitu yang juga muncul di dalam game; akun lain memakai jubah lokalnya.
 */
@Composable
internal fun AccountSkinPreview(
    account: UserAccount,
    modifier: Modifier = Modifier,
    forHome: Boolean = false,
    // Pengali ukuran figur (1 = muat pas di ruangnya). Kaki tetap di tempat; figur tumbuh ke atas dan samping.
    scale: Float = 1f,
    animationEnabled: Boolean = true,
    animationPose: String = "idle",
    uiAnimations: Boolean = true,
    lowEndMode: Boolean = false
) {
    val context = LocalContext.current
    // Naik revisi = jubah diganti di wardrobe atau login disegarkan: muat ulang dari server
    val capeRevision by SkinUtils.capeRevision.collectAsState()
    // Model lengan dari server Mojang (null = pakai model yang tersimpan di akun)
    var remoteSlim by remember(account.id) { mutableStateOf<Boolean?>(null) }
    val skinState = produceState<ImageBitmap?>(
        initialValue = null,
        account.id,
        account.customSkinPath,
        account.skinModel,
        account.safeAccountType,
        capeRevision
    ) {
        // Skin Microsoft yang sudah tersimpan di perangkat tampil dulu tanpa menunggu jaringan
        if (account.safeAccountType == "microsoft") {
            val cached = withContext(Dispatchers.IO) {
                if (SkinUtils.resolveSkinFile(context, account) != null) {
                    null
                } else {
                    SkinUtils.cachedMojangSkin(context, account)
                        ?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
                        ?.asImageBitmap()
                }
            }
            if (cached != null) value = cached
        }
        // Server Mojang bisa menolak sementara (batas laju) atau tidak terjangkau: coba lagi beberapa kali
        var attempt = 0
        while (true) {
            val result = loadPreviewSkin(context, account, forHome)
            remoteSlim = result.slim
            if (result.image != null || value == null) value = result.image
            if (!result.retry || attempt >= PREVIEW_RETRY_DELAYS_MS.size) break
            delay(PREVIEW_RETRY_DELAYS_MS[attempt++])
        }
    }
    val skin = skinState.value
    val slim = remoteSlim ?: (account.safeSkinModel == "slim")

    // Áo choàng dimuat terpisah dari skin supaya skin tampil duluan
    val capeState = produceState<ImageBitmap?>(
        initialValue = null,
        account.id,
        account.customCapePath,
        account.safeAccountType,
        capeRevision
    ) {
        if (account.safeAccountType == "microsoft") {
            val cached = withContext(Dispatchers.IO) {
                SkinUtils.cachedMojangCape(context, account)
                    ?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
                    ?.asImageBitmap()
            }
            if (cached != null) value = cached
        }
        var attempt = 0
        while (true) {
            var retry = false
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val file = if (account.safeAccountType == "microsoft") {
                        val textures = SkinUtils.ensureMojangTextures(context, account)
                        retry = !textures.complete
                        textures.cape
                    } else {
                        SkinUtils.resolveCapeFile(context, account)
                    }
                    file?.takeIf { it.length() > 0 }
                        ?.let { BitmapFactory.decodeFile(it.absolutePath) }
                        ?.asImageBitmap()
                }.getOrNull()
            }
            if (!retry || attempt >= PREVIEW_RETRY_DELAYS_MS.size) break
            delay(PREVIEW_RETRY_DELAYS_MS[attempt++])
        }
    }
    val cape = capeState.value

    // Sudut putar: dibaca hanya saat menggambar, jadi menggeser tidak memicu komposisi ulang.
    // Figur mulai agak miring (0.5 rad), supaya terlihat bervolume, dan diam di sana sampai digeser.
    var angle by remember(account.id) { mutableFloatStateOf(0.5f) }
    val animActive = animationEnabled && uiAnimations && !lowEndMode
    val poseKey = skinPoseToAnimKey(animationPose)

    if (skin == null) {
        if (forHome) {
            // Home: kosong sebentar selama berkas dibaca (kepala kecil lalu berganti figur terasa berkedip)
            Box(modifier = modifier)
            return
        }
        // Belum ada berkas skin: tampilkan kepala saja
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            NuxAccountAvatar(
                account = account,
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
    } else {
        val skinModifier = modifier
            .padding(vertical = 6.dp)
            .pointerInput(account.id) {
                detectHorizontalDragGestures { _, dragX -> angle += dragX * 0.012f }
            }
        if (animActive) {
            val transition = rememberInfiniteTransition(label = "skinPose")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = skinPoseDurationMs(poseKey), easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "skinPhase"
            )
            Canvas(modifier = skinModifier) {
                drawSkin3D(skin, cape, slim, angle, scale, poseKey, phase)
            }
        } else {
            Canvas(modifier = skinModifier) {
                drawSkin3D(skin, cape, slim, angle, scale, poseKey, -1f)
            }
        }
    }
}

/**
 * Satu kotak bagian tubuh: posisi (pusat x, sisi atas) dan ukuran dalam piksel skin, plus asal tekstur.
 * [grow] = seberapa jauh lapisan luar (topi, jaket, lengan baju, celana) menggembung ke tiap arah, dalam
 * piksel skin; di game asli topi 0,5 dan bagian lain 0,25.
 */
private class SkinBox(
    val cx: Float,
    val top: Float,
    val w: Int,
    val h: Int,
    val d: Int,
    val u: Int,
    val v: Int,
    val ou: Int,
    val ov: Int,
    val hasOverlay: Boolean,
    val grow: Float = 0.25f
)

/** Peredam cahaya sisi yang miring dari kamera: sisi yang menghadap lurus tetap terang, yang miring sedikit gelap. */
private fun skinShade(facing: Float): ColorFilter {
    val v = 0.74f + 0.26f * facing.coerceIn(0f, 1f)
    return ColorFilter.lighting(Color(v, v, v), Color.Black)
}

/**
 * Menggambar model skin diputar sebesar [angle] radian mengelilingi sumbu tegak. Karena hanya berputar
 * ke samping (tanpa miring), setiap sisi tegak tampil sebagai persegi panjang yang lebarnya mengecil,
 * jadi cukup beberapa drawImage tanpa matriks. Bagian terjauh digambar lebih dulu.
 *
 * Lapisan luar (topi, jaket, lengan baju, celana) digambar sebagai kotak yang sedikit lebih besar dari
 * badannya, seperti di game, jadi punya ketebalan dan tidak terlihat seperti tempelan rata. Tiap sisi juga
 * diberi bayangan halus menurut seberapa miring ia terhadap kamera, supaya badan terasa bervolume.
 */
private fun DrawScope.drawSkin3D(
    img: ImageBitmap,
    cape: ImageBitmap?,
    slim: Boolean,
    angle: Float,
    scale: Float = 1f,
    poseKey: String = "idle",
    phase: Float = 0f
) {
    val legacy = img.height < 64
    val armW = if (slim) 3 else 4
    // Ruang tambahan untuk lapisan luar yang menggembung (topi 0,5 di atas kepala) dan lengan yang berputar
    val fitUnit = minOf(size.width / 17.2f, size.height / 33.2f)
    if (fitUnit <= 0f) return
    val unit = fitUnit * scale.coerceIn(0.2f, 3f)
    val ox = size.width / 2f
    // Garis tanah ditentukan ukuran yang muat pas; pada skala 1 hasilnya sama persis dengan sebelumnya
    val oy = (size.height - 32f * fitUnit) / 2f + 32f * fitUnit - 32f * unit
    val cosA = cos(angle)
    val sinA = sin(angle)
    val frontShade = skinShade(abs(cosA))
    val sideShade = skinShade(abs(sinA))

    val enabled = phase >= 0f
    val animPhase = if (enabled) phase else 0f
    val swing = if (enabled) skinAnimPhase(poseKey, animPhase) else 0f
    val key = if (enabled) skinPoseToAnimKey(poseKey) else "idle" 
    // Offset per bagian (satuan piksel skin). Positif Y = turun.
    val headBob = when (key) {
        "idle" -> swing * 0.3f
        "run" -> abs(swing) * 0.25f
        "dance" -> swing * 0.35f
        "sit" -> 0f
        else -> swing * 0.15f
    }
    val bodyBob = when (key) {
        "run" -> abs(swing) * 0.2f
        "dance" -> swing * 0.2f
        "sit" -> 0f
        else -> headBob * 0.5f
    }
    val armSwing = when (key) {
        "run" -> swing * 2.2f
        "dance" -> swing * 1.8f
        "work" -> swing * 1.6f
        "idle" -> swing * 0.4f
        "wave" -> swing * 0.4f
        "eat" -> swing * 0.3f
        "sit" -> swing * 0.2f
        else -> swing * 0.4f
    }
    val legSwing = when (key) {
        "run" -> swing * 2.0f
        "dance" -> swing * 1.2f
        "idle" -> 0f
        "sit" -> 0f
        "eat" -> 0f
        "wave" -> 0f
        "work" -> swing * 0.25f
        else -> 0f
    }
    // Pose khusus
    val rightArmRaise = when (key) {
        "wave" -> -5.5f + swing * 0.6f
        "eat" -> -4.8f + swing * 0.8f
        "work" -> -2.0f
        else -> 0f
    }
    val leftArmRaise = when (key) {
        "dance" -> swing * 0.6f
        else -> 0f
    }
    val sitShift = if (key == "sit") 2.0f else 0f

    // Bayangan lembut di bawah kaki
    drawOval(
        color = Color.Black.copy(alpha = 0.32f),
        topLeft = Offset(ox - 6f * unit, oy + 32f * unit - unit * 0.3f),
        size = Size(12f * unit, unit * 1.3f)
    )

    fun box(
        cx: Float, top: Float, w: Int, h: Int, d: Int,
        u: Int, v: Int, ou: Int, ov: Int, hasOverlay: Boolean, grow: Float = 0.25f
    ) = SkinBox(cx, top, w, h, d, u, v, ou, ov, hasOverlay, grow)

    val head = box(0f, 0f + headBob + sitShift, 8, 8, 8, 0, 0, 32, 0, true, 0.5f)
    val body = box(0f, 8f + bodyBob + sitShift, 8, 12, 4, 16, 16, 16, 32, !legacy)
    val armR = box(
        -(4f + armW / 2f), 8f + bodyBob + sitShift + rightArmRaise, armW, 12, 4, 40, 16, 40, 32, !legacy
    )
    val armL = box(
        4f + armW / 2f, 8f + bodyBob + sitShift + leftArmRaise, armW, 12, 4,
        if (legacy) 40 else 32, if (legacy) 16 else 48, 48, 48, !legacy
    )
    val legR = box(-2f, 20f + sitShift, 4, 12, 4, 0, 16, 0, 32, !legacy)
    val legL = box(
        2f, 20f + sitShift, 4, 12, 4,
        if (legacy) 0 else 16, if (legacy) 16 else 48, 0, 48, !legacy
    )

    class Posed(val b: SkinBox, val armLegSwing: Float)
    val posed = listOf(
        Posed(head, 0f),
        Posed(body, 0f),
        Posed(armR, armSwing),
        Posed(armL, -armSwing),
        Posed(legR, -legSwing),
        Posed(legL, legSwing)
    )

    // Áo choàng menggantung di belakang badan: dilihat dari depan ia terjauh (digambar dulu),
    // dilihat dari belakang ia terdekat (digambar terakhir).
    val capeBehind = cosA >= 0f
    if (cape != null && capeBehind) drawCape(cape, unit, ox, oy, cosA, sinA)

    for (p in posed.sortedByDescending { -it.b.cx * sinA }) {
        val b = p.b
        val hw = b.w / 2f
        val hd = b.d / 2f
        val swingY = p.armLegSwing

        // [e] = penggembungan lapisan ini (0 untuk lapisan dalam); kotak jadi lebih lebar, dalam, dan tinggi
        fun face(u0: Int, v0: Int, srcW: Int, x1: Float, z1: Float, x2: Float, z2: Float, e: Float, shade: ColorFilter) {
            val sx1 = (b.cx + x1) * cosA + z1 * sinA
            val sx2 = (b.cx + x2) * cosA + z2 * sinA
            if (sx2 - sx1 < 0.01f) return   // sisi membelakangi kamera
            val dstW = ((sx2 - sx1) * unit).roundToInt().coerceAtLeast(1)
            // swingY áp nhẹ cho tay/chân: dịch đỉnh theo pha (tạo cảm giác vung)
            val yShift = if (p.armLegSwing != 0f) swingY * 0.35f else 0f
            drawImage(
                image = img,
                srcOffset = IntOffset(u0, v0),
                srcSize = IntSize(srcW, b.h),
                dstOffset = IntOffset((ox + sx1 * unit).roundToInt(), (oy + (b.top - e + yShift) * unit).roundToInt()),
                dstSize = IntSize(dstW, ((b.h + 2f * e) * unit).roundToInt()),
                filterQuality = FilterQuality.None,
                colorFilter = shade
            )
        }

        fun layer(u: Int, v: Int, e: Float) {
            val x = hw + e
            val z = hd + e
            face(u + b.d, v + b.d, b.w, -x, -z, x, -z, e, frontShade)             // depan
            face(u + 2 * b.d + b.w, v + b.d, b.w, x, z, -x, z, e, frontShade)     // belakang
            face(u, v + b.d, b.d, -x, z, -x, -z, e, sideShade)                    // sisi kanan tubuh
            face(u + b.d + b.w, v + b.d, b.d, x, -z, x, z, e, sideShade)          // sisi kiri tubuh
        }

        layer(b.u, b.v, 0f)
        if (b.hasOverlay) layer(b.ou, b.ov, b.grow)
    }

    if (cape != null && !capeBehind) drawCape(cape, unit, ox, oy, cosA, sinA)
}

/**
 * Áo choàng: kotak 10 x 16 x 1 tepat di belakang badan (tanpa kemiringan). Sisi luar, yang terlihat dari
 * belakang, memakai petak (1,1) pada tekstur jubah; dua sisi samping setebal 1 piksel. Tekstur HD
 * (128x64 dan seterusnya) diskalakan lewat [s]. Sisi dalam dan atas tertutup badan, jadi tidak digambar.
 */
private fun DrawScope.drawCape(cape: ImageBitmap, unit: Float, ox: Float, oy: Float, cosA: Float, sinA: Float) {
    val s = when {
        cape.width >= 64 -> cape.width / 64
        cape.width >= 22 -> cape.width / 22 // format lama 22x17
        else -> 1
    }
    // Petak yang dibutuhkan harus ada di dalam gambar (22 x 17 satuan tekstur)
    if (cape.width < 22 * s || cape.height < 17 * s) return

    val top = 8f      // sejajar bahu
    val hw = 5f       // lebar 10
    val zIn = 2f      // menempel punggung (badan setebal 4, dari -2 sampai 2)
    val zOut = 3f

    fun face(u0: Int, v0: Int, srcW: Int, x1: Float, z1: Float, x2: Float, z2: Float) {
        val sx1 = x1 * cosA + z1 * sinA
        val sx2 = x2 * cosA + z2 * sinA
        if (sx2 - sx1 < 0.01f) return   // sisi membelakangi kamera
        val dstW = ((sx2 - sx1) * unit).roundToInt().coerceAtLeast(1)
        drawImage(
            image = cape,
            srcOffset = IntOffset(u0 * s, v0 * s),
            srcSize = IntSize(srcW * s, 16 * s),
            dstOffset = IntOffset((ox + sx1 * unit).roundToInt(), (oy + top * unit).roundToInt()),
            dstSize = IntSize(dstW, (16 * unit).roundToInt()),
            filterQuality = FilterQuality.None
        )
    }

    face(1, 1, 10, hw, zOut, -hw, zOut)   // luar (terlihat dari belakang)
    face(0, 1, 1, -hw, zOut, -hw, zIn)    // sisi kanan tubuh
    face(11, 1, 1, hw, zIn, hw, zOut)     // sisi kiri tubuh
}

private fun acctAccent(type: String): Color = when (type) {
    "microsoft" -> NuxColors.SkyBlueDark
    "elyby" -> NuxColors.PurpleDark
    else -> NuxColors.Yellow
}

private fun acctTypeLabel(type: String): String = when (type) {
    "microsoft" -> "Microsoft"
    "elyby" -> "Ely.by"
    else -> "Offline"
}

private fun acctTypeDesc(type: String): String = when (type) {
    "microsoft" -> "Akun resmi Microsoft"
    "elyby" -> "Akun terverifikasi Ely.by"
    else -> "Akun offline / lokal"
}

/** Lencana jenis akun (Offline / Microsoft / Ely.by) berwarna sesuai penyedia. */
@Composable
private fun AccountTypePill(type: String) {
    val accent = acctAccent(type)
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.16f), shape)
            .border(NuxSizes.GlassBorder, accent.copy(alpha = 0.4f), shape)
            .padding(horizontal = 7.dp, vertical = 1.dp)
    ) {
        Text(
            text = acctTypeLabel(type),
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Dialog konfirmasi hapus akun. Dipakai di layar Akun dan di menu akun cepat Home. */
@Composable
internal fun DeleteAccountDialog(
    target: UserAccount,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.55f)
            .wrapContentHeight(),
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(NuxColors.ErrorRed.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = NuxColors.ErrorRed,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Hapus akun?",
                color = NuxColors.DarkGray,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Hapus profil '${target.username}' (${acctTypeLabel(target.safeAccountType)}) dari perangkat ini?",
                color = NuxColors.GrayNeutral,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NuxButton(
                    onClick = onDismiss,
                    backgroundColor = Color.Transparent,
                    cornerRadius = 20.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Batal", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                NuxButton(
                    onClick = {
                        AccountManager.removeAccount(context, target)
                        Toast.makeText(context, "Profil '${target.username}' dihapus", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    backgroundColor = NuxColors.ErrorRed,
                    contentColor = NuxColors.DarkGray,
                    cornerRadius = 20.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Hapus", fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
internal fun AddAccountModal(
    onDismiss: () -> Unit,
    onAccountAdded: (UserAccount) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf("offline") } // "offline", "microsoft", "elyby"

    // Offline State
    var offlineName by remember { mutableStateOf("") }

    // Microsoft State
    var msDeviceCode by remember { mutableStateOf<MicrosoftDeviceCode?>(null) }
    var msErrorMsg by remember { mutableStateOf<String?>(null) }
    var isMsLoading by remember { mutableStateOf(false) }

    // Ely.by State (login langsung email/username + password, kode 2FA diminta hanya bila akun memakainya)
    var elyLogin by remember { mutableStateOf("") }
    var elyPassword by remember { mutableStateOf("") }
    var elyTwoFactor by remember { mutableStateOf("") }
    var elyNeedsTwoFactor by remember { mutableStateOf(false) }
    var elyErrorMsg by remember { mutableStateOf<String?>(null) }
    var isElyLoading by remember { mutableStateOf(false) }

    val submitElyBy: () -> Unit = submit@{
        if (isElyLoading) return@submit
        isElyLoading = true
        elyErrorMsg = null
        scope.launch {
            val sentCode = elyTwoFactor.isNotBlank()
            val res = ElyByAuthService.loginWithCredentials(
                usernameOrEmail = elyLogin,
                password = elyPassword,
                twoFactorCode = if (elyNeedsTwoFactor) elyTwoFactor else null
            )
            val acc = res.getOrNull()
            if (acc != null) {
                val cached = try {
                    SkinUtils.ensureSkinAndCapeCached(context, acc)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    acc
                }
                isElyLoading = false
                elyPassword = ""
                elyTwoFactor = ""
                onAccountAdded(cached)
            } else {
                isElyLoading = false
                val err = res.exceptionOrNull()
                if (err is ElyByTwoFactorRequiredException) {
                    elyNeedsTwoFactor = true
                    elyErrorMsg = if (sentCode) "Kode 2FA salah atau sudah kedaluwarsa. Coba kode terbaru." else err.message
                    elyTwoFactor = ""
                } else {
                    elyErrorMsg = err?.message ?: "Gagal masuk ke Ely.by."
                }
            }
        }
    }

    val tintOffline = AmberUi.AccentSoft
    val tintMicrosoft = Color(0xFF6CB6FF)
    val tintElyBy = Color(0xFFB79CFF)

    // Aturan nama Minecraft: 3-16 karakter, huruf/angka/garis bawah. Server (termasuk server offline-mode) menolak selain itu.
    val offlineNameRegex = remember { Regex("^[A-Za-z0-9_]{3,16}$") }

    val saveOffline: () -> Unit = {
        val cleanName = offlineName.trim()
        if (!offlineNameRegex.matches(cleanName)) {
            Toast.makeText(context, "Nama harus 3-16 karakter: huruf, angka, atau garis bawah (_)", Toast.LENGTH_SHORT).show()
        } else {
            val offlineUuid = UUID.nameUUIDFromBytes("OfflinePlayer:$cleanName".toByteArray(Charsets.UTF_8))
                .toString()
                .replace("-", "")
            val newAcc = UserAccount(
                id = "offline_${System.currentTimeMillis()}",
                username = cleanName,
                uuid = offlineUuid,
                accessToken = "0",
                isOffline = true,
                accountType = "offline"
            )
            onAccountAdded(newAcc)
        }
    }

    // Isi kartu kanan: judul penyedia terpilih, lalu form/aksi khusus penyedia itu.
    val providerPanel: @Composable () -> Unit = {
        val tint = when (selectedTab) {
            "microsoft" -> tintMicrosoft
            "elyby" -> tintElyBy
            else -> tintOffline
        }
        val headIcon = when (selectedTab) {
            "microsoft" -> Icons.Outlined.Language
            "elyby" -> Icons.Outlined.Public
            else -> Icons.Outlined.Person
        }
        val headTitle = when (selectedTab) {
            "microsoft" -> "Masuk dengan akun Microsoft / Xbox"
            "elyby" -> "Masuk dengan akun Ely.by"
            else -> "Offline"
        }
        val headDesc = when (selectedTab) {
            "microsoft" -> "Jendela otorisasi dibuka langsung di launcher, tanpa perlu keluar aplikasi."
            "elyby" -> "Masuk dengan email atau username dan password akun Ely.by. Mendukung verifikasi dua langkah (2FA)."
            else -> "Lokal · tanpa login"
        }
        AmberPanel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = headIcon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = headTitle,
                    color = AmberUi.Text,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = headDesc,
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(14.dp))

            when (selectedTab) {
                // ---------------- OFFLINE ----------------
                "offline" -> {
                    val offlineNameOk = offlineNameRegex.matches(offlineName.trim())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Kepala pemain (pratinjau nama)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(AmberUi.SurfaceRaised, CircleShape)
                                .border(1.dp, AmberUi.Outline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            // Pratinjau hanya untuk nama yang valid, supaya tiap ketikan tidak memicu unduhan gambar.
                            if (offlineNameOk) {
                                NuxNetworkImage(
                                    model = "https://mc-heads.net/avatar/${offlineName.trim()}/80",
                                    contentDescription = offlineName,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    fallbackInitials = offlineName.trim().take(2).uppercase(),
                                    shape = RoundedCornerShape(10.dp),
                                    maxSidePx = 128
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = AmberUi.TextDim,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        AmberField(
                            value = offlineName,
                            onValueChange = { offlineName = it },
                            placeholder = "Nama pemain (Steve, Alex...)",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (offlineName.trim().isNotEmpty() && !offlineNameOk) {
                        Text(
                            text = "Nama harus 3-16 karakter: huruf, angka, atau garis bawah (_).",
                            color = AmberUi.Danger,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    Text(
                        text = "Akun offline tidak butuh login. Tidak bisa masuk server premium (online-mode), dan skin kustom biasanya hanya terlihat olehmu. Mengganti nama dianggap pemain baru di server, jadi inventori dan progres tidak ikut.",
                        color = AmberUi.TextDim,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    AmberActionButton(
                        text = "Simpan akun",
                        onClick = saveOffline,
                        icon = Icons.Outlined.Check,
                        enabled = offlineNameOk,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // ---------------- MICROSOFT ----------------
                "microsoft" -> {
                    if (msErrorMsg != null) {
                        Text(
                            text = msErrorMsg!!,
                            color = AmberUi.Danger,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    AmberActionButton(
                        text = if (isMsLoading) "Menghubungi..." else "Masuk dengan Microsoft",
                        onClick = {
                            isMsLoading = true
                            msErrorMsg = null
                            scope.launch {
                                val res = MicrosoftAuthService.startDeviceCodeFlow()
                                isMsLoading = false
                                res.fold(
                                    onSuccess = { dc ->
                                        msDeviceCode = dc
                                    },
                                    onFailure = { err ->
                                        msErrorMsg = err.message ?: "Gagal memulai otorisasi Microsoft."
                                    }
                                )
                            }
                        },
                        icon = Icons.Outlined.Language,
                        loading = isMsLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // ---------------- ELY.BY ----------------
                "elyby" -> {
                    val elyCanSubmit = elyLogin.isNotBlank() && elyPassword.isNotEmpty() &&
                        (!elyNeedsTwoFactor || elyTwoFactor.isNotBlank()) && !isElyLoading
                    AmberField(
                        value = elyLogin,
                        onValueChange = { elyLogin = it },
                        placeholder = "Email atau username Ely.by",
                        icon = Icons.Outlined.Person,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    AmberField(
                        value = elyPassword,
                        onValueChange = { elyPassword = it },
                        placeholder = "Password",
                        icon = Icons.Outlined.Lock,
                        password = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (elyNeedsTwoFactor) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AmberField(
                            value = elyTwoFactor,
                            onValueChange = { elyTwoFactor = it.filter { ch -> ch.isDigit() }.take(8) },
                            placeholder = "Kode 2FA (6 digit)",
                            icon = Icons.Outlined.Lock,
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (elyErrorMsg != null) {
                        Text(
                            text = elyErrorMsg!!,
                            color = AmberUi.Danger,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                    Text(
                        text = "Password hanya dikirim ke server Ely.by dan tidak disimpan di launcher. Yang disimpan hanya token login.",
                        color = AmberUi.TextDim,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    AmberActionButton(
                        text = if (isElyLoading) "Menghubungi..." else "Masuk ke Ely.by",
                        onClick = submitElyBy,
                        icon = Icons.Outlined.Check,
                        loading = isElyLoading,
                        enabled = elyCanSubmit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    AmberPage(
        onDismiss = onDismiss,
        title = "Tambah akun",
        icon = Icons.Outlined.PersonAdd,
        subtitle = "Pilih cara masuk ke Minecraft"
    ) { info ->
        if (info.narrow) {
            // HP portrait: tiga pil penyedia sejajar di atas, kartu di bawahnya, semua bisa digulir.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmberChoicePill(
                        text = "Offline",
                        selected = selectedTab == "offline",
                        onClick = { selectedTab = "offline" },
                        modifier = Modifier.weight(1f)
                    )
                    AmberChoicePill(
                        text = "Microsoft",
                        selected = selectedTab == "microsoft",
                        onClick = { selectedTab = "microsoft" },
                        modifier = Modifier.weight(1f)
                    )
                    AmberChoicePill(
                        text = "Ely.by",
                        selected = selectedTab == "elyby",
                        onClick = { selectedTab = "elyby" },
                        modifier = Modifier.weight(1f)
                    )
                }
                providerPanel()
            }
        } else {
            // Layar lebar: pil penyedia di rail kiri, kartu isi di kanan.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.85f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AmberRailItem(
                        title = "Offline",
                        description = "Lokal · tanpa login",
                        icon = Icons.Outlined.Person,
                        tint = tintOffline,
                        selected = selectedTab == "offline",
                        onClick = { selectedTab = "offline" }
                    )
                    AmberRailItem(
                        title = "Microsoft",
                        description = "Resmi · akun Mojang",
                        icon = Icons.Outlined.Language,
                        tint = tintMicrosoft,
                        selected = selectedTab == "microsoft",
                        onClick = { selectedTab = "microsoft" }
                    )
                    AmberRailItem(
                        title = "Ely.by",
                        description = "Browser · skin & jubah",
                        icon = Icons.Outlined.Public,
                        tint = tintElyBy,
                        selected = selectedTab == "elyby",
                        onClick = { selectedTab = "elyby" }
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .verticalScroll(rememberScrollState())
                ) {
                    providerPanel()
                }
            }
        }
    }

    if (msDeviceCode != null) {
        NuxMicrosoftAuthDialog(
            deviceCode = msDeviceCode!!,
            onDismiss = {
                msDeviceCode = null
            },
            onSuccess = { acc ->
                msDeviceCode = null
                onAccountAdded(acc)
            },
            onError = { err ->
                msDeviceCode = null
                msErrorMsg = err
            }
        )
    }
}

@Composable
fun NuxAccountAvatar(
    account: UserAccount,
    modifier: Modifier = Modifier,
    fallbackInitials: String = account.username.take(2).uppercase()
) {
    val context = LocalContext.current
    val headBitmapState = produceState<Bitmap?>(
        initialValue = null,
        account.id,
        account.customSkinPath,
        account.safeAccountType
    ) {
        value = SkinUtils.getAccountHeadBitmap(context, account, targetSize = 64)
    }

    val headBitmap = headBitmapState.value

    if (headBitmap != null) {
        Image(
            bitmap = headBitmap.asImageBitmap(),
            contentDescription = account.username,
            modifier = modifier,
            filterQuality = FilterQuality.None
        )
    } else {
        Box(
            modifier = modifier.background(NuxColors.SurfaceInput),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallbackInitials,
                color = NuxColors.DarkGray,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// =============================================================================
// WARDROBE LOKAL DI LAYAR AKUN
// =============================================================================

/** Keadaan daftar wardrobe: sedang dimuat, siap (boleh kosong), atau gagal dibaca. */
private sealed interface WardrobeUi {
    data object Loading : WardrobeUi
    data class Ready(val state: WardrobeState) : WardrobeUi
    data class Failed(val message: String) : WardrobeUi
}

/** Dua halaman kartu detail akun di kanan. */
private enum class AccountDetailTab { PROFILE, WARDROBE }

private const val WARDROBE_PREFS = "ellen_wardrobe"
private const val WARDROBE_KEY = "wardrobe_v1"

/** Penyimpanan wardrobe di SharedPreferences; format teks baris-per-baris diurus [WardrobeStore]. */
private class PrefsWardrobeStorage(context: Context) : WardrobeStorage {
    private val prefs = context.applicationContext
        .getSharedPreferences(WARDROBE_PREFS, Context.MODE_PRIVATE)

    override fun read(): String? = prefs.getString(WARDROBE_KEY, null)

    override fun write(text: String) {
        prefs.edit().putString(WARDROBE_KEY, text).apply()
    }
}

/** Pesan pendek untuk tiap alasan penolakan saat menyimpan skin ke wardrobe. */
private fun wardrobeRejectMessage(reason: AddSkinResult.Reason): String = when (reason) {
    AddSkinResult.Reason.INVALID_ID -> "Skin tidak bisa disimpan: id tidak valid"
    AddSkinResult.Reason.INVALID_NAME -> "Skin tidak bisa disimpan: nama kosong atau terlalu panjang"
    AddSkinResult.Reason.INVALID_PATH -> "Skin tidak bisa disimpan: lokasi berkas tidak valid"
    AddSkinResult.Reason.INVALID_TIME -> "Skin tidak bisa disimpan: waktu tidak valid"
    AddSkinResult.Reason.DUPLICATE -> "Skin ini sudah ada di wardrobe"
    AddSkinResult.Reason.LIMIT -> "Wardrobe penuh (maksimal ${WardrobeStore.MAX_SAVED_SKINS} skin)"
}

