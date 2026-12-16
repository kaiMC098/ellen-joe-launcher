@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.screens.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.ChipSelector
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.SliderRow
import com.ellenjoe.launcher.ui.components.ToggleRow

private data class RendererOption(val name: String, val desc: String)

private val RENDERERS = listOf(
    RendererOption("OpenGL ES", "Qua gl4es — tương thích nhất, ổn định trên mọi máy. Khuyên dùng khi mới bắt đầu."),
    RendererOption("Vulkan (Zink)", "Qua Mesa Zink — mới hơn, máy mạnh thường được FPS cao hơn. Một số shader cũ có thể lỗi."),
    RendererOption("VirGL", "virtio-gpu kiểu PC — đẹp nhưng nặng máy và hao pin. Chỉ cho máy khoẻ."),
    RendererOption("ANGLE", "OpenGL ES theo chuẩn Google qua Vulkan/Direct3D — ổn định, hợp một số máy lạ driver."),
    RendererOption("Vulkan Native", "Gọi Vulkan trực tiếp bằng Mesa native — tiềm năng FPS cao nhất, cần máy hỗ trợ tốt."),
    RendererOption("Phần mềm (CPU)", "Chạy bằng CPU (llvmpipe/Lavapipe) — chậm, chỉ dùng để mở game khi GPU lỗi.")
)

