@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.screens.settings

import android.view.InputDevice
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.SliderRow
import com.ellenjoe.launcher.ui.components.ToggleRow

private fun padLabels(scheme: String): List<String> = when (scheme) {
    "PlayStation" -> listOf("Cross", "Circle", "Square", "Triangle")
    "Nintendo" -> listOf("B", "A", "Y", "X")
    else -> listOf("A", "B", "X", "Y") // Xbox
}

@Composable
fun GamepadSettings(controller: AppController) {
    val settings = controller.settings
    var scanTick by remember { mutableIntStateOf(0) }
    val devices = remember(scanTick) {
        val blocked = listOf("touchscreen", "virtual", "uinput", "gpio", "headset", "goodix", "ft5x", "synaptics")
        val looksLikeGamepad = listOf("xbox", "playstation", "dual", "nintendo", "controller", "gamepad", "8bitdo", "gamesir")
        InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }
            .filter { dev ->
                if (dev.isVirtual) return@filter false
                val lower = dev.name.lowercase()
                if (blocked.any { lower.contains(it) }) return@filter false
                val src = dev.sources
                (src and InputDevice.SOURCE_GAMEPAD) != 0 ||
                    ((src and InputDevice.SOURCE_JOYSTICK) != 0 && looksLikeGamepad.any { lower.contains(it) })
            }
            .distinctBy { it.descriptor }
    }
    val labels = padLabels(settings.padScheme)

    SettingsCard("Kết nối tay cầm") {
        Text(
            "Tay cầm Bluetooth/USB loại Xbox, PlayStation, Nintendo hoặc tay cầm điện thoại. Android tự liệt kê thiết bị thật — việc ghép đôi Bluetooth làm trong Cài đặt Android.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        if (devices.isEmpty()) {
            Text("Chưa thấy tay cầm nào đang kết nối. Bật tay cầm, ghép đôi Bluetooth nếu cần, rồi bấm Quét lại.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            devices.forEach { d ->
                Text("• ${d.name}  (vendor ${d.vendorId}, product ${d.productId})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        PinkButton("Quét lại thiết bị", onClick = {
            scanTick++
            controller.log("Quét tay cầm: thấy ${devices.size} thiết bị")
            controller.toast("Đã quét: ${devices.size} tay cầm")
        })

        Spacer(Modifier.height(16.dp))
        Text("Sơ đồ nút", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            listOf("Xbox", "PlayStation", "Nintendo").forEach { scheme ->
                FilterChip(
                    selected = settings.padScheme == scheme,
                    onClick = { controller.updateSettings { padScheme = scheme } },
                    label = { Text(scheme) }
                )
            }
        }

        // Sơ đồ tay cầm minh hoạ
        Box(
            modifier = Modifier.fillMaxWidth().height(152.dp)
                .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(60.dp))
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(60.dp))
        ) {
            PadButton(labels[3], Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 92.dp))
            PadButton(labels[1], Modifier.align(Alignment.CenterEnd).padding(end = 42.dp))
            PadButton(labels[0], Modifier.align(Alignment.BottomEnd).padding(bottom = 14.dp, end = 92.dp))
            PadButton(labels[2], Modifier.align(Alignment.CenterEnd).padding(end = 142.dp))
            Box(
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 44.dp).size(54.dp)
                    .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("L3", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            Box(
                modifier = Modifier.align(Alignment.Center).padding(start = 110.dp).size(42.dp)
                    .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("R3", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            Text("LB", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart).padding(14.dp))
            Text("RB", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(14.dp))
        }
        Text(
            "Chú thích: ${labels[0]} = nút dưới (nhảy), ${labels[1]} = nút phải (thoát/lùi), ${labels[2]} = nút trái, ${labels[3]} = nút trên (leo/túi đồ tuỳ game).",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp)
        )

        SliderRow("Độ nhạy cần analog (deadzone)", "${settings.padDeadzone}%", settings.padDeadzone.toFloat(), 0f..40f, steps = 39) { v ->
            controller.updateSettings { padDeadzone = v.toInt() }
        }
        ToggleRow("Rung tay cầm", "Rung khi bị đánh hoặc phá block (nếu tay cầm hỗ trợ)", settings.padVibration) { v ->
            controller.updateSettings { padVibration = v }
        }
        ToggleRow("Tự kết nối lại khi mở app", "Nhớ tay cầm đã ghép trước đó", settings.padAutoReconnect) { v ->
            controller.updateSettings { padAutoReconnect = v }
        }
    }
}

@Composable
private fun PadButton(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(40.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = if (label.length > 2) 8.sp else 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}
