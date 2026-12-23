package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GifProviderType
import com.example.data.KeyboardLanguage
import com.example.data.KeyboardPreferences
import com.example.data.KeyboardSettings
import com.example.data.KeyboardTheme
import com.example.data.local.ClipboardEntity
import com.example.data.local.KurdDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KeyboardViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = KeyboardPreferences.getInstance(application)
    private val db = KurdDatabase.getInstance(application)

    val settings: StateFlow<KeyboardSettings> = prefs.settings

    val clipboardItems: StateFlow<List<ClipboardEntity>> = db.clipboardDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _imeEnabled = MutableStateFlow(false)
    val imeEnabled: StateFlow<Boolean> = _imeEnabled.asStateFlow()

    private val _imeSelected = MutableStateFlow(false)
    val imeSelected: StateFlow<Boolean> = _imeSelected.asStateFlow()

    init {
        refreshImeStatus()
    }

    fun refreshImeStatus() {
        val ctx = getApplication<Application>()
        _imeEnabled.value = ImeStatusHelper.isKeyboardEnabled(ctx)
        _imeSelected.value = ImeStatusHelper.isKeyboardSelected(ctx)
    }

    fun setTheme(theme: KeyboardTheme) = prefs.setTheme(theme)
    fun setActiveLanguage(language: KeyboardLanguage) = prefs.setActiveLanguage(language)
    fun setLanguageEnabled(language: KeyboardLanguage, enabled: Boolean) =
        prefs.setLanguageEnabled(language, enabled)

    fun setSelectedFontId(fontId: String) = prefs.setSelectedFontId(fontId)
    fun setShowFontToolbar(show: Boolean) = prefs.setShowFontToolbar(show)
    fun setShowNumberRow(show: Boolean) = prefs.setShowNumberRow(show)
    fun setShowSuggestions(show: Boolean) = prefs.setShowSuggestions(show)
    fun setShowNextWordSuggestions(show: Boolean) = prefs.setShowNextWordSuggestions(show)
    fun setAutoCorrectEnabled(enabled: Boolean) = prefs.setAutoCorrectEnabled(enabled)
    fun setSoundEnabled(enabled: Boolean) = prefs.setSoundEnabled(enabled)
    fun setVibrationEnabled(enabled: Boolean) = prefs.setVibrationEnabled(enabled)
    fun setKeyPreviewEnabled(enabled: Boolean) = prefs.setKeyPreviewEnabled(enabled)
    fun setKeyboardHeightPercent(percent: Int) = prefs.setKeyboardHeightPercent(percent)
    fun setKeySizePercent(percent: Int) = prefs.setKeySizePercent(percent)
    fun setClipboardEnabled(enabled: Boolean) = prefs.setClipboardEnabled(enabled)
    fun setGifProvider(provider: GifProviderType) = prefs.setGifProvider(provider)
    fun setGifApiKey(apiKey: String) = prefs.setGifApiKey(apiKey)

    fun toggleClipboardPin(item: ClipboardEntity) {
        viewModelScope.launch {
            db.clipboardDao().setPinned(item.id, !item.pinned)
        }
    }

    fun deleteClipboardItem(item: ClipboardEntity) {
        viewModelScope.launch {
            db.clipboardDao().deleteById(item.id)
        }
    }

    fun clearUnpinnedClipboard() {
        viewModelScope.launch {
            db.clipboardDao().clearUnpinned()
        }
    }

    fun clearAllClipboard() {
        viewModelScope.launch {
            db.clipboardDao().clearAll()
        }
    }

    fun clearLearnedDictionary() {
        viewModelScope.launch {
            db.wordUsageDao().clearAll()
        }
    }
}
