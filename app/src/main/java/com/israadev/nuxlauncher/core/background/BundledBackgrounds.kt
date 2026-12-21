package com.israadev.nuxlauncher.core.background

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import java.io.File

/**
 * Latar animasi bawaan: video MP4 di `assets/home_bg`. Videonya tidak disalin ke penyimpanan,
 * pemutar membacanya langsung dari aset lewat AssetFileDescriptor (lihat HomeVideoPlayer).
 *
 * Poster (satu bingkai diam) dibuat sekali dari aset lalu disimpan sebagai JPEG di cache: dipakai
 * sebagai pratinjau di dialog latar dan sebagai gambar cadangan saat video belum siap diputar.
 */
object BundledBackgrounds {

    data class Item(val id: String, val label: String, val asset: String)

    val items: List<Item> = listOf(
        Item("video_angry", "Ellen Marah", "home_bg/ellen_angry.mp4"),
        Item("video_street", "Ellen di Jalan", "home_bg/ellen_street.mp4"),
        Item("video_looking", "Ellen Menatapmu", "home_bg/ellen_looking.mp4"),
        Item("video_sunset", "Ellen Menikmati Senja", "home_bg/ellen_sunset.mp4")
    )

    fun find(id: String): Item? = items.firstOrNull { it.id == id }

    /** Poster JPEG di cache, atau null bila bingkai tidak bisa diambil (video tetap bisa diputar). */
    fun poster(context: Context, item: Item): File? {
        val out = File(context.cacheDir, "home_bg_${item.id}.jpg")
        if (out.isFile && out.length() > 0L) return out
        val retriever = MediaMetadataRetriever()
        return try {
            val afd = context.assets.openFd(item.asset)
            afd.use { retriever.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val frame = retriever.frameAtTime ?: return null
            val tmp = File(out.parentFile, out.name + ".tmp")
            val saved = tmp.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            frame.recycle()
            if (saved && tmp.renameTo(out)) {
                out
            } else {
                tmp.delete()
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }
}
