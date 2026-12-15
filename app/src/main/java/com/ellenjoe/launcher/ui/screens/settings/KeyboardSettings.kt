package com.ellenjoe.launcher.ui.screens.settings

import android.view.InputDevice
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.ToggleRow

@Composable
fun KeyboardSettings(controller: AppController) {
    val settings = controller.settings
    var scanTick by remember { mutableIntStateOf(0) }
    var listeningAction by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    val devices = remember(scanTick) {
        val blocked = listOf("gpio", "headset", "touchscreen", "uinput", "pmic", "virtual", "goodix", "ft5x", "synaptics", "acc_det")
        InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }
            .filter { !it.isVirtual && (it.sources and InputDevice.SOURCE_KEYBOARD) != 0 }
            .filter { dev -> blocked.none { dev.name.lowercase().contains(it) } }
            .distinctBy { it.descriptor }
    }

    LaunchedEffect(listeningAction) {
        if (listeningAction != null) {
            try { focusRequester.requestFocus() } catch (_: Exception) { }
        }
    }

    // Ô nhận phím ẩn cho cơ chế "gõ phím thật để gán lại".
    Box(
        modifier = Modifier
            .size(1.dp)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                val action = listeningAction ?: return@onKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val label = keyLabel(event)
                if (label != null) {
                    controller.updateSettings { keyMap[action] = label }
                    controller.log("Gán phím $action = $label")
                    controller.toast("Đã gán: $action → $label")
                    listeningAction = null
                    true
                } else false
            }
    )

    SettingsCard("Kết nối bàn phím") {
        Text(
            "Bàn phím Bluetooth/USB ngoài. Android tự liệt kê thiết bị thật đang gắn với máy ở mục dưới — app không tự quét Bluetooth (hệ thống Android quản lý ghép đôi).",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Text("Thiết bị bàn phím hệ thống nhìn thấy:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        if (devices.isEmpty()) {
            Text("Chưa thấy bàn phím ngoài. Hãy bật Bluetooth, ghép đôi bàn phím trong Cài đặt Android, rồi bấm Quét lại.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            devices.forEach { d ->
                Text("• ${d.name}  (vendor ${d.vendorId}, product ${d.productId})", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        PinkButton("Quét lại thiết bị", onClick = {
            scanTick++
            controller.log("Quét bàn phím: thấy ${devices.size} thiết bị")
            controller.toast("Đã quét: ${devices.size} bàn phím")
        })

        Spacer(Modifier.height(16.dp))
        Text("Gán phím trong game", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(
            "Bấm “Gán lại” ở một dòng rồi gõ phím thật trên bàn phím (hoặc bàn phím ảo/bluetooth). Chỉ dùng được với bàn phím cứng đang kết nối.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        settings.keyMap.entries.forEach { (action, keyName) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(action, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        if (listeningAction == action) "Bấm phím…" else keyName,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { listeningAction = action }) { Text("Gán lại") }
            }
        }

        ToggleRow("Hỗ trợ chuột ngoài", "Chuột Bluetooth/USB để xoay tầm nhìn và phá/đặt block", settings.kbMouse) { v ->
            controller.updateSettings { kbMouse = v }
        }
        ToggleRow("Chặn phím hệ thống Android", "Tránh thoát game khi bấm nhầm phím hệ thống", settings.blockSystemKeys) { v ->
            controller.updateSettings { blockSystemKeys = v }
        }
    }
}

private fun keyLabel(event: androidx.compose.ui.input.key.KeyEvent): String? {
    val uni = event.utf16CodePoint
    if (uni != 0) {
        val ch = uni.toChar()
        if (ch.isLetterOrDigit()) return ch.uppercaseChar().toString()
    }
    return when (event.key.nativeKeyCode) {
        AndroidKeyEvent.KEYCODE_SPACE -> "Space"
        AndroidKeyEvent.KEYCODE_SHIFT_LEFT -> "Shift trái"
        AndroidKeyEvent.KEYCODE_SHIFT_RIGHT -> "Shift phải"
        AndroidKeyEvent.KEYCODE_CTRL_LEFT -> "Control trái"
        AndroidKeyEvent.KEYCODE_CTRL_RIGHT -> "Control phải"
        AndroidKeyEvent.KEYCODE_ALT_LEFT -> "Alt trái"
        AndroidKeyEvent.KEYCODE_ENTER -> "Enter"
        AndroidKeyEvent.KEYCODE_BACK -> "Esc / Back"
        AndroidKeyEvent.KEYCODE_TAB -> "Tab"
        AndroidKeyEvent.KEYCODE_ESCAPE -> "Esc"
        AndroidKeyEvent.KEYCODE_DEL -> "Backspace"
        AndroidKeyEvent.KEYCODE_F5 -> "F5"
        else -> null
    }
}
