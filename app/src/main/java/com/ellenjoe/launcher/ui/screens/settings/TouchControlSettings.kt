@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.SliderRow
import com.ellenjoe.launcher.ui.components.ToggleRow
import com.ellenjoe.launcher.ui.components.TouchPreview

@Composable
fun TouchControlSettings(controller: AppController) {
    val settings = controller.settings
    SettingsCard("Điều khiển cảm ứng") {
        Text(
            "Kéo cả cụm joystick và cụm nút A/B/Nhảy/Đặt trong khung dưới để đặt vị trí; thả tay thì lưu. Vị trí đã đặt được áp cho nút ảo khi vào game.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        TouchPreview(
            controller,
            onJoystickOffsetChange = { x, y ->
                controller.updateSettings { joyOffsetX = x; joyOffsetY = y }
            },
            onButtonsOffsetChange = { x, y ->
                controller.updateSettings { btnOffsetX = x; btnOffsetY = y }
            }
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                controller.updateSettings {
                    joyOffsetX = 0f; joyOffsetY = 0f; btnOffsetX = 0f; btnOffsetY = 0f
                }
            },
            enabled = settings.joyOffsetX != 0f || settings.joyOffsetY != 0f ||
                settings.btnOffsetX != 0f || settings.btnOffsetY != 0f
        ) { Text("Đặt lại vị trí") }
        Spacer(Modifier.height(12.dp))

        Text("Mẫu bố trí nhanh", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            FilterChip(selected = settings.joySide == "left" && settings.ctlSize == 58, onClick = {
                controller.updateSettings { joySide = "left"; ctlSize = 58; ctlOpacity = 100; showJoystick = true; showCtlButtons = true }
            }, label = { Text("Mặc định") })
            FilterChip(selected = settings.joySide == "left" && settings.ctlSize == 66, onClick = {
                controller.updateSettings { joySide = "left"; ctlSize = 66 }
            }, label = { Text("Thuận tay trái") })
            FilterChip(selected = settings.joySide == "right", onClick = {
                controller.updateSettings { joySide = "right"; ctlSize = 66 }
            }, label = { Text("Thuận tay phải") })
            FilterChip(selected = settings.ctlSize == 48, onClick = {
                controller.updateSettings { ctlSize = 48; ctlOpacity = 75 }
            }, label = { Text("Gọn màn hình nhỏ") })
        }

        SliderRow("Kích thước nút (tối thiểu 48px để chạm chuẩn)", "${settings.ctlSize}px", settings.ctlSize.toFloat(), 48f..84f, steps = 12) { v ->
            controller.updateSettings { ctlSize = v.toInt() }
        }
        SliderRow("Độ trong suốt nút", "${settings.ctlOpacity}%", settings.ctlOpacity.toFloat(), 30f..100f, steps = 13) { v ->
            controller.updateSettings { ctlOpacity = v.toInt() }
        }
        SliderRow("Độ nhạy cảm ứng", "${settings.touchSensitivity}", settings.touchSensitivity.toFloat(), 1f..10f, steps = 8) { v ->
            controller.updateSettings { touchSensitivity = v.toInt() }
        }

        ToggleRow("Hiện cần điều khiển (joystick)", "Di chuyển bằng tay trái hoặc tay phải tuỳ mẫu bố trí", settings.showJoystick) { v ->
            controller.updateSettings { showJoystick = v }
        }
        ToggleRow("Hiện nút Nhảy / Đặt block / Tấn công", "Các nút thao tác chính trong game", settings.showCtlButtons) { v ->
            controller.updateSettings { showCtlButtons = v }
        }
        ToggleRow("Rung nhẹ khi bấm nút", "Phản hồi xúc giác trên điện thoại hỗ trợ rung", settings.touchVibration) { v ->
            controller.updateSettings { touchVibration = v }
        }
    }
}
