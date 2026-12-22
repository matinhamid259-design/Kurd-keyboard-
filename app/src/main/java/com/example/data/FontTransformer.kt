package com.example.data

/**
 * Real Unicode font style transformer for Latin letters and digits.
 *
 * IMPORTANT HONESTY NOTE:
 * Android IMEs cannot change other apps' installed system fonts globally.
 * Unicode mathematical/enclosed alphabets support Latin letters (and digits for several styles),
 * while Kurdish Sorani and Arabic do NOT have equivalent styled Unicode alphabets for most styles.
 * Unsupported characters are ALWAYS returned untouched to preserve readability and exact spelling.
 */
data class FontStyle(
    val id: String,
    val name: String,
    val keywords: List<String>,
    val supportsDigits: Boolean,
    val supportsLowercase: Boolean = true,
    val supportsUppercase: Boolean = true,
    val supportsRtlScript: Boolean = false,
    val note: String? = null
) {
    val previewAa: String get() = FontTransformer.transform("Aa", id)
    val previewSample: String get() = FontTransformer.transform("KURD 123", id)
}

object FontTransformer {

    val styles: List<FontStyle> = listOf(
        FontStyle(
            id = "normal",
            name = "Normal",
            keywords = listOf("normal", "default", "plain", "reset", "regular", "standard"),
            supportsDigits = true,
            supportsRtlScript = true,
            note = "Standard characters for all languages."
        ),
        FontStyle(
            id = "serif_bold",
            name = "Bold",
            keywords = listOf("bold", "serif bold", "strong", "heavy", "thick"),
            supportsDigits = true
        ),
        FontStyle(
            id = "serif_italic",
            name = "Italic",
            keywords = listOf("italic", "slant", "oblique", "serif italic", "cursive"),
            supportsDigits = false
        ),
        FontStyle(
            id = "serif_bold_italic",
            name = "Bold Italic",
            keywords = listOf("bold italic", "heavy italic", "emphasis", "serif"),
            supportsDigits = false
        ),
        FontStyle(
            id = "sans",
            name = "Sans Serif",
            keywords = listOf("sans", "sans serif", "clean", "modern"),
            supportsDigits = true
        ),
        FontStyle(
            id = "sans_bold",
            name = "Sans Bold",
            keywords = listOf("sans bold", "modern bold", "gothic bold", "clean bold"),
            supportsDigits = true
        ),
        FontStyle(
            id = "sans_italic",
            name = "Sans Italic",
            keywords = listOf("sans italic", "clean italic", "modern italic"),
            supportsDigits = false
        ),
        FontStyle(
            id = "sans_bold_italic",
            name = "Sans B-Italic",
            keywords = listOf("sans bold italic", "italic bold", "slant bold"),
            supportsDigits = false
        ),
        FontStyle(
            id = "script",
            name = "Script",
            keywords = listOf("script", "cursive", "handwriting", "calligraphy", "fancy"),
            supportsDigits = false
        ),
        FontStyle(
            id = "script_bold",
            name = "Bold Script",
            keywords = listOf("bold script", "brush", "calligraphy bold", "fancy bold"),
            supportsDigits = false
        ),
        FontStyle(
            id = "gothic",
            name = "Gothic",
            keywords = listOf("gothic", "fraktur", "blackletter", "old english", "medieval"),
            supportsDigits = false
        ),
        FontStyle(
            id = "gothic_bold",
            name = "Bold Gothic",
            keywords = listOf("bold gothic", "fraktur bold", "heavy gothic", "medieval"),
            supportsDigits = false
        ),
        FontStyle(
            id = "monospace",
            name = "Monospace",
            keywords = listOf("mono", "monospace", "code", "typewriter", "fixed"),
            supportsDigits = true
        ),
        FontStyle(
            id = "double_struck",
            name = "Double-Struck",
            keywords = listOf("double", "double struck", "outline", "blackboard", "math"),
            supportsDigits = true
        ),
        FontStyle(
            id = "small_caps",
            name = "Small Caps",
            keywords = listOf("small caps", "mini", "tiny", "caps", "petite"),
            supportsDigits = false,
            supportsUppercase = false
        ),
        FontStyle(
            id = "circled",
            name = "Circled",
            keywords = listOf("circled", "circle", "bubble", "round", "ring"),
            supportsDigits = true
        ),
        FontStyle(
            id = "bubble_dark",
            name = "Dark Bubble",
            keywords = listOf("bubble", "dark bubble", "filled circle", "black circle", "dot"),
            supportsDigits = true,
            note = "Maps letters and 0–9 to filled circular glyphs (uppercase appearance)."
        ),
        FontStyle(
            id = "squared",
            name = "Squared",
            keywords = listOf("squared", "square", "box", "outlined box"),
            supportsDigits = false,
            note = "Maps letters to outlined square glyphs (uppercase appearance)."
        ),
        FontStyle(
            id = "squared_dark",
            name = "Dark Square",
            keywords = listOf("dark square", "filled square", "block", "bold box"),
            supportsDigits = false,
            note = "Maps letters to filled square glyphs (uppercase appearance)."
        ),
        FontStyle(
            id = "fullwidth",
            name = "Wide",
            keywords = listOf("wide", "fullwidth", "vaporwave", "spaced", "aesthetic"),
            supportsDigits = true
        ),
        FontStyle(
            id = "underline",
            name = "Underline",
            keywords = listOf("underline", "line", "decorative", "underscore"),
            supportsDigits = true,
            supportsRtlScript = false,
            note = "Uses combining low line on non-space Latin/digit characters."
        ),
        FontStyle(
            id = "strikethrough",
            name = "Strike",
            keywords = listOf("strike", "strikethrough", "cross", "decorative", "slash"),
            supportsDigits = true,
            supportsRtlScript = false,
            note = "Uses combining stroke overlay on Latin/digit characters."
        )
    )