@Composable
fun RamRenderSettings(controller: AppController) {
    val settings = controller.settings
    SettingsCard("RAM & Trình kết xuất") {
        Text(
            "Chỉnh đúng máy thì game mượt và mát. Cấp RAM quá tay cho máy yếu thường gây giật vì hệ thống phải thu hồi bộ nhớ.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        SliderRow(
            label = "RAM cấp cho game",
            valueText = com.ellenjoe.launcher.data.formatRamGB(settings.ramGB),
            value = settings.ramGB,
            valueRange = 1f..8f,
            steps = 13
        ) { v -> controller.updateSettings { ramGB = v } }

        listOf(2f to "Máy 4GB → 2GB", 3f to "Máy 6GB → 3GB", 4f to "Máy 8GB → 4GB", 6f to "Máy 12GB+ → 6GB")
            .chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    pair.forEach { (v, label) ->
                        FilterChip(
                            selected = settings.ramGB == v,
                            onClick = { controller.updateSettings { ramGB = v } },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

        Spacer(Modifier.height(6.dp))
        Text("Java Runtime mặc định", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(
            "Tự động theo phiên bản khi đổi bản ở trang Chơi: ≤1.16 dùng Java 8 • 1.17 dùng Java 16 • 1.18–1.20.4 dùng Java 17 • 1.20.5+ dùng Java 21.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ChipSelector(listOf("Java 8", "Java 16", "Java 17", "Java 21"), settings.javaRuntime) { r ->
            controller.updateSettings { javaRuntime = r }
            controller.toast("Runtime mặc định: $r")
        }

        Spacer(Modifier.height(10.dp))
        Text("TRÌNH KẾT XUẤT ĐỒ HOẠ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        RENDERERS.chunked(3).forEach { rowRenderers ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            rowRenderers.forEach { r ->
                val selected = settings.renderer == r.name
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.18f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { controller.updateSettings { renderer = r.name } },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(r.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(r.desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        }

        // Phase 9: driver đồ hoạ chi tiết theo đúng các setting của Zalith
        // (RendererSettings: vulkanDriver/zinkPreferSystemDriver/
        // sfpewPluginLayer/sfpewRelaxedContext). Mỗi mục chỉ sáng khi renderer
        // đang chọn thật sự dùng tới nó — renderer còn lại hiện mờ kèm chú
        // thích thay vì ẩn hẳn, để người dùng vẫn thấy giá trị đã lưu và biết
        // phải đổi renderer nào mới áp dụng được. Các giá trị chuẩn hoá/id đều
        // lấy từ ZalithMappings (hàm thuần, có unit test).
        Spacer(Modifier.height(14.dp))
        Text("DRIVER ĐỒ HOẠ (Vulkan / Zink / SFPEW)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(
            "Đúng các setting driver của engine Zalith. Mục nào mờ là renderer hiện hành (${settings.renderer}) không dùng tới — đổi renderer ở trên để bật, giá trị đã lưu vẫn giữ nguyên.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        val vulkanDriverRelevant = ZalithMappings.rendererUsesVulkanDriver(settings.renderer)
        val zinkDriverRelevant = ZalithMappings.rendererUsesZinkSystemDriverPreference(settings.renderer)
        val sfpewRelevant = ZalithMappings.rendererUsesSfpew(settings.renderer)
        val currentVulkanDriver = ZalithMappings.normalizeVulkanDriver(settings.vulkanDriver)
        val vulkanDriverOptions = ZalithMappings.VULKAN_DRIVER_OPTIONS + if (
            ZalithMappings.VULKAN_DRIVER_OPTIONS.none { it.value == currentVulkanDriver }
        ) {
            listOf(
                ZalithMappings.VulkanDriverOption(
                    label = currentVulkanDriver,
                    value = currentVulkanDriver,
                    description = "Driver plugin đã lưu trước đó (id là tên gói APK của plugin driver)."
                )
            )
        } else {
            emptyList()
        }

        Text("Vulkan driver", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(
            ZalithMappings.VULKAN_DRIVER_OPTIONS.firstOrNull { it.value == currentVulkanDriver }
                ?.description
                ?: "Driver plugin đã lưu (theo tên gói APK).",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().alpha(if (vulkanDriverRelevant) 1f else 0.45f)
        ) {
            vulkanDriverOptions.forEach { option ->
                FilterChip(
                    selected = currentVulkanDriver == option.value,
                    enabled = vulkanDriverRelevant,
                    onClick = { controller.updateSettings { vulkanDriver = option.value } },
                    label = { Text(option.label, fontSize = 11.sp) }
                )
            }
        }
        Text(
            "Giá trị Zalith đang lưu: $currentVulkanDriver" +
                if (vulkanDriverRelevant) "."
                else " — mờ vì renderer này không nạp driver Vulkan; chọn Vulkan (Zink) hoặc Vulkan Native để áp dụng.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        DriverToggleRow(
            title = "Ưu tiên driver hệ thống cho Zink",
            desc = "Cho Mesa Zink ưu tiên driver Vulkan hệ thống của máy trước Turnip đóng gói (zinkPreferSystemDriver). Chỉ renderer Vulkan (Zink) đọc mục này.",
            checked = settings.zinkPreferSystemDriver,
            enabled = zinkDriverRelevant
        ) { v -> controller.updateSettings { zinkPreferSystemDriver = v } }

        DriverToggleRow(
            title = "Lớp tương thích SFPEW",
            desc = "Bật lớp SimpleFPEWrapper cho renderer có hỗ trợ SFPEW (sfpewPluginLayer). Với ANGLE (MobileGlues), Ellen đồng bộ mục này vào công tắc SFPEW riêng của chính renderer khi chơi.",
            checked = settings.sfpewPluginLayer,
            enabled = sfpewRelevant
        ) { v -> controller.updateSettings { sfpewPluginLayer = v } }

        DriverToggleRow(
            title = "SFPEW — relaxed context",
            desc = "Nới lỏng yêu cầu context khi SFPEW chạy (sfpewRelaxedContext), chỉ có tác dụng khi lớp SFPEW ở trên đang bật lúc vào game.",
            checked = settings.sfpewRelaxedContext,
            enabled = sfpewRelevant
        ) { v -> controller.updateSettings { sfpewRelaxedContext = v } }

        if (!sfpewRelevant) {
            Text(
                "Hai mục SFPEW đang mờ vì renderer hiện hành không dùng SFPEW — chọn ANGLE (MobileGlues) để bật.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(14.dp))
        SliderRow("Tỉ lệ phân giải", "${settings.resolutionScale}%", settings.resolutionScale.toFloat(), 50f..100f, steps = 4) { v ->
            controller.updateSettings { resolutionScale = v.toInt() }
        }
        Text("Điện thoại nóng máy: kéo xuống 70–80% để giảm tải đồ hoạ.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        SliderRow("Khoảng cách hiển thị", "${settings.renderDistance} chunk", settings.renderDistance.toFloat(), 4f..16f, steps = 5) { v ->
            controller.updateSettings { renderDistance = v.toInt() }
        }

        Text("Giới hạn FPS", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        ChipSelector(listOf("30 FPS", "60 FPS", "120 FPS", "Không giới hạn"), settings.fpsLimit) { v ->
            controller.updateSettings { fpsLimit = v }
        }

        ToggleRow("Đồ hoạ nhanh (Fast Graphics)", "Tắt mây và bóng đổ để tăng FPS trên máy yếu", settings.fastGraphics) { v ->
            controller.updateSettings { fastGraphics = v }
        }

        Spacer(Modifier.height(6.dp))
        val hint = when {
            settings.ramGB <= 2f -> "Gợi ý: ${settings.ramGB}GB + OpenGL ES + ${settings.renderDistance} chunk là cân bằng cho đa số máy. Game cần Java ${settings.javaRuntime} cho bản ${settings.selectedVersion}."
            settings.ramGB <= 4f -> "Gợi ý: mức này hợp máy 8GB RAM, có thể bật thêm shader nhẹ ở mục Tải nội dung."
            else -> "RAM cao chỉ tốt khi máy thật sự khoẻ — cấp quá nhiều có thể gây giật khi app khác đang chạy nền."
        }
        Text(hint, fontSize = 12.sp, color = Color(0xFFFFB3C6))
    }
}

/**
 * Một dòng bật/tắt của nhóm driver Phase 9: bản địa của màn này (thay vì dùng
 * `ToggleRow` không có trạng thái mờ) để mục không liên quan tới renderer hiện
 * hành thì mờ và không bấm được, kèm chú thích ở phần mô tả.
 */
@Composable
private fun DriverToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = enabled) { onChange(!checked) }
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
