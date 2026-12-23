package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.GifProviderType
import com.example.data.KeyboardLanguage
import com.example.data.KeyboardSettings
import com.example.data.KeyboardTheme
import com.example.data.local.ClipboardEntity
import com.example.ui.KeyboardViewModel

@Composable
fun SettingsScreen(
    settings: KeyboardSettings,
    clipboardItems: List<ClipboardEntity>,
    viewModel: KeyboardViewModel,
    modifier: Modifier = Modifier
) {
    var apiKeyDraft by remember(settings.gifApiKey) { mutableStateOf(settings.gifApiKey) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = "Settings", style = MaterialTheme.typography.headlineSmall)

            // Appearance (Two Themes ONLY)
            SettingsSectionCard(title = stringResource(R.string.settings_section_appearance)) {
                Text(
                    text = "Strict monochrome themes — Black or White only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyboardTheme.entries.forEach { t ->
                        val active = settings.theme == t
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_theme_${t.id}")
                                .clickable { viewModel.setTheme(t) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = t.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Languages
            SettingsSectionCard(title = stringResource(R.string.settings_section_languages)) {
                KeyboardLanguage.entries.forEachIndexed { idx, lang ->
                    val enabled = lang in settings.enabledLanguages
                    SwitchRow(
                        title = lang.nativeName,
                        subtitle = "${lang.displayName} · ${if (lang.isRtl) "Right-to-Left (RTL)" else "Left-to-Right (LTR)"}",
                        checked = enabled,
                        testTag = "toggle_lang_${lang.id}",
                        onCheckedChange = { viewModel.setLanguageEnabled(lang, it) }
                    )
                    if (idx < KeyboardLanguage.entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }

            // Font Toolbar
            SettingsSectionCard(title = stringResource(R.string.settings_section_toolbar)) {
                SwitchRow(
                    title = "Show font toolbar above keys",
                    subtitle = "Keeps searchable Aa Unicode font styles visible at all times.",
                    checked = settings.showFontToolbar,
                    testTag = "toggle_font_toolbar",
                    onCheckedChange = viewModel::setShowFontToolbar
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = "Show number row on top",
                    subtitle = "Hide for extra typing space (digits stay available via the 123 key).",
                    checked = settings.showNumberRow,
                    testTag = "toggle_number_row",
                    onCheckedChange = viewModel::setShowNumberRow
                )
            }

            // Typing & Suggestions (Auto-correct OFF by default)
            SettingsSectionCard(title = stringResource(R.string.settings_section_typing)) {
                SwitchRow(
                    title = "Word suggestions",
                    subtitle = "Local dictionary prefix suggestions above the keyboard. No AI.",
                    checked = settings.showSuggestions,
                    testTag = "toggle_suggestions",
                    onCheckedChange = viewModel::setShowSuggestions
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = "Next-word suggestions",
                    subtitle = "Predicts common next words locally in Sorani, English, and Arabic.",
                    checked = settings.showNextWordSuggestions,
                    testTag = "toggle_next_word",
                    onCheckedChange = viewModel::setShowNextWordSuggestions
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = "Auto-correct (OFF by default)",
                    subtitle = "Keep OFF to guarantee KURD Keyboard never replaces what you type automatically.",
                    checked = settings.autoCorrectEnabled,
                    testTag = "toggle_autocorrect",
                    onCheckedChange = viewModel::setAutoCorrectEnabled
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = viewModel::clearLearnedDictionary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("clear_dictionary_button")
                ) {
                    Text("Reset Learned Local Words")
                }
            }

            // Sound & Haptics
            SettingsSectionCard(title = stringResource(R.string.settings_section_feedback)) {
                SwitchRow(
                    title = "Vibration on keypress",
                    subtitle = "Subtle tactile pulse when tapping keys.",
                    checked = settings.vibrationEnabled,
                    testTag = "toggle_vibration",
                    onCheckedChange = viewModel::setVibrationEnabled
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = "Sound on keypress",
                    subtitle = "System keypress click sound.",
                    checked = settings.soundEnabled,
                    testTag = "toggle_sound",
                    onCheckedChange = viewModel::setSoundEnabled
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SwitchRow(
                    title = "Key popup preview",
                    subtitle = "Shows a crisp floating keycap preview on tap.",
                    checked = settings.keyPreviewEnabled,
                    testTag = "toggle_key_preview",
                    onCheckedChange = viewModel::setKeyPreviewEnabled
                )
            }

            // Layout Dimensions
            SettingsSectionCard(title = stringResource(R.string.settings_section_size)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Keyboard height", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${settings.keyboardHeightPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = settings.keyboardHeightPercent.toFloat(),
                    onValueChange = { viewModel.setKeyboardHeightPercent(it.toInt()) },
                    valueRange = 80f..130f,
                    modifier = Modifier.testTag("slider_keyboard_height")
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Key label size", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${settings.keySizePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = settings.keySizePercent.toFloat(),
                    onValueChange = { viewModel.setKeySizePercent(it.toInt()) },
                    valueRange = 85f..115f,
                    modifier = Modifier.testTag("slider_key_size")
                )
            }

            // GIF Provider Settings
            SettingsSectionCard(title = stringResource(R.string.settings_section_gif)) {
                Text(
                    text = stringResource(R.string.gif_disclosure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GifProviderType.entries.forEach { p ->
                        val active = settings.gifProvider == p
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { viewModel.setGifProvider(p) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = p.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text("${settings.gifProvider.label} API Key (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gif_api_key_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            apiKeyDraft = ""
                            viewModel.setGifApiKey("")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Clear Key")
                    }
                    Button(
                        onClick = { viewModel.setGifApiKey(apiKeyDraft) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_gif_key_button")
                    ) {
                        Text("Save Key")
                    }
                }
                Text(
                    text = if (settings.isGifConfigured) "Status: Configured (${settings.gifProvider.label})"
                    else "Status: Not configured (GIF search honestly disabled)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Clipboard History Manager
            SettingsSectionCard(title = stringResource(R.string.settings_section_clipboard)) {
                SwitchRow(
                    title = "Save clipboard history locally",
                    subtitle = "Password and Android sensitive clips are always skipped.",
                    checked = settings.clipboardEnabled,
                    testTag = "toggle_clipboard",
                    onCheckedChange = viewModel::setClipboardEnabled
                )
                if (clipboardItems.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    clipboardItems.take(8).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.content,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.toggleClipboardPin(item) }) {
                                Icon(
                                    imageVector = if (item.pinned) Icons.Filled.PushPin
                                    else Icons.Outlined.PushPin,
                                    contentDescription = if (item.pinned) "Unpin" else "Pin",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.deleteClipboardItem(item) }) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete clip",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = viewModel::clearUnpinnedClipboard,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Clear Unpinned")
                        }
                        OutlinedButton(
                            onClick = viewModel::clearAllClipboard,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Clear All")
                        }
                    }
                } else {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "No saved clips yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // About
            SettingsSectionCard(title = stringResource(R.string.settings_section_about)) {
                Text("KURD Keyboard", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} · Native Android Input Method Service",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Built with Kotlin, Android IME, and Jetpack Compose. No ads, no subscriptions, no AI, and no hidden cloud sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
