package com.israadev.nuxlauncher.core.contenttools

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream
import kotlin.math.min

/**
 * Thông tin thực tế đọc được từ `level.dat` của một world Minecraft Java.
 * Mọi trường đều có thể null nếu world chưa có hoặc tag tương ứng không tồn tại.
 */
data class WorldLevelInfo(
    val levelName: String? = null,
    val seed: Long? = null,
    val spawnX: Int? = null,
    val spawnY: Int? = null,
    val spawnZ: Int? = null,
    val dataVersion: Int? = null
)

/**
 * Đọc tối thiểu NBT trong `level.dat` để lấy seed/ tên world / tọa độ sinh ra — phục vụ xem nhanh
 * bản đồ chunk mà không cần thư viện NBT nặng hay dữ liệu giả.
 *
 * `level.dat` chuẩn của Minecraft Java là NBT nén GZIP, gốc là COMPOUND chứa tag "Data".
 * Bộ đọc chỉ đi vào nhánh "Data" và bỏ qua toàn bộ phần còn lại, có giới hạn kích thước/độ sâu/
 * số tag để một world hỏng hay ác ý không thể làm launcher treo hoặc tốn RAM.
 */
object WorldSeedReader {
    const val MAX_COMPRESSED_BYTES = 8L * 1024 * 1024
    const val MAX_UNCOMPRESSED_BYTES = 32L * 1024 * 1024
    private const val MAX_DEPTH = 8
    private const val MAX_VISITS = 20_000
    private const val MAX_ARRAY_LENGTH = 1_000_000

    private const val TAG_END = 0
    private const val TAG_BYTE = 1
    private const val TAG_SHORT = 2
    private const val TAG_INT = 3
    private const val TAG_LONG = 4
    private const val TAG_FLOAT = 5
    private const val TAG_DOUBLE = 6
    private const val TAG_BYTE_ARRAY = 7
    private const val TAG_STRING = 8
    private const val TAG_LIST = 9
    private const val TAG_COMPOUND = 10
    private const val TAG_INT_ARRAY = 11
    private const val TAG_LONG_ARRAY = 12

    /** Đọc [levelDat]; trả null nếu thiếu, quá lớn, nén hỏng hoặc không phải NBT hợp lệ. */
    fun read(levelDat: File): WorldLevelInfo? {
        if (!levelDat.isFile || levelDat.length() > MAX_COMPRESSED_BYTES) return null
        val raw = try {
            levelDat.readBytes()
        } catch (_: IOException) {
            return null
        }
        if (raw.isEmpty() || raw.size > MAX_COMPRESSED_BYTES) return null
        val gzipped = raw.size >= 2 && (raw[0].toInt() and 0xFF) == 0x1F && (raw[1].toInt() and 0xFF) == 0x8B
        return try {
            val input = if (gzipped) {
                limited(GZIPInputStream(ByteArrayInputStream(raw)), MAX_UNCOMPRESSED_BYTES)
            } else {
                ByteArrayInputStream(raw)
            }
            input.use { parse(it) }
        } catch (_: Exception) {
            null
        }
    }

    /** Đọc trực tiếp từ mảng byte; [gzipped] xác định có giải nén GZIP hay không. Dùng cho test JVM. */
    fun read(raw: ByteArray, gzipped: Boolean): WorldLevelInfo? = try {
        val input = if (gzipped) {
            limited(GZIPInputStream(ByteArrayInputStream(raw)), MAX_UNCOMPRESSED_BYTES)
        } else {
            ByteArrayInputStream(raw)
        }
        input.use { parse(it) }
    } catch (_: Exception) {
        null
    }

    /** liên kết ChunkBase chỉ chứa seed số; không đưa tên world hay dữ liệu cá nhân lên URL. */
    fun chunkBaseUrl(info: WorldLevelInfo): String? {
        val seed = info.seed ?: return null
        return "https://www.chunkbase.com/apps/seed-map#seed=$seed"
    }

    private fun limited(source: GZIPInputStream, maxBytes: Long): ByteArrayInputStream {
        val buffer = ByteArrayOutputStreamCapped(maxBytes)
        val chunk = ByteArray(8192)
        while (true) {
            val read = source.read(chunk)
            if (read < 0) break
            buffer.write(chunk, 0, read)
        }
        return ByteArrayInputStream(buffer.toByteArray())
    }

