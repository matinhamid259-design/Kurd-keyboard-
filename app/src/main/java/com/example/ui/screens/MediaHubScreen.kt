package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.EmojiCatalog
import com.example.data.EmojiCategory
import com.example.data.EmojiEntry
import com.example.data.EmoticonCatalog
import com.example.data.GifItem
import com.example.data.GifRepository
import com.example.data.GifSearchResult
import com.example.data.KeyboardPreferences
import com.example.data.KeyboardSettings
import com.example.data.SkinTones
import com.example.data.StickerCatalog
import com.example.data.StickerCategory
import com.example.data.StickerItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MediaSubTab(val label: String, val tag: String) {
    EMOJI("Emoji", "media_tab_emoji"),
    EMOTICON(":-)", "media_tab_emoticon"),
    STICKER("Sticker", "media_tab_sticker"),
    GIF("GIF", "media_tab_gif")
}

@Composable
fun MediaHubScreen(
    settings: KeyboardSettings,
    onOpenGifSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { KeyboardPreferences.getInstance(context) }
    var activeTab by remember { mutableStateOf(MediaSubTab.EMOJI) }

    fun copyText(text: String, label: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Emoji, GIF & Stickers",
                style = MaterialTheme.typography.headlineSmall
            )

            // Segmented monochrome selector: Emoji | :-) | Sticker | GIF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MediaSubTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(tab.tag)
                            .clickable { activeTab = tab },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                MediaSubTab.EMOJI -> EmojiExplorerSection(
                    prefs = prefs,
                    onPickEmoji = { emoji ->
                        prefs.recordRecentEmoji(emoji)
                        copyText(emoji, "Emoji")
                    }
                )
                MediaSubTab.EMOTICON -> EmoticonExplorerSection(
                    onPickEmoticon = { face -> copyText(face, "Emoticon") }
                )
                MediaSubTab.STICKER -> StickerExplorerSection(
                    context = context,
                    prefs = prefs
                )
                MediaSubTab.GIF -> GifExplorerSection(
                    context = context,
                    settings = settings,
                    onOpenGifSettings = onOpenGifSettings
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun EmojiExplorerSection(
    prefs: KeyboardPreferences,
    onPickEmoji: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(EmojiCategory.SMILEYS) }
    var recent by remember { mutableStateOf(prefs.getRecentEmojis()) }
    var favorites by remember { mutableStateOf(prefs.getFavoriteEmojis()) }
    var selectedForVariants by remember { mutableStateOf<EmojiEntry?>(null) }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search ${EmojiCatalog.all.size} emojis (EN / کوردی / عربي)") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emoji_search_input")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EmojiCategory.entries.forEach { cat ->
            val selected = query.isEmpty() && cat == selectedCategory
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clickable {
                        query = ""
                        selectedCategory = cat
                    },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${cat.icon} ${cat.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }

    // Optional skin-tone & gender variants strip when long-pressed
    selectedForVariants?.let { entry ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.name.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleSmall
                    )
                    val isFav = entry.char in favorites
                    Text(
                        text = if (isFav) "★ Remove Fav" else "☆ Add Fav",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                prefs.toggleFavoriteEmoji(entry.char)
                                favorites = prefs.getFavoriteEmojis()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val variants = buildList {
                        add(entry.char)
                        if (entry.supportsSkinTone) {
                            SkinTones.modifiers.drop(1).forEach { (mod, _) ->
                                add(SkinTones.apply(entry.char, mod))
                            }
                        }
                        entry.genderVariants.forEach { add(it) }
                    }.distinct()
                    variants.forEach { v ->
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    onPickEmoji(v)
                                    recent = prefs.getRecentEmojis()
                                    selectedForVariants = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = v, fontSize = 24.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    val entries = remember(query, selectedCategory, recent, favorites) {
        if (query.isNotEmpty()) EmojiCatalog.search(query)
        else EmojiCatalog.byCategory(selectedCategory, recent, favorites)
    }

    if (entries.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                text = when {
                    query.isNotEmpty() -> "No emojis matching \"$query\"."
                    selectedCategory == EmojiCategory.RECENT -> "Tap any emoji to add it to Recent."
                    selectedCategory == EmojiCategory.FAVORITES -> "Long-press any emoji to pin it to Favorites."
                    else -> "No emojis found."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp)
            )
        }
    } else {
        Text(
            text = "Tap to copy · Long-press for skin tones & favorites",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            entries.forEach { entry ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = {
                                onPickEmoji(entry.char)
                                recent = prefs.getRecentEmojis()
                            },
                            onLongClick = { selectedForVariants = entry }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = entry.char, fontSize = 24.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmoticonExplorerSection(
    onPickEmoticon: (String) -> Unit
) {
    Text(
        text = "Tap any classic text emoticon to copy it:",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EmoticonCatalog.items.forEach { face ->
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clickable { onPickEmoticon(face) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = face,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun StickerExplorerSection(
    context: Context,
    prefs: KeyboardPreferences
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(StickerCategory.ALL) }
    var recent by remember { mutableStateOf(prefs.getRecentStickers()) }
    var favorites by remember { mutableStateOf(prefs.getFavoriteStickers()) }

    fun shareSticker(item: StickerItem) {
        prefs.recordRecentSticker(item.id)
        recent = prefs.getRecentStickers()
        scope.launch {
            val uri = withContext(Dispatchers.IO) { StickerCatalog.getShareableUri(context, item) }
            if (uri == null) {
                Toast.makeText(context, "Could not prepare sticker.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, item.label)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share sticker"))
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search ${StickerCatalog.all.size} offline stickers") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sticker_search_input")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StickerCategory.entries.forEach { cat ->
            val selected = cat == category && query.isEmpty()
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clickable {
                        query = ""
                        category = cat
                    },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    val items = remember(category, query, recent, favorites) {
        StickerCatalog.filter(category, query, recent, favorites)
    }

    if (items.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                text = "No stickers in this category yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp)
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { item ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.95f)
                                .clickable { shareSticker(item) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (item.drawableRes != null) MaterialTheme.colorScheme.surface
                            else if (item.darkBg) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                                if (item.drawableRes != null) {
                                    Image(
                                        painter = painterResource(id = item.drawableRes),
                                        contentDescription = item.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(bottom = 14.dp)
                                    )
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier.align(Alignment.Center),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = item.badgeText ?: item.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = if (item.darkBg) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        item.badgeSubtext?.let { sub ->
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                color = if (item.darkBg) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Share ${item.label}",
                                    tint = if (item.drawableRes == null && item.darkBg) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GifExplorerSection(
    context: Context,
    settings: KeyboardSettings,
    onOpenGifSettings: () -> Unit
) {
    val repo = remember { GifRepository() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<GifSearchResult?>(null) }

    fun runSearch() {
        if (!settings.isGifConfigured) {
            result = GifSearchResult.NotConfigured
            return
        }
        loading = true
        scope.launch {
            result = repo.searchGifs(query, settings.gifProvider, settings.gifApiKey)
            loading = false
        }
    }

    LaunchedEffect(settings.gifApiKey, settings.gifProvider) {
        if (settings.isGifConfigured) {
            runSearch()
        } else {
            result = GifSearchResult.NotConfigured
        }
    }

    if (!settings.isGifConfigured) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "GIF Provider Not Configured",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.gif_disclosure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onOpenGifSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_gif_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Configure Tenor / GIPHY API Key")
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search GIFs (${settings.gifProvider.label})") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { runSearch() },
                modifier = Modifier.height(52.dp)
            ) {
                Text("Go")
            }
        }

        when (val state = result) {
            is GifSearchResult.Error -> Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            is GifSearchResult.Success -> {
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.items.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { gif: GifItem ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1.3f)
                                            .clickable {
                                                scope.launch {
                                                    val uri = repo.downloadGifToCache(context, gif)
                                                    if (uri != null) {
                                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "image/gif"
                                                            putExtra(Intent.EXTRA_STREAM, uri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(intent, "Share GIF"))
                                                    } else {
                                                        Toast.makeText(context, "Could not download GIF.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Box {
                                            AsyncImage(
                                                model = gif.previewUrl,
                                                contentDescription = gif.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = "GIF",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            else -> if (loading) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
