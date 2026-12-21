package com.qeyd.kitabcasi.data

/**
 * Hazır kateqoriyalar açar sözlə saxlanır, ekranda isə seçilmiş dildə göstərilir.
 * İstifadəçinin özünün yazdığı kateqoriya olduğu kimi saxlanır.
 */
object Categories {
    const val GENERAL = "general"
    val expense = listOf(GENERAL, "food", "transport", "utilities", "home", "shopping", "fun", "health", "education", "other")
    val income = listOf("salary", GENERAL, "gift", "other")
    val builtIn = (expense + income).toSet()

    /** 1.x versiyasındakı Azərbaycanca adlar -> yeni açarlar. */
    private val legacy = mapOf(
        "Ümumi" to GENERAL, "Qida" to "food", "Nəqliyyat" to "transport", "Kommunal" to "utilities",
        "Əyləncə" to "fun", "Sağlamlıq" to "health", "Digər" to "other",
    )

    fun fromLegacy(name: String) = legacy[name] ?: name.ifBlank { GENERAL }
}
