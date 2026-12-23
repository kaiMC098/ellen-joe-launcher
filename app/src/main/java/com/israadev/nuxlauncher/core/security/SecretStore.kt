package com.israadev.nuxlauncher.core.security

import android.content.Context
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Penyimpanan rahasia kecil (mis. kunci API CurseForge) milik aplikasi.
 *
 * Nilai dienkripsi AES/GCM dengan kunci yang dibuat dan dijaga Android Keystore (kunci itu tidak bisa
 * diekspor dari perangkat), lalu disimpan di SharedPreferences privat. Rahasia tidak pernah masuk ke
 * berkas pengaturan biasa, log, atau cadangan pengaturan yang diekspor pengguna.
 *
 * [init] dipanggil sekali di [com.israadev.nuxlauncher.NuxApplication.onCreate]; sesudah itu
 * get/set aman dipanggil dari thread mana pun.
 */
object SecretStore {

    private const val PREFS = "amber_secrets"
    private const val KEY_ALIAS = "amber_secrets_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val CURSEFORGE = "curseforge_api_key"
    private const val ASSISTANT = "assistant_api_key"
    private const val GCM_IV_BYTES = 12

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun curseForgeKey(): String = get(CURSEFORGE)

    /** Menyimpan (atau menghapus bila kosong) kunci CurseForge. False = Keystore gagal, kunci tidak tersimpan. */
    fun setCurseForgeKey(value: String): Boolean = try {
        if (value.isBlank()) remove(CURSEFORGE) else put(CURSEFORGE, value)
        true
    } catch (_: Throwable) {
        false
    }

    /**
     * Kunci API asisten AI (opsional). Disimpan terenkripsi seperti kunci CurseForge: tidak pernah
     * masuk ke settings.json, cadangan pengaturan, log, atau Crash Analyzer.
     */
    fun assistantKey(): String = get(ASSISTANT)

    /** Menyimpan kunci asisten; string kosong menghapusnya. False = Keystore gagal, kunci tidak tersimpan. */
    fun setAssistantKey(value: String): Boolean = try {
        val clean = com.israadev.nuxlauncher.core.assistant.AssistantKey.sanitize(value)
        if (clean.isEmpty()) remove(ASSISTANT) else put(ASSISTANT, clean)
        true
    } catch (_: Throwable) {
        false
    }

    fun removeAssistantKey() {
        remove(ASSISTANT)
    }

    private fun prefs() = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance("AES", ANDROID_KEYSTORE)
        generator.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    @Synchronized
    private fun put(name: String, value: String) {
        val prefs = prefs() ?: return
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val blob = Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
        // commit (bukan apply): kunci API harus sudah tersimpan sebelum aplikasi bisa ditutup.
        prefs.edit().putString(name, blob).commit()
    }

    @Synchronized
    private fun get(name: String): String {
        val prefs = prefs() ?: return ""
        val blob = prefs.getString(name, null) ?: return ""
        return try {
            val bytes = Base64.decode(blob, Base64.NO_WRAP)
            if (bytes.size <= GCM_IV_BYTES) return ""
            val iv = bytes.copyOfRange(0, GCM_IV_BYTES)
            val data = bytes.copyOfRange(GCM_IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (_: Throwable) {
            // Kunci Keystore hilang/berubah (mis. data aplikasi dipulihkan dari cadangan): isi lama
            // tidak bisa dibuka lagi. Dibuang supaya pengguna diminta mengisi ulang, bukan crash.
            prefs.edit().remove(name).commit()
            ""
        }
    }

    @Synchronized
    private fun remove(name: String) {
        prefs()?.edit()?.remove(name)?.commit()
    }
}

/**
 * [com.israadev.nuxlauncher.core.assistant.AssistantKeyStore] yang memakai [SecretStore]
 * (Android Keystore AES/GCM). Dipisah sebagai antarmuka supaya alur simpan/baca/hapus bisa diuji
 * di JVM dengan penyimpanan memori.
 */
object AssistantKeyVault : com.israadev.nuxlauncher.core.assistant.AssistantKeyStore {
    override fun read(): String = SecretStore.assistantKey()

    override fun write(value: String): Boolean = SecretStore.setAssistantKey(value)

    override fun remove() = SecretStore.removeAssistantKey()
}
