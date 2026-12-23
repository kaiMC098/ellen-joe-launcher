package com.israadev.nuxlauncher.core.wardrobe

/**
 * Penyimpanan teks kecil untuk wardrobe. Implementasi Android memakai SharedPreferences
 * (lihat AccountsScreen), sedangkan pengujian memakai penyimpanan di memori.
 *
 * [read] boleh melempar atau mengembalikan null bila belum ada isi; [WardrobeStore.load] menanganinya
 * dengan aman dan memulai dari wardrobe kosong. [write] yang melempar ditangkap oleh [WardrobeStore.save].
 */
interface WardrobeStorage {
    fun read(): String?
    fun write(text: String)
}
