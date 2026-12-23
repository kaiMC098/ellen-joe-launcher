package com.israadev.nuxlauncher.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.layer.GraphicsLayer

/**
 * Lapisan latar yang sudah diburamkan (dibuat DashboardScreen) untuk gaya Liquid Glass.
 * Null = tidak ada latar blur, atau HP di bawah Android 12 yang belum mendukung blur.
 *
 * Nama lama dipertahankan; kaca baru ([ellenGlass]) membacanya lewat jalur yang sama.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<GraphicsLayer?> { null }

enum class AmberGlassKind {
    /** Panel gelap di layar Mod/Akun/Pengaturan. */
    Panel,

    /** Tombol dan pil di atas foto latar terang di Home. */
    Home
}

/**
 * Nama lama untuk kaca Ellen. Semua pemanggil lama (bar atas, lembar, dialog, kartu melayang)
 * otomatis mengikuti preset kaca OFF / LIGHT / FULL lewat [ellenGlass], tanpa perlu diubah.
 *
 * [role] menentukan apakah permukaan boleh memakai blur. Bawaannya kartu melayang; bar atas
 * sebaiknya mengirim [EllenGlassRole.TopBar].
 */
fun Modifier.amberGlass(
    shape: Shape,
    kind: AmberGlassKind = AmberGlassKind.Panel,
    role: EllenGlassRole = EllenGlassRole.FloatingCard
): Modifier = ellenGlass(
    shape = shape,
    role = role,
    fill = if (kind == AmberGlassKind.Home) AmberUi.HomeGlass else AmberUi.Surface,
    edge = if (kind == AmberGlassKind.Home) AmberUi.HomeGlassEdge else AmberUi.Outline
)
