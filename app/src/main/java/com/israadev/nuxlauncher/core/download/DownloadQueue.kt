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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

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
 * - Hỗ trợ resume bằng HTTP Range (nếu server hỗ trợ) khi tạm dừng/tiếp tục.
 *
 * Ghi chú tương thích: queue này dành cho tải URL -> file (mod/resource) và có thể
 * chạy custom work cho luồng tải phức tạp hơn. Luồng tải Minecraft đầy đủ vẫn dùng
 * [MinecraftDownloader]/[InstallSession] nhưng helper tải file đơn có thể đi qua queue.
 */
object DownloadQueue {

    private val stateLock = Any()
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()
    private val attemptCounts = ConcurrentHashMap<String, AtomicInteger>()
    private val customWorks = ConcurrentHashMap<String, suspend (DownloadTask, (Float, Long) -> Unit) -> Unit>()

    /** Số task chạy đồng thời tối đa. 6 cukup cepat tanpa membuat HP nóng hay thiếu RAM. */
    @Volatile
    var maxConcurrent: Int = 6

    /** Scope chạy worker. Có thể override trong test. */
    @Volatile
    var scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Hàm tải thực sự mặc định (URL -> file). Override trong test để kiểm soát hành vi.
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

    fun enqueue(task: DownloadTask): String = enqueue(task, null)

    /**
     * Enqueue task. [work] nếu có sẽ được dùng thay cho [runner] mặc định
     * (dùng để nối các luồng tải phức tạp nhưng vẫn có pause/retry/cancel của queue).
     */
    fun enqueue(
        task: DownloadTask,
        work: (suspend (DownloadTask, (Float, Long) -> Unit) -> Unit)? = null
    ): String {
        val id = task.id.ifBlank { UUID.randomUUID().toString() }
        val normalized = task.copy(id = id, status = DownloadStatus.QUEUED, error = null)
        synchronized(stateLock) {
            _tasks.value = _tasks.value.filterNot { it.id == id } + normalized
            attemptCounts.putIfAbsent(id, AtomicInteger(0))
            if (work != null) customWorks[id] = work else customWorks.remove(id)
        }
        pump()
        return id
    }

    fun pause(id: String) {
        synchronized(stateLock) {
            jobs.remove(id)?.cancel()
            updateTaskLocked(id) { it.copy(status = DownloadStatus.PAUSED) }
        }
        pump()
    }

    fun resume(id: String) {
        synchronized(stateLock) {
            val current = _tasks.value.firstOrNull { it.id == id } ?: return
            if (current.status != DownloadStatus.PAUSED) return
            // Reset progress: URL tải có thể resume bằng Range, nhưng custom-work (vd mod install)
            // có thể phải chạy lại từ đầu; hiển thị tiến độ cũ sẽ gây hiểu nhầm.
            updateTaskLocked(id) { it.copy(status = DownloadStatus.QUEUED, progress = 0f, bytes = 0L, error = null) }
        }
        pump()
    }

    fun retry(id: String) {
        synchronized(stateLock) {
            val current = _tasks.value.firstOrNull { it.id == id } ?: return
            if (current.status != DownloadStatus.ERROR && current.status != DownloadStatus.PAUSED && current.status != DownloadStatus.COMPLETED) return
            attemptCounts[id]?.set(0)
            updateTaskLocked(id) { it.copy(status = DownloadStatus.QUEUED, progress = 0f, bytes = 0L, error = null) }
            // Retry từ đầu: xóa file .part cũ để tránh nối sai offset.
            runCatching {
                val dest = File(current.dest)
                File(dest.parentFile, dest.name + ".part").delete()
            }
        }
        pump()
    }

    fun cancel(id: String) {
        val destPath = synchronized(stateLock) {
            val d = _tasks.value.firstOrNull { it.id == id }?.dest
            jobs.remove(id)?.cancel()
            _tasks.value = _tasks.value.filterNot { it.id == id }
            attemptCounts.remove(id)
            customWorks.remove(id)
            d
        }
        // Hủy thì dọn .part để không rác.
        if (destPath != null) {
            runCatching {
                val dest = File(destPath)
                File(dest.parentFile, dest.name + ".part").delete()
            }
        }
        pump()
    }

    private fun pump() {
        val toStart = synchronized(stateLock) {
            val max = maxConcurrent
            if (max <= 0) return
            val running = _tasks.value.count { it.status == DownloadStatus.DOWNLOADING }
            val available = (max - running).coerceAtLeast(0)
            if (available <= 0) return
            val candidates = _tasks.value.filter { it.status == DownloadStatus.QUEUED && !jobs.containsKey(it.id) }.take(available)
            candidates.onEach { t -> updateTaskLocked(t.id) { it.copy(status = DownloadStatus.DOWNLOADING, error = null) } }
        }
        for (task in toStart) {
            startTask(task)
        }
    }