    fun findStyle(id: String): FontStyle = styles.find { it.id == id } ?: styles.first()

    fun search(query: String): List<FontStyle> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return styles
        return styles.filter { style ->
            style.name.lowercase().contains(q) || style.keywords.any { it.contains(q) }
        }
    }

    /**
     * Returns true if the given character has a real transformed Unicode equivalent in [styleId].
     */
    fun canTransformChar(ch: Char, styleId: String): Boolean {
        if (styleId == "normal") return true
        return transformChar(ch, styleId) != ch.toString()
    }

    fun isRtlScriptChar(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x0600..0x06FF) || // Arabic & Kurdish Sorani block
            (code in 0x0750..0x077F) ||    // Arabic Supplement
            (code in 0x08A0..0x08FF) ||    // Arabic Extended-A
            (code in 0xFB50..0xFDFF) ||    // Arabic Presentation Forms-A
            (code in 0xFE70..0xFEFF)       // Arabic Presentation Forms-B
    }

    fun transform(input: String, styleId: String): String {
        if (styleId == "normal" || input.isEmpty()) return input
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            sb.append(transformChar(ch, styleId))
        }
        return sb.toString()
    }

    private fun transformChar(ch: Char, styleId: String): String {
        // Never alter Kurdish Sorani or Arabic script characters; preserve spelling & readability.
        if (isRtlScriptChar(ch)) return ch.toString()

        return when (styleId) {
            "normal" -> ch.toString()
            "serif_bold" -> mapMath(ch, upper = 0x1D400, lower = 0x1D41A, digit = 0x1D7CE)
            "serif_italic" -> mapSerifItalic(ch)
            "serif_bold_italic" -> mapMath(ch, upper = 0x1D468, lower = 0x1D482, digit = null)
            "sans" -> mapMath(ch, upper = 0x1D5A0, lower = 0x1D5BA, digit = 0x1D7E2)
            "sans_bold" -> mapMath(ch, upper = 0x1D5D4, lower = 0x1D5EE, digit = 0x1D7EC)
            "sans_italic" -> mapMath(ch, upper = 0x1D608, lower = 0x1D622, digit = null)
            "sans_bold_italic" -> mapMath(ch, upper = 0x1D63C, lower = 0x1D656, digit = null)
            "script" -> mapScript(ch)
            "script_bold" -> mapMath(ch, upper = 0x1D4D0, lower = 0x1D4EA, digit = null)
            "gothic" -> mapFraktur(ch)
            "gothic_bold" -> mapMath(ch, upper = 0x1D56C, lower = 0x1D586, digit = null)
            "monospace" -> mapMath(ch, upper = 0x1D670, lower = 0x1D68A, digit = 0x1D7F6)
            "double_struck" -> mapDoubleStruck(ch)
            "small_caps" -> SMALL_CAPS_MAP[ch] ?: ch.toString()
            "circled" -> mapCircled(ch)
            "bubble_dark" -> mapDarkBubble(ch)
            "squared" -> mapSquared(ch)
            "squared_dark" -> mapDarkSquared(ch)
            "fullwidth" -> mapFullwidth(ch)
            "underline" -> if (ch.isLetterOrDigit()) "$ch\u0332" else ch.toString()
            "strikethrough" -> if (ch.isLetterOrDigit()) "$ch\u0336" else ch.toString()
            else -> ch.toString()
        }
    }

    private fun cp(codePoint: Int): String = String(Character.toChars(codePoint))

    private fun mapMath(ch: Char, upper: Int, lower: Int, digit: Int?): String = when (ch) {
        in 'A'..'Z' -> cp(upper + (ch - 'A'))
        in 'a'..'z' -> cp(lower + (ch - 'a'))
        in '0'..'9' -> if (digit != null) cp(digit + (ch - '0')) else ch.toString()
        else -> ch.toString()
    }

    private fun mapSerifItalic(ch: Char): String = when (ch) {
        'h' -> "\u210E" // Planck constant (standard Unicode italic h)
        in 'A'..'Z' -> cp(0x1D434 + (ch - 'A'))
        in 'a'..'z' -> cp(0x1D44E + (ch - 'a'))
        else -> ch.toString()
    }

    private fun mapScript(ch: Char): String = when (ch) {
        'B' -> "\u212C"
        'E' -> "\u2130"
        'F' -> "\u2131"
        'H' -> "\u210B"
        'I' -> "\u2110"
        'L' -> "\u2112"
        'M' -> "\u2133"
        'R' -> "\u211B"
        'e' -> "\u212F"
        'g' -> "\u210A"
        'o' -> "\u2134"
        in 'A'..'Z' -> cp(0x1D49C + (ch - 'A'))
        in 'a'..'z' -> cp(0x1D4B6 + (ch - 'a'))
        else -> ch.toString()
    }

    private fun mapFraktur(ch: Char): String = when (ch) {
        'C' -> "\u212D"
        'H' -> "\u210C"
        'I' -> "\u2111"
        'R' -> "\u211C"
        'Z' -> "\u2128"
        in 'A'..'Z' -> cp(0x1D504 + (ch - 'A'))
        in 'a'..'z' -> cp(0x1D51E + (ch - 'a'))
        else -> ch.toString()
    }

    private fun mapDoubleStruck(ch: Char): String = when (ch) {
        'C' -> "\u2102"
        'H' -> "\u210D"
        'N' -> "\u2115"
        'P' -> "\u2119"
        'Q' -> "\u211A"
        'R' -> "\u211D"
        'Z' -> "\u2124"
        in 'A'..'Z' -> cp(0x1D538 + (ch - 'A'))
        in 'a'..'z' -> cp(0x1D552 + (ch - 'a'))
        in '0'..'9' -> cp(0x1D7D8 + (ch - '0'))
        else -> ch.toString()
    }

    private fun mapCircled(ch: Char): String = when (ch) {
        '0' -> "\u24EA"
        in '1'..'9' -> cp(0x2460 + (ch - '1'))
        in 'A'..'Z' -> cp(0x24B6 + (ch - 'A'))
        in 'a'..'z' -> cp(0x24D0 + (ch - 'a'))
        else -> ch.toString()
    }

    private fun mapDarkBubble(ch: Char): String = when {
        ch == '0' -> "\u24FF"
        ch in '1'..'9' -> cp(0x2776 + (ch - '1'))
        ch in 'A'..'Z' -> cp(0x1F150 + (ch - 'A'))
        ch in 'a'..'z' -> cp(0x1F150 + (ch - 'a'))
        else -> ch.toString()
    }

    private fun mapSquared(ch: Char): String = when {
        ch in 'A'..'Z' -> cp(0x1F130 + (ch - 'A'))
        ch in 'a'..'z' -> cp(0x1F130 + (ch - 'a'))
        else -> ch.toString()
    }

    private fun mapDarkSquared(ch: Char): String = when {
        ch in 'A'..'Z' -> cp(0x1F170 + (ch - 'A'))
        ch in 'a'..'z' -> cp(0x1F170 + (ch - 'a'))
        else -> ch.toString()
    }

    private fun mapFullwidth(ch: Char): String = when (ch) {
        in '!'..'~' -> cp(0xFF01 + (ch - '!'))
        else -> ch.toString()
    }

    private val SMALL_CAPS_MAP: Map<Char, String> = mapOf(
        'a' to "ᴀ", 'b' to "ʙ", 'c' to "ᴄ", 'd' to "ᴅ", 'e' to "ᴇ",
        'f' to "ꜰ", 'g' to "ɢ", 'h' to "ʜ", 'i' to "ɪ", 'j' to "ᴊ",
        'k' to "ᴋ", 'l' to "ʟ", 'm' to "ᴍ", 'n' to "ɴ", 'o' to "ᴏ",
        'p' to "ᴘ", 'q' to "ǫ", 'r' to "ʀ", 's' to "s", 't' to "ᴛ",
        'u' to "ᴜ", 'v' to "ᴠ", 'w' to "ᴡ", 'x' to "x", 'y' to "ʏ",
        'z' to "ᴢ"
    )
}
