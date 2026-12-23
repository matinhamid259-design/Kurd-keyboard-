package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EmojiCatalog
import com.example.data.EmoticonCatalog
import com.example.data.FontTransformer
import com.example.data.KeyAction
import com.example.data.KeyboardLanguage
import com.example.data.KeyboardLayouts
import com.example.data.KeyboardMode
import com.example.data.KeyboardSettings
import com.example.data.StickerCatalog

private enum class PreviewPanel {
    KEYS,
    EMOJI,
    EMOTICON,
    STICKER,
    GIF
}

/**
 * Interactive visual preview showing the user's real configured KURD Keyboard layout,
 * Black/White theme, feature toolbar (Emoji, :-), GIF, Sticker), font toolbar,
 * language, height scale, and key size scale.
 */
@Composable
fun LiveKeyboardPreview(
    settings: KeyboardSettings,
    onSelectFont: (String) -> Unit,
    onSwitchLanguage: () -> Unit,
    onOpenGifSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(KeyboardMode.ALPHA) }
    var panel by remember { mutableStateOf(PreviewPanel.KEYS) }
    var shifted by remember { mutableStateOf(false) }

    val rows = remember(
        settings.activeLanguage,
        mode,
        shifted,
        settings.selectedFontId,
        settings.showNumberRow
    ) {
        KeyboardLayouts.buildRows(
            language = settings.activeLanguage,
            mode = mode,
            shifted = shifted,
            selectedFontId = settings.selectedFontId,
            showNumberRow = settings.showNumberRow
        )
    }

    val keyBg = MaterialTheme.colorScheme.primaryContainer
    val specialBg = MaterialTheme.colorScheme.secondaryContainer
    val borderColor = MaterialTheme.colorScheme.outline
    val rowHeight = (34f * (settings.keyboardHeightPercent / 100f)).coerceIn(28f, 44f).dp
    val fontScale = settings.keySizePercent / 100f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
        ) {
            // Top bar label + suggestion preview
            if (settings.showSuggestions && panel == PreviewPanel.KEYS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = onSwitchLanguage)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = settings.activeLanguage.shortCode,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp
                        )
                    }
                    val sampleWords = when (settings.activeLanguage) {
                        KeyboardLanguage.SORANI -> listOf("سڵاو", "چۆنیت", "سوپاس")
                        KeyboardLanguage.ENGLISH -> listOf("Hello", "Thanks", "Please")
                        KeyboardLanguage.ARABIC -> listOf("مرحباً", "شكراً", "أهلاً")
                    }
                    sampleWords.forEach { w ->
                        Text(
                            text = w,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Feature Toolbar: Emoji | :-) | GIF | Sticker | ABC
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                data class ToolItem(val label: String, val target: PreviewPanel)
                val tools = listOf(
                    ToolItem("😊", PreviewPanel.EMOJI),
                    ToolItem(":-)", PreviewPanel.EMOTICON),
                    ToolItem("GIF", PreviewPanel.GIF),
                    ToolItem("STK", PreviewPanel.STICKER),
                    ToolItem("ABC", PreviewPanel.KEYS)
                )
                tools.forEach { tool ->
                    val active = panel == tool.target
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondaryContainer
                            )
                            .border(
                                0.75.dp,
                                if (active) MaterialTheme.colorScheme.primary else borderColor,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                panel = if (panel == tool.target) PreviewPanel.KEYS else tool.target
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tool.label,
                            fontSize = if (tool.label.length > 2) 10.5.sp else 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Font toolbar directly above keys
            if (settings.showFontToolbar && panel == PreviewPanel.KEYS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FontTransformer.styles.take(14).forEach { style ->
                        val active = style.id == settings.selectedFontId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primaryContainer
                                )
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else borderColor,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable { onSelectFont(style.id) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.previewAa,
                                color = if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            when (panel) {
                PreviewPanel.EMOJI -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EmojiCatalog.all.take(28).chunked(7).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                row.forEach { entry ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = entry.char, fontSize = 20.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                PreviewPanel.EMOTICON -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EmoticonCatalog.items.take(16).chunked(4).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                row.forEach { face ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(keyBg)
                                            .border(0.75.dp, borderColor, RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = face,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PreviewPanel.STICKER -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StickerCatalog.all.take(4).forEach { item ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(keyBg)
                                    .border(0.75.dp, borderColor, RoundedCornerShape(8.dp))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.drawableRes != null) {
                                    Image(
                                        painter = painterResource(id = item.drawableRes),
                                        contentDescription = item.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                PreviewPanel.GIF -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (settings.isGifConfigured) "GIF Search Ready (${settings.gifProvider.label})"
                            else "GIF Provider Not Configured",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (settings.isGifConfigured) "Open the Media tab to search and share live GIFs."
                            else "Add your Tenor or GIPHY API key in Settings to enable GIF search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!settings.isGifConfigured) {
                            Spacer(Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable(onClick = onOpenGifSettings)
                            ) {
                                Text(
                                    text = "Configure GIF Key",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                PreviewPanel.KEYS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rows.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowHeight),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                row.forEach { spec ->
                                    Box(
                                        modifier = Modifier
                                            .weight(spec.weight)
                                            .height(rowHeight)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (spec.isSpecial) specialBg else keyBg)
                                            .border(0.75.dp, borderColor, RoundedCornerShape(5.dp))
                                            .clickable {
                                                when (val action = spec.action) {
                                                    is KeyAction.SwitchMode -> {
                                                        mode = action.mode
                                                        shifted = false
                                                    }
                                                    KeyAction.Shift -> shifted = !shifted
                                                    KeyAction.SwitchLanguage -> {
                                                        mode = KeyboardMode.ALPHA
                                                        shifted = false
                                                        onSwitchLanguage()
                                                    }
                                                    else -> Unit
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = spec.label,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            fontSize = (if (spec.label.length > 2) 9.5f else 12.5f * fontScale).sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
