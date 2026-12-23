package com.example.data

sealed class KeyAction {
    data class Text(val value: String, val label: String = value) : KeyAction()
    data object Shift : KeyAction()
    data object Backspace : KeyAction()
    data object Enter : KeyAction()
    data object Space : KeyAction()
    data object SwitchLanguage : KeyAction()
    data class SwitchMode(val mode: KeyboardMode) : KeyAction()
    data class OpenPanel(val panel: KeyboardPanel) : KeyAction()
    data object OpenSettings : KeyAction()
}

data class KeySpec(
    val action: KeyAction,
    val label: String,
    val weight: Float = 1f,
    val isSpecial: Boolean = false
)

object KeyboardLayouts {

    val allRequiredSymbols = listOf(
        "@", "#", "$", "_", "&", "-", "+", "(", ")", "/",
        "*", "\"", "'", ":", ";", "?", "!", "%", "=", "[",
        "]", "{", "}", "\\", "|", "~", "`", "<", ">"
    )

    fun buildRows(
        language: KeyboardLanguage,
        mode: KeyboardMode,
        shifted: Boolean,
        selectedFontId: String = "normal",
        showNumberRow: Boolean = true
    ): List<List<KeySpec>> {
        return when (mode) {
            KeyboardMode.ALPHA -> when (language) {
                KeyboardLanguage.SORANI -> soraniRows(shifted)
                KeyboardLanguage.ARABIC -> arabicRows(shifted)
                KeyboardLanguage.ENGLISH -> englishRows(shifted, selectedFontId, showNumberRow)
            }
            KeyboardMode.NUMBERS -> numberRows(language)
            KeyboardMode.SYMBOLS -> symbolRows(language)
        }
    }

