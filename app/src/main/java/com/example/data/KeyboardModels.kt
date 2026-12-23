package com.example.data

enum class KeyboardTheme(val id: String, val label: String) {
    BLACK("black", "Black"),
    WHITE("white", "White");

    companion object {
        fun fromId(id: String?): KeyboardTheme = entries.find { it.id == id } ?: BLACK
    }
}

enum class KeyboardLanguage(
    val id: String,
    val displayName: String,
    val shortCode: String,
    val nativeName: String,
    val isRtl: Boolean,
    val speechLocale: String,
) {
    SORANI("ckb", "Kurdish Sorani", "کو", "کوردی سۆرانی", true, "ckb-IQ"),
    ENGLISH("en", "English", "EN", "English", false, "en-US"),
    ARABIC("ar", "Arabic", "عر", "العربية", true, "ar-IQ");

    companion object {
        fun fromId(id: String?): KeyboardLanguage = entries.find { it.id == id } ?: SORANI
    }
}

enum class KeyboardMode {
    ALPHA,
    NUMBERS,
    SYMBOLS
}

enum class KeyboardPanel {
    KEYS,
    EMOJI,
    EMOTICON,
    GIF,
    STICKER,
    CLIPBOARD,
    VOICE
}

enum class GifProviderType(val id: String, val label: String) {
    TENOR("tenor", "Tenor API v2"),
    GIPHY("giphy", "GIPHY API v1");

    companion object {
        fun fromId(id: String?): GifProviderType = entries.find { it.id == id } ?: TENOR
    }
}

data class KeyboardSettings(
    val theme: KeyboardTheme = KeyboardTheme.BLACK,
    val activeLanguage: KeyboardLanguage = KeyboardLanguage.SORANI,
    val enabledLanguages: Set<KeyboardLanguage> = setOf(
        KeyboardLanguage.SORANI,
        KeyboardLanguage.ENGLISH,
        KeyboardLanguage.ARABIC
    ),
    val selectedFontId: String = "normal",
    val showFontToolbar: Boolean = true,
    val showNumberRow: Boolean = true,
    val showSuggestions: Boolean = true,
    val showNextWordSuggestions: Boolean = true,
    val autoCorrectEnabled: Boolean = false, // OFF by default — never auto-replace typed words
    val soundEnabled: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val keyPreviewEnabled: Boolean = true,
    val keyboardHeightPercent: Int = 100, // 80..130
    val keySizePercent: Int = 100,        // 85..115
    val clipboardEnabled: Boolean = true,
    val gifProvider: GifProviderType = GifProviderType.TENOR,
    val gifApiKey: String = ""
) {
    val isGifConfigured: Boolean get() = gifApiKey.isNotBlank()
}
