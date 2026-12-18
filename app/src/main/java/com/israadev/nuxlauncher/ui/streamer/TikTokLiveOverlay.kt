package com.israadev.nuxlauncher.ui.streamer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.core.streamer.TikTokLiveManager

/**
 * Overlay nhỏ hiển thị event TikTok Live (comment/gift/join/follow).
 * Không log sessionId. Tự dừng khi overlay tắt / low-end mode / caller yêu cầu dừng.
 */
@Composable
fun TikTokLiveOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    username: String,
    sessionId: String?,
    lowEndMode: Boolean,
    inGame: Boolean = false
) {
    val events by TikTokLiveManager.events.collectAsState()
    val status by TikTokLiveManager.status.collectAsState()

    LaunchedEffect(enabled, username, sessionId, lowEndMode, inGame) {
        val shouldRun = enabled && !lowEndMode && !inGame && username.isNotBlank()
        if (shouldRun) {
            TikTokLiveManager.connect(username, sessionId)
        } else {
            TikTokLiveManager.stopIfInactive(enabled, lowEndMode, inGame)
            if (!enabled || username.isBlank()) TikTokLiveManager.disconnect()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Không rò kết nối khi overlay bị tháo khỏi composition.
            if (!enabled || lowEndMode || inGame) TikTokLiveManager.disconnect()
        }
    }

    if (!enabled || username.isBlank() || lowEndMode || inGame) return

    val shown = events.takeLast(5).asReversed()
    Column(
        modifier = modifier
            .widthIn(max = 260.dp)
            .background(Color(0xAA121217), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "TikTok LIVE • ${status}",
            color = Color(0xFFFFD60A),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        shown.forEach { e ->
            val line = when (e.type) {
                "comment" -> "${e.user}: ${e.message}"
                "gift" -> "${e.user} sent ${e.message}"
                "join" -> "${e.user} joined"
                "follow" -> "${e.user} followed"
                "error" -> "Error: ${e.message}"
                else -> e.message
            }
            Text(
                text = line,
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 2
            )
        }
    }
}

/** Convenience wrapper đọc settings hiện tại. */
@Composable
fun TikTokLiveOverlayFromSettings(modifier: Modifier = Modifier, inGame: Boolean = false) {
    val settings by SettingsManager.settings.collectAsState()
    TikTokLiveOverlay(
        modifier = modifier,
        enabled = settings.tiktokLiveOverlayEnabled,
        username = settings.tiktokLiveUsername,
        sessionId = settings.tiktokSessionId.ifBlank { null },
        lowEndMode = settings.lowEndMode,
        inGame = inGame
    )
}