    private fun englishRows(
        shifted: Boolean,
        fontId: String,
        showNumberRow: Boolean
    ): List<List<KeySpec>> {
        fun key(ch: String): KeySpec {
            val c = if (shifted) ch.uppercase() else ch.lowercase()
            val display = if (fontId == "normal") c else FontTransformer.transform(c, fontId)
            return KeySpec(KeyAction.Text(c, display), display, weight = 1f)
        }
        return buildList {
            if (showNumberRow) {
                add(
                    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { d ->
                        val display = if (fontId == "normal") d else FontTransformer.transform(d, fontId)
                        KeySpec(KeyAction.Text(d, display), display, weight = 1f)
                    }
                )
            }
            add(listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").map(::key))
            add(listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map(::key))
            add(
                buildList {
                    add(KeySpec(KeyAction.Shift, if (shifted) "⬆" else "⇧", weight = 1.4f, isSpecial = true))
                    listOf("z", "x", "c", "v", "b", "n", "m").forEach { add(key(it)) }
                    add(KeySpec(KeyAction.Backspace, "⌫", weight = 1.4f, isSpecial = true))
                }
            )
            add(bottomRow(KeyboardLanguage.ENGLISH, KeyboardMode.ALPHA))
        }
    }

    /**
     * Full Kurdish Sorani (کوردی سۆرانی) Unicode layout.
     * Every standard Sorani letter is directly visible without long-press!
     */
    private fun soraniRows(shifted: Boolean): List<List<KeySpec>> {
        fun k(ch: String) = KeySpec(KeyAction.Text(ch), ch, weight = 1f)
        return if (!shifted) {
            listOf(
                listOf("ق", "و", "ە", "ر", "ت", "ی", "ئ", "ح", "ۆ", "پ").map(::k),
                listOf("ا", "س", "د", "ف", "گ", "ه", "ژ", "ک", "ل", "ڵ").map(::k),
                listOf("ش", "چ", "ع", "غ", "ط", "ص", "ض", "ث", "ێ", "ڕ").map(::k),
                buildList {
                    add(KeySpec(KeyAction.Shift, "⇧", weight = 1.35f, isSpecial = true))
                    listOf("ز", "خ", "ج", "ڤ", "ب", "ن", "م").forEach { add(k(it)) }
                    add(KeySpec(KeyAction.Backspace, "⌫", weight = 1.35f, isSpecial = true))
                },
                bottomRow(KeyboardLanguage.SORANI, KeyboardMode.ALPHA)
            )
        } else {
            listOf(
                listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠").map(::k),
                listOf("ظ", "ذ", "ة", "أ", "إ", "آ", "ؤ", "ء", "ى", "ـ").map(::k),
                listOf("«", "»", "؛", "؟", "،", "٫", "٬", "٪", "‌", "؟").let {
                    listOf("«", "»", "؛", "؟", "،", "٫", "٬", "٪", "(", ")").map(::k)
                },
                buildList {
                    add(KeySpec(KeyAction.Shift, "⬆", weight = 1.35f, isSpecial = true))
                    listOf("و", "ە", "ێ", "ۆ", "ڕ", "ڵ", "ڤ").forEach { add(k(it)) }
                    add(KeySpec(KeyAction.Backspace, "⌫", weight = 1.35f, isSpecial = true))
                },
                bottomRow(KeyboardLanguage.SORANI, KeyboardMode.ALPHA)
            )
        }
    }

    /**
     * Full Arabic (العربية) layout with all letters visible directly without long-press.
     * Shift reveals Arabic Tashkeel (diacritics) and Eastern Arabic punctuation/digits.
     */
    private fun arabicRows(shifted: Boolean): List<List<KeySpec>> {
        fun k(ch: String) = KeySpec(KeyAction.Text(ch), ch, weight = 1f)
        return if (!shifted) {
            listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج").map(::k),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك").map(::k),
                listOf("د", "ط", "ذ", "ز", "و", "ة", "ى", "ر", "ؤ").map(::k),
                buildList {
                    add(KeySpec(KeyAction.Shift, "⇧", weight = 1.35f, isSpecial = true))
                    listOf("ئ", "ء", "ظ", "إ", "أ", "آ", "لا").forEach { add(k(it)) }
                    add(KeySpec(KeyAction.Backspace, "⌫", weight = 1.35f, isSpecial = true))
                },
                bottomRow(KeyboardLanguage.ARABIC, KeyboardMode.ALPHA)
            )
        } else {
            listOf(
                listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠").map(::k),
                listOf("َ", "ً", "ُ", "ٌ", "ِ", "ٍ", "ْ", "ّ", "ٰ", "ـ").map(::k),
                listOf("«", "»", "؛", "؟", "،", "٪", "٫", "٬", "پ", "چ").map(::k),
                buildList {
                    add(KeySpec(KeyAction.Shift, "⬆", weight = 1.35f, isSpecial = true))
                    listOf("ژ", "گ", "ڤ", "ێ", "ۆ", "ڵ", "ڕ").forEach { add(k(it)) }
                    add(KeySpec(KeyAction.Backspace, "⌫", weight = 1.35f, isSpecial = true))
                },
                bottomRow(KeyboardLanguage.ARABIC, KeyboardMode.ALPHA)
            )
        }
    }

    /**
     * Dedicated Number Pad layout with math operators and optional Eastern Arabic-Indic digits.
     */
    private fun numberRows(language: KeyboardLanguage): List<List<KeySpec>> {
        fun k(ch: String, weight: Float = 1f, special: Boolean = false) =
            KeySpec(KeyAction.Text(ch), ch, weight = weight, isSpecial = special)

        val topExtraRow = if (language.isRtl) {
            listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠").map { k(it) }
        } else {
            listOf("+", "-", "*", "/", "=", "%", "(", ")", "$", "#").map { k(it, special = true) }
        }

        return listOf(
            topExtraRow,
            listOf(k("+", special = true), k("1", 1.5f), k("2", 1.5f), k("3", 1.5f), k("-", special = true)),
            listOf(k("*", special = true), k("4", 1.5f), k("5", 1.5f), k("6", 1.5f), k("/", special = true)),
            listOf(
                k("=", special = true),
                k("7", 1.5f),
                k("8", 1.5f),
                k("9", 1.5f),
                KeySpec(KeyAction.Backspace, "⌫", weight = 1f, isSpecial = true)
            ),
            listOf(
                KeySpec(KeyAction.SwitchMode(KeyboardMode.ALPHA), language.shortCode, weight = 1.2f, isSpecial = true),
                KeySpec(KeyAction.SwitchMode(KeyboardMode.SYMBOLS), "#+=", weight = 1.2f, isSpecial = true),
                k("0", 1.8f),
                k(if (language.isRtl) "،" else ",", 0.9f),
                k(".", 0.9f),
                KeySpec(KeyAction.Space, "␣", weight = 1.3f),
                KeySpec(KeyAction.Enter, "↵", weight = 1.3f, isSpecial = true)
            )
        )
    }

    /**
     * Dedicated Symbol layout containing ALL required symbols visibly with zero long-press:
     * @ # $ _ & - + ( ) / * " ' : ; ? ! % = [ ] { } \ | ~ ` < >
     */
    private fun symbolRows(language: KeyboardLanguage): List<List<KeySpec>> {
        fun k(ch: String) = KeySpec(KeyAction.Text(ch), ch, weight = 1f)
        return listOf(
            listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map(::k),
            listOf("*", "\"", "'", ":", ";", "?", "!", "%", "=", "\\").map(::k),
            listOf("[", "]", "{", "}", "|", "~", "`", "<", ">", "•").map(::k),
            buildList {
                add(KeySpec(KeyAction.SwitchMode(KeyboardMode.NUMBERS), "123", weight = 1.35f, isSpecial = true))
                val extras = if (language.isRtl) {
                    listOf("،", "؛", "؟", "«", "»", "€", "£")
                } else {
                    listOf("€", "£", "¥", "°", "^", "§", "…")
                }
                extras.forEach { add(k(it)) }
                add(KeySpec(KeyAction.Backspace, "⌫", weight = 1.35f, isSpecial = true))
            },
            bottomRow(language, KeyboardMode.SYMBOLS)
        )
    }

    private fun bottomRow(language: KeyboardLanguage, mode: KeyboardMode): List<KeySpec> {
        val comma = if (language.isRtl) "،" else ","
        val leftSwitch = if (mode == KeyboardMode.ALPHA) {
            KeySpec(KeyAction.SwitchMode(KeyboardMode.NUMBERS), "123", weight = 1.2f, isSpecial = true)
        } else {
            KeySpec(KeyAction.SwitchMode(KeyboardMode.ALPHA), "ABC", weight = 1.2f, isSpecial = true)
        }
        val symSwitch = if (mode == KeyboardMode.SYMBOLS) {
            KeySpec(KeyAction.SwitchMode(KeyboardMode.NUMBERS), "123", weight = 1.05f, isSpecial = true)
        } else {
            KeySpec(KeyAction.SwitchMode(KeyboardMode.SYMBOLS), "#+=", weight = 1.05f, isSpecial = true)
        }
        return listOf(
            leftSwitch,
            symSwitch,
            KeySpec(KeyAction.SwitchLanguage, "🌐", weight = 0.95f, isSpecial = true),
            KeySpec(KeyAction.Text(comma), comma, weight = 0.8f),
            KeySpec(KeyAction.Space, language.nativeName, weight = 3.2f),
            KeySpec(KeyAction.Text("."), ".", weight = 0.8f),
            KeySpec(KeyAction.Enter, "↵", weight = 1.4f, isSpecial = true)
        )
    }
}
