package com.muhammadamin.craft.ui.i18n

/** Bahasa antarmuka yang dipilih pengguna di Pengaturan. */
enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    INDONESIA("id", "Indonesia", "Bahasa Indonesia"),
    ENGLISH_UK("en-GB", "English (UK)", "English (UK)"),
    MALAYSIA("ms-MY", "Malaysia", "Bahasa Melayu");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: INDONESIA
    }
}

/** Pilih teks sesuai bahasa aktif: Indonesia / English (UK) / Malaysia. */
fun tr(language: AppLanguage, indonesia: String, englishUk: String, malaysia: String): String =
    when (language) {
        AppLanguage.INDONESIA -> indonesia
        AppLanguage.ENGLISH_UK -> englishUk
        AppLanguage.MALAYSIA -> malaysia
    }

/** Terjemahkan status loading yang dikenal; teks lain ditampilkan apa adanya. */
fun splashStatusText(language: AppLanguage, status: String): String = when (status) {
    "Menginisialisasi database SQLite..." -> tr(
        language, status,
        "Initialising the SQLite database...",
        "Memulakan pangkalan data SQLite..."
    )
    "Memeriksa penyimpanan lokal SQLite..." -> tr(
        language, status,
        "Checking local SQLite storage...",
        "Menyemak storan tempatan SQLite..."
    )
    "Memuat proyek Anda..." -> tr(
        language, status,
        "Loading your projects...",
        "Memuatkan projek anda..."
    )
    "Siap digunakan." -> tr(language, status, "Ready to use.", "Sedia untuk digunakan.")
    else -> status
}
