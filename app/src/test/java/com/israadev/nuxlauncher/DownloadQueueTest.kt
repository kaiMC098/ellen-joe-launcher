package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.download.DownloadQueue
import com.israadev.nuxlauncher.core.download.DownloadStatus
import com.israadev.nuxlauncher.core.download.DownloadTask
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DownloadQueueTest {

    @Before
    fun setUp() {
        DownloadQueue.resetForTest()
        DownloadQueue.maxConcurrent = 0 // deterministic by default; tests opt-in to pumping
        DownloadQueue.runner = { _, _ -> }
    }

    @After
    fun tearDown() {
        DownloadQueue.resetForTest()
    }

    private fun task(
        id: String = "t1",
        name: String = "file.jar",
        url: String = "https://example.com/file.jar",
        dest: String = "/tmp/file.jar",
        status: DownloadStatus = DownloadStatus.QUEUED
    ) = DownloadTask(
        id = id,
        name = name,
        url = url,
        dest = dest,
        status = status,
        progress = 0f,
        bytes = 0L
    )

    @Test
    fun `enqueue adds task as QUEUED`() {
        val id = DownloadQueue.enqueue(task(id = "a"))
        assertEquals("a", id)
        val t = DownloadQueue.tasks.value.first { it.id == "a" }
        assertEquals(DownloadStatus.QUEUED, t.status)
    }

    @Test
    fun `pause moves task to PAUSED`() {
        val id = DownloadQueue.enqueue(task(id = "p1"))
        DownloadQueue.pause(id)
        val t = DownloadQueue.tasks.value.first { it.id == id }
        assertEquals(DownloadStatus.PAUSED, t.status)
    }

    @Test
    fun `resume moves PAUSED task to QUEUED or DOWNLOADING`() {
        val id = DownloadQueue.enqueue(task(id = "r1"))
        DownloadQueue.pause(id)
        DownloadQueue.resume(id)
        val status = DownloadQueue.tasks.value.first { it.id == id }.status
        assertTrue(
            "Expected QUEUED or DOWNLOADING but was $status",
            status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING
        )
    }

    @Test
    fun `retry moves ERROR task to QUEUED`() {
        DownloadQueue.enqueue(task(id = "e1"))
        DownloadQueue.forceStatusForTest("e1", DownloadStatus.ERROR)

        DownloadQueue.retry("e1")

        val status = DownloadQueue.tasks.value.first { it.id == "e1" }.status
        assertTrue(
            "Expected QUEUED or DOWNLOADING but was $status",
            status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING
        )
    }

    @Test
    fun `cancel removes task`() {
        val id = DownloadQueue.enqueue(task(id = "c1"))
        DownloadQueue.cancel(id)
        assertFalse(DownloadQueue.tasks.value.any { it.id == id })
    }

    @Test
    fun `never runs two tasks at same time`() = runBlocking {
        DownloadQueue.resetForTest()
        val gate1 = CompletableDeferred<Unit>()
        val gate2 = CompletableDeferred<Unit>()
        var running = 0
        var maxRunning = 0
        val lock = Any()

        DownloadQueue.maxConcurrent = 1
        DownloadQueue.runner = { t, _ ->
            val g = if (t.id == "a") gate1 else gate2
            synchronized(lock) {
                running++
                if (running > maxRunning) maxRunning = running
            }
            try {
                g.await()
            } finally {
                synchronized(lock) { running-- }
            }
        }

        DownloadQueue.enqueue(task(id = "a"))
        DownloadQueue.enqueue(task(id = "b"))

        waitUntil { DownloadQueue.tasks.value.any { it.id == "a" && it.status == DownloadStatus.DOWNLOADING } }
        // give b a chance to (incorrectly) start
        repeat(20) { yield() }
        Thread.sleep(60)

        val downloading = DownloadQueue.tasks.value.count { it.status == DownloadStatus.DOWNLOADING }
        assertTrue("At most 1 DOWNLOADING but was $downloading", downloading <= 1)
        assertTrue("maxRunning should be <= 1 but was $maxRunning", maxRunning <= 1)

        gate1.complete(Unit)
        waitUntil { DownloadQueue.tasks.value.none { it.id == "a" && it.status == DownloadStatus.DOWNLOADING } }
        gate2.complete(Unit)
        waitUntil { DownloadQueue.tasks.value.none { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED } }
    }

    private suspend fun waitUntil(timeoutMs: Long = 3000, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition()) {
            if (System.currentTimeMillis() - start > timeoutMs) break
            yield()
            Thread.sleep(10)
        }
    }
}
