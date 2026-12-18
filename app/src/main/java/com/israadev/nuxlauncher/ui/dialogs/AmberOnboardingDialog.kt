package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.ui.components.AmberAlert
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.theme.AmberUi

/**
 * Cổng hiển thị onboarding lần đầu: chỉ bật khi các dialog chuỗi khởi động đã xong,
 * không có pop-up cập nhật/"có gì mới" đang mở, và người dùng chưa hoàn tất onboarding.
 */
internal fun shouldShowOnboarding(
    introDone: Boolean,
    migrationIdle: Boolean,
    updateOpen: Boolean,
    whatsNewOpen: Boolean,
    completed: Boolean
): Boolean = introDone && migrationIdle && !updateOpen && !whatsNewOpen && !completed

private data class OnboardingPage(
    val title: String,
    val icon: String,
    val body: String,
    val hint: String
)

@Composable
fun AmberOnboardingDialog(
    enabled: Boolean,
    onFinished: () -> Unit
) {
    if (!enabled) return

    val pages = remember {
        listOf(
            OnboardingPage(
                title = "Tải game",
                icon = "download",
                body = "Tải phiên bản Minecraft Bedrock bạn muốn chơi ngay trong launcher.",
                hint = "Vào tab Tải xuống, chọn phiên bản rồi chờ tải xong."
            ),
            OnboardingPage(
                title = "Tạo instance",
                icon = "copy",
                body = "Mỗi instance là một bản cài riêng với mod, gói tài nguyên và cài đặt của nó.",
                hint = "Mở tab Instance để tạo bản mới hoặc nhân bản bản đang có."
            ),
            OnboardingPage(
                title = "Chỉnh control",
                icon = "gamepad",
                body = "Tùy chỉnh nút điều khiển cảm ứng cho phù hợp với cách bạn chơi.",
                hint = "Vào Cài đặt > Điều khiển để chỉnh bố cục, kích thước và độ mờ nút."
            ),
            OnboardingPage(
                title = "Hoàn tất",
                icon = "check",
                body = "Bạn đã sẵn sàng. Chọn instance rồi bấm PLAY để bắt đầu chơi.",
                hint = "Bạn có thể xem lại các mẹo này bất cứ lúc nào trong Cài đặt."
            )
        )
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    val page = pages[pageIndex]
    val isLast = pageIndex == pages.lastIndex

    AmberAlert(
        onDismissRequest = onFinished,
        title = page.title,
        icon = page.icon,
        accent = AmberUi.Accent,
        actions = {
            AmberButton(
                text = "Bỏ qua",
                onClick = onFinished,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Ghost
            )
            if (pageIndex > 0) {
                AmberButton(
                    text = "Quay lại",
                    onClick = { pageIndex -= 1 },
                    modifier = Modifier.weight(1f),
                    style = AmberButtonStyle.Ghost
                )
            }
            AmberButton(
                text = if (isLast) "Bắt đầu" else "Tiếp",
                onClick = {
                    if (isLast) onFinished() else pageIndex += 1
                },
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Primary
            )
        }
    ) {
        Text(
            text = "Bước ${pageIndex + 1}/${pages.size}",
            color = AmberUi.Accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = page.body,
            color = Amber.Text,
            fontSize = 14.sp,
            lineHeight = 21.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            color = Color.White.copy(alpha = 0.05f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = page.hint,
                color = Amber.TextDim,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            pages.forEachIndexed { index, _ ->
                val active = index == pageIndex
                Surface(
                    color = if (active) AmberUi.Accent else Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .height(6.dp)
                        .weight(1f)
                ) {}
                if (index != pages.lastIndex) Spacer(modifier = Modifier.width(6.dp))
            }
        }
    }
}
