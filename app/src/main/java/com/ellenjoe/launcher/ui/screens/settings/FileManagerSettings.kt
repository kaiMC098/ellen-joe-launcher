package com.ellenjoe.launcher.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.AppFolder
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FileManagerSettings(controller: AppController) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var importTarget by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val folders by produceState<List<AppFolder>>(initialValue = emptyList(), key1 = refreshTick) {
        value = withContext(Dispatchers.IO) { AppFileManager.listFolders(context) }
    }
    val total = folders.sumOf { it.sizeBytes }
    val totalGb = 12.0 * 1024 * 1024 * 1024
    val fraction = if (totalGb > 0) (total.toFloat() / totalGb.toFloat()).coerceIn(0f, 1f) else 0f

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = importTarget
        importTarget = null
        if (uri != null && target != null) {
            scope.launch(Dispatchers.IO) {
                val f = AppFileManager.copyUriToFolder(context, uri, target)
                withContext(Dispatchers.Main) {
                    if (f != null) {
                        controller.toast("Đã nhập: ${f.name} → thư mục $target")
                        controller.log("Nhập file ${f.name} vào /$target")
                    } else {
                        controller.toast("Không nhập được file đã chọn")
                    }
                    refreshTick++
                }
            }
        }
    }

    SettingsCard("Quản lý file của app") {
        Text(
            "Thư mục riêng của ellen-joe-launcher trong bộ nhớ trong — xem dung lượng, dọn dẹp, nhập/xuất. App không cần quyền truy cập toàn bộ thư viện ảnh/tài liệu.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            PinkButton("⇪ Nhập file", onClick = {
                importTarget = "downloads"
                importLauncher.launch(arrayOf("*/*"))
            }, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = {
                val f = controller.backupConfig()
                controller.toast(if (f != null) "Đã sao lưu: ${f.name}" else "Sao lưu thất bại")
                refreshTick++
            }, modifier = Modifier.weight(1f)) { Text("Sao lưu", fontSize = 12.sp) }
            OutlinedButton(onClick = {
                val freed = controller.clearCache()
                controller.toast("Đã dọn ${formatBytes(freed)} cache tạm")
                refreshTick++
            }, modifier = Modifier.weight(1f)) { Text("Dọn cache", fontSize = 12.sp) }
        }
        Text("Nhập file hỗ trợ .zip / .jar / .mrpack — chọn thư mục đích ở từng dòng bên dưới.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))

        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tổng dung lượng app", fontSize = 12.sp)
            Text("${formatBytes(total)} / 12 GB", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        Text(context.filesDir.absolutePath, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(12.dp))
        if (folders.isEmpty()) {
            Text("Đang đọc thư mục…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        folders.forEach { folder ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(11.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(folder.icon, fontSize = 19.sp, modifier = Modifier.width(38.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(folder.label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("${folder.fileCount} file • ${formatBytes(folder.sizeBytes)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(folder.file.absolutePath, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = {
                    importTarget = folder.key
                    importLauncher.launch(arrayOf("*/*"))
                }) { Text("Nhập file", fontSize = 11.sp) }
                Spacer(Modifier.width(6.dp))
                TextButton(onClick = { refreshTick++ }) { Text("Làm mới", fontSize = 11.sp) }
            }
        }
    }
}
