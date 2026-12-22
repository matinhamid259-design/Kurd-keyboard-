package com.example.ime

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.example.MainActivity
import com.example.R
import com.example.data.EmojiCategory
import com.example.data.FontTransformer
import com.example.data.GifItem
import com.example.data.GifRepository
import com.example.data.GifSearchResult
import com.example.data.KeyAction
import com.example.data.KeySpec
import com.example.data.KeyboardLanguage
import com.example.data.KeyboardLayouts
import com.example.data.KeyboardMode
import com.example.data.KeyboardPanel
import com.example.data.KeyboardPreferences
import com.example.data.KeyboardSettings
import com.example.data.StickerCatalog
import com.example.data.StickerCategory
import com.example.data.StickerItem
import com.example.data.SuggestionEngine
import com.example.data.local.ClipboardEntity
import com.example.data.local.KurdDatabase
import com.example.ui.VoiceInputActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Real Android InputMethodService for KURD Keyboard.
 *
 * Features:
 * - Complete Kurdish Sorani (کوردی سۆرانی), English, and Arabic (العربية) layouts.
 * - Strict Black & White themes only.
 * - Permanent horizontally scrollable Unicode Font Toolbar directly above the keys.
 * - Local word & next-word suggestions WITHOUT auto-correct (OFF by default).
 * - Emoji search + skin/gender variants, Text Emoticons, Offline Stickers, configurable GIFs,
 *   local Clipboard history (password-aware), and SpeechRecognizer Voice Typing.
 */
class KurdKeyboardService : InputMethodService() {

    private class KeyCell(
        var spec: KeySpec,
        val view: TextView,
        val baseDrawable: Drawable,
        val pressedDrawable: Drawable,
        val activeShiftDrawable: Drawable? = null
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var preferences: KeyboardPreferences
    private lateinit var database: KurdDatabase
    private lateinit var suggestionEngine: SuggestionEngine
    private val gifRepository = GifRepository()

    private var settings = KeyboardSettings()
    private var mode = KeyboardMode.ALPHA
    private var panel = KeyboardPanel.KEYS
    private var shifted = false
    private var isPasswordField = false
    private var activeEditorInfo: EditorInfo? = null

    // Panel state
    private var searchTarget = SearchTarget.NONE
    private var fontSearchQuery = ""
    private var emojiSearchQuery = ""
    private var stickerSearchQuery = ""
    private var gifSearchQuery = ""
    private var emojiCategory = EmojiCategory.SMILEYS
    private var stickerCategory = StickerCategory.ALL
    private var gifSearchState: GifSearchResult? = null
    private var gifLoading = false
    private var clipboardItems: List<ClipboardEntity> = emptyList()
    private var suggestions: List<String> = emptyList()

    // Voice state
    private var voiceLanguage = KeyboardLanguage.ENGLISH
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var voiceStatusText = "Tap to start speaking."

    // UI references
    private lateinit var rootContainer: LinearLayout
    private var keysContainer: LinearLayout? = null
    private var activeKeyRows: List<List<KeyCell>> = emptyList()
    private var activeRowViews: List<LinearLayout> = emptyList()
    private var activePalette: ImePalette = ImePalette.BLACK
    private var suggestionChipsRow: LinearLayout? = null
    private var suggestionJob: Job? = null

    // Reused key preview popup (avoids WindowManager churn on every tap)
    private var keyPreviewPopup: PopupWindow? = null
    private var keyPreviewText: TextView? = null
    private var keyPreviewBgColor: Int = 0
    private val anchorLocation = IntArray(2)

    // Cached feedback services for zero-latency soft taps
    private var audioManager: AudioManager? = null
    private var vibrator: Vibrator? = null
    private var softVibrationEffect: VibrationEffect? = null

    // Multi-touch pointer tracking for zero dropped taps & smooth roll-over typing
    private val activePointers = mutableMapOf<Int, KeyCell>()
    private val committedPointers = mutableSetOf<Int>()
    private var backspacePointerId: Int? = null

    // Repeat handler for Backspace
    private val repeatHandler = Handler(Looper.getMainLooper())
    private val backspaceRepeat = object : Runnable {
        override fun run() {
            performBackspace()
            repeatHandler.postDelayed(this, 52L)
        }
    }

    private var clipboardManager: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureClipboardIfAllowed()
    }

    override fun onCreate() {
        super.onCreate()
        preferences = KeyboardPreferences.getInstance(this)
        database = KurdDatabase.getInstance(this)
        suggestionEngine = SuggestionEngine(database.wordUsageDao())
        settings = preferences.settings.value
        voiceLanguage = settings.activeLanguage

        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        vibrator = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
        softVibrationEffect = createSoftVibrationEffect(vibrator)

        try {
            clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboardManager?.addPrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
            clipboardManager = null
        }

        serviceScope.launch {
            preferences.settings.collectLatest { updated ->
                val prevGifKey = settings.gifApiKey
                val prevGifProvider = settings.gifProvider
                settings = updated
                if (prevGifKey != updated.gifApiKey || prevGifProvider != updated.gifProvider) {
                    gifSearchState = null
                }
                if (::rootContainer.isInitialized) {
                    rebuildKeyboardUi()
                }
            }
        }

        serviceScope.launch {
            database.clipboardDao().observeAll().collectLatest { list ->
                clipboardItems = list
                if (panel == KeyboardPanel.CLIPBOARD && ::rootContainer.isInitialized) {
                    rebuildKeyboardUi()
                }
            }
        }

        serviceScope.launch {
            VoiceResultBus.results.collectLatest { dictated ->
                commitDictatedText(dictated)
            }
        }
    }

