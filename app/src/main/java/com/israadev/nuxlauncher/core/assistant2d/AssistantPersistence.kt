package com.israadev.nuxlauncher.core.assistant2d

import android.content.Context

/**
 * Penyimpanan kunci-nilai kecil yang bisa diganti di unit test tanpa Android.
 * Implementasi produksi: [SharedPreferencesAssistantStore].
 */
interface AssistantKeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

/**
 * Menyimpan seragam Ellen yang dipilih. Sengaja terpisah dari `settings.json`:
 * pilihan kosmetik ini tidak perlu ikut cadangan pengaturan atau memicu penulisan ulang
 * seluruh setelan launcher.
 */
class AssistantOutfitPersistence(
    private val store: AssistantKeyValueStore,
    private val key: String = KEY
) {
    companion object {
        const val KEY = "ellen_assistant_outfit_v1"
    }

    /** Seragam tersimpan; nilai kosong/rusak kembali ke [EllenOutfit.Default]. */
    fun load(): EllenOutfit = EllenOutfit.fromId(store.getString(key))

    fun save(outfit: EllenOutfit) {
        store.putString(key, outfit.id)
    }
}

/** Implementasi [AssistantKeyValueStore] di atas SharedPreferences privat aplikasi. */
class SharedPreferencesAssistantStore(context: Context) : AssistantKeyValueStore {
    companion object {
        const val PREFS = "ellen_assistant_2d"
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}
