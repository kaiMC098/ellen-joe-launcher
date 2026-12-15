package com.ellenjoe.launcher.data

import java.io.File
import java.security.MessageDigest

/**
 * Cầu nối tới nhân Rust `ejcore` (native-core/). Khi APK không chứa thư viện
 * .so (build trong máy chưa có Rust toolchain), app tự dùng Kotlin dự phòng
 * thay vì báo lỗi — vì vậy người dùng không bao giờ bị kẹt vì thiếu thư viện.
 */
object NativeCore {

    val isAvailable: Boolean = try {
        System.loadLibrary("ejcore")
        true
    } catch (_: Throwable) {
        false
    }

    @JvmStatic
    external fun sha1Hex(data: ByteArray): String

    @JvmStatic
    external fun verifySha1(data: ByteArray, expectedHex: String): Boolean

    /** Đọc file theo chunk ngay trong Rust, không nạp cả file vào RAM như cách cũ. */
    @JvmStatic
    external fun sha1File(path: String): String

    @JvmStatic
    external fun verifyFile(path: String, expectedHex: String): Boolean

    fun sha1HexWithFallback(data: ByteArray): String {
        if (isAvailable) {
            try {
                return sha1Hex(data)
            } catch (_: Throwable) {
                // Rơi xuống dự phòng bên dưới.
            }
        }
        return kotlinSha1Hex(data)
    }

    fun verifyWithFallback(data: ByteArray, expectedHex: String): Boolean {
        val expected = expectedHex.trim()
        if (expected.isEmpty()) return true
        if (isAvailable) {
            try {
                return verifySha1(data, expected)
            } catch (_: Throwable) {
                // Rơi xuống dự phòng bên dưới.
            }
        }
        return kotlinSha1Hex(data).equals(expected, ignoreCase = true)
    }

    fun verifyFile(file: File, expectedHex: String): Boolean {
        if (expectedHex.isBlank()) return true
        if (isAvailable) {
            try {
                return verifyFile(file.absolutePath, expectedHex)
            } catch (_: Throwable) {
                // Rơi xuống dự phòng streaming bên dưới.
            }
        }
        // Dự phòng cũng đọc theo chunk để không nạp cả file game (hàng chục MB) vào RAM.
        return try {
            val digest = MessageDigest.getInstance("SHA-1")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            hex.equals(expectedHex.trim(), ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    /** Tên lớp kiểm tra đã dùng để ghi log/dễ chẩn đoán trên máy người dùng. */
    fun engineName(): String = if (isAvailable) "Rust ejcore" else "Kotlin MessageDigest (dự phòng)"

    private fun kotlinSha1Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(data)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
