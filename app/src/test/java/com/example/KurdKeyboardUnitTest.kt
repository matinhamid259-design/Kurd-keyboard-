package com.example

import com.example.data.EmojiCatalog
import com.example.data.EmoticonCatalog
import com.example.data.FontTransformer
import com.example.data.KeyboardLanguage
import com.example.data.KeyboardLayouts
import com.example.data.KeyboardMode
import com.example.data.KeyboardSettings
import com.example.data.KeyboardTheme
import com.example.data.StickerCatalog
import com.example.data.StickerCategory
import com.example.data.SuggestionEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KurdKeyboardUnitTest {

    @Test
    fun defaults_haveAutoCorrectOffAndSuggestionsOn() {
        val defaults = KeyboardSettings()
        assertFalse("Auto-correct must be OFF by default", defaults.autoCorrectEnabled)
        assertTrue("Word suggestions must be ON by default", defaults.showSuggestions)
        assertTrue("Next-word suggestions must be ON by default", defaults.showNextWordSuggestions)
        assertTrue("Font toolbar must be visible by default", defaults.showFontToolbar)
        assertTrue("Top number row must be visible by default", defaults.showNumberRow)
        assertEquals(2, KeyboardTheme.entries.size)
    }

    @Test
    fun keyboardLayouts_canHideTopNumberRow() {
        val withNumbers = KeyboardLayouts.buildRows(
            language = KeyboardLanguage.ENGLISH,
            mode = KeyboardMode.ALPHA,
            shifted = false,
            showNumberRow = true
        )
        assertEquals(5, withNumbers.size)
        assertTrue(withNumbers.first().map { it.label }.containsAll(listOf("1", "5", "0")))

        val withoutNumbers = KeyboardLayouts.buildRows(
            language = KeyboardLanguage.ENGLISH,
            mode = KeyboardMode.ALPHA,
            shifted = false,
            showNumberRow = false
        )
        assertEquals(4, withoutNumbers.size)
        val hiddenLabels = withoutNumbers.flatten().map { it.label }.toSet()
        assertFalse("Top digit row should be hidden", "5" in hiddenLabels)
        assertTrue("Dedicated 123 button must remain accessible", "123" in hiddenLabels)
    }

    @Test
    fun fontTransformer_transformsEnglishAndPreservesSoraniAndArabic() {
        val bold = FontTransformer.transform("Hello", "serif_bold")
        assertTrue("Bold style should transform ASCII letters", bold != "Hello")

        val sorani = "سڵاو کوردستان"
        assertEquals("Sorani must stay untouched", sorani, FontTransformer.transform(sorani, "serif_bold"))
        assertEquals("Sorani must stay untouched in gothic", sorani, FontTransformer.transform(sorani, "gothic"))

        val arabic = "مرحباً بالعالم"
        assertEquals("Arabic must stay untouched", arabic, FontTransformer.transform(arabic, "monospace"))

        val searchResults = FontTransformer.search("gothic")
        assertTrue(searchResults.any { it.id == "gothic" })
    }

    @Test
    fun keyboardLayouts_includeAllRequiredSymbolsWithoutLongPress() {
        val symbolRows = KeyboardLayouts.buildRows(
            language = KeyboardLanguage.ENGLISH,
            mode = KeyboardMode.SYMBOLS,
            shifted = false
        )
        val labels = symbolRows.flatten().map { it.label }.toSet()
        for (sym in KeyboardLayouts.allRequiredSymbols) {
            assertTrue("Missing required symbol: $sym", sym in labels)
        }
    }

    @Test
    fun keyboardLayouts_soraniContainsCoreLetters() {
        val rows = KeyboardLayouts.buildRows(
            language = KeyboardLanguage.SORANI,
            mode = KeyboardMode.ALPHA,
            shifted = false
        )
        val labels = rows.flatten().map { it.label }.toSet()
        val coreSorani = listOf("ئ", "ا", "ب", "پ", "ت", "ج", "چ", "ح", "خ", "د", "ر", "ڕ", "ز", "ژ", "س", "ش", "ع", "غ", "ف", "ڤ", "ق", "ک", "گ", "ل", "ڵ", "م", "ن", "و", "ۆ", "ه", "ە", "ی", "ێ")
        for (ch in coreSorani) {
            assertTrue("Missing Sorani character: $ch", ch in labels)
        }
    }

    @Test
    fun keyboardLayouts_arabicContainsCoreLetters() {
        val rows = KeyboardLayouts.buildRows(
            language = KeyboardLanguage.ARABIC,
            mode = KeyboardMode.ALPHA,
            shifted = false
        )
        val labels = rows.flatten().map { it.label }.toSet()
        val coreArabic = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "د", "ط", "ذ", "ز", "و", "ة", "ى", "ر", "ؤ", "ئ", "ء", "ظ", "إ", "أ", "آ")
        for (ch in coreArabic) {
            assertTrue("Missing Arabic character: $ch", ch in labels)
        }
    }

    @Test
    fun suggestionEngine_worksOfflineForAllThreeLanguages() = runTest {
        val engine = SuggestionEngine(wordUsageDao = null)

        val enPrefix = engine.getSuggestions(KeyboardLanguage.ENGLISH, "hel", "", includeNextWord = true)
        assertTrue(enPrefix.any { it.equals("hello", ignoreCase = true) })

        val enNext = engine.getSuggestions(KeyboardLanguage.ENGLISH, "", "thank", includeNextWord = true)
        assertTrue("Expected next-word suggestion 'you'", enNext.contains("you"))

        val ckbPrefix = engine.getSuggestions(KeyboardLanguage.SORANI, "سڵ", "", includeNextWord = true)
        assertTrue(ckbPrefix.contains("سڵاو"))

        val arNext = engine.getSuggestions(KeyboardLanguage.ARABIC, "", "السلام", includeNextWord = true)
        assertTrue(arNext.contains("عليكم"))
    }

    @Test
    fun emoticonCatalog_containsAllRequestedEmoticons() {
        val required = listOf(":-)", ":^)", "(^^)", "o:-)", ":,-)", "B-)", ":-$", ":-*", ":'(", "(T_T)", ":-X", "=_=", "O_o")
        for (e in required) {
            assertTrue("Missing emoticon: $e", e in EmoticonCatalog.items)
        }
    }

    @Test
    fun emojiSearch_findsByEnglishKurdishAndArabicKeywords() {
        assertTrue("Expected rich emoji catalog (>=250)", EmojiCatalog.all.size >= 250)
        assertTrue(EmojiCatalog.search("tea").any { it.char == "🍵" })
        assertTrue(EmojiCatalog.search("سڵاو").any { it.char == "👋" })
        assertTrue(EmojiCatalog.search("قلب").any { it.char == "❤️" })
        assertTrue(EmojiCatalog.byCategory(com.example.data.EmojiCategory.GESTURES, emptyList(), emptySet()).isNotEmpty())
        assertTrue(EmojiCatalog.byCategory(com.example.data.EmojiCategory.HEARTS, emptyList(), emptySet()).isNotEmpty())
    }

    @Test
    fun stickerCatalog_hasOfflineArtAndLanguagePacks() {
        val art = StickerCatalog.all.filter { it.drawableRes != null }
        assertEquals(4, art.size)
        val kurdish = StickerCatalog.filter(StickerCategory.KURDISH, "", emptyList(), emptySet())
        assertTrue(kurdish.isNotEmpty())
        val arabic = StickerCatalog.filter(StickerCategory.ARABIC, "", emptyList(), emptySet())
        assertTrue(arabic.isNotEmpty())
    }
}
