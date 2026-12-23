package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.download.DownloadQueue
import com.israadev.nuxlauncher.core.download.DownloadStatus
import com.israadev.nuxlauncher.core.download.DownloadTask
import com.israadev.nuxlauncher.ui.components.AmberActionButton
import com.israadev.nuxlauncher.ui.components.AmberOverlay
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenGlassRole
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.israadev.nuxlauncher.ui.theme.NuxType
import com.israadev.nuxlauncher.ui.theme.ellenGlass
import java.util.Locale

/**
 * Dialog hàng đợi tải xuống: hiển thị task với nút pause/resume/retry/xóa.
 * Dùng chung cho tải mod/resource và làm điểm vào quan sát tải.
 */
@Composable
fun NuxDownloadQueueDialog(
    onDismissRequest: () -> Unit
) {
    val tasks by DownloadQueue.tasks.collectAsState()

    AmberOverlay(onDismiss = onDismissRequest, scrimAlpha = 0.68f) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // Daftar menyesuaikan tinggi layar: di HP landscape pendek tetap muat tanpa terpotong.
            val listHeight = (maxHeight * 0.36f).coerceIn(64.dp, 280.dp)
            Box(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth(0.94f)
                    // Lembar unduhan: kaca terkendali dengan tabir gelap, bukan lapisan penuh layar.
                    .ellenGlass(NuxSizes.ShapeDialog, EllenGlassRole.Sheet)
                    .padding(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(AmberUi.Secondary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Hàng đợi tải xuống",
                            color = AmberUi.Text,
                            style = NuxType.Headline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Tối đa ${DownloadQueue.maxConcurrent} tải cùng lúc. Có thể tạm dừng/tiếp tục/thử lại.",
                        color = AmberUi.TextDim,
                        style = NuxType.Label,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )

                    if (tasks.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(NuxSizes.ShapeSmall)
                                .background(NuxColors.SurfaceWhite, NuxSizes.ShapeSmall)
                                .drawBehind { drawRect(NuxGradients.SheenSoft) }
                                .border(1.dp, NuxGradients.edge(AmberUi.Outline), NuxSizes.ShapeSmall)
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                tint = AmberUi.Secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Không có tác vụ tải xuống.",
                                color = AmberUi.TextDim,
                                style = NuxType.Label,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(listHeight),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(tasks, key = { it.id }) { task ->
                                QueueTaskRow(task = task)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AmberActionButton(
                            text = "Coba lagi semua",
                            onClick = { DownloadQueue.retryAllFailed() },
                            enabled = tasks.any {
                                it.status == DownloadStatus.ERROR || it.status == DownloadStatus.PAUSED
                            },
                            filled = false
                        )
                        AmberActionButton(text = "Đóng", onClick = onDismissRequest)
                    }
                }
            }
        }
    }
}

/** Tombol ikon kecil berbentuk lingkaran kaca untuk kendali satu unduhan. */
@Composable
private fun QueueIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = AmberUi.Text
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(AmberUi.SurfaceRaised, CircleShape)
            .drawBehind { drawRect(NuxGradients.SheenSoft) }
            .border(1.dp, NuxGradients.edge(AmberUi.Outline), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun QueueTaskRow(task: DownloadTask) {
    val shape = NuxSizes.ShapeSmall
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NuxColors.SurfaceWhite, shape)
            .drawBehind { drawRect(NuxGradients.SheenSoft) }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), shape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.name,
                    color = AmberUi.Text,
                    style = NuxType.BodyStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusLabel(task.status),
                    color = when (task.status) {
                        DownloadStatus.ERROR -> AmberUi.Danger
                        DownloadStatus.COMPLETED -> AmberUi.Success
                        else -> AmberUi.TextDim
                    },
                    style = NuxType.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = progressSummary(task),
                    color = AmberUi.TextDim,
                    style = NuxType.Caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.status == DownloadStatus.ERROR) {
                    task.error?.takeIf { it.isNotBlank() }?.let { errorText ->
                        Text(
                            text = errorText,
                            color = AmberUi.Danger,
                            style = NuxType.Caption,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            when (task.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    QueueIconButton(Icons.Outlined.Pause, "Tạm dừng", onClick = { DownloadQueue.pause(task.id) })
                }
                DownloadStatus.PAUSED -> {
                    QueueIconButton(Icons.Outlined.PlayArrow, "Tiếp tục", onClick = { DownloadQueue.resume(task.id) })
                }
                DownloadStatus.ERROR, DownloadStatus.COMPLETED -> {
                    QueueIconButton(Icons.Outlined.Refresh, "Thử lại", onClick = { DownloadQueue.retry(task.id) })
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            QueueIconButton(Icons.Outlined.Delete, "Xóa", onClick = { DownloadQueue.cancel(task.id) }, tint = AmberUi.TextDim)
        }

        if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.PAUSED || (task.progress > 0f && task.status != DownloadStatus.ERROR)) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { task.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = if (task.status == DownloadStatus.COMPLETED) AmberUi.Secondary else AmberUi.Accent,
                trackColor = AmberUi.SurfaceHigh
            )
        }
    }
}

private fun statusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.QUEUED -> "Đang chờ"
    DownloadStatus.DOWNLOADING -> "Đang tải"
    DownloadStatus.PAUSED -> "Tạm dừng"
    DownloadStatus.COMPLETED -> "Hoàn tất"
    DownloadStatus.ERROR -> "Lỗi"
}

/** Satu baris ringkas: persen, ukuran terunduh/total, lalu kecepatan. */
private fun progressSummary(task: DownloadTask): String {
    val percent = (task.progress.coerceIn(0f, 1f) * 100f).toInt()
    val size = if (task.totalBytes > 0L) {
        "${formatBytes(task.bytes)} / ${formatBytes(task.totalBytes)}"
    } else {
        formatBytes(task.bytes)
    }
    val speed = String.format(Locale.US, "%.2f MB/s", task.bytesPerSecond.coerceAtLeast(0L) / 1048576.0)
    return "$percent% · $size · $speed"
}

private fun formatBytes(bytes: Long): String {
    val value = bytes.coerceAtLeast(0L)
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        value >= gb -> String.format(Locale.US, "%.2f GB", value / gb)
        value >= mb -> String.format(Locale.US, "%.1f MB", value / mb)
        value >= kb -> String.format(Locale.US, "%.0f KB", value / kb)
        else -> "$value B"
    }
}