    override fun onDestroy() {
        stopListening()
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        repeatHandler.removeCallbacksAndMessages(null)
        dismissKeyPreview()
        keyPreviewPopup = null
        keyPreviewText = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onEvaluateInputViewShown(): Boolean {
        super.onEvaluateInputViewShown()
        // Always allow showing the soft keyboard even when a hardware/emulator keyboard is attached.
        return true
    }

    override fun onShowInputRequested(flags: Int, configChange: Boolean): Boolean {
        super.onShowInputRequested(flags, configChange)
        return true
    }

    override fun onEvaluateFullscreenMode(): Boolean {
        // Keep the target app visible instead of covering it with a fullscreen extract view.
        return false
    }

    override fun onCreateInputView(): View {
        rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            minimumHeight = dp(240)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        // Respect system gesture bar / 3-button nav bar insets cleanly without hiding content
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { view, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            view.setPadding(navBars.left, 0, navBars.right, navBars.bottom)
            insets
        }
        rebuildKeyboardUi()
        return rootContainer
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        activeEditorInfo = attribute
        isPasswordField = detectPasswordField(attribute)
        if (!restarting) {
            mode = KeyboardMode.ALPHA
            panel = KeyboardPanel.KEYS
            searchTarget = SearchTarget.NONE
            shifted = false
        }
        voiceLanguage = settings.activeLanguage
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        activeEditorInfo = info
        isPasswordField = detectPasswordField(info)
        mode = KeyboardMode.ALPHA
        panel = KeyboardPanel.KEYS
        searchTarget = SearchTarget.NONE
        shifted = false
        voiceLanguage = settings.activeLanguage
        updateInputViewShown()
        if (::rootContainer.isInitialized) {
            rebuildKeyboardUi()
            rootContainer.requestLayout()
            ViewCompat.requestApplyInsets(rootContainer)
        }
        refreshSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopListening()
        dismissKeyPreview()
        clearActivePointers()
        repeatHandler.removeCallbacksAndMessages(null)
        super.onFinishInputView(finishingInput)
    }

    private fun createSoftVibrationEffect(vib: Vibrator?): VibrationEffect? {
        if (vib == null || !vib.hasVibrator()) return null
        return try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    val amp = if (vib.hasAmplitudeControl()) 100 else VibrationEffect.DEFAULT_AMPLITUDE
                    VibrationEffect.createOneShot(10L, amp)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun clearActivePointers() {
        activePointers.values.forEach { cell ->
            restoreKeyDrawable(cell)
        }
        activePointers.clear()
        committedPointers.clear()
        backspacePointerId = null
        repeatHandler.removeCallbacks(backspaceRepeat)
    }

    private fun restoreKeyDrawable(cell: KeyCell) {
        cell.view.background = if (cell.spec.action is KeyAction.Shift && shifted && cell.activeShiftDrawable != null) {
            cell.activeShiftDrawable
        } else {
            cell.baseDrawable
        }
        if (cell.spec.action is KeyAction.Shift) {
            cell.view.setTextColor(if (shifted) activePalette.pillActiveText else activePalette.textPrimary)
        }
    }

    private fun detectPasswordField(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputType = info.inputType
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val cls = inputType and InputType.TYPE_MASK_CLASS
        return (cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            )) || (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    private fun roundedBg(fill: Int, stroke: Int? = null, radiusDp: Float = 7f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                radiusDp,
                resources.displayMetrics
            )
            if (stroke != null) {
                setStroke(dp(1), stroke)
            }
        }
    }

    private fun rebuildKeyboardUi() {
        clearActivePointers()
        dismissKeyPreview()
        val palette = ImePalette.forTheme(settings.theme)
        activePalette = palette
        rootContainer.setBackgroundColor(palette.background)
        rootContainer.removeAllViews()
        suggestionChipsRow = null
        keysContainer = null
        activeKeyRows = emptyList()
        activeRowViews = emptyList()

        // 1. Suggestion strip (never auto-corrects; off if user disables or inside password field)
        if (settings.showSuggestions && !isPasswordField && panel == KeyboardPanel.KEYS && searchTarget == SearchTarget.NONE) {
            rootContainer.addView(buildSuggestionBar(palette))
        }

        // 2. Quick Feature Toolbar (Emoji, Emoticon, GIF, Sticker, Clipboard, Voice, Settings)
        rootContainer.addView(buildFeatureToolbar(palette))

        // 3. Font Toolbar permanently positioned directly above the keys
        if (settings.showFontToolbar && (panel == KeyboardPanel.KEYS || searchTarget == SearchTarget.FONT)) {
            rootContainer.addView(buildFontToolbar(palette))
        }

        // 4. Active Panel content
        when (panel) {
            KeyboardPanel.EMOJI -> {
                rootContainer.addView(
                    KeyboardMediaPanels.buildEmojiPanel(
                        context = this,
                        palette = palette,
                        selectedCategory = emojiCategory,
                        query = emojiSearchQuery,
                        searchActive = searchTarget == SearchTarget.EMOJI,
                        recent = preferences.getRecentEmojis(),
                        favorites = preferences.getFavoriteEmojis(),
                        onSelectCategory = { cat ->
                            emojiCategory = cat
                            emojiSearchQuery = ""
                            searchTarget = SearchTarget.NONE
                            rebuildKeyboardUi()
                        },
                        onTapSearch = {
                            searchTarget = SearchTarget.EMOJI
                            rebuildKeyboardUi()
                        },
                        onClearSearch = {
                            emojiSearchQuery = ""
                            rebuildKeyboardUi()
                        },
                        onCommitEmoji = { emoji ->
                            currentInputConnection?.commitText(emoji, 1)
                            preferences.recordRecentEmoji(emoji)
                            feedback()
                        },
                        onToggleFavorite = { emoji ->
                            val added = preferences.toggleFavoriteEmoji(emoji)
                            Toast.makeText(
                                this,
                                if (added) "Saved to favorite emojis" else "Removed from favorites",
                                Toast.LENGTH_SHORT
                            ).show()
                            rebuildKeyboardUi()
                        },
                        onBack = {
                            panel = KeyboardPanel.KEYS
                            searchTarget = SearchTarget.NONE
                            rebuildKeyboardUi()
                        }
                    )
                )
            }

            KeyboardPanel.EMOTICON -> {
                rootContainer.addView(
                    KeyboardMediaPanels.buildEmoticonPanel(
                        context = this,
                        palette = palette,
                        onCommit = { face ->
                            currentInputConnection?.commitText(face, 1)
                            feedback()
                        },
                        onBack = {
                            panel = KeyboardPanel.KEYS
                            rebuildKeyboardUi()
                        }
                    )
                )
            }

            KeyboardPanel.STICKER -> {
                rootContainer.addView(
                    KeyboardMediaPanels.buildStickerPanel(
                        context = this,
                        palette = palette,
                        selectedCategory = stickerCategory,
                        query = stickerSearchQuery,
                        searchActive = searchTarget == SearchTarget.STICKER,
                        recent = preferences.getRecentStickers(),
                        favorites = preferences.getFavoriteStickers(),
                        onSelectCategory = { cat ->
                            stickerCategory = cat
                            stickerSearchQuery = ""
                            searchTarget = SearchTarget.NONE
                            rebuildKeyboardUi()
                        },
                        onTapSearch = {
                            searchTarget = SearchTarget.STICKER
                            rebuildKeyboardUi()
                        },
                        onClearSearch = {
                            stickerSearchQuery = ""
                            rebuildKeyboardUi()
                        },
                        onSelectSticker = { sticker ->
                            handleStickerSelected(sticker)
                        },
                        onToggleFavorite = { id ->
                            val added = preferences.toggleFavoriteSticker(id)
                            Toast.makeText(
                                this,
                                if (added) "Pinned to favorite stickers" else "Removed from favorites",
                                Toast.LENGTH_SHORT
                            ).show()
                            rebuildKeyboardUi()
                        },
                        onBack = {
                            panel = KeyboardPanel.KEYS
                            searchTarget = SearchTarget.NONE
                            rebuildKeyboardUi()
                        }
                    )
                )
            }

            KeyboardPanel.GIF -> {
                if (gifSearchState == null && !gifLoading) {
                    if (!settings.isGifConfigured) {
                        gifSearchState = GifSearchResult.NotConfigured
                    } else {
                        triggerGifSearch(gifSearchQuery)
                    }
                }
                rootContainer.addView(
                    KeyboardMediaPanels.buildGifPanel(
                        context = this,
                        palette = palette,
                        scope = serviceScope,
                        query = gifSearchQuery,
                        searchActive = searchTarget == SearchTarget.GIF,
                        state = gifSearchState,
                        isLoading = gifLoading,
                        onTapSearch = {
                            searchTarget = SearchTarget.GIF
                            rebuildKeyboardUi()
                        },
                        onClearSearch = {
                            gifSearchQuery = ""
                            if (settings.isGifConfigured) triggerGifSearch("") else rebuildKeyboardUi()
                        },
                        onSubmitSearch = {
                            searchTarget = SearchTarget.NONE
                            triggerGifSearch(gifSearchQuery)
                        },
                        onSelectGif = { gif -> handleGifSelected(gif) },
                        onOpenSettings = { openAppSettings("gif") },
                        onBack = {
                            panel = KeyboardPanel.KEYS
                            searchTarget = SearchTarget.NONE
                            rebuildKeyboardUi()
                        }
                    )
                )
            }

            KeyboardPanel.CLIPBOARD -> {
                rootContainer.addView(
                    KeyboardMediaPanels.buildClipboardPanel(
                        context = this,
                        palette = palette,
                        items = clipboardItems,
                        clipboardEnabled = settings.clipboardEnabled,
                        onInsert = { text ->
                            currentInputConnection?.commitText(text, 1)
                            feedback()
                        },
                        onTogglePin = { item ->
                            serviceScope.launch {
                                database.clipboardDao().setPinned(item.id, !item.pinned)
                            }
                        },
                        onDelete = { item ->
                            serviceScope.launch {
                                database.clipboardDao().deleteById(item.id)
                            }
                        },
                        onClearUnpinned = {
                            serviceScope.launch {
                                database.clipboardDao().clearUnpinned()
                            }
                        },
                        onBack = {
                            panel = KeyboardPanel.KEYS
                            rebuildKeyboardUi()
                        }
                    )
                )
            }

            KeyboardPanel.VOICE -> {
                val hasPerm = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                rootContainer.addView(
                    KeyboardMediaPanels.buildVoicePanel(
                        context = this,
                        palette = palette,
                        selectedLanguage = voiceLanguage,
                        hasMicPermission = hasPerm,
                        isListening = isListening,
                        statusText = voiceStatusText,
                        onSelectLanguage = { lang ->
                            stopListening()
                            voiceLanguage = lang
                            voiceStatusText = "Selected ${lang.nativeName}. Tap to speak."
                            rebuildKeyboardUi()
                        },
                        onToggleListening = {
                            if (!hasPerm) {
                                launchVoicePermissionActivity()
                            } else if (isListening) {
                                stopListening()
                            } else {
                                startListening()
                            }
                        },
                        onBack = {
                            stopListening()
                            panel = KeyboardPanel.KEYS
                            rebuildKeyboardUi()
                        }
                    )
                )
            }

            KeyboardPanel.KEYS -> Unit
        }

        // 5. Render keys when on KEYS panel OR when typing into an inline search bar
        if (panel == KeyboardPanel.KEYS || searchTarget != SearchTarget.NONE) {
            val keyboardLang = if (searchTarget != SearchTarget.NONE) {
                if (searchTarget == SearchTarget.FONT || searchTarget == SearchTarget.GIF) KeyboardLanguage.ENGLISH
                else settings.activeLanguage
            } else {
                settings.activeLanguage
            }
            val rows = KeyboardLayouts.buildRows(
                language = keyboardLang,
                mode = mode,
                shifted = shifted,
                selectedFontId = if (searchTarget != SearchTarget.NONE) "normal" else settings.selectedFontId
            )
            rootContainer.addView(buildKeysContainer(rows, palette, compact = searchTarget != SearchTarget.NONE && panel != KeyboardPanel.KEYS))
        }
    }

    private fun buildSuggestionBar(palette: ImePalette): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(palette.barBackground)
            setPadding(dp(6), dp(3), dp(6), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(34)
            )
        }

