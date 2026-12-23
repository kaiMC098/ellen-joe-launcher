package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.contenttools.ChunkCleanup
import com.israadev.nuxlauncher.core.contenttools.ChunkDeleteResult
import com.israadev.nuxlauncher.core.contenttools.WorldBackupResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneId
import java.util.zip.ZipFile

class ChunkCleanupTest {

    private fun tempDir(): File = Files.createTempDirectory("chunk-test").toFile()

    private fun world(dir: File, name: String = "MyWorld", regions: Map<String, Int> = mapOf("r.0.0.mca" to 10, "r.1.0.mca" to 20)): File {
        val world = File(dir, name)
        val region = File(world, "region").apply { mkdirs() }
        File(world, "level.dat").writeBytes(byteArrayOf(1, 2, 3))
        regions.forEach { (file, size) -> File(region, file).writeBytes(ByteArray(size) { 1 }) }
        return world
    }

    @Test
    fun `scan world lists only mca files and totals sizes`() {
        val dir = tempDir()
        val world = world(dir)
        File(world, "region/notes.txt").writeText("x")
        File(world, "region/sub.mca").mkdirs()
        val scan = ChunkCleanup.scanWorld(world)
        assertEquals("MyWorld", scan.worldName)
        assertEquals(listOf("r.0.0.mca", "r.1.0.mca"), scan.regions.map { it.name })
        assertEquals(30L, scan.totalBytes)
    }

    @Test
    fun `backup file name is stable, readable and safe`() {
        val millis = Instant.parse("2026-12-23T15:30:00Z").toEpochMilli()
        val utc = ZoneId.of("UTC")
        assertEquals(
            "My World-chunks-backup-20261223-153000.zip",
            ChunkCleanup.backupFileName("My World", millis, utc)
        )
        assertEquals(
            "secret-chunks-backup-20261223-153000.zip",
            ChunkCleanup.backupFileName("../../secret", millis, utc)
        )
    }

    @Test
    fun `selection only keeps known region names`() {
        val world = world(tempDir())
        val scan = ChunkCleanup.scanWorld(world)
        assertEquals(listOf("r.1.0.mca"), ChunkCleanup.selected(scan, setOf("r.1.0.mca", "../level.dat")).map { it.name })
        assertEquals(20L, ChunkCleanup.selectedBytes(scan, setOf("r.1.0.mca")))
    }

    @Test
    fun `unique backup file never overwrites an older backup`() {
        val dir = tempDir()
        val name = "World-chunks-backup-20261223-153000.zip"
        assertEquals(name, ChunkCleanup.uniqueBackupFile(dir, name).name)
        File(dir, name).writeText("lama")
        assertEquals("World-chunks-backup-20261223-153000-2.zip", ChunkCleanup.uniqueBackupFile(dir, name).name)
        File(dir, "World-chunks-backup-20261223-153000-2.zip").writeText("lama 2")
        assertEquals("World-chunks-backup-20261223-153000-3.zip", ChunkCleanup.uniqueBackupFile(dir, name).name)
    }

    @Test
    fun `backup contains whole world except session lock`() {
        val dir = tempDir()
        val world = world(dir)
        File(world, "session.lock").writeText("lock")
        val target = File(dir, "backup.zip")
        val result = ChunkCleanup.backupWorld(world, target)
        assertTrue(result is WorldBackupResult.Done)
        assertTrue(target.length() > 0)
        ZipFile(target).use { zip ->
            assertNotNull(zip.getEntry("MyWorld/level.dat"))
            assertNotNull(zip.getEntry("MyWorld/region/r.0.0.mca"))
            assertEquals(null, zip.getEntry("MyWorld/session.lock"))
        }
        val scan = ChunkCleanup.scanWorld(world)
        assertTrue(ChunkCleanup.verifyBackup(world, scan.regions, target))
    }

    @Test
    fun `backup refuses to write inside the world`() {
        val world = world(tempDir())
        val target = File(world, "region/backup.zip")
        val result = ChunkCleanup.backupWorld(world, target)
        assertEquals(WorldBackupResult.Failed(ChunkCleanup.MSG_BACKUP_INSIDE), result)
        assertFalse(target.exists())
    }

    @Test
    fun `delete refuses without a backup`() {
        val world = world(tempDir())
        val result = ChunkCleanup.deleteSelected(world, setOf("r.0.0.mca"), File(world.parentFile, "missing.zip"))
        assertEquals(ChunkDeleteResult.Failed(ChunkCleanup.MSG_BACKUP_MISSING), result)
        assertTrue(File(world, "region/r.0.0.mca").exists())
    }

    @Test
    fun `delete refuses a stale backup`() {
        val dir = tempDir()
        val world = world(dir)
        val backup = File(dir, "backup.zip")
        assertTrue(ChunkCleanup.backupWorld(world, backup) is WorldBackupResult.Done)
        val region = File(world, "region/r.0.0.mca")
        region.setLastModified(backup.lastModified() + 60_000)
        val result = ChunkCleanup.deleteSelected(world, setOf("r.0.0.mca"), backup)
        assertTrue(result is ChunkDeleteResult.Failed)
        assertEquals(ChunkCleanup.MSG_BACKUP_STALE, (result as ChunkDeleteResult.Failed).message)
        assertTrue(region.exists())
    }

    @Test
    fun `delete refuses a backup that misses a selected region`() {
        val dir = tempDir()
        val world = world(dir, regions = mapOf("r.0.0.mca" to 10))
        val backup = File(dir, "backup.zip")
        assertTrue(ChunkCleanup.backupWorld(world, backup) is WorldBackupResult.Done)
        // Region baru muncul setelah cadangan dibuat, tetapi waktunya dibuat lebih lama dari cadangan
        // supaya yang diuji benar-benar pemeriksaan isi zip, bukan pemeriksaan waktu.
        val extra = File(world, "region/r.9.9.mca").apply { writeBytes(ByteArray(4)) }
        extra.setLastModified(backup.lastModified() - 60_000)
        val result = ChunkCleanup.deleteSelected(world, setOf("r.0.0.mca", "r.9.9.mca"), backup)
        assertEquals(
            ChunkDeleteResult.Failed(ChunkCleanup.MSG_BACKUP_INCOMPLETE, backup = backup),
            result
        )
        assertTrue(extra.exists())
        assertTrue(File(world, "region/r.0.0.mca").exists())
    }

    @Test
    fun `delete removes selected regions only after a verified backup`() {
        val dir = tempDir()
        val world = world(dir)
        val backup = File(dir, "backup.zip")
        assertTrue(ChunkCleanup.backupWorld(world, backup) is WorldBackupResult.Done)
        val result = ChunkCleanup.deleteSelected(world, setOf("r.0.0.mca"), backup)
        assertTrue(result is ChunkDeleteResult.Done)
        assertEquals(1, (result as ChunkDeleteResult.Done).deleted)
        assertEquals(10L, result.freedBytes)
        assertFalse(File(world, "region/r.0.0.mca").exists())
        assertTrue(File(world, "region/r.1.0.mca").exists())
        assertTrue(File(world, "level.dat").exists())
        assertTrue(backup.exists())
    }

    @Test
    fun `list worlds only shows folders with a region directory`() {
        val dir = tempDir()
        world(dir, "A")
        File(dir, "Empty/saves").mkdirs()
        assertEquals(listOf("A"), ChunkCleanup.listWorlds(dir).map { it.name })
    }
}
