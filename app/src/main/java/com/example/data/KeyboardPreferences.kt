package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only SharedPreferences store shared cleanly between MainActivity (Compose UI)
 * and KurdKeyboardService (Android IME). Never transmits any setting off-device.
 */
class KeyboardPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<KeyboardSettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readSettings()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun readSettings(): KeyboardSettings {
        val enabledRaw = prefs.getStringSet(KEY_ENABLED_LANGUAGES, null)
        val enabledLangs = if (enabledRaw.isNullOrEmpty()) {
            setOf(KeyboardLanguage.SORANI, KeyboardLanguage.ENGLISH, KeyboardLanguage.ARABIC)
        } else {
            enabledRaw.map { KeyboardLanguage.fromId(it) }.toSet()
                .ifEmpty { setOf(KeyboardLanguage.ENGLISH) }
        }
        val storedActive = KeyboardLanguage.fromId(prefs.getString(KEY_ACTIVE_LANGUAGE, KeyboardLanguage.SORANI.id))
        val activeLang = if (storedActive in enabledLangs) storedActive else enabledLangs.first()

        return KeyboardSettings(
            theme = KeyboardTheme.fromId(prefs.getString(KEY_THEME, KeyboardTheme.BLACK.id)),
            activeLanguage = activeLang,
            enabledLanguages = enabledLangs,
            selectedFontId = prefs.getString(KEY_SELECTED_FONT, "normal") ?: "normal",
            showFontToolbar = prefs.getBoolean(KEY_SHOW_FONT_TOOLBAR, true),
            showNumberRow = prefs.getBoolean(KEY_SHOW_NUMBER_ROW, true),
            showSuggestions = prefs.getBoolean(KEY_SHOW_SUGGESTIONS, true),
            showNextWordSuggestions = prefs.getBoolean(KEY_SHOW_NEXT_WORD, true),
            autoCorrectEnabled = prefs.getBoolean(KEY_AUTO_CORRECT, false),
            soundEnabled = prefs.getBoolean(KEY_SOUND, false),
            vibrationEnabled = prefs.getBoolean(KEY_VIBRATION, true),
            keyPreviewEnabled = prefs.getBoolean(KEY_KEY_PREVIEW, true),
            keyboardHeightPercent = prefs.getInt(KEY_HEIGHT_PERCENT, 100).coerceIn(80, 130),
            keySizePercent = prefs.getInt(KEY_KEY_SIZE_PERCENT, 100).coerceIn(85, 115),
            clipboardEnabled = prefs.getBoolean(KEY_CLIPBOARD_ENABLED, true),
            gifProvider = GifProviderType.fromId(prefs.getString(KEY_GIF_PROVIDER, GifProviderType.TENOR.id)),
            gifApiKey = prefs.getString(KEY_GIF_API_KEY, "") ?: ""
        )
    }

    fun setTheme(theme: KeyboardTheme) {
        prefs.edit().putString(KEY_THEME, theme.id).apply()
    }

    fun setActiveLanguage(language: KeyboardLanguage) {
        prefs.edit().putString(KEY_ACTIVE_LANGUAGE, language.id).apply()
    }

    fun nextLanguage(): KeyboardLanguage {
        val current = _settings.value
        val ordered = KeyboardLanguage.entries.filter { it in current.enabledLanguages }
        if (ordered.isEmpty()) return KeyboardLanguage.ENGLISH
        val idx = ordered.indexOf(current.activeLanguage)
        val next = ordered[(idx + 1) % ordered.size]
        setActiveLanguage(next)
        return next
    }

    fun setLanguageEnabled(language: KeyboardLanguage, enabled: Boolean) {
        val current = _settings.value.enabledLanguages.toMutableSet()
        if (enabled) {
            current.add(language)
        } else if (current.size > 1) {
            current.remove(language)
        }
        val editor = prefs.edit().putStringSet(KEY_ENABLED_LANGUAGES, current.map { it.id }.toSet())
        if (_settings.value.activeLanguage !in current) {
            editor.putString(KEY_ACTIVE_LANGUAGE, current.first().id)
        }
        editor.apply()
    }

    fun setSelectedFontId(fontId: String) {
        prefs.edit().putString(KEY_SELECTED_FONT, fontId).apply()
    }

    fun setShowFontToolbar(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_FONT_TOOLBAR, show).apply()
    }

    fun setShowNumberRow(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_NUMBER_ROW, show).apply()
    }

    fun setShowSuggestions(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_SUGGESTIONS, show).apply()
    }

    fun setShowNextWordSuggestions(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_NEXT_WORD, show).apply()
    }

    fun setAutoCorrectEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CORRECT, enabled).apply()
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATION, enabled).apply()
    }

    fun setKeyPreviewEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEY_PREVIEW, enabled).apply()
    }

    fun setKeyboardHeightPercent(percent: Int) {
        prefs.edit().putInt(KEY_HEIGHT_PERCENT, percent.coerceIn(80, 130)).apply()
    }

    fun setKeySizePercent(percent: Int) {
        prefs.edit().putInt(KEY_KEY_SIZE_PERCENT, percent.coerceIn(85, 115)).apply()
    }

    fun setClipboardEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLIPBOARD_ENABLED, enabled).apply()
    }

    fun setGifProvider(provider: GifProviderType) {
        prefs.edit().putString(KEY_GIF_PROVIDER, provider.id).apply()
    }

    fun setGifApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GIF_API_KEY, apiKey.trim()).apply()
    }

    fun getRecentEmojis(): List<String> {
        val raw = prefs.getString(KEY_RECENT_EMOJIS, "") ?: ""
        return raw.split(SEP).filter { it.isNotEmpty() }
    }

    fun recordRecentEmoji(emoji: String) {
        val list = getRecentEmojis().toMutableList()
        list.remove(emoji)
        list.add(0, emoji)
        prefs.edit().putString(KEY_RECENT_EMOJIS, list.take(40).joinToString(SEP)).apply()
    }

    fun getFavoriteEmojis(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITE_EMOJIS, emptySet()) ?: emptySet()
    }

    fun toggleFavoriteEmoji(emoji: String): Boolean {
        val set = getFavoriteEmojis().toMutableSet()
        val added = if (emoji in set) {
            set.remove(emoji)
            false
        } else {
            set.add(emoji)
            true
        }
        prefs.edit().putStringSet(KEY_FAVORITE_EMOJIS, set).apply()
        return added
    }

    fun getRecentStickers(): List<String> {
        val raw = prefs.getString(KEY_RECENT_STICKERS, "") ?: ""
        return raw.split(SEP).filter { it.isNotEmpty() }
    }

    fun recordRecentSticker(stickerId: String) {
        val list = getRecentStickers().toMutableList()
        list.remove(stickerId)
        list.add(0, stickerId)
        prefs.edit().putString(KEY_RECENT_STICKERS, list.take(24).joinToString(SEP)).apply()
    }

    fun getFavoriteStickers(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITE_STICKERS, emptySet()) ?: emptySet()
    }

    fun toggleFavoriteSticker(stickerId: String): Boolean {
        val set = getFavoriteStickers().toMutableSet()
        val added = if (stickerId in set) {
            set.remove(stickerId)
            false
        } else {
            set.add(stickerId)
            true
        }
        prefs.edit().putStringSet(KEY_FAVORITE_STICKERS, set).apply()
        return added
    }

    companion object {
        const val PREFS_NAME = "kurd_keyboard_prefs"
        private const val SEP = "\u001F"
        private const val KEY_THEME = "theme"
        private const val KEY_ACTIVE_LANGUAGE = "active_language"
        private const val KEY_ENABLED_LANGUAGES = "enabled_languages"
        private const val KEY_SELECTED_FONT = "selected_font"
        private const val KEY_SHOW_FONT_TOOLBAR = "show_font_toolbar"
        private const val KEY_SHOW_NUMBER_ROW = "show_number_row"
        private const val KEY_SHOW_SUGGESTIONS = "show_suggestions"
        private const val KEY_SHOW_NEXT_WORD = "show_next_word"
        private const val KEY_AUTO_CORRECT = "auto_correct"
        private const val KEY_SOUND = "sound"
        private const val KEY_VIBRATION = "vibration"
        private const val KEY_KEY_PREVIEW = "key_preview"
        private const val KEY_HEIGHT_PERCENT = "height_percent"
        private const val KEY_KEY_SIZE_PERCENT = "key_size_percent"
        private const val KEY_CLIPBOARD_ENABLED = "clipboard_enabled"
        private const val KEY_GIF_PROVIDER = "gif_provider"
        private const val KEY_GIF_API_KEY = "gif_api_key"
        private const val KEY_RECENT_EMOJIS = "recent_emojis"
        private const val KEY_FAVORITE_EMOJIS = "favorite_emojis"
        private const val KEY_RECENT_STICKERS = "recent_stickers"
        private const val KEY_FAVORITE_STICKERS = "favorite_stickers"

        @Volatile
        private var instance: KeyboardPreferences? = null

        fun getInstance(context: Context): KeyboardPreferences {
            return instance ?: synchronized(this) {
                instance ?: KeyboardPreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}
