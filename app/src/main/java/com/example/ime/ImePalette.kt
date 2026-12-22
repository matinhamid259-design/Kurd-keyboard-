package com.example.ime

import android.graphics.Color
import com.example.data.KeyboardTheme

/**
 * Strict two-theme palette for KURD Keyboard IME.
 * Only BLACK and WHITE monochrome themes exist — zero extra colors.
 */
data class ImePalette(
    val isDark: Boolean,
    val background: Int,
    val barBackground: Int,
    val keyBackground: Int,
    val keyPressed: Int,
    val specialKeyBackground: Int,
    val specialKeyPressed: Int,
    val border: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val pillActiveBg: Int,
    val pillActiveText: Int,
    val pillInactiveBg: Int,
    val pillInactiveText: Int,
    val popupBg: Int,
    val popupText: Int
) {
    companion object {
        val BLACK = ImePalette(
            isDark = true,
            background = Color.parseColor("#000000"),
            barBackground = Color.parseColor("#0A0A0A"),
            keyBackground = Color.parseColor("#1A1A1A"),
            keyPressed = Color.parseColor("#333333"),
            specialKeyBackground = Color.parseColor("#262626"),
            specialKeyPressed = Color.parseColor("#404040"),
            border = Color.parseColor("#333333"),
            textPrimary = Color.parseColor("#FFFFFF"),
            textSecondary = Color.parseColor("#A3A3A3"),
            pillActiveBg = Color.parseColor("#FFFFFF"),
            pillActiveText = Color.parseColor("#000000"),
            pillInactiveBg = Color.parseColor("#1A1A1A"),
            pillInactiveText = Color.parseColor("#E5E5E5"),
            popupBg = Color.parseColor("#2C2C2C"),
            popupText = Color.parseColor("#FFFFFF")
        )

        val WHITE = ImePalette(
            isDark = false,
            background = Color.parseColor("#FFFFFF"),
            barBackground = Color.parseColor("#F5F5F5"),
            keyBackground = Color.parseColor("#F0F0F0"),
            keyPressed = Color.parseColor("#D4D4D4"),
            specialKeyBackground = Color.parseColor("#E0E0E0"),
            specialKeyPressed = Color.parseColor("#C7C7C7"),
            border = Color.parseColor("#CFCFCF"),
            textPrimary = Color.parseColor("#000000"),
            textSecondary = Color.parseColor("#555555"),
            pillActiveBg = Color.parseColor("#000000"),
            pillActiveText = Color.parseColor("#FFFFFF"),
            pillInactiveBg = Color.parseColor("#EAEAEA"),
            pillInactiveText = Color.parseColor("#1A1A1A"),
            popupBg = Color.parseColor("#FFFFFF"),
            popupText = Color.parseColor("#000000")
        )

        fun forTheme(theme: KeyboardTheme): ImePalette = when (theme) {
            KeyboardTheme.BLACK -> BLACK
            KeyboardTheme.WHITE -> WHITE
        }
    }
}