    private class ByteArrayOutputStreamCapped(private val maxBytes: Long) {
        private val out = java.io.ByteArrayOutputStream()
        fun write(buf: ByteArray, off: Int, len: Int) {
            if (out.size().toLong() + len > maxBytes) throw IOException("NBT quá lớn")
            out.write(buf, off, len)
        }
        fun toByteArray(): ByteArray = out.toByteArray()
    }

    private class Reader(private val input: ByteArrayInputStream) {
        var visits = 0

        fun u8(): Int {
            val v = input.read()
            if (v < 0) throw IOException("NBT cắt cụt")
            return v and 0xFF
        }

        fun i16(): Int = (u8() shl 8) or u8()
        fun i32(): Int = (u8() shl 24) or (u8() shl 16) or (u8() shl 8) or u8()
        fun i64(): Long = (i32().toLong() shl 32) or (i32().toLong() and 0xFFFFFFFFL)

        fun skip(n: Long) {
            var left = n
            while (left > 0) {
                val step = min(left, Int.MAX_VALUE.toLong()).toInt()
                if (input.skip(step.toLong()) == 0L) throw IOException("NBT cắt cụt")
                left -= step
            }
        }

        fun string(): String {
            val len = i16()
            val bytes = ByteArray(len)
            var off = 0
            while (off < len) {
                val read = input.read(bytes, off, len - off)
                if (read < 0) throw IOException("Chuỗi NBT cắt cụt")
                off += read
            }
            return String(bytes, Charsets.UTF_8)
        }

        fun payload(type: Int, depth: Int, out: MutableMap<String, Any?>) {
            if (++visits > MAX_VISITS || depth > MAX_DEPTH) throw IOException("NBT vượt giới hạn")
            when (type) {
                TAG_BYTE -> u8()
                TAG_SHORT -> skip(2)
                TAG_INT -> skip(4)
                TAG_LONG -> skip(8)
                TAG_FLOAT -> skip(4)
                TAG_DOUBLE -> skip(8)
                TAG_BYTE_ARRAY -> skip(i32().toLong())
                TAG_STRING -> string()
                TAG_INT_ARRAY -> skip(i32().toLong() * 4L)
                TAG_LONG_ARRAY -> skip(i32().toLong() * 8L)
                TAG_LIST -> {
                    val elementType = u8()
                    val count = i32()
                    if (count < 0 || count > MAX_ARRAY_LENGTH) throw IOException("Danh sách NBT quá lớn")
                    repeat(count) { payload(elementType, depth + 1, out) }
                }
                TAG_COMPOUND -> compound(depth + 1, out)
                else -> throw IOException("Loại tag NBT không biết: $type")
            }
        }

        fun compound(depth: Int, out: MutableMap<String, Any?>) {
            if (depth > MAX_DEPTH) throw IOException("NBT quá sâu")
            while (true) {
                val type = u8()
                if (type == TAG_END) return
                val name = string()
                // Chỉ thu thập các trường cần thiết ở nhánh Data; phần còn lại đọc/bỏ qua đúng định dạng.
                val keep = depth >= 1 && name in WANTED
                if (keep && type in WANTED_TYPES) {
                    val value = when (type) {
                        TAG_INT -> i32()
                        TAG_LONG -> i64()
                        TAG_STRING -> string()
                        else -> {
                            payload(type, depth, out)
                            null
                        }
                    }
                    if (value != null) out[name] = value
                } else {
                    payload(type, depth, out)
                }
            }
        }
    }

    private val WANTED = setOf("LevelName", "RandomSeed", "SpawnX", "SpawnY", "SpawnZ", "DataVersion")
    private val WANTED_TYPES = setOf(TAG_INT, TAG_LONG, TAG_STRING)

    private fun parse(input: ByteArrayInputStream): WorldLevelInfo? {
        val reader = Reader(input)
        if (reader.u8() != TAG_COMPOUND) return null
        reader.string() // tên root thường là ""
        val values = HashMap<String, Any?>()
        // Đọc trực tiếp cấp gốc: tag "Data" là COMPOUND chứa các trường cần lấy.
        while (true) {
            val type = reader.u8()
            if (type == TAG_END) break
            val name = reader.string()
            if (name == "Data" && type == TAG_COMPOUND) {
                reader.compound(1, values)
            } else {
                reader.payload(type, 1, values)
            }
        }
        return WorldLevelInfo(
            levelName = values["LevelName"] as? String,
            seed = values["RandomSeed"] as? Long,
            spawnX = values["SpawnX"] as? Int,
            spawnY = values["SpawnY"] as? Int,
            spawnZ = values["SpawnZ"] as? Int,
            dataVersion = values["DataVersion"] as? Int
        )
    }
}
