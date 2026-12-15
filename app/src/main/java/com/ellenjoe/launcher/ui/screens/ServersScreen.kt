@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.ServerItem
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.TagChip

@Composable
fun ServersScreen(controller: AppController) {
    var showAdd by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ServerItem?>(null) }
    var pendingDeleteServer by remember { mutableStateOf<ServerItem?>(null) }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Máy chủ chơi chung", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        PinkButton("+ Thêm máy chủ", onClick = { showAdd = true })
    }
    Text(
        "Nút “Đo cổng” đo thời gian kết nối TCP thật tới cổng server (không phải ping trong game). Bấm Chơi sẽ vào server khi engine giai đoạn 2 sẵn sàng.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)
    )

    if (controller.servers.isEmpty()) {
        Text("Chưa có máy chủ nào. Bấm “Thêm máy chủ” để nhập IP của bạn bè.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    controller.servers.forEach { server ->
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("☁", color = Color.White, fontSize = 20.sp) }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(server.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("${server.ip}:${server.port} • ${server.version}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(server.pingText, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                }
                OutlinedButton(onClick = { controller.pingServer(server) }) { Text("Đo cổng") }
                Spacer(Modifier.width(8.dp))
                PinkButton("Chơi", onClick = { selected = server })
                IconButton(onClick = { pendingDeleteServer = server }) { Text("🗑", fontSize = 16.sp) }
            }
        }
    }

    pendingDeleteServer?.let { s ->
        AlertDialog(
            onDismissRequest = { pendingDeleteServer = null },
            title = { Text("Xoá máy chủ “${s.name}”?") },
            text = { Text("Địa chỉ ${s.ip}:${s.port} sẽ bị gỡ khỏi danh sách. Bạn thêm lại được bất cứ lúc nào bằng nút Thêm máy chủ.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteServer = null
                    controller.removeServer(s)
                    controller.toast("Đã xoá ${s.name}")
                }) { Text("Xoá máy chủ") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteServer = null }) { Text("Huỷ") } }
        )
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var ip by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("25565") }
        var ver by remember { mutableStateOf("Bất kỳ") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Thêm máy chủ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Tên máy chủ") }, singleLine = true)
                    OutlinedTextField(ip, { ip = it }, label = { Text("IP / địa chỉ (vd: play.example.net)") }, singleLine = true)
                    OutlinedTextField(port, { port = it.filter { c -> c.isDigit() } }, label = { Text("Cổng") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Bất kỳ", "1.21.4", "1.20.1").forEach { v ->
                            FilterChip(selected = ver == v, onClick = { ver = v }, label = { Text(v) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (ip.isBlank()) {
                        controller.toast("Hãy nhập IP máy chủ")
                        return@TextButton
                    }
                    controller.addServer(name, ip, port.toIntOrNull() ?: 25565, ver)
                    controller.toast("Đã thêm máy chủ $ip")
                    showAdd = false
                }) { Text("Thêm") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Huỷ") } }
        )
    }

    selected?.let { server ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("Vào ${server.name}") },
            text = {
                Text("Địa chỉ: ${server.ip}:${server.port}\nPhiên bản gợi ý: ${server.version}\n\nViệc kết nối vào server cần engine game giai đoạn 2 (Java Runtime + LWJGL). Địa chỉ này đã được lưu trong app để dùng ngay khi engine xong.")
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.log("Chọn vào máy chủ ${server.ip} (chờ engine giai đoạn 2)")
                    controller.toast("Đã ghi nhận lựa chọn chờ engine giai đoạn 2")
                    selected = null
                }) { Text("Đã hiểu") }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Đóng") } }
        )
    }
}
