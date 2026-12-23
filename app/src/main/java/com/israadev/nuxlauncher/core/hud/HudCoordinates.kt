package com.israadev.nuxlauncher.core.hud

import com.israadev.nuxlauncher.core.extension.HudElement

/** Satu titik di layar, dalam piksel atau persen tergantung fungsi yang mengembalikannya. */
data class HudPoint(val x: Float, val y: Float)

/**
 * Konversi murni (tanpa Android) antara posisi persen layar dan piksel.
 *
 * Profil HUD menyimpan posisi sebagai persen (0..100) supaya tidak bergeser saat resolusi, DPI
 * atau orientasi layar berubah. Layar hanya mengubahnya menjadi piksel saat menggambar:
 * `percentToPixels(xPercent, lebarLayarPx)`. Semua nilai dijepit ke 0..100, jadi JSON yang
 * dimodifikasi tangan tidak bisa menaruh elemen di luar layar.
 */
object HudCoordinates {

    const val MIN_PERCENT = 0f
    const val MAX_PERCENT = 100f

    /** Menjepit ke 0..100; NaN dianggap 0 supaya hasilnya selalu bisa digambar. */
    fun clampPercent(value: Float): Float =
        if (value.isNaN()) MIN_PERCENT else value.coerceIn(MIN_PERCENT, MAX_PERCENT)

    /** Persen -> piksel pada satu sumbu. Ukuran layar <= 0 menghasilkan 0. */
    fun percentToPixels(percent: Float, sizePx: Int): Float {
        if (sizePx <= 0) return 0f
        return clampPercent(percent) / MAX_PERCENT * sizePx
    }

    /** Piksel -> persen pada satu sumbu (dijepit). Ukuran layar <= 0 atau NaN menghasilkan 0. */
    fun pixelsToPercent(pixels: Float, sizePx: Int): Float {
        if (sizePx <= 0 || pixels.isNaN()) return 0f
        return clampPercent(pixels / sizePx * MAX_PERCENT)
    }

    /** Titik persen -> piksel untuk layar [widthPx] x [heightPx]. */
    fun toScreenPoint(xPercent: Float, yPercent: Float, widthPx: Int, heightPx: Int): HudPoint =
        HudPoint(
            x = percentToPixels(xPercent, widthPx),
            y = percentToPixels(yPercent, heightPx)
        )

    /** Titik piksel -> persen untuk layar [widthPx] x [heightPx]. */
    fun fromScreenPoint(xPx: Float, yPx: Float, widthPx: Int, heightPx: Int): HudPoint =
        HudPoint(
            x = pixelsToPercent(xPx, widthPx),
            y = pixelsToPercent(yPx, heightPx)
        )

    /**
     * Posisi persen yang membuat elemen berukuran [elementWidthPx] x [elementHeightPx] tetap utuh di
     * dalam layar (dipakai saat menggeser di pratinjau). Bila elemen lebih besar dari layar, pusatnya
     * diletakkan di tengah (50%) supaya tidak memantul di tepi.
     */
    fun clampInsideScreen(
        xPercent: Float,
        yPercent: Float,
        elementWidthPx: Float,
        elementHeightPx: Float,
        screenWidthPx: Int,
        screenHeightPx: Int
    ): HudPoint = HudPoint(
        x = clampAxis(xPercent, elementWidthPx, screenWidthPx),
        y = clampAxis(yPercent, elementHeightPx, screenHeightPx)
    )

    private fun clampAxis(percent: Float, elementPx: Float, screenPx: Int): Float {
        if (screenPx <= 0) return MAX_PERCENT / 2f
        val half = elementPx.coerceAtLeast(0f) / 2f / screenPx * MAX_PERCENT
        val low = if (half < MAX_PERCENT / 2f) half else MAX_PERCENT / 2f
        val high = if (half < MAX_PERCENT / 2f) MAX_PERCENT - half else MAX_PERCENT / 2f
        return clampPercent(percent).coerceIn(low, high)
    }

    /** Titik jangkar elemen HUD dalam piksel; sama dengan [toScreenPoint] untuk elemen HUD. */
    fun anchorOf(element: HudElement, widthPx: Int, heightPx: Int): HudPoint =
        toScreenPoint(element.xPercent, element.yPercent, widthPx, heightPx)

    /**
     * Validasi satu elemen untuk digambar: aturan model (id, kind, skala, properti) ditambah
     * pemeriksaan posisi persen yang bisa dikonversi. Daftar kosong berarti aman digambar.
     */
    fun validate(element: HudElement): List<String> = buildList {
        addAll(element.validate())
        if (!element.xPercent.isFinite()) add("xPercent must be finite")
        if (!element.yPercent.isFinite()) add("yPercent must be finite")
    }
}
