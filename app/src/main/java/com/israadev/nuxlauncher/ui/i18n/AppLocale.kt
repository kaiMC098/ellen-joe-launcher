package com.israadev.nuxlauncher.ui.i18n

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.LocaleList
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Đồng bộ locale của Android resources với lựa chọn ngôn ngữ của launcher.
 *
 * - Chuỗi giao diện mới nằm trong `res/values/strings.xml` (tiếng Anh, fallback) và
 *   `res/values-vi/strings.xml` (tiếng Việt, mặc định). [wrap] đọc lựa chọn đã lưu,
 *   dựng [Configuration.locales] qua [LocaleListCompat] rồi tạo context đã bọc locale.
 * - [Tr] vẫn là nguồn dịch của các màn cũ (TSV); [sync] gọi `Activity.recreate()` sau khi
 *   đổi ngôn ngữ để `stringResource` cũng nhận locale mới.
 */
object AppLocale {
    const val PREFS_NAME = "amber_launcher_prefs"
    const val KEY_LANGUAGE = "language"
    const val DEFAULT_CHOICE = Tr.VI

    /**
     * Mã BCP-47 cho từng lựa chọn. Tách hàm thuần để test JVM không cần Android.
     * "system" trả về null (dùng locale thiết bị, không ghi đè).
     */
    fun bcp47(choice: String?, systemTag: String = Locale.getDefault().toLanguageTag()): String? = when (choice) {
        Tr.SYSTEM -> null
        Tr.ID -> "id-ID"
        Tr.EN -> "en-US"
        Tr.ES -> "es-ES"
        Tr.VI, null -> "vi-VN"
        Tr.PT -> "pt-BR"
        Tr.TH -> "th-TH"
        Tr.ZH -> "zh-CN"
        Tr.FIL -> "fil-PH"
        else -> "vi-VN"
    }

    fun savedChoice(context: Context): String = try {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, DEFAULT_CHOICE) ?: DEFAULT_CHOICE
    } catch (_: Throwable) {
        DEFAULT_CHOICE
    }

    /** Trả về context đã bọc locale; trả nguyên [base] khi chọn "theo hệ thống". */
    fun wrap(base: Context): Context {
        val tag = bcp47(savedChoice(base)) ?: return base
        return try {
            val compat = LocaleListCompat.forLanguageTags(tag)
            if (compat.isEmpty) return base
            val config = Configuration(base.resources.configuration)
            config.setLocales(LocaleList.forLanguageTags(compat.toLanguageTags()))
            val primary = config.locales[0]
            if (primary != null) Locale.setDefault(primary)
            base.createConfigurationContext(config)
        } catch (_: Throwable) {
            base
        }
    }

    /** Dựng lại Activity để toàn bộ `stringResource` dùng locale mới. */
    fun sync(context: Context) {
        var ctx: Context? = context
        while (ctx != null) {
            if (ctx is Activity) {
                try {
                    ctx.recreate()
                } catch (_: Throwable) {
                }
                return
            }
            ctx = (ctx as? ContextWrapper)?.baseContext
        }
    }
}
