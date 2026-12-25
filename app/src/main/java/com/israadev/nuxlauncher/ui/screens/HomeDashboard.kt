package com.israadev.nuxlauncher.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.assistant2d.AssistantCharacterPanel
import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenColors
import com.israadev.nuxlauncher.ui.theme.EllenGlassRole
import com.israadev.nuxlauncher.ui.theme.EllenType
import com.israadev.nuxlauncher.ui.theme.amberGlass
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Trang chủ theo bố cục 3 cột:
 * - Trái: thẻ MINECRAFT JAVA EDITION, thanh trượt độ mờ hình nền, 4 phím cài đặt nhanh.
 * - Giữa: TRỢ LÝ ELLEN AI (Live2D + trạng thái + bong bóng chat + chip gợi ý + ô nhập).
 * - Phải: tài khoản đang hoạt động, quản lý Mod & Shader, bộ nhớ & hiệu năng.
 *
 * Mọi chuỗi lấy từ `res/values/strings.xml` (fallback tiếng Anh) và `res/values-vi/strings.xml`
 * (tiếng Việt mặc định) qua [stringResource]. Dữ liệu lấy từ các store hiện có, không tạo dữ liệu giả.
 */
@Composable
fun HomeDashboard(
    instance: Instance?,
    settings: LauncherSettings,
    account: UserAccount?,
    isReady: Boolean,
    installing: Boolean,
    assistantEnabled: Boolean,
    onPlay: () -> Unit,
    onEditInstance: () -> Unit,
    onPickInstance: () -> Unit,
    onCreateInstance: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSettingsTab: (Int) -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenHudEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compact = maxWidth < 900.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InstancePickerHeader(
                instance = instance,
                onPickInstance = onPickInstance
            )
            if (compact) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LaunchColumn(
                        instance = instance,
                        settings = settings,
                        isReady = isReady,
                        installing = installing,
                        onPlay = onPlay,
                        onEditInstance = onEditInstance,
                        onCreateInstance = onCreateInstance,
                        onOpenSettingsTab = onOpenSettingsTab,
                        onOpenHudEditor = onOpenHudEditor
                    )
                    AssistantColumn(
                        settings = settings,
                        assistantEnabled = assistantEnabled,
                        onOpenAssistant = onOpenAssistant
                    )
                    InfoColumn(
                        instance = instance,
                        account = account,
                        onNavigate = onNavigate
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.06f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LaunchColumn(
                            instance = instance,
                            settings = settings,
                            isReady = isReady,
                            installing = installing,
                            onPlay = onPlay,
                            onEditInstance = onEditInstance,
                            onCreateInstance = onCreateInstance,
                            onOpenSettingsTab = onOpenSettingsTab,
                            onOpenHudEditor = onOpenHudEditor
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.98f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AssistantColumn(
                            settings = settings,
                            assistantEnabled = assistantEnabled,
                            onOpenAssistant = onOpenAssistant
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.92f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InfoColumn(
                            instance = instance,
                            account = account,
                            onNavigate = onNavigate
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstancePickerHeader(
    instance: Instance?,
    onPickInstance: () -> Unit
) {
    val shape = remember { RoundedCornerShape(18.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .amberPress()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .clickable { onPickInstance() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            M3Text(
                text = stringResource(R.string.home_select_instance),
                color = AmberUi.Secondary,
                style = EllenType.Kicker,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
            Spacer(Modifier.height(2.dp))
            val title = instance?.name?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.home_select_instance_empty)
            M3Text(
                text = title,
                color = if (instance == null) AmberUi.TextDim else AmberUi.Text,
                style = EllenType.Title,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (instance != null) {
            Spacer(Modifier.width(8.dp))
            M3Text(
                text = "${instance.loader.replaceFirstChar { it.uppercase(Locale.ROOT) }} · ${instance.mcVersion}",
                color = AmberUi.TextDim,
                style = EllenType.Caption,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = stringResource(R.string.home_select_instance),
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LaunchColumn(
    instance: Instance?,
    settings: LauncherSettings,
    isReady: Boolean,
    installing: Boolean,
    onPlay: () -> Unit,
    onEditInstance: () -> Unit,
    onCreateInstance: () -> Unit,
    onOpenSettingsTab: (Int) -> Unit,
    onOpenHudEditor: () -> Unit
) {
    val context = LocalContext.current
    GameLaunchCard(
        instance = instance,
        settings = settings,
        isReady = isReady,
        installing = installing,
        onPlay = onPlay,
        onEditInstance = onEditInstance,
        onCreateInstance = onCreateInstance
    )
    BackgroundDimCard(settings = settings)
    QuickSettingsGrid(
        onOpenGraphics = { onOpenSettingsTab(3) },
        onOpenGame = { onOpenSettingsTab(1) },
        onOpenTouch = { onOpenSettingsTab(4) },
        onOpenHud = onOpenHudEditor
    )
}

@Composable
private fun GameLaunchCard(
    instance: Instance?,
    settings: LauncherSettings,
    isReady: Boolean,
    installing: Boolean,
    onPlay: () -> Unit,
    onEditInstance: () -> Unit,
    onCreateInstance: () -> Unit
) {
    val context = LocalContext.current
    val shape = remember { RoundedCornerShape(20.dp) }
    val bannerShape = remember { RoundedCornerShape(14.dp) }
    val ramMb = instance?.overrideRamMb ?: settings.ramMb
    val mods = remember(instance?.id) { countInstanceFiles(context, instance, "mods", ".jar", ".zip") }
    val fps = if (settings.fpsCap > 0) settings.fpsCap.toString() else stringResource(R.string.home_fps_unlimited)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        M3Text(
            text = stringResource(R.string.home_minecraft_edition),
            color = AmberUi.Secondary,
            style = EllenType.Kicker,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        // Banner: đồ họa gradient + tên instance, không cần ảnh ngoài.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .clip(bannerShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            EllenColors.CrimsonDeep.copy(alpha = 0.92f),
                            EllenColors.CharcoalHigh,
                            EllenColors.Charcoal
                        )
                    )
                )
                .border(1.dp, AmberUi.Outline.copy(alpha = 0.6f), bannerShape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column {
                M3Text(
                    text = instance?.name ?: stringResource(R.string.home_select_instance_empty),
                    color = Color.White,
                    style = EllenType.Headline,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                M3Text(
                    text = if (instance != null) {
                        "${instance.loader.replaceFirstChar { it.uppercase(Locale.ROOT) }} · Minecraft ${instance.mcVersion}"
                    } else {
                        stringResource(R.string.home_no_instance_hint)
                    },
                    color = AmberUi.TextDim,
                    style = EllenType.Caption,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (instance != null) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .amberPress(enabled = !installing)
                        .clip(remember { RoundedCornerShape(12.dp) })
                        .background(
                            Brush.horizontalGradient(
                                listOf(EllenColors.Crimson, EllenColors.CrimsonHighlight)
                            )
                        )
                        .clickable(enabled = !installing) { onPlay() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    M3Text(
                        text = stringResource(R.string.home_play_now),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Row(
                    modifier = Modifier
                        .height(42.dp)
                        .amberPress()
                        .clip(remember { RoundedCornerShape(12.dp) })
                        .border(1.dp, AmberUi.Outline, RoundedCornerShape(12.dp))
                        .clickable { onEditInstance() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = AmberUi.Text,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    M3Text(
                        text = stringResource(R.string.home_configure),
                        color = AmberUi.Text,
                        style = EllenType.Label,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .amberPress()
                        .clip(remember { RoundedCornerShape(12.dp) })
                        .background(
                            Brush.horizontalGradient(
                                listOf(EllenColors.Crimson, EllenColors.CrimsonHighlight)
                            )
                        )
                        .clickable { onCreateInstance() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    M3Text(
                        text = stringResource(R.string.home_create_instance),
                        color = Color.White,
                        style = EllenType.Label,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatTile(
                label = stringResource(R.string.home_ram_allocated),
                value = stringResource(R.string.home_mb, ramMb),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = stringResource(R.string.home_mods_enabled),
                value = mods.toString(),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = stringResource(R.string.home_fps_max),
                value = fps,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = remember { RoundedCornerShape(10.dp) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(EllenColors.CharcoalDeep.copy(alpha = 0.45f))
            .border(1.dp, AmberUi.Outline.copy(alpha = 0.5f), shape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        M3Text(
            text = value,
            color = AmberUi.Text,
            style = EllenType.Label,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(2.dp))
        M3Text(
            text = label,
            color = AmberUi.TextDim,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BackgroundDimCard(settings: LauncherSettings) {
    val context = LocalContext.current
    val shape = remember { RoundedCornerShape(16.dp) }
    var draft by remember(settings.bgDim) { mutableFloatStateOf(settings.bgDim.coerceIn(0, 100).toFloat()) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            M3Text(
                text = stringResource(R.string.home_bg_dim),
                color = AmberUi.Text,
                style = EllenType.Label,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            M3Text(
                text = stringResource(R.string.home_bg_dim_value, draft.roundToInt()),
                color = AmberUi.SecondarySoft,
                style = EllenType.Caption,
                maxLines = 1,
                softWrap = false
            )
        }
        Slider(
            value = draft,
            onValueChange = { draft = it.coerceIn(0f, 100f) },
            onValueChangeFinished = {
                SettingsManager.updateSettings(
                    context,
                    SettingsManager.settings.value.copy(bgDim = draft.roundToInt().coerceIn(0, 100))
                )
            },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = AmberUi.BrandAmber,
                activeTrackColor = AmberUi.BrandAmber,
                inactiveTrackColor = AmberUi.Outline
            ),
            modifier = Modifier.fillMaxWidth().height(30.dp)
        )
    }
}

@Composable
private fun QuickSettingsGrid(
    onOpenGraphics: () -> Unit,
    onOpenGame: () -> Unit,
    onOpenTouch: () -> Unit,
    onOpenHud: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        M3Text(
            text = stringResource(R.string.home_quick_settings),
            color = AmberUi.Silver.copy(alpha = 0.80f),
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.8.sp,
            maxLines = 1,
            softWrap = false
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickSettingTile(
                icon = Icons.Outlined.Palette,
                label = stringResource(R.string.home_quick_graphics),
                onClick = onOpenGraphics,
                modifier = Modifier.weight(1f)
            )
            QuickSettingTile(
                icon = Icons.Outlined.ViewInAr,
                label = stringResource(R.string.home_quick_game),
                onClick = onOpenGame,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickSettingTile(
                icon = Icons.Outlined.TouchApp,
                label = stringResource(R.string.home_quick_touch),
                onClick = onOpenTouch,
                modifier = Modifier.weight(1f)
            )
            QuickSettingTile(
                icon = Icons.Outlined.Tune,
                label = stringResource(R.string.home_quick_hud),
                onClick = onOpenHud,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickSettingTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    Row(
        modifier = modifier
            .height(48.dp)
            .amberPress()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(17.dp)
        )
        M3Text(
            text = label,
            color = AmberUi.Text,
            style = EllenType.Label,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AssistantColumn(
    settings: LauncherSettings,
    assistantEnabled: Boolean,
    onOpenAssistant: () -> Unit
) {
    val context = LocalContext.current
    val shape = remember { RoundedCornerShape(20.dp) }
    var input by remember { mutableStateOf("") }
    var lastUser by remember { mutableStateOf<String?>(null) }
    var lastReply by remember { mutableStateOf<String?>(null) }
    val greeting = stringResource(R.string.home_assistant_greeting)

    fun send() {
        val text = input.trim()
        if (text.isEmpty()) return
        lastUser = text
        lastReply = if (assistantEnabled) {
            context.getString(R.string.home_assistant_reply, text)
        } else {
            context.getString(R.string.home_assistant_off_reply)
        }
        input = ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            M3Text(
                text = stringResource(R.string.home_assistant_title),
                color = AmberUi.Secondary,
                style = EllenType.Kicker,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(
                        if (assistantEnabled) Color(0xFF22C55E) else AmberUi.TextFaint,
                        CircleShape
                    )
            )
            Spacer(Modifier.width(5.dp))
            M3Text(
                text = stringResource(
                    if (assistantEnabled) R.string.home_assistant_active else R.string.home_assistant_inactive
                ),
                color = if (assistantEnabled) AmberUi.Text else AmberUi.TextDim,
                style = EllenType.Caption,
                maxLines = 1,
                softWrap = false
            )
        }

        // Live2D + fallback memakai host yang sama dengan panel Tentang; tidak memotong kepala karena
        // panel menggambar model dengan skala utuh di dalam kanvas WebView.
        AssistantCharacterPanel(
            state = if (assistantEnabled) AssistantState.IDLE else AssistantState.IDLE,
            outfit = EllenOutfit.Default,
            mood = null,
            speech = lastReply,
            active = assistantEnabled,
            voiceEnabled = false,
            vfxEnabled = !settings.lowEndMode,
            densityScale = 1f,
            onInteract = onOpenAssistant,
            onOutfitSelected = {},
            onAlertLog = onOpenAssistant,
            onAlertSuggestion = onOpenAssistant
        )

        // Bong bóng chat: pesan pengguna terakhir (bila ada) + balasan Ellen.
        lastUser?.let { text ->
            val bubbleShape = remember { RoundedCornerShape(12.dp) }
            M3Text(
                text = text,
                color = AmberUi.Text,
                style = EllenType.Body,
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(bubbleShape)
                    .background(EllenColors.CrimsonDeep.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        val reply = lastReply ?: greeting
        val replyShape = remember { RoundedCornerShape(12.dp) }
        M3Text(
            text = reply,
            color = AmberUi.Text,
            style = EllenType.Caption,
            modifier = Modifier
                .fillMaxWidth()
                .clip(replyShape)
                .background(EllenColors.CharcoalDeep.copy(alpha = 0.55f))
                .border(1.dp, AmberUi.Outline.copy(alpha = 0.5f), replyShape)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )

        // Chip gợi ý: cuộn ngang nên không bao giờ tràn hay bị cắt.
        val presets = listOf(
            stringResource(R.string.home_assistant_preset_1),
            stringResource(R.string.home_assistant_preset_2),
            stringResource(R.string.home_assistant_preset_3),
            stringResource(R.string.home_assistant_preset_4)
        )
        ChipRow(items = presets, selected = -1, onSelect = { input = presets[it] })
        val moods = listOf(
            stringResource(R.string.home_assistant_mood_1),
            stringResource(R.string.home_assistant_mood_2),
            stringResource(R.string.home_assistant_mood_3)
        )
        var mood by remember { mutableIntStateOf(0) }
        ChipRow(items = moods, selected = mood, onSelect = { mood = it })

        // Ô nhập + nút gửi.
        val inputShape = remember { RoundedCornerShape(14.dp) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(inputShape)
                .background(EllenColors.CharcoalDeep.copy(alpha = 0.6f))
                .border(1.dp, AmberUi.Outline, inputShape)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
                if (input.isEmpty()) {
                    M3Text(
                        text = stringResource(R.string.home_assistant_placeholder),
                        color = AmberUi.TextFaint,
                        style = EllenType.Body,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    textStyle = EllenType.Body.copy(color = AmberUi.Text),
                    cursorBrush = SolidColor(AmberUi.Secondary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(AmberUi.BrandAmber, CircleShape)
                    .clickable { send() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.home_assistant_send),
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun ChipRow(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEachIndexed { index, text ->
            val active = index == selected
            val chipShape = remember { RoundedCornerShape(percent = 50) }
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(chipShape)
                    .background(
                        if (active) EllenColors.CrimsonMist else EllenColors.CharcoalDeep.copy(alpha = 0.5f),
                        chipShape
                    )
                    .border(
                        1.dp,
                        if (active) AmberUi.BrandAmber.copy(alpha = 0.7f) else AmberUi.Outline,
                        chipShape
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                M3Text(
                    text = text,
                    color = if (active) AmberUi.Text else AmberUi.TextDim,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun InfoColumn(
    instance: Instance?,
    account: UserAccount?,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val accounts by AccountManager.accounts.collectAsState()
    val activeAccount = account ?: accounts.firstOrNull()

    AccountSummaryCard(
        account = activeAccount,
        onChangeAccount = { onNavigate("accounts") },
        onOpenWardrobe = { onNavigate("accounts") }
    )
    ModsSummaryCard(
        instance = instance,
        onManageQuick = { onNavigate("mods") }
    )
    MemorySummaryCard()
}

@Composable
private fun AccountSummaryCard(
    account: UserAccount?,
    onChangeAccount: () -> Unit,
    onOpenWardrobe: () -> Unit
) {
    val shape = remember { RoundedCornerShape(20.dp) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        M3Text(
            text = stringResource(R.string.home_account_title),
            color = AmberUi.Secondary,
            style = EllenType.Kicker,
            maxLines = 1,
            softWrap = false
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (account != null) {
                NuxAccountAvatar(
                    account = account,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .border(1.dp, AmberUi.Outline, CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(EllenColors.CharcoalHigh, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SmartToy,
                        contentDescription = null,
                        tint = AmberUi.TextDim,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                M3Text(
                    text = account?.username?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.home_account_empty),
                    color = AmberUi.Text,
                    style = EllenType.Title,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                val typeLabel = when (account?.safeAccountType) {
                    "elyby" -> stringResource(R.string.home_account_type_elyby)
                    "microsoft" -> stringResource(R.string.home_account_type_microsoft)
                    else -> stringResource(R.string.home_account_type_offline)
                }
                val online = account != null && !account.isOffline
                M3Text(
                    text = "$typeLabel · " + stringResource(
                        if (online) R.string.home_account_online else R.string.home_account_offline
                    ),
                    color = if (online) Color(0xFF22C55E) else AmberUi.TextDim,
                    style = EllenType.Caption,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionPill(
                label = stringResource(R.string.home_account_change),
                onClick = onChangeAccount,
                modifier = Modifier.weight(1f)
            )
            ActionPill(
                label = stringResource(R.string.home_account_wardrobe),
                onClick = onOpenWardrobe,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(12.dp) }
    Box(
        modifier = modifier
            .height(36.dp)
            .amberPress()
            .clip(shape)
            .background(EllenColors.CharcoalDeep.copy(alpha = 0.5f), shape)
            .border(1.dp, AmberUi.Outline, shape)
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        M3Text(
            text = label,
            color = AmberUi.Text,
            style = EllenType.Caption,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ModsSummaryCard(
    instance: Instance?,
    onManageQuick: () -> Unit
) {
    val context = LocalContext.current
    val shape = remember { RoundedCornerShape(20.dp) }
    val mods = remember(instance?.id) { countInstanceFiles(context, instance, "mods", ".jar", ".zip") }
    val shaders = remember(instance?.id) { countInstanceFiles(context, instance, "shaderpacks", ".zip") }
    val textures = remember(instance?.id) { countInstanceFiles(context, instance, "resourcepacks", ".zip") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        M3Text(
            text = stringResource(R.string.home_mods_title),
            color = AmberUi.Secondary,
            style = EllenType.Kicker,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CountTile(
                value = mods.toString(),
                label = stringResource(R.string.home_mods_count),
                modifier = Modifier.weight(1f)
            )
            CountTile(
                value = shaders.toString(),
                label = stringResource(R.string.home_shaders_count),
                modifier = Modifier.weight(1f)
            )
            CountTile(
                value = textures.toString(),
                label = stringResource(R.string.home_textures_count),
                modifier = Modifier.weight(1f)
            )
        }
        ActionPill(
            label = stringResource(R.string.home_mods_quick),
            onClick = onManageQuick,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CountTile(value: String, label: String, modifier: Modifier = Modifier) {
    val shape = remember { RoundedCornerShape(10.dp) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(EllenColors.CharcoalDeep.copy(alpha = 0.45f))
            .border(1.dp, AmberUi.Outline.copy(alpha = 0.5f), shape)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        M3Text(
            text = value,
            color = AmberUi.Text,
            style = EllenType.Title,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(2.dp))
        M3Text(
            text = label,
            color = AmberUi.TextDim,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MemorySummaryCard() {
    val context = LocalContext.current
    val shape = remember { RoundedCornerShape(20.dp) }
    val usedMb by rememberUsedRamMb()
    val totalMb = remember { totalDeviceRamMb(context) }
    val ramText = formatRamPair(usedMb, totalMb)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        M3Text(
            text = stringResource(R.string.home_memory_title),
            color = AmberUi.Secondary,
            style = EllenType.Kicker,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Speed,
                contentDescription = null,
                tint = AmberUi.SecondarySoft,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            M3Text(
                text = stringResource(R.string.home_ram_usage, ramText.first, ramText.second),
                color = AmberUi.Text,
                style = EllenType.Label,
                maxLines = 1,
                softWrap = false
            )
        }
        val optimizedMsg = stringResource(R.string.home_ram_optimized)
        ActionPill(
            label = stringResource(R.string.home_optimize_ram),
            onClick = {
                // Tối ưu tạm thời: gọi GC và dọn cache tạm của app (không xoá dữ liệu người dùng).
                System.gc()
                runCatching { context.cacheDir?.listFiles()?.forEach { if (it.isFile) it.delete() } }
                Toast.makeText(context, optimizedMsg, Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Đếm tệp đang bật trong thư mục instance (bỏ qua `.disabled`). */
private fun countInstanceFiles(context: Context, instance: Instance?, folder: String, vararg extensions: String): Int {
    if (instance == null) return 0
    return try {
        val dir = File(InstanceManager.getInstanceGameDir(context, instance), folder)
        dir.listFiles()?.count { file ->
            file.isFile &&
                !file.name.endsWith(".disabled", ignoreCase = true) &&
                extensions.any { file.name.endsWith(it, ignoreCase = true) }
        } ?: 0
    } catch (_: Throwable) {
        0
    }
}

private fun totalDeviceRamMb(context: Context): Int {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        (info.totalMem / 1048576L).toInt().coerceAtLeast(0)
    } catch (_: Throwable) {
        0
    }
}

@Composable
private fun rememberUsedRamMb(): androidx.compose.runtime.State<Int> {
    val context = LocalContext.current.applicationContext
    return produceState(initialValue = usedRamMb(context)) {
        while (true) {
            value = usedRamMb(context)
            delay(5000L)
        }
    }
}

private fun usedRamMb(context: Context): Int {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val total = info.totalMem / 1048576L
        val avail = info.availMem / 1048576L
        (total - avail).coerceAtLeast(0L).toInt()
    } catch (_: Throwable) {
        0
    }
}

/** "X,Y" trong GB, 1 chữ số thập phân: cặp (đã dùng, tổng) để đưa vào chuỗi `home_ram_usage`. */
private fun formatRamPair(usedMb: Int, totalMb: Int): Pair<String, String> {
    val locale = Locale.US
    val used = String.format(locale, "%.1f", usedMb.coerceAtLeast(0) / 1024f)
    val total = String.format(locale, "%.1f", totalMb.coerceAtLeast(0) / 1024f)
    return used to total
}
