package com.israadev.nuxlauncher.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.controls.ControlLayoutIO
import com.israadev.nuxlauncher.core.controls.ControlLayoutManager
import com.israadev.nuxlauncher.core.controls.ControlPresetManager
import com.israadev.nuxlauncher.core.controls.ControlStoreManager
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.components.NuxTextField
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Kho Control: nơi người chơi tìm, tải, lưu vào preset, dùng ngay, đánh giá sao và chia sẻ layout
 * của mình (bằng đăng lên kho hoặc sao chép / nhập mã chia sẻ EJC1:...).
 */
@Composable
fun ControlStoreDialog(
    onDismiss: () -> Unit,
    onPresetsChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presetDir = remember { ControlPresetManager.dir(context) }

    var entries by remember { mutableStateOf<List<ControlStoreManager.StoreEntry>>(emptyList()) }
    var myRatings by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var activeCategory by remember { mutableStateOf(ControlStoreManager.CAT_ALL) }
    var sortBy by remember { mutableStateOf("popular") }
    var query by remember { mutableStateOf("") }
    var showPublish by remember { mutableStateOf(false) }
    var showCodeImport by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            loading = true
            val loaded = ControlStoreManager.loadEntries(context)
            val ratings = withContext(Dispatchers.IO) { ControlStoreManager.getUserRatings(context) }
            entries = loaded
            myRatings = ratings
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    val filtered = remember(entries, activeCategory, sortBy, query) {
        val q = query.trim()
        val list = entries.filter { e ->
            (activeCategory == ControlStoreManager.CAT_ALL || e.category == activeCategory) &&
                (q.isEmpty() || e.name.contains(q, true) || e.description.contains(q, true) || e.author.contains(q, true))
        }
        when (sortBy) {
            "rating" -> list.sortedByDescending { it.ratingAvg }
            "newest" -> list.sortedByDescending { it.createdAt }
            else -> list.sortedByDescending { it.downloads }
        }
    }

    val maxH = (LocalConfiguration.current.screenHeightDp * 0.9f).dp

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 680.dp),
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxH)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "KHO CONTROL CỘNG ĐỒNG",
                        color = AmberUi.Text,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "Tải, đánh giá, lưu và chia sẻ layout control bằng mã hoặc lên kho",
                        color = AmberUi.TextDim,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = AmberUi.Text)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NuxTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Tìm layout (PvP, sinh tồn...)",
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                AmberButton(
                    text = "Nhập mã",
                    onClick = { showCodeImport = true },
                    style = AmberButtonStyle.Ghost,
                    height = 44.dp
                )
                AmberButton(
                    text = "Chia sẻ",
                    onClick = { showPublish = true },
                    style = AmberButtonStyle.Primary,
                    height = 44.dp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControlStoreManager.CATEGORIES.forEach { (catId, label) ->
                    AmberChoicePill(
                        text = label,
                        selected = activeCategory == catId,
                        onClick = { activeCategory = catId }
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                listOf("popular" to "Tải nhiều", "rating" to "Sao cao", "newest" to "Mới nhất").forEach { (id, label) ->
                    AmberChoicePill(
                        text = label,
                        selected = sortBy == id,
                        onClick = { sortBy = id }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (loading) {
                    Text(
                        text = "Đang tải kho control...",
                        color = AmberUi.TextDim,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                } else if (filtered.isEmpty()) {
                    Text(
                        text = "Không tìm thấy layout control phù hợp.",
                        color = AmberUi.TextDim,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    filtered.forEach { entry ->
                        StoreEntryCard(
                            entry = entry,
                            myRating = myRatings[entry.id],
                            onRate = { stars ->
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        ControlStoreManager.rateEntry(context, entry.id, stars)
                                    }
                                    Toast.makeText(context, "Đã đánh giá $stars sao cho ${entry.name}", Toast.LENGTH_SHORT).show()
                                    reload()
                                }
                            },
                            onSavePreset = {
                                scope.launch {
                                    val res = ControlStoreManager.parseEntryButtons(entry)
                                    if (res is ControlLayoutIO.ImportResult.Ok) {
                                        val saved = withContext(Dispatchers.IO) {
                                            ControlStoreManager.recordDownload(context, entry.id)
                                            ControlPresetManager.saveButtons(presetDir, entry.name, res.buttons)
                                        }
                                        val ok = saved is ControlPresetManager.SaveResult.Saved
                                        Toast.makeText(
                                            context,
                                            if (ok) "Đã lưu '${entry.name}' vào Preset!" else "Không thể lưu preset (có thể đã đạt giới hạn)",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onPresetsChanged()
                                        reload()
                                    } else {
                                        Toast.makeText(context, "Mã layout không hợp lệ", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onUseNow = {
                                scope.launch {
                                    val res = ControlStoreManager.parseEntryButtons(entry)
                                    if (res is ControlLayoutIO.ImportResult.Ok) {
                                        withContext(Dispatchers.IO) {
                                            ControlStoreManager.recordDownload(context, entry.id)
                                            ControlPresetManager.savePrevious(presetDir, ControlLayoutManager.exportJson(context))
                                            ControlLayoutManager.importLayout(context, res.buttons)
                                            ControlPresetManager.saveButtons(presetDir, entry.name, res.buttons)
                                        }
                                        Toast.makeText(context, "Đang dùng layout '${entry.name}'!", Toast.LENGTH_SHORT).show()
                                        onPresetsChanged()
                                        onDismiss()
                                    }
                                }
                            },
                            onCopyCode = {
                                copyTextToClipboard(context, "Control Share Code", entry.shareCode)
                                Toast.makeText(context, "Đã sao chép mã chia sẻ (${entry.name})", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }

    if (showPublish) {
        PublishControlDialog(
            onDismiss = { showPublish = false },
            onPublished = { entry ->
                showPublish = false
                copyTextToClipboard(context, "Control Share Code", entry.shareCode)
                Toast.makeText(context, "Đã đăng lên Kho Control & sao chép mã chia sẻ!", Toast.LENGTH_LONG).show()
                reload()
            }
        )
    }

    if (showCodeImport) {
        ImportControlCodeDialog(
            onDismiss = { showCodeImport = false },
            onImported = { presetName ->
                showCodeImport = false
                Toast.makeText(context, "Đã nhập layout '$presetName'!", Toast.LENGTH_SHORT).show()
                onPresetsChanged()
                onDismiss()
            }
        )
    }
}

@Composable
private fun StoreEntryCard(
    entry: ControlStoreManager.StoreEntry,
    myRating: Int?,
    onRate: (Int) -> Unit,
    onSavePreset: () -> Unit,
    onUseNow: () -> Unit,
    onCopyCode: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AmberUi.SurfaceRaised, shape)
            .border(1.dp, AmberUi.Outline, shape)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.name,
                        color = AmberUi.Text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AmberUi.Accent.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = ControlStoreManager.categoryLabel(entry.category),
                            color = AmberUi.AccentSoft,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = "Tác giả: ${entry.author} • ${entry.buttonCount} nút • ${entry.downloads} lượt tải",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = String.format(Locale.US, "★ %.1f (%d)", entry.ratingAvg, entry.ratingCount),
                color = Amber.Yellow,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        if (entry.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = entry.description,
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Thanh chọn đánh giá 1-5 sao
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (star in 1..5) {
                    val active = (myRating ?: 0) >= star
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onRate(star) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (active) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Đánh giá $star sao",
                            tint = if (active) Amber.Yellow else AmberUi.TextDim,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            AmberButton(
                text = "Mã",
                onClick = onCopyCode,
                style = AmberButtonStyle.Ghost,
                height = 38.dp
            )
            AmberButton(
                text = "Lưu",
                onClick = onSavePreset,
                style = AmberButtonStyle.Ghost,
                height = 38.dp
            )
            AmberButton(
                text = "Dùng",
                onClick = onUseNow,
                style = AmberButtonStyle.Primary,
                height = 38.dp
            )
        }
    }
}

@Composable
private fun PublishControlDialog(
    onDismiss: () -> Unit,
    onPublished: (ControlStoreManager.StoreEntry) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ControlStoreManager.CAT_SURVIVAL) }

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 500.dp),
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Chia sẻ layout hiện tại",
                color = AmberUi.Text,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp
            )
            NuxTextField(value = name, onValueChange = { name = it }, placeholder = "Tên layout (vd: PvP 4 ngón)", singleLine = true)
            NuxTextField(value = author, onValueChange = { author = it }, placeholder = "Tên của bạn", singleLine = true)
            NuxTextField(value = description, onValueChange = { description = it }, placeholder = "Mô tả ngắn cách bấm...", singleLine = false)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ControlStoreManager.CATEGORIES.filter { it.first != ControlStoreManager.CAT_ALL }.forEach { (id, label) ->
                    AmberChoicePill(text = label, selected = category == id, onClick = { category = id })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmberButton(text = "Hủy", onClick = onDismiss, style = AmberButtonStyle.Ghost, modifier = Modifier.weight(1f), height = 42.dp)
                AmberButton(
                    text = "Đăng & chép mã",
                    onClick = {
                        scope.launch {
                            val currentButtons = ControlLayoutManager.buttons.value.ifEmpty {
                                ControlLayoutManager.getDefaultButtons()
                            }
                            val res = withContext(Dispatchers.IO) {
                                ControlStoreManager.publishCurrentLayout(
                                    context, name, author, category, description, currentButtons
                                )
                            }
                            res.onSuccess(onPublished).onFailure {
                                Toast.makeText(context, it.message ?: "Không thể chia sẻ", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    style = AmberButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                    height = 42.dp
                )
            }
        }
    }
}

@Composable
fun ImportControlCodeDialog(
    onDismiss: () -> Unit,
    onImported: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var presetName by remember { mutableStateOf("") }
    var codeText by remember { mutableStateOf("") }
    var applyImmediately by remember { mutableStateOf(true) }

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 520.dp),
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Nhập / Xuất mã chia sẻ Control",
                color = AmberUi.Text,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp
            )
            Text(
                text = "Dán mã bắt đầu bằng EJC1:... hoặc JSON layout, hoặc sao chép mã của layout bạn đang dùng.",
                color = AmberUi.TextDim,
                fontSize = 12.sp
            )
            NuxTextField(value = presetName, onValueChange = { presetName = it }, placeholder = "Tên lưu preset (tùy chọn)", singleLine = true)
            NuxTextField(value = codeText, onValueChange = { codeText = it }, placeholder = "Dán mã EJC1:... hoặc JSON", singleLine = false)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmberChoicePill(
                    text = if (applyImmediately) "Lưu & Dùng luôn" else "Chỉ lưu Preset",
                    selected = applyImmediately,
                    onClick = { applyImmediately = !applyImmediately }
                )
                Spacer(modifier = Modifier.weight(1f))
                AmberButton(
                    text = "Chép mã hiện tại",
                    onClick = {
                        val buttons = ControlLayoutManager.buttons.value.ifEmpty { ControlLayoutManager.getDefaultButtons() }
                        val code = ControlLayoutIO.toShareCode(buttons)
                        copyTextToClipboard(context, "Control Share Code", code)
                        Toast.makeText(context, "Đã sao chép mã layout hiện tại!", Toast.LENGTH_SHORT).show()
                    },
                    style = AmberButtonStyle.Ghost,
                    height = 40.dp
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmberButton(text = "Hủy", onClick = onDismiss, style = AmberButtonStyle.Ghost, modifier = Modifier.weight(1f), height = 42.dp)
                AmberButton(
                    text = "Nhập layout",
                    onClick = {
                        val parsed = ControlLayoutIO.fromShareCode(codeText)
                        if (parsed !is ControlLayoutIO.ImportResult.Ok) {
                            Toast.makeText(context, "Mã hoặc JSON layout không hợp lệ!", Toast.LENGTH_SHORT).show()
                            return@AmberButton
                        }
                        val finalName = ControlPresetManager.cleanName(presetName).ifBlank {
                            "Control chia sẻ"
                        }
                        scope.launch {
                            val dir = ControlPresetManager.dir(context)
                            withContext(Dispatchers.IO) {
                                if (applyImmediately) {
                                    ControlPresetManager.savePrevious(dir, ControlLayoutManager.exportJson(context))
                                    ControlLayoutManager.importLayout(context, parsed.buttons)
                                }
                                ControlPresetManager.saveButtons(dir, finalName, parsed.buttons)
                            }
                            onImported(finalName)
                        }
                    },
                    style = AmberButtonStyle.Primary,
                    modifier = Modifier.weight(1.2f),
                    height = 42.dp
                )
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