    private fun startTask(task: DownloadTask) {
        val job = scope.launch {
            try {
                val attempt = attemptCounts.getOrPut(task.id) { AtomicInteger(0) }.get()
                if (attempt > 0) {
                    val backoffMs = (500L * (1L shl (attempt - 1).coerceAtMost(4))).coerceAtMost(8000L)
                    delay(backoffMs)
                }
                val work = customWorks[task.id] ?: runner
                work(snapshot(task.id) ?: task) { progress, bytes ->
                    synchronized(stateLock) {
                        updateTaskLocked(task.id) {
                            if (it.status == DownloadStatus.DOWNLOADING) it.copy(progress = progress.coerceIn(0f, 1f), bytes = bytes)
                            else it
                        }
                    }
                }
                jobs.remove(task.id)
                synchronized(stateLock) {
                    val current = _tasks.value.firstOrNull { it.id == task.id }
                    // Chỉ hoàn tất nếu task vẫn đang DOWNLOADING. Nếu đã PAUSED/cancelled (custom work
                    // không hợp tác hủy và trả về bình thường), không ghi đè trạng thái.
                    if (current?.status == DownloadStatus.DOWNLOADING) {
                        updateTaskLocked(task.id) { it.copy(status = DownloadStatus.COMPLETED, progress = 1f, error = null) }
                        customWorks.remove(task.id)
                    }
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                jobs.remove(task.id)
                synchronized(stateLock) {
                    // pause/cancel đã set trạng thái; nếu vẫn DOWNLOADING thì coi như pause.
                    updateTaskLocked(task.id) {
                        if (it.status == DownloadStatus.DOWNLOADING) it.copy(status = DownloadStatus.PAUSED) else it
                    }
                }
            } catch (t: Throwable) {
                jobs.remove(task.id)
                val attempts = attemptCounts.getOrPut(task.id) { AtomicInteger(0) }.incrementAndGet()
                synchronized(stateLock) {
                    val stillActive = _tasks.value.any { it.id == task.id && it.status == DownloadStatus.DOWNLOADING }
                    if (!stillActive) {
                        // Đã pause/cancel trong lúc work đang chạy; không ghi đè trạng thái.
                    } else if (attempts <= maxAutoRetries) {
                        // Progres lama milik percobaan yang gagal: dikosongkan supaya UI tidak menampilkan persen palsu.
                        updateTaskLocked(task.id) {
                            it.copy(status = DownloadStatus.QUEUED, progress = 0f, bytes = 0L, error = t.message)
                        }
                    } else {
                        updateTaskLocked(task.id) { it.copy(status = DownloadStatus.ERROR, error = t.message ?: t.javaClass.simpleName) }
                        customWorks.remove(task.id)
                    }
                }
            } finally {
                pump()
            }
        }
        jobs[task.id] = job
    }

    private fun snapshot(id: String): DownloadTask? = synchronized(stateLock) {
        _tasks.value.firstOrNull { it.id == id }
    }

    private fun updateTaskLocked(id: String, transform: (DownloadTask) -> DownloadTask) {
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

        var existing = if (part.exists()) part.length() else 0L
        if (existing < 0L) existing = 0L

        val reqBuilder = Request.Builder().url(task.url)
        if (existing > 0L) {
            reqBuilder.header("Range", "bytes=$existing-")
        }
        val request = reqBuilder.build()

        client.newCall(request).execute().use { response ->
            if (response.code == 416) {
                // Range không hợp lệ; thử lại từ đầu.
                runCatching { part.delete() }
                existing = 0L
            }
            val effectiveResponse = if (response.code == 416) {
                client.newCall(Request.Builder().url(task.url).build()).execute()
            } else response

            effectiveResponse.use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for ${task.url}")
                val body = resp.body
                val code = resp.code
                val append = code == 206 && existing > 0L
                val startAt = if (append) existing else 0L
                if (!append && existing > 0L) {
                    // Server không hỗ trợ Range -> tải lại từ đầu.
                    runCatching { part.delete() }
                }

                val contentLen = body.contentLength()
                val total = when {
                    contentLen > 0 && append -> startAt + contentLen
                    contentLen > 0 -> contentLen
                    else -> -1L
                }

                RandomAccessFile(part, "rw").use { raf ->
                    if (append) {
                        raf.seek(startAt)
                    } else {
                        raf.setLength(0)
                    }
                    body.byteStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        var read: Int
                        var copied = startAt
                        var last = 0L
                        if (startAt > 0L) {
                            val initialProgress = if (total > 0) startAt.toFloat() / total.toFloat() else 0f
                            onProgress(initialProgress, startAt)
                        }
                        while (input.read(buf).also { read = it } != -1) {
                            coroutineContext.ensureActive()
                            raf.write(buf, 0, read)
                            copied += read
                            val now = System.currentTimeMillis()
                            if (now - last >= 120L) {
                                last = now
                                val p = if (total > 0) copied.toFloat() / total.toFloat() else 0f
                                onProgress(p, copied)
                            }
                        }
                        // Sambungan yang ditutup lebih awal tidak boleh dianggap selesai lalu di-rename.
                        if (total > 0 && copied != total) {
                            throw IOException("Unduhan terputus: $copied dari $total byte (${task.url})")
                        }
                        onProgress(1f, copied)
                    }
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
        customWorks.clear()
        synchronized(stateLock) {
            _tasks.value = emptyList()
        }
        maxConcurrent = 1
        maxAutoRetries = 2
        runner = { task, onProgress -> defaultRunner(task, onProgress) }
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    /** Chỉ dành cho test JVM. */
    fun forceStatusForTest(id: String, status: DownloadStatus) {
        synchronized(stateLock) {
            updateTaskLocked(id) { it.copy(status = status, error = if (status == DownloadStatus.ERROR) "error" else it.error) }
        }
    }
}
