package com.israadev.nuxlauncher.core.download

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    ERROR
}

data class DownloadTask(
    val id: String,
    val name: String,
    val url: String,
    val dest: String,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val bytes: Long = 0L,
    val error: String? = null
)

/**
 * Hàng đợi tải xuống tối giản nhưng thật.
 *
 * - StateFlow danh sách task để UI quan sát.
 * - pause/resume/retry/cancel.
 * - Tối đa [maxConcurrent] task chạy đồng thời (mặc định 1).
 * - Tải thật qua HTTP, ghi vào `.part` rồi rename; retry với backoff.
 *
 * Ghi chú tương thích: queue này dành cho tải URL -> file (mod/resource). Luồng tải
 * Minecraft đầy đủ vẫn dùng [MinecraftDownloader]/[InstallSession]; queue không thay thế
 * chúng mà cung cấp cơ chế hàng đợi dùng chung và điểm vào UI.
 */
object DownloadQueue {

    private val mutex = Mutex()
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()
    private val attemptCounts = ConcurrentHashMap<String, AtomicInteger>()

    /** Số task chạy đồng thời tối đa. 1-2 theo thiết kế. */
    @Volatile
    var maxConcurrent: Int = 1

    /** Scope chạy worker. Có thể override trong test. */
    @Volatile
    var scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Hàm tải thực sự. Override trong test để kiểm soát hành vi.
     * Tham số: (task, onProgress(progress0to1, bytesRead)).
     */
    @Volatile
    var runner: suspend (DownloadTask, (Float, Long) -> Unit) -> Unit = { task, onProgress ->
        defaultRunner(task, onProgress)
    }

    /** Client dùng cho tải mặc định. */
    @Volatile
    var client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /** Số lần tự thử lại khi lỗi mạng (ngoài lần đầu). */
    @Volatile
    var maxAutoRetries: Int = 2

    fun enqueue(task: DownloadTask): String {
        val id = task.id.ifBlank { UUID.randomUUID().toString() }
        val normalized = task.copy(id = id, status = DownloadStatus.QUEUED, error = null)
        _tasks.value = _tasks.value.filterNot { it.id == id } + normalized
        attemptCounts.putIfAbsent(id, AtomicInteger(0))
        pump()
        return id
    }

    fun pause(id: String) {
        jobs.remove(id)?.cancel()
        updateTask(id) { it.copy(status = DownloadStatus.PAUSED) }
        pump()
    }

    fun resume(id: String) {
        val current = _tasks.value.firstOrNull { it.id == id } ?: return
        if (current.status != DownloadStatus.PAUSED) return
        updateTask(id) { it.copy(status = DownloadStatus.QUEUED, error = null) }
        pump()
    }

    fun retry(id: String) {
        val current = _tasks.value.firstOrNull { it.id == id } ?: return
        if (current.status != DownloadStatus.ERROR && current.status != DownloadStatus.PAUSED && current.status != DownloadStatus.COMPLETED) return
        attemptCounts[id]?.set(0)
        updateTask(id) { it.copy(status = DownloadStatus.QUEUED, progress = 0f, bytes = 0L, error = null) }
        pump()
    }

    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        _tasks.value = _tasks.value.filterNot { it.id == id }
        attemptCounts.remove(id)
        pump()
    }

    private fun pump() {
        val max = maxConcurrent
        if (max <= 0) return
        val running = _tasks.value.count { it.status == DownloadStatus.DOWNLOADING }
        val available = max - running
        if (available <= 0) return
        val toStart = _tasks.value.filter { it.status == DownloadStatus.QUEUED }.take(available)
        for (task in toStart) {
            startTask(task)
        }
    }

    private fun startTask(task: DownloadTask) {
        if (jobs.containsKey(task.id)) return
        updateTask(task.id) { it.copy(status = DownloadStatus.DOWNLOADING, error = null) }
        val job = scope.launch {
            try {
                val attempt = attemptCounts.getOrPut(task.id) { AtomicInteger(0) }.get()
                if (attempt > 0) {
                    val backoffMs = (500L * (1L shl (attempt - 1).coerceAtMost(4))).coerceAtMost(8000L)
                    delay(backoffMs)
                }
                runner(task.snapshot()) { progress, bytes ->
                    updateTask(task.id) {
                        if (it.status == DownloadStatus.DOWNLOADING) it.copy(progress = progress.coerceIn(0f, 1f), bytes = bytes)
                        else it
                    }
                }
                jobs.remove(task.id)
                updateTask(task.id) { it.copy(status = DownloadStatus.COMPLETED, progress = 1f, error = null) }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                jobs.remove(task.id)
                // pause/cancel đã set trạng thái; nếu vẫn là DOWNLOADING thì coi như pause.
                updateTask(task.id) {
                    if (it.status == DownloadStatus.DOWNLOADING) it.copy(status = DownloadStatus.PAUSED) else it
                }
            } catch (t: Throwable) {
                jobs.remove(task.id)
                val attempts = attemptCounts.getOrPut(task.id) { AtomicInteger(0) }.incrementAndGet()
                if (attempts <= maxAutoRetries && _tasks.value.any { it.id == task.id && it.status == DownloadStatus.DOWNLOADING }) {
                    updateTask(task.id) { it.copy(status = DownloadStatus.QUEUED, error = t.message) }
                } else {
                    updateTask(task.id) { it.copy(status = DownloadStatus.ERROR, error = t.message ?: t.javaClass.simpleName) }
                }
            } finally {
                pump()
            }
        }
        jobs[task.id] = job
    }

    private fun DownloadTask.snapshot(): DownloadTask = _tasks.value.firstOrNull { it.id == id } ?: this

    private fun updateTask(id: String, transform: (DownloadTask) -> DownloadTask) {
        val list = _tasks.value
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val updated = transform(list[idx])
        if (updated === list[idx]) return
        val copy = list.toMutableList()
        copy[idx] = updated
        _tasks.value = copy
    }

    private suspend fun defaultRunner(task: DownloadTask, onProgress: (Float, Long) -> Unit) {
        val dest = File(task.dest)
        dest.parentFile?.mkdirs()
        val part = File(dest.parentFile, dest.name + ".part")
        val request = Request.Builder().url(task.url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for ${task.url}")
            val body = response.body
            val total = body.contentLength()
            body.byteStream().use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var read: Int
                    var copied = 0L
                    var last = 0L
                    while (input.read(buf).also { read = it } != -1) {
                        coroutineContext.ensureActive()
                        output.write(buf, 0, read)
                        copied += read
                        val now = System.currentTimeMillis()
                        if (now - last >= 120L) {
                            last = now
                            val p = if (total > 0) copied.toFloat() / total.toFloat() else 0f
                            onProgress(p, copied)
                        }
                    }
                    output.flush()
                    onProgress(if (total > 0) 1f else 1f, copied)
                }
            }
        }
        if (dest.exists()) dest.delete()
        if (!part.renameTo(dest)) {
            part.copyTo(dest, overwrite = true)
            part.delete()
        }
    }

    /** Chỉ dành cho test JVM. */
    fun resetForTest() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        attemptCounts.clear()
        _tasks.value = emptyList()
        maxConcurrent = 1
        maxAutoRetries = 2
        runner = { task, onProgress -> defaultRunner(task, onProgress) }
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    /** Chỉ dành cho test JVM. */
    fun forceStatusForTest(id: String, status: DownloadStatus) {
        updateTask(id) { it.copy(status = status, error = if (status == DownloadStatus.ERROR) "error" else it.error) }
    }
}
