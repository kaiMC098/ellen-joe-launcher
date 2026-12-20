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
                title = "Unduh game",
                icon = "download",
                body = "Unduh versi Minecraft Bedrock yang ingin kamu mainkan langsung di launcher.",
                hint = "Buka tab Unduhan, pilih versi, lalu tunggu unduhan selesai."
            ),
            OnboardingPage(
                title = "Buat instance",
                icon = "copy",
                body = "Setiap instance adalah pemasangan terpisah dengan mod, resource pack, dan pengaturannya sendiri.",
                hint = "Buka tab Instance untuk membuat yang baru atau menggandakan yang sudah ada."
            ),
            OnboardingPage(
                title = "Atur control",
                icon = "gamepad",
                body = "Sesuaikan tombol kontrol sentuh agar cocok dengan cara kamu bermain.",
                hint = "Buka Pengaturan > Kontrol untuk mengatur tata letak, ukuran, dan transparansi tombol."
            ),
            OnboardingPage(
                title = "Selesai",
                icon = "check",
                body = "Kamu sudah siap. Pilih instance lalu tekan PLAY untuk mulai bermain.",
                hint = "Kamu bisa melihat tips ini lagi kapan saja di Pengaturan."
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
                text = "Lewati",
                onClick = onFinished,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Ghost
            )
            if (pageIndex > 0) {
                AmberButton(
                    text = "Kembali",
                    onClick = { pageIndex -= 1 },
                    modifier = Modifier.weight(1f),
                    style = AmberButtonStyle.Ghost
                )
            }
            AmberButton(
                text = if (isLast) "Mulai" else "Lanjut",
                onClick = {
                    if (isLast) onFinished() else pageIndex += 1
                },
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Primary
            )
        }
    ) {
        Text(
            text = "Langkah ${pageIndex + 1}/${pages.size}",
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
