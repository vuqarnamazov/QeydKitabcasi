package com.qeyd.kitabcasi.data

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import com.qeyd.kitabcasi.domain.parseAmount
import com.qeyd.kitabcasi.security.PinHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Ekranların izlədiyi ayarlar. */
data class Settings(
    val theme: ThemeMode,
    val language: String,
    val currency: String,
    val budget: Long,
    val hasPin: Boolean,
    val biometric: Boolean,
)

private const val PREFS = "qeyd_store" // 1.x ilə eyni ad: köhnə məlumat burada qalır

/** Ayarların saxlanması (SharedPreferences). */
class SettingsStore(context: Context) {
    val prefs: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    init {
        migrateOldSettings()
    }

    private val state = MutableStateFlow(read())
    val flow: StateFlow<Settings> = state

    private fun read() = Settings(
        theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM,
        language = prefs.getString("language", "az") ?: "az",
        currency = prefs.getString("currency", "₼") ?: "₼",
        budget = prefs.getLong("budget_minor", 0),
        hasPin = prefs.contains("pin_hash"),
        biometric = prefs.getBoolean("biometric", false),
    )

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        state.value = read()
    }

    fun setTheme(value: ThemeMode) = edit { putString("theme", value.name) }
    fun setLanguage(value: String) = edit { putString("language", value) }
    fun setCurrency(value: String) = edit { putString("currency", value) }
    fun setBudget(value: Long) = edit { putLong("budget_minor", value); remove("budget_level") }
    fun setBiometric(value: Boolean) = edit { putBoolean("biometric", value) }
    fun setPin(pin: String) = edit { putString("pin_hash", PinHasher.hash(pin)); resetAttempts() }
    fun removePin() = edit { remove("pin_hash"); remove("biometric"); resetAttempts() }

    /** Səhv cəhdlərdən sonra nə vaxta qədər gözləmək lazımdır (0 = gözləmə yoxdur). */
    val blockedUntil: Long get() = prefs.getLong("pin_blocked_until", 0)

    /** PIN-i yoxlayır; hər 5 səhv cəhddən sonra 30 saniyə bloklayır. */
    fun checkPin(pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < blockedUntil) return false
        val ok = PinHasher.matches(pin, prefs.getString("pin_hash", null) ?: return true)
        prefs.edit().apply {
            if (ok) resetAttempts() else {
                val fails = prefs.getInt("pin_fails", 0) + 1
                putInt("pin_fails", fails)
                if (fails % 5 == 0) putLong("pin_blocked_until", now + 30_000)
            }
        }.apply()
        return ok
    }

    private fun SharedPreferences.Editor.resetAttempts() {
        remove("pin_fails"); remove("pin_blocked_until")
    }

    /** 1.x ayarları: açıq mətnli PIN hash-ə çevrilir, büdcə və qaranlıq rejim köçürülür. */
    private fun migrateOldSettings() {
        if (prefs.getBoolean("settings_v2", false)) return
        prefs.edit().apply {
            if (prefs.getBoolean("dark_mode", false)) putString("theme", ThemeMode.DARK.name)
            parseAmount(prefs.getString("budget", "") ?: "")?.let { putLong("budget_minor", it) }
            prefs.getString("pin", "")?.takeIf { it.isNotBlank() }?.let { putString("pin_hash", PinHasher.hash(it)) }
            remove("pin")
            putBoolean("settings_v2", true)
        }.apply()
    }
}

/** Seçilmiş dildə Context. Bildirişlər də bu sayədə düzgün dildə çıxır. */
fun Context.localized(): Context {
    val lang = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("language", "az") ?: "az"
    if (lang == "system") return this
    val config = Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
    return createConfigurationContext(config)
}
