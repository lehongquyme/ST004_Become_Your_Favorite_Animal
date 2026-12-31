package com.tqascend.becomeanimal.app.util

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Ngôn ngữ của app. Mặc định theo ngôn ngữ máy nếu app có hỗ trợ, còn lại "en". */
object Lang {
    // Hiện có tiếng Anh và tiếng Việt; thêm ngôn ngữ = thêm values-xx/strings.xml + 1 dòng ở đây
    val supported = listOf(
        "en" to "🇺🇸  English", "vi" to "🇻🇳  Tiếng Việt", "es" to "🇪🇸  Español", "fr" to "🇫🇷  Français",
        "pt" to "🇧🇷  Português", "hi" to "🇮🇳  हिन्दी", "in" to "🇮🇩  Indonesia", "de" to "🇩🇪  Deutsch",
        "ja" to "🇯🇵  日本語", "ko" to "🇰🇷  한국어", "it" to "🇮🇹  Italiano", "nl" to "🇳🇱  Nederlands",
        "ru" to "🇷🇺  Русский", "tr" to "🇹🇷  Türkçe", "th" to "🇹🇭  ไทย", "ar" to "🇸🇦  العربية",
        "pl" to "🇵🇱  Polski", "sv" to "🇸🇪  Svenska"
    )
    private const val KEY = "lang"
    /** Mã ngôn ngữ đang dùng, là Compose state nên đổi là UI cập nhật ngay, không cần tạo lại Activity. */
    var code: String by mutableStateOf("vi")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("app", Context.MODE_PRIVATE)

    fun current(ctx: Context): String =
        prefs(ctx).getString(KEY, null) ?: Locale.getDefault().language.let { if (it == "id") "in" else it }.let { l -> if (supported.any { it.first == l }) l else "en" }

    fun set(ctx: Context, c: String) {
        prefs(ctx).edit().putString(KEY, c).apply()
        code = c
        Str.reset()
    }

    /** Context đã áp ngôn ngữ đã chọn, dùng cho attachBaseContext và Str. */
    fun wrap(base: Context): Context {
        val code = current(base)
        val locale = Locale(code)
        Locale.setDefault(locale)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        return base.createConfigurationContext(cfg)
    }
}

/** Lấy chuỗi ngoài Compose (ViewModel, Worker, Model). */
object Str {
    lateinit var app: Context
    private val cache = HashMap<String, Context>()

    fun get(@StringRes id: Int, vararg args: Any): String {
        val code = Lang.current(app)
        val ctx = cache.getOrPut(code) { Lang.wrap(app) }
        return ctx.getString(id, *args)
    }

    fun reset() = cache.clear()
}