        // Language indicator pill
        bar.addView(TextView(this).apply {
            text = settings.activeLanguage.shortCode
            setTextColor(palette.pillActiveText)
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = roundedBg(palette.pillActiveBg, null, 6f)
            setPadding(dp(7), dp(3), dp(7), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(6) }
            setOnClickListener {
                preferences.nextLanguage()
                mode = KeyboardMode.ALPHA
                shifted = false
                refreshSuggestions()
            }
        })

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        suggestionChipsRow = row
        populateSuggestionChips(row, palette)

        scroll.addView(row)
        bar.addView(scroll)
        return bar
    }

    private fun populateSuggestionChips(row: LinearLayout, palette: ImePalette) {
        row.removeAllViews()
        val list = if (suggestions.isEmpty()) listOf("Auto-correct OFF") else suggestions
        list.forEachIndexed { idx, word ->
            val isHint = suggestions.isEmpty()
            row.addView(TextView(this).apply {
                text = word
                setTextColor(if (isHint) palette.textSecondary else palette.textPrimary)
                textSize = if (isHint) 11.5f else 13.5f
                typeface = if (idx == 0 && !isHint) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(3), dp(12), dp(3))
                if (!isHint) {
                    setOnClickListener {
                        acceptSuggestion(word)
                    }
                }
            })
            if (idx < list.lastIndex && !isHint) {
                row.addView(View(this).apply {
                    setBackgroundColor(palette.border)
                    layoutParams = LinearLayout.LayoutParams(dp(1), dp(16))
                })
            }
        }
    }

    private fun buildFeatureToolbar(palette: ImePalette): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(palette.barBackground)
            setPadding(dp(4), dp(2), dp(4), dp(2))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(38)
            )
        }

        data class ToolBtn(val label: String, val desc: String, val active: Boolean, val onClick: () -> Unit)

        val buttons = listOf(
            ToolBtn("😊", getString(R.string.cd_emoji), panel == KeyboardPanel.EMOJI) {
                togglePanel(KeyboardPanel.EMOJI)
            },
            ToolBtn(":-)", getString(R.string.cd_emoticon), panel == KeyboardPanel.EMOTICON) {
                togglePanel(KeyboardPanel.EMOTICON)
            },
            ToolBtn("GIF", getString(R.string.cd_gif), panel == KeyboardPanel.GIF) {
                togglePanel(KeyboardPanel.GIF)
            },
            ToolBtn("STK", getString(R.string.cd_sticker), panel == KeyboardPanel.STICKER) {
                togglePanel(KeyboardPanel.STICKER)
            },
            ToolBtn("📋", getString(R.string.cd_clipboard), panel == KeyboardPanel.CLIPBOARD) {
                togglePanel(KeyboardPanel.CLIPBOARD)
            },
            ToolBtn("🎤", getString(R.string.cd_mic), panel == KeyboardPanel.VOICE) {
                togglePanel(KeyboardPanel.VOICE)
            },
            ToolBtn("⚙", getString(R.string.cd_settings), false) {
                openAppSettings("settings")
            }
        )

        buttons.forEach { btn ->
            bar.addView(TextView(this).apply {
                text = btn.label
                contentDescription = btn.desc
                textSize = if (btn.label.length > 2) 11.5f else 15f
                typeface = if (btn.active || btn.label == "GIF" || btn.label == "STK") Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (btn.active) palette.pillActiveText else palette.textPrimary)
                gravity = Gravity.CENTER
                background = roundedBg(
                    if (btn.active) palette.pillActiveBg else palette.specialKeyBackground,
                    if (btn.active) null else palette.border,
                    7f
                )
                layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                setOnClickListener {
                    feedback()
                    btn.onClick()
                }
            })
        }

        return bar
    }

    private fun buildFontToolbar(palette: ImePalette): View {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.barBackground)
        }

        // Inline font search bar when active
        if (searchTarget == SearchTarget.FONT) {
            wrapper.addView(
                LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(palette.keyBackground, palette.textPrimary, 7f)
                    setPadding(dp(10), dp(4), dp(6), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(32)
                    ).apply { setMargins(dp(6), dp(2), dp(6), dp(2)) }
                    addView(TextView(this@KurdKeyboardService).apply {
                        text = if (fontSearchQuery.isEmpty()) "🔍 Type to filter fonts…|" else "🔍 $fontSearchQuery|"
                        setTextColor(if (fontSearchQuery.isEmpty()) palette.textSecondary else palette.textPrimary)
                        textSize = 12f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(TextView(this@KurdKeyboardService).apply {
                        text = "Done"
                        setTextColor(palette.pillActiveText)
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        background = roundedBg(palette.pillActiveBg, null, 5f)
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        setOnClickListener {
                            searchTarget = SearchTarget.NONE
                            rebuildKeyboardUi()
                        }
                    })
                }
            )
        }

        val rowWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(3))
        }

        // Font search toggle button
        rowWrapper.addView(TextView(this).apply {
            text = "🔍"
            contentDescription = getString(R.string.cd_search_fonts)
            textSize = 13f
            gravity = Gravity.CENTER
            background = roundedBg(
                if (searchTarget == SearchTarget.FONT) palette.pillActiveBg else palette.specialKeyBackground,
                palette.border,
                7f
            )
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                rightMargin = dp(4)
            }
            setOnClickListener {
                searchTarget = if (searchTarget == SearchTarget.FONT) SearchTarget.NONE else SearchTarget.FONT
                rebuildKeyboardUi()
            }
        })

        // Scrollable font styles displaying "Aa" previews
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val styles = FontTransformer.search(fontSearchQuery)
        styles.forEach { style ->
            val selected = style.id == settings.selectedFontId
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = roundedBg(
                    if (selected) palette.pillActiveBg else palette.pillInactiveBg,
                    if (selected) null else palette.border,
                    7f
                )
                setPadding(dp(10), dp(3), dp(10), dp(3))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(34)
                ).apply { rightMargin = dp(4) }
                setOnClickListener {
                    preferences.setSelectedFontId(style.id)
                    feedback()
                    if (searchTarget == SearchTarget.FONT) {
                        searchTarget = SearchTarget.NONE
                    }
                    if (settings.activeLanguage.isRtl && style.id != "normal") {
                        Toast.makeText(
                            this@KurdKeyboardService,
                            "${settings.activeLanguage.nativeName} keeps original spelling; Latin/digits use ${style.name}.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            chip.addView(TextView(this).apply {
                text = style.previewAa
                setTextColor(if (selected) palette.pillActiveText else palette.pillInactiveText)
                textSize = 13f
                maxLines = 1
                gravity = Gravity.CENTER
            })
            chip.addView(TextView(this).apply {
                text = style.name
                setTextColor(if (selected) palette.pillActiveText else palette.textSecondary)
                textSize = 8f
                maxLines = 1
                gravity = Gravity.CENTER
            })
            chipRow.addView(chip)
        }
        scroll.addView(chipRow)
        rowWrapper.addView(scroll)
        wrapper.addView(rowWrapper)

        // Subtle honest RTL note when a styled Unicode font is selected while typing Sorani or Arabic
        if (settings.activeLanguage.isRtl && settings.selectedFontId != "normal") {
            wrapper.addView(TextView(this).apply {
                text = "${settings.activeLanguage.nativeName} script preserved — Unicode styles apply to Latin & supported digits."
                setTextColor(palette.textSecondary)
                textSize = 9.5f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(8), 0, dp(8), dp(2))
            })
        }

        return wrapper
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildKeysContainer(
        rows: List<List<KeySpec>>,
        palette: ImePalette,
        compact: Boolean
    ): LinearLayout {
        val heightFactor = settings.keyboardHeightPercent / 100f
        val baseRowHeight = if (compact) 38 else 48
        val rowHeightDp = (baseRowHeight * heightFactor).toInt().coerceIn(34, 66)
        val textScale = settings.keySizePercent / 100f
        val hInset = dp(2)
        val vInset = dp(2)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
            setPadding(dp(2), dp(2), dp(2), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val builtRows = ArrayList<List<KeyCell>>(rows.size)
        val builtRowViews = ArrayList<LinearLayout>(rows.size)

        rows.forEach { rowSpecs ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(rowHeightDp)
                )
            }
            val rowCells = ArrayList<KeyCell>(rowSpecs.size)
            rowSpecs.forEach { spec ->
                val cell = buildKeyView(spec, palette, textScale, hInset, vInset)
                rowCells.add(cell)
                rowLayout.addView(cell.view)
            }
            builtRows.add(rowCells)
            builtRowViews.add(rowLayout)
            container.addView(rowLayout)
        }

        activeKeyRows = builtRows
        activeRowViews = builtRowViews
        keysContainer = container

        // Single multi-touch listener on the full container eliminates dead gaps between keys
        // and supports fast two-thumb roll-over typing with zero dropped taps.
        container.setOnTouchListener { _, event ->
            handleKeysContainerTouch(event, palette)
        }
        return container
    }

    private fun buildKeyView(
        spec: KeySpec,
        palette: ImePalette,
        textScale: Float,
        hInset: Int,
        vInset: Int
    ): KeyCell {
        val label = if (spec.action is KeyAction.Enter) enterActionLabel() else spec.label
        val baseBg = if (spec.isSpecial) palette.specialKeyBackground else palette.keyBackground
        val pressedBg = if (spec.isSpecial) palette.specialKeyPressed else palette.keyPressed

        // InsetDrawable gives crisp visual separation while keeping 100% of pixels clickable!
        val baseDrawable = InsetDrawable(roundedBg(baseBg, palette.border, 7f), hInset, vInset, hInset, vInset)
        val pressedDrawable = InsetDrawable(roundedBg(pressedBg, palette.textSecondary, 7f), hInset, vInset, hInset, vInset)
        val activeShiftDrawable = if (spec.action is KeyAction.Shift) {
            InsetDrawable(roundedBg(palette.pillActiveBg, palette.pillActiveBg, 7f), hInset, vInset, hInset, vInset)
        } else {
            null
        }

        val keyView = TextView(this).apply {
            text = label
            contentDescription = keyContentDescription(spec.action, label)
            setTextColor(if (spec.action is KeyAction.Shift && shifted) palette.pillActiveText else palette.textPrimary)
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
            isClickable = false
            isFocusable = false
            background = if (spec.action is KeyAction.Shift && shifted && activeShiftDrawable != null) {
                activeShiftDrawable
            } else {
                baseDrawable
            }
            typeface = if (spec.isSpecial && spec.action !is KeyAction.Text) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val rawSize = when {
                spec.action is KeyAction.Space -> 12f
                label.length > 2 -> 11.5f
                spec.isSpecial -> 16f
                else -> 19f
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, (rawSize * textScale).coerceIn(10f, 26f))
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                spec.weight
            )
        }

        return KeyCell(spec, keyView, baseDrawable, pressedDrawable, activeShiftDrawable)
    }

    private fun keyContentDescription(action: KeyAction, label: String): String = when (action) {
        is KeyAction.Shift -> getString(R.string.cd_shift)
        is KeyAction.Backspace -> getString(R.string.cd_backspace)
        is KeyAction.Enter -> getString(R.string.cd_enter)
        is KeyAction.Space -> getString(R.string.cd_space)
        is KeyAction.SwitchLanguage -> getString(R.string.cd_language_switch)
        else -> label
    }

    private fun findKeyAt(x: Float, y: Float): KeyCell? {
        val rowViews = activeRowViews
        val keyRows = activeKeyRows
        if (rowViews.isEmpty() || keyRows.isEmpty()) return null

        // Nearest row vertically (clamped so top/bottom padding never drops a tap)
        var targetRowIdx = 0
        var foundRow = false
        for (i in rowViews.indices) {
            val rv = rowViews[i]
            if (y >= rv.top && y <= rv.bottom) {
                targetRowIdx = i
                foundRow = true
                break
            }
        }
        if (!foundRow) {
            targetRowIdx = if (y < rowViews.first().top) 0 else rowViews.lastIndex
        }

        val cells = keyRows.getOrNull(targetRowIdx) ?: return null
        if (cells.isEmpty()) return null
        val rowLeft = rowViews[targetRowIdx].left.toFloat()
        val localX = x - rowLeft

        // Exact or nearest horizontal key inside row (zero dead gaps!)
        for (cell in cells) {
            if (localX >= cell.view.left && localX <= cell.view.right) {
                return cell
            }
        }
        return if (localX < cells.first().view.left) cells.first() else cells.last()
    }

    private fun handleKeysContainerTouch(event: MotionEvent, palette: ImePalette): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val actionIndex = event.actionIndex
                val pointerId = event.getPointerId(actionIndex)

                // Fast roll-over typing: when a second thumb taps before the first lifts,
                // commit the earlier held key immediately in exact tap order.
                if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN && activePointers.isNotEmpty()) {
                    val toRollOver = activePointers.entries.toList()
                    for ((prevId, prevCell) in toRollOver) {
                        if (prevId != pointerId && prevId !in committedPointers && prevCell.spec.action !is KeyAction.Backspace) {
                            committedPointers.add(prevId)
                            restoreKeyDrawable(prevCell)
                            handleKeyAction(prevCell.spec.action)
                        }
                    }
                }

                val cell = findKeyAt(event.getX(actionIndex), event.getY(actionIndex)) ?: return true
                activePointers[pointerId] = cell
                committedPointers.remove(pointerId)
                cell.view.background = cell.pressedDrawable
                if (cell.spec.action is KeyAction.Shift) {
                    cell.view.setTextColor(palette.textPrimary)
                }
                feedback(cell.view)

                val label = if (cell.spec.action is KeyAction.Enter) enterActionLabel() else cell.spec.label
                if (cell.spec.action is KeyAction.Text && settings.keyPreviewEnabled) {
                    showKeyPreview(cell.view, label, palette)
                }
                if (cell.spec.action is KeyAction.Backspace) {
                    backspacePointerId = pointerId
                    performBackspace()
                    repeatHandler.removeCallbacks(backspaceRepeat)
                    repeatHandler.postDelayed(backspaceRepeat, 320L)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                var latestMovedCell: KeyCell? = null
                for (i in 0 until event.pointerCount) {
                    val pointerId = event.getPointerId(i)
                    val prevCell = activePointers[pointerId] ?: continue
                    if (pointerId in committedPointers) continue
                    val nextCell = findKeyAt(event.getX(i), event.getY(i)) ?: continue
                    if (nextCell !== prevCell) {
                        restoreKeyDrawable(prevCell)
                        // Don't accidentally slide into/out of backspace repeat mid-drag
                        if (prevCell.spec.action is KeyAction.Backspace && pointerId == backspacePointerId) {
                            repeatHandler.removeCallbacks(backspaceRepeat)
                            backspacePointerId = null
                        }
                        activePointers[pointerId] = nextCell
                        nextCell.view.background = nextCell.pressedDrawable
                        if (nextCell.spec.action is KeyAction.Shift) {
                            nextCell.view.setTextColor(palette.textPrimary)
                        }
                        if (nextCell.spec.action is KeyAction.Text && settings.keyPreviewEnabled) {
                            latestMovedCell = nextCell
                        } else if (nextCell.spec.action !is KeyAction.Text) {
                            dismissKeyPreview()
                        }
                    }
                }
                if (latestMovedCell != null) {
                    showKeyPreview(latestMovedCell.view, latestMovedCell.spec.label, palette)
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val actionIndex = event.actionIndex
                val pointerId = event.getPointerId(actionIndex)
                val cell = activePointers.remove(pointerId)
                val alreadyCommitted = committedPointers.remove(pointerId)

                if (cell != null) {
                    restoreKeyDrawable(cell)
                }
                if (pointerId == backspacePointerId) {
                    repeatHandler.removeCallbacks(backspaceRepeat)
                    backspacePointerId = null
                }
                if (activePointers.isEmpty()) {
                    dismissKeyPreview()
                }
                if (cell != null && !alreadyCommitted && cell.spec.action !is KeyAction.Backspace) {
                    handleKeyAction(cell.spec.action)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                clearActivePointers()
                dismissKeyPreview()
                return true
            }
        }
        return false
    }

    private fun updateShiftInPlace() {
        val keyboardLang = if (searchTarget != SearchTarget.NONE) {
            if (searchTarget == SearchTarget.FONT || searchTarget == SearchTarget.GIF) KeyboardLanguage.ENGLISH
            else settings.activeLanguage
        } else {
            settings.activeLanguage
        }
        val rows = KeyboardLayouts.buildRows(
            language = keyboardLang,
            mode = mode,
            shifted = shifted,
            selectedFontId = if (searchTarget != SearchTarget.NONE) "normal" else settings.selectedFontId
        )
        if (rows.size != activeKeyRows.size || rows.indices.any { rows[it].size != activeKeyRows[it].size }) {
            rebuildKeyboardUi()
            return
        }
        for (r in rows.indices) {
            val specs = rows[r]
            val cells = activeKeyRows[r]
            for (c in specs.indices) {
                val spec = specs[c]
                val cell = cells[c]
                cell.spec = spec
                val label = if (spec.action is KeyAction.Enter) enterActionLabel() else spec.label
                if (cell.view.text.toString() != label) {
                    cell.view.text = label
                }
                cell.view.contentDescription = keyContentDescription(spec.action, label)
                if (spec.action is KeyAction.Shift) {
                    restoreKeyDrawable(cell)
                }
            }
        }
    }

    private fun enterActionLabel(): String {
        val action = activeEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        return when (action) {
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }
    }

    private fun handleKeyAction(action: KeyAction) {
        when (action) {
            is KeyAction.Text -> {
                if (searchTarget != SearchTarget.NONE) {
                    appendSearchQuery(action.value)
                    return
                }
                val styled = if (settings.selectedFontId == "normal" || settings.activeLanguage.isRtl) {
                    action.value
                } else {
                    FontTransformer.transform(action.value, settings.selectedFontId)
                }
                currentInputConnection?.commitText(styled, 1)
                if (shifted && settings.activeLanguage == KeyboardLanguage.ENGLISH) {
                    shifted = false
                    updateShiftInPlace()
                }
                refreshSuggestions()
            }
            KeyAction.Shift -> {
                shifted = !shifted
                updateShiftInPlace()
            }
            KeyAction.Backspace -> performBackspace()
            KeyAction.Space -> {
                if (searchTarget != SearchTarget.NONE) {
                    appendSearchQuery(" ")
                    return
                }
                // Learn completed word locally (only if NOT password field)
                if (!isPasswordField) {
                    val word = extractCurrentWord()
                    if (word.isNotBlank()) {
                        serviceScope.launch {
                            suggestionEngine.recordCommittedWord(settings.activeLanguage, word)
                        }
                    }
                }
                currentInputConnection?.commitText(" ", 1)
                refreshSuggestions()
            }
            KeyAction.Enter -> {
                when (searchTarget) {
                    SearchTarget.GIF -> {
                        searchTarget = SearchTarget.NONE
                        triggerGifSearch(gifSearchQuery)
                        return
                    }
                    SearchTarget.FONT, SearchTarget.EMOJI, SearchTarget.STICKER -> {
                        searchTarget = SearchTarget.NONE
                        rebuildKeyboardUi()
                        return
                    }
                    SearchTarget.NONE -> Unit
                }
                val ic = currentInputConnection ?: return
                val actionId = activeEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
                val handled = if (actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic.performEditorAction(actionId)
                } else false
                if (!handled) {
                    ic.commitText("\n", 1)
                }
                refreshSuggestions()
            }
            KeyAction.SwitchLanguage -> {
                preferences.nextLanguage()
                mode = KeyboardMode.ALPHA
                shifted = false
                refreshSuggestions()
            }
            is KeyAction.SwitchMode -> {
                mode = action.mode
                shifted = false
                rebuildKeyboardUi()
            }
            is KeyAction.OpenPanel -> togglePanel(action.panel)
            KeyAction.OpenSettings -> openAppSettings("settings")
        }
    }

    private fun performBackspace() {
        if (searchTarget != SearchTarget.NONE) {
            when (searchTarget) {
                SearchTarget.FONT -> if (fontSearchQuery.isNotEmpty()) fontSearchQuery = fontSearchQuery.dropLast(1)
                SearchTarget.EMOJI -> if (emojiSearchQuery.isNotEmpty()) emojiSearchQuery = emojiSearchQuery.dropLast(1)
                SearchTarget.STICKER -> if (stickerSearchQuery.isNotEmpty()) stickerSearchQuery = stickerSearchQuery.dropLast(1)
                SearchTarget.GIF -> if (gifSearchQuery.isNotEmpty()) gifSearchQuery = gifSearchQuery.dropLast(1)
                SearchTarget.NONE -> Unit
            }
            rebuildKeyboardUi()
            return
        }
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
            if (before.isNotEmpty()) {
                val lastCodePoint = Character.codePointBefore(before, before.length)
                val count = Character.charCount(lastCodePoint)
                // Also handle combining underline/strike marks cleanly
                val deleteLen = if (before.length >= 2 && (before.last() == '\u0332' || before.last() == '\u0336')) 2 else count
                ic.deleteSurroundingText(deleteLen, 0)
            }
        }
        refreshSuggestions()
    }

    private fun appendSearchQuery(text: String) {
        when (searchTarget) {
            SearchTarget.FONT -> fontSearchQuery += text
            SearchTarget.EMOJI -> emojiSearchQuery += text
            SearchTarget.STICKER -> stickerSearchQuery += text
            SearchTarget.GIF -> gifSearchQuery += text
            SearchTarget.NONE -> return
        }
        rebuildKeyboardUi()
    }

    private fun togglePanel(target: KeyboardPanel) {
        if (panel == KeyboardPanel.VOICE && target != KeyboardPanel.VOICE) {
            stopListening()
        }
        panel = if (panel == target) KeyboardPanel.KEYS else target
        searchTarget = SearchTarget.NONE
        rebuildKeyboardUi()
    }

    private fun extractCurrentWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString() ?: return ""
        val idx = before.indexOfLast { it.isWhitespace() || it in ".,!?،؛؟()[]{}:" }
        return if (idx == -1) before else before.substring(idx + 1)
    }

    private fun extractPreviousWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString()?.trimEnd() ?: return ""
        val parts = before.split(Regex("\\s+")).filter { it.isNotBlank() }
        return parts.lastOrNull().orEmpty()
    }

    private fun refreshSuggestions() {
        if (!settings.showSuggestions || isPasswordField) {
            suggestions = emptyList()
            suggestionChipsRow?.let { populateSuggestionChips(it, activePalette) }
            return
        }
        suggestionJob?.cancel()
        val lang = settings.activeLanguage
        val includeNext = settings.showNextWordSuggestions
        suggestionJob = serviceScope.launch {
            delay(18L)
            val current = extractCurrentWord()
            val previous = if (current.isEmpty()) extractPreviousWord() else ""
            val result = withContext(Dispatchers.Default) {
                suggestionEngine.getSuggestions(
                    language = lang,
                    currentWord = current,
                    previousWord = previous,
                    includeNextWord = includeNext
                )
            }
            suggestions = result
            // Update only the suggestion chips — never tear down the active keyboard keys mid-touch!
            val row = suggestionChipsRow
            if (panel == KeyboardPanel.KEYS && row != null) {
                populateSuggestionChips(row, activePalette)
            }
        }
    }

    private fun acceptSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val current = extractCurrentWord()
        if (current.isNotEmpty()) {
            ic.deleteSurroundingText(current.length, 0)
        }
        val styled = if (settings.selectedFontId == "normal" || settings.activeLanguage.isRtl) {
            word
        } else {
            FontTransformer.transform(word, settings.selectedFontId)
        }
        ic.commitText("$styled ", 1)
        if (!isPasswordField) {
            serviceScope.launch {
                suggestionEngine.recordCommittedWord(settings.activeLanguage, word)
            }
        }
        feedback()
        refreshSuggestions()
    }

    private fun showKeyPreview(anchor: View, label: String, palette: ImePalette) {
        val textView = keyPreviewText ?: TextView(this).apply {
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(46)
            minHeight = dp(48)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }.also { keyPreviewText = it }

        val popup = keyPreviewPopup ?: PopupWindow(
            textView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            isTouchable = false
            isFocusable = false
            animationStyle = 0
            elevation = 4f
        }.also { keyPreviewPopup = it }

        textView.text = label
        if (keyPreviewBgColor != palette.popupBg) {
            keyPreviewBgColor = palette.popupBg
            textView.setTextColor(palette.popupText)
            textView.background = roundedBg(palette.popupBg, palette.border, 8f)
        }

        try {
            anchor.getLocationInWindow(anchorLocation)
            textView.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val popupW = textView.measuredWidth.coerceAtLeast(dp(46))
            val popupH = textView.measuredHeight.coerceAtLeast(dp(48))
            val x = (anchorLocation[0] + (anchor.width - popupW) / 2).coerceAtLeast(0)
            val y = (anchorLocation[1] - popupH - dp(6)).coerceAtLeast(0)
            if (popup.isShowing) {
                popup.update(x, y, popupW, popupH)
            } else {
                popup.width = popupW
                popup.height = popupH
                popup.showAtLocation(rootContainer, Gravity.TOP or Gravity.START, x, y)
            }
        } catch (_: Exception) {
            // Safely ignore transient window detachment
        }
    }

    private fun dismissKeyPreview() {
        try {
            if (keyPreviewPopup?.isShowing == true) {
                keyPreviewPopup?.dismiss()
            }
        } catch (_: Exception) {
        }
    }

    private fun feedback(view: View? = null) {
        if (settings.soundEnabled) {
            audioManager?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
        }
        if (settings.vibrationEnabled) {
            try {
                val vib = vibrator
                val effect = softVibrationEffect
                if (vib != null && effect != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(effect)
                } else if (view != null) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } else if (vib != null) {
                    @Suppress("DEPRECATION")
                    vib.vibrate(10L)
                }
            } catch (_: Exception) {
                // Ignore if device lacks vibrator permission/hardware
            }
        }
    }

    private fun captureClipboardIfAllowed() {
        if (!settings.clipboardEnabled || isPasswordField) return
        val cm = clipboardManager ?: return
        val clip = cm.primaryClip ?: return
        if (clip.itemCount == 0) return
        val desc = clip.description
        // Skip sensitive clips flagged by Android 13+ (ClipDescription.EXTRA_IS_SENSITIVE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sensitive = desc?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) ?: false
            if (sensitive) return
        }
        val text = clip.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
        if (text.isEmpty() || text.length > 1000) return
        serviceScope.launch {
            val existing = database.clipboardDao().findByContent(text)
            database.clipboardDao().upsert(
                ClipboardEntity(
                    id = existing?.id ?: 0,
                    content = text,
                    pinned = existing?.pinned ?: false,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    private fun handleStickerSelected(item: StickerItem) {
        preferences.recordRecentSticker(item.id)
        serviceScope.launch {
            val uri = withContext(Dispatchers.IO) { StickerCatalog.getShareableUri(this@KurdKeyboardService, item) }
            if (uri == null) {
                Toast.makeText(this@KurdKeyboardService, "Could not prepare sticker.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val inserted = commitImageContent(uri, "image/png", item.label)
            if (!inserted) {
                shareMediaFallback(uri, "image/png", item.label)
            }
        }
    }

    private fun triggerGifSearch(query: String) {
        if (!settings.isGifConfigured) {
            gifSearchState = GifSearchResult.NotConfigured
            gifLoading = false
            rebuildKeyboardUi()
            return
        }
        gifLoading = true
        rebuildKeyboardUi()
        serviceScope.launch {
            val res = gifRepository.searchGifs(query, settings.gifProvider, settings.gifApiKey)
            gifSearchState = res
            gifLoading = false
            if (panel == KeyboardPanel.GIF) {
                rebuildKeyboardUi()
            }
        }
    }

    private fun handleGifSelected(gif: GifItem) {
        Toast.makeText(this, "Preparing GIF…", Toast.LENGTH_SHORT).show()
        serviceScope.launch {
            val uri = gifRepository.downloadGifToCache(this@KurdKeyboardService, gif)
            if (uri == null) {
                Toast.makeText(this@KurdKeyboardService, "Failed to download GIF.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val inserted = commitImageContent(uri, "image/gif", gif.title)
            if (!inserted) {
                shareMediaFallback(uri, "image/gif", gif.title)
            }
        }
    }

    private fun commitImageContent(uri: Uri, mimeType: String, description: String): Boolean {
        val ic = currentInputConnection ?: return false
        val info = activeEditorInfo ?: return false
        val mimeTypes = EditorInfoCompat.getContentMimeTypes(info)
        val supportsMime = mimeTypes.any { ClipDescription.compareMimeTypes(mimeType, it) }
        if (!supportsMime) return false

        val contentInfo = InputContentInfoCompat(
            uri,
            ClipDescription(description, arrayOf(mimeType)),
            null
        )
        return InputConnectionCompat.commitContent(
            ic,
            info,
            contentInfo,
            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
            null
        )
    }

    private fun shareMediaFallback(uri: Uri, mimeType: String, label: String) {
        Toast.makeText(
            this,
            "This text field doesn't accept direct images — opening Share sheet.",
            Toast.LENGTH_SHORT
        ).show()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, label)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            val chooser = Intent.createChooser(intent, "Share $label").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(this, "No compatible app found to share this image.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchVoicePermissionActivity() {
        val intent = Intent(this, VoiceInputActivity::class.java).apply {
            putExtra(VoiceInputActivity.EXTRA_LOCALE, voiceLanguage.speechLocale)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open microphone permission screen.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            voiceStatusText = "No speech recognition service is available on this device."
            rebuildKeyboardUi()
            return
        }
        stopListening()
        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceStatusText = "Listening (${voiceLanguage.nativeName})…"
                    rebuildKeyboardUi()
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    voiceStatusText = "Processing speech…"
                    rebuildKeyboardUi()
                }
                override fun onError(error: Int) {
                    isListening = false
                    voiceStatusText = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched. Try again."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "${voiceLanguage.nativeName} isn't supported by this device's speech service."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission is required."
                        SpeechRecognizer.ERROR_NETWORK ->
                            "Network required by the selected speech service."
                        else -> "Speech recognition unavailable (code $error)."
                    }
                    rebuildKeyboardUi()
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!text.isNullOrBlank()) {
                        commitDictatedText(text)
                        voiceStatusText = "Inserted: \"$text\""
                    } else {
                        voiceStatusText = "Nothing heard. Tap to try again."
                    }
                    rebuildKeyboardUi()
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguage.speechLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, voiceLanguage.speechLocale)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            }
            isListening = true
            voiceStatusText = "Starting microphone…"
            rebuildKeyboardUi()
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListening = false
            voiceStatusText = "Could not start speech recognizer on this device."
            rebuildKeyboardUi()
        }
    }

    private fun stopListening() {
        isListening = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun commitDictatedText(text: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val prefix = if (before.isNotEmpty() && !before[0].isWhitespace()) " " else ""
        ic.commitText("$prefix$text", 1)
    }

    private fun openAppSettings(section: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("start_tab", section)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }
}
