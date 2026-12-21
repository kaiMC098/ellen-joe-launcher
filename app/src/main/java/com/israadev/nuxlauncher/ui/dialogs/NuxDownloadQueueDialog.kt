package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.download.DownloadQueue
import com.israadev.nuxlauncher.core.download.DownloadStatus
import com.israadev.nuxlauncher.core.download.DownloadTask
import com.israadev.nuxlauncher.ui.components.AmberActionButton
import com.israadev.nuxlauncher.ui.components.AmberOverlay
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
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
    val shape = RoundedCornerShape(24.dp)

    AmberOverlay(onDismiss = onDismissRequest, scrimAlpha = 0.68f) {
        Box(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.94f)
                .clip(shape)
                .background(Color(0xFF18171C), shape)
                .border(1.dp, AmberUi.OutlineStrong, shape)
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Hàng đợi tải xuống",
                    color = AmberUi.Text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Tối đa ${DownloadQueue.maxConcurrent} tải cùng lúc. Có thể tạm dừng/tiếp tục/thử lại.",
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                if (tasks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(14.dp))
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "Không có tác vụ tải xuống.", color = AmberUi.TextDim, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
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

@Composable
private fun QueueTaskRow(task: DownloadTask) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, AmberUi.Outline, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.name,
                    color = AmberUi.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusLabel(task.status),
                    color = when (task.status) {
                        DownloadStatus.ERROR -> Color(0xFFFF8A80)
                        DownloadStatus.COMPLETED -> Color(0xFF9BE59B)
                        else -> AmberUi.TextDim
                    },
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = progressSummary(task),
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.status == DownloadStatus.ERROR) {
                    task.error?.takeIf { it.isNotBlank() }?.let { errorText ->
                        Text(
                            text = errorText,
                            color = Color(0xFFFF8A80),
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when (task.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    IconButton(onClick = { DownloadQueue.pause(task.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.Pause, contentDescription = "Tạm dừng", tint = AmberUi.Text)
                    }
                }
                DownloadStatus.PAUSED -> {
                    IconButton(onClick = { DownloadQueue.resume(task.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Tiếp tục", tint = AmberUi.Text)
                    }
                }
                DownloadStatus.ERROR, DownloadStatus.COMPLETED -> {
                    IconButton(onClick = { DownloadQueue.retry(task.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Thử lại", tint = AmberUi.Text)
                    }
                }
            }

            IconButton(onClick = { DownloadQueue.cancel(task.id) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Delete, contentDescription = "Xóa", tint = AmberUi.TextDim)
            }
        }

        if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.PAUSED || (task.progress > 0f && task.status != DownloadStatus.ERROR)) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { task.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = AmberUi.Accent,
                trackColor = Color.White.copy(alpha = 0.08f)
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
