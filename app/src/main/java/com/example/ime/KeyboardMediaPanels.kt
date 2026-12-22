package com.example.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import com.example.data.EmojiCatalog
import com.example.data.EmojiCategory
import com.example.data.EmojiEntry
import com.example.data.EmoticonCatalog
import com.example.data.GifItem
import com.example.data.GifSearchResult
import com.example.data.KeyboardLanguage
import com.example.data.SkinTones
import com.example.data.StickerCatalog
import com.example.data.StickerCategory
import com.example.data.StickerItem
import com.example.data.local.ClipboardEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

enum class SearchTarget {
    NONE,
    FONT,
    EMOJI,
    STICKER,
    GIF
}

/**
 * Native Android View builders for the IME's Emoji, Emoticon, Sticker, GIF, Clipboard,
 * and Voice Typing panels.
 *
 * NOTE: Uses explicit LinearLayout rows with weight=1f instead of GridLayout width=0
 * so every emoji, emoticon, sticker, and GIF cell always renders visibly across all
 * Android versions and screen densities.
 */
object KeyboardMediaPanels {

    private fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    private fun roundedBg(fill: Int, stroke: Int? = null, radiusDp: Float = 8f, context: Context): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                radiusDp,
                context.resources.displayMetrics
            )
            if (stroke != null) {
                setStroke(dp(context, 1), stroke)
            }
        }
    }

    /**
     * Renders [items] in guaranteed equal-width LinearLayout rows of [columns] columns.
     */
    private fun <T> buildGridRows(
        context: Context,
        items: List<T>,
        columns: Int,
        rowHeightDp: Int,
        spacingDp: Int = 3,
        cellBuilder: (T) -> View
    ): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 8))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        items.chunked(columns).forEach { chunk ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(context, rowHeightDp)
                ).apply {
                    bottomMargin = dp(context, spacingDp)
                }
            }
            chunk.forEach { item ->
                val cell = cellBuilder(item)
                cell.layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    1f
                ).apply {
                    setMargins(dp(context, spacingDp), 0, dp(context, spacingDp), 0)
                }
                row.addView(cell)
            }
            val missing = columns - chunk.size
            repeat(missing) {
                row.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        1f
                    ).apply {
                        setMargins(dp(context, spacingDp), 0, dp(context, spacingDp), 0)
                    }
                })
            }
            container.addView(row)
        }
        return container
    }

    private fun makeHeaderBar(
        context: Context,
        palette: ImePalette,
        title: String,
        onBack: () -> Unit,
        rightView: View? = null
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(palette.barBackground)
            setPadding(dp(context, 6), dp(context, 4), dp(context, 6), dp(context, 4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 40)
            )

            addView(TextView(context).apply {
                text = "← ABC"
                setTextColor(palette.textPrimary)
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = roundedBg(palette.specialKeyBackground, palette.border, 6f, context)
                setPadding(dp(context, 10), dp(context, 6), dp(context, 10), dp(context, 6))
                setOnClickListener { onBack() }
            })

            addView(TextView(context).apply {
                text = title
                setTextColor(palette.textPrimary)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })

            if (rightView != null) {
                addView(rightView)
            } else {
                addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(context, 52), dp(context, 1))
                })
            }
        }
    }

    private fun makeSearchBar(
        context: Context,
        palette: ImePalette,
        hint: String,
        query: String,
        active: Boolean,
        onTapSearch: () -> Unit,
        onClear: () -> Unit
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(
                palette.keyBackground,
                if (active) palette.textPrimary else palette.border,
                8f,
                context
            )
            setPadding(dp(context, 10), dp(context, 4), dp(context, 6), dp(context, 4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 34)
            ).apply {
                setMargins(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4))
            }
            setOnClickListener { onTapSearch() }

            addView(TextView(context).apply {
                text = if (query.isEmpty()) "🔍 $hint" else "🔍 $query" + if (active) "|" else ""
                setTextColor(if (query.isEmpty()) palette.textSecondary else palette.textPrimary)
                textSize = 12.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })

            if (query.isNotEmpty()) {
                addView(TextView(context).apply {
                    text = "✕"
                    setTextColor(palette.textSecondary)
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 8), dp(context, 2), dp(context, 8), dp(context, 2))
                    setOnClickListener { onClear() }
                })
            }
        }
    }

    fun buildEmojiPanel(
        context: Context,
        palette: ImePalette,
        selectedCategory: EmojiCategory,
        query: String,
        searchActive: Boolean,
        recent: List<String>,
        favorites: Set<String>,
        onSelectCategory: (EmojiCategory) -> Unit,
        onTapSearch: () -> Unit,
        onClearSearch: () -> Unit,
        onCommitEmoji: (String) -> Unit,
        onToggleFavorite: (String) -> Unit,
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        root.addView(makeHeaderBar(context, palette, "Emoji (${EmojiCatalog.all.size})", onBack))
        root.addView(
            makeSearchBar(
                context, palette, "Search emoji (e.g. heart, tea, سڵاو)…",
                query, searchActive, onTapSearch, onClearSearch
            )
        )

        // Category strip
        val catScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }
        val catRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 4))
        }
        EmojiCategory.entries.forEach { cat ->
            val selected = query.isEmpty() && cat == selectedCategory
            catRow.addView(TextView(context).apply {
                text = "${cat.icon} ${cat.label}"
                textSize = 11f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) palette.pillActiveText else palette.pillInactiveText)
                background = roundedBg(
                    if (selected) palette.pillActiveBg else palette.pillInactiveBg,
                    palette.border,
                    14f,
                    context
                )
                setPadding(dp(context, 9), dp(context, 5), dp(context, 9), dp(context, 5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(context, 4) }
                setOnClickListener { onSelectCategory(cat) }
            })
        }
        catScroll.addView(catRow)
        root.addView(catScroll)

        val entries = if (query.isNotEmpty()) {
            EmojiCatalog.search(query)
        } else {
            EmojiCatalog.byCategory(selectedCategory, recent, favorites)
        }

        val gridHeightDp = if (searchActive) 104 else 188
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, gridHeightDp)
            )
        }

        if (entries.isEmpty()) {
            scroll.addView(TextView(context).apply {
                text = when {
                    query.isNotEmpty() -> "No emojis matching \"$query\""
                    selectedCategory == EmojiCategory.RECENT -> "Tap any emoji to save it in Recent."
                    selectedCategory == EmojiCategory.FAVORITES -> "Long-press any emoji to pin it to Favorites."
                    else -> "No emojis in this category."
                }
                setTextColor(palette.textSecondary)
                textSize = 12.5f
                gravity = Gravity.CENTER
                setPadding(dp(context, 16), dp(context, 28), dp(context, 16), dp(context, 28))
            })
        } else {
            scroll.addView(
                buildGridRows(
                    context = context,
                    items = entries,
                    columns = 7,
                    rowHeightDp = 44,
                    spacingDp = 2
                ) { entry ->
                    TextView(context).apply {
                        text = entry.char
                        contentDescription = entry.name
                        textSize = 23f
                        gravity = Gravity.CENTER
                        background = roundedBg(palette.background, null, 6f, context)
                        setOnClickListener { onCommitEmoji(entry.char) }
                        setOnLongClickListener { anchor ->
                            showEmojiVariantsPopup(
                                context, palette, anchor, entry,
                                isFavorite = entry.char in favorites,
                                onSelect = onCommitEmoji,
                                onToggleFavorite = { onToggleFavorite(entry.char) }
                            )
                            true
                        }
                    }
                }
            )
        }

        root.addView(scroll)
        return root
    }

    private fun showEmojiVariantsPopup(
        context: Context,
        palette: ImePalette,
        anchor: View,
        entry: EmojiEntry,
        isFavorite: Boolean,
        onSelect: (String) -> Unit,
        onToggleFavorite: () -> Unit
    ) {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(palette.popupBg, palette.border, 10f, context)
            setPadding(dp(context, 6), dp(context, 4), dp(context, 6), dp(context, 4))
        }
        val popup = PopupWindow(
            container,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        )

        val variants = buildList {
            if (entry.supportsSkinTone) {
                SkinTones.modifiers.forEach { (mod, _) -> add(SkinTones.apply(entry.char, mod)) }
            }
            entry.genderVariants.forEach { add(it) }
        }.distinct()

        variants.forEach { v ->
            container.addView(TextView(context).apply {
                text = v
                textSize = 22f
                gravity = Gravity.CENTER
                setPadding(dp(context, 6), dp(context, 4), dp(context, 6), dp(context, 4))
                setOnClickListener {
                    popup.dismiss()
                    onSelect(v)
                }
            })
        }

        container.addView(TextView(context).apply {
            text = if (isFavorite) "★ Unpin" else "☆ Fav"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.textPrimary)
            setPadding(dp(context, 8), dp(context, 6), dp(context, 8), dp(context, 6))
            setOnClickListener {
                popup.dismiss()
                onToggleFavorite()
            }
        })

        popup.elevation = 8f
        popup.showAsDropDown(anchor, 0, -dp(context, 92))
    }

    fun buildEmoticonPanel(
        context: Context,
        palette: ImePalette,
        onCommit: (String) -> Unit,
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }
        root.addView(makeHeaderBar(context, palette, "Text Emoticons :-)", onBack))

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 218)
            )
        }
        scroll.addView(
            buildGridRows(
                context = context,
                items = EmoticonCatalog.items,
                columns = 4,
                rowHeightDp = 44,
                spacingDp = 3
            ) { face ->
                TextView(context).apply {
                    text = face
                    setTextColor(palette.textPrimary)
                    textSize = 14f
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    background = roundedBg(palette.keyBackground, palette.border, 8f, context)
                    setOnClickListener { onCommit(face) }
                }
            }
        )
        root.addView(scroll)
        return root
    }

    fun buildStickerPanel(
        context: Context,
        palette: ImePalette,
        selectedCategory: StickerCategory,
        query: String,
        searchActive: Boolean,
        recent: List<String>,
        favorites: Set<String>,
        onSelectCategory: (StickerCategory) -> Unit,
        onTapSearch: () -> Unit,
        onClearSearch: () -> Unit,
        onSelectSticker: (StickerItem) -> Unit,
        onToggleFavorite: (String) -> Unit,
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }
        root.addView(makeHeaderBar(context, palette, "Offline Stickers (${StickerCatalog.all.size})", onBack))
        root.addView(
            makeSearchBar(
                context, palette, "Search stickers…",
                query, searchActive, onTapSearch, onClearSearch
            )
        )

        val catScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        val catRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 4))
        }
        StickerCategory.entries.forEach { cat ->
            val selected = cat == selectedCategory && query.isEmpty()
            catRow.addView(TextView(context).apply {
                text = cat.label
                textSize = 11f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) palette.pillActiveText else palette.pillInactiveText)
                background = roundedBg(
                    if (selected) palette.pillActiveBg else palette.pillInactiveBg,
                    palette.border,
                    14f,
                    context
                )
                setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(context, 4) }
                setOnClickListener { onSelectCategory(cat) }
            })
        }
        catScroll.addView(catRow)
        root.addView(catScroll)

        val items = StickerCatalog.filter(selectedCategory, query, recent, favorites)
        val gridHeightDp = if (searchActive) 104 else 178
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, gridHeightDp)
            )
        }

        if (items.isEmpty()) {
            scroll.addView(TextView(context).apply {
                text = when (selectedCategory) {
                    StickerCategory.FAVORITES -> "Long-press a sticker to save it to Favorites."
                    StickerCategory.RECENT -> "Your recently shared stickers appear here."
                    else -> "No stickers found."
                }
                setTextColor(palette.textSecondary)
                textSize = 12.5f
                gravity = Gravity.CENTER
                setPadding(dp(context, 16), dp(context, 24), dp(context, 16), dp(context, 24))
            })
        } else {
            scroll.addView(
                buildGridRows(
                    context = context,
                    items = items,
                    columns = 4,
                    rowHeightDp = 76,
                    spacingDp = 3
                ) { item ->
                    val card = FrameLayout(context).apply {
                        background = roundedBg(palette.keyBackground, palette.border, 10f, context)
                        setOnClickListener { onSelectSticker(item) }
                        setOnLongClickListener {
                            onToggleFavorite(item.id)
                            true
                        }
                    }

                    if (item.drawableRes != null) {
                        card.addView(ImageView(context).apply {
                            setImageResource(item.drawableRes)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            contentDescription = item.label
                            setPadding(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 4))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        })
                    } else {
                        card.addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setPadding(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 4))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            addView(TextView(context).apply {
                                text = item.badgeText ?: item.label
                                setTextColor(palette.textPrimary)
                                textSize = if ((item.badgeText ?: "").length > 8) 11f else 13f
                                typeface = Typeface.DEFAULT_BOLD
                                gravity = Gravity.CENTER
                                maxLines = 2
                            })
                            item.badgeSubtext?.let { sub ->
                                addView(TextView(context).apply {
                                    text = sub
                                    setTextColor(palette.textSecondary)
                                    textSize = 8.5f
                                    gravity = Gravity.CENTER
                                })
                            }
                        })
                    }

                    if (item.id in favorites) {
                        card.addView(TextView(context).apply {
                            text = "★"
                            setTextColor(palette.textPrimary)
                            textSize = 11f
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.TOP or Gravity.END
                            ).apply {
                                setMargins(0, dp(context, 2), dp(context, 4), 0)
                            }
                        })
                    }
                    card
                }
            )
        }
        root.addView(scroll)
        return root
    }

    fun buildGifPanel(
        context: Context,
        palette: ImePalette,
        scope: CoroutineScope,
        query: String,
        searchActive: Boolean,
        state: GifSearchResult?,
        isLoading: Boolean,
        onTapSearch: () -> Unit,
        onClearSearch: () -> Unit,
        onSubmitSearch: () -> Unit,
        onSelectGif: (GifItem) -> Unit,
        onOpenSettings: () -> Unit,
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }

        val searchBtn = TextView(context).apply {
            text = "Search"
            setTextColor(palette.pillActiveText)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBg(palette.pillActiveBg, null, 6f, context)
            setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5))
            setOnClickListener { onSubmitSearch() }
        }
        root.addView(makeHeaderBar(context, palette, "GIF Search", onBack, searchBtn))
        root.addView(
            makeSearchBar(
                context, palette, "Search GIFs (Tenor / GIPHY)…",
                query, searchActive, onTapSearch, onClearSearch
            )
        )

        val contentHeightDp = if (searchActive) 104 else 196
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, contentHeightDp)
            )
        }

        when {
            state is GifSearchResult.NotConfigured -> {
                scroll.addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 20), dp(context, 18), dp(context, 20), dp(context, 18))

                    addView(TextView(context).apply {
                        text = "No GIF Provider Configured"
                        setTextColor(palette.textPrimary)
                        textSize = 14f
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                    })
                    addView(TextView(context).apply {
                        text = "To protect privacy, GIF search stays off until you add your own Tenor or GIPHY API key in Settings. Regular typing is never sent."
                        setTextColor(palette.textSecondary)
                        textSize = 11.5f
                        gravity = Gravity.CENTER
                        setPadding(0, dp(context, 8), 0, dp(context, 12))
                    })
                    addView(TextView(context).apply {
                        text = "Open GIF Settings"
                        setTextColor(palette.pillActiveText)
                        textSize = 12f
                        typeface = Typeface.DEFAULT_BOLD
                        background = roundedBg(palette.pillActiveBg, null, 8f, context)
                        setPadding(dp(context, 16), dp(context, 9), dp(context, 16), dp(context, 9))
                        setOnClickListener { onOpenSettings() }
                    })
                })
            }
            isLoading -> {
                scroll.addView(TextView(context).apply {
                    text = "Searching GIFs…"
                    setTextColor(palette.textSecondary)
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 16), dp(context, 36), dp(context, 16), dp(context, 36))
                })
            }
            state is GifSearchResult.Error -> {
                scroll.addView(TextView(context).apply {
                    text = state.message
                    setTextColor(palette.textSecondary)
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 16), dp(context, 28), dp(context, 16), dp(context, 28))
                })
            }
            state is GifSearchResult.Success && state.items.isEmpty() -> {
                scroll.addView(TextView(context).apply {
                    text = "No GIFs found. Try another search term."
                    setTextColor(palette.textSecondary)
                    textSize = 12.5f
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 16), dp(context, 28), dp(context, 16), dp(context, 28))
                })
            }
            state is GifSearchResult.Success -> {
                scroll.addView(
                    buildGridRows(
                        context = context,
                        items = state.items,
                        columns = 3,
                        rowHeightDp = 78,
                        spacingDp = 3
                    ) { gif ->
                        val frame = FrameLayout(context).apply {
                            background = roundedBg(palette.keyBackground, palette.border, 8f, context)
                            setOnClickListener { onSelectGif(gif) }
                        }
                        val image = ImageView(context).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            contentDescription = gif.title
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                        val badge = TextView(context).apply {
                            text = "GIF"
                            textSize = 9f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(palette.pillActiveText)
                            background = roundedBg(palette.pillActiveBg, null, 4f, context)
                            setPadding(dp(context, 4), dp(context, 1), dp(context, 4), dp(context, 1))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.BOTTOM or Gravity.START
                            ).apply { setMargins(dp(context, 4), 0, 0, dp(context, 4)) }
                        }
                        frame.addView(image)
                        frame.addView(badge)

                        scope.launch(Dispatchers.IO) {
                            val bmp: Bitmap? = try {
                                URL(gif.previewUrl).openStream().use { BitmapFactory.decodeStream(it) }
                            } catch (_: Exception) {
                                null
                            }
                            if (bmp != null) {
                                withContext(Dispatchers.Main) { image.setImageBitmap(bmp) }
                            }
                        }
                        frame
                    }
                )
            }
            else -> {
                scroll.addView(TextView(context).apply {
                    text = "Tap Search to load trending GIFs."
                    setTextColor(palette.textSecondary)
                    textSize = 12.5f
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 16), dp(context, 28), dp(context, 16), dp(context, 28))
                })
            }
        }

        root.addView(scroll)
        return root
    }

    fun buildClipboardPanel(
        context: Context,
        palette: ImePalette,
        items: List<ClipboardEntity>,
        clipboardEnabled: Boolean,
        onInsert: (String) -> Unit,
        onTogglePin: (ClipboardEntity) -> Unit,
        onDelete: (ClipboardEntity) -> Unit,
        onClearUnpinned: () -> Unit,
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }

        val clearBtn = TextView(context).apply {
            text = "Clear"
            setTextColor(palette.textPrimary)
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBg(palette.specialKeyBackground, palette.border, 6f, context)
            setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5))
            setOnClickListener { onClearUnpinned() }
        }
        root.addView(makeHeaderBar(context, palette, "Clipboard", onBack, if (items.isNotEmpty()) clearBtn else null))

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 210)
            )
        }

        if (!clipboardEnabled) {
            scroll.addView(TextView(context).apply {
                text = "Clipboard history is paused in Settings."
                setTextColor(palette.textSecondary)
                textSize = 12.5f
                gravity = Gravity.CENTER
                setPadding(dp(context, 16), dp(context, 36), dp(context, 16), dp(context, 36))
            })
        } else if (items.isEmpty()) {
            scroll.addView(TextView(context).apply {
                text = "Copied text will appear here locally. Password fields are never recorded."
                setTextColor(palette.textSecondary)
                textSize = 12.5f
                gravity = Gravity.CENTER
                setPadding(dp(context, 20), dp(context, 36), dp(context, 20), dp(context, 36))
            })
        } else {
            val list = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 8))
            }
            items.forEach { entity ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(palette.keyBackground, palette.border, 8f, context)
                    setPadding(dp(context, 10), dp(context, 8), dp(context, 6), dp(context, 8))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(context, 5) }
                    setOnClickListener { onInsert(entity.content) }
                }

                row.addView(TextView(context).apply {
                    text = entity.content
                    setTextColor(palette.textPrimary)
                    textSize = 12.5f
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })

                row.addView(TextView(context).apply {
                    text = if (entity.pinned) "★" else "☆"
                    setTextColor(palette.textPrimary)
                    textSize = 16f
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 10), dp(context, 4), dp(context, 6), dp(context, 4))
                    setOnClickListener { onTogglePin(entity) }
                })

                row.addView(TextView(context).apply {
                    text = "✕"
                    setTextColor(palette.textSecondary)
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 6), dp(context, 4), dp(context, 8), dp(context, 4))
                    setOnClickListener { onDelete(entity) }
                })

                list.addView(row)
            }
            scroll.addView(list)
        }
        root.addView(scroll)
        return root
    }

    fun buildVoicePanel(
        context: Context,
        palette: ImePalette,
        selectedLanguage: KeyboardLanguage,
        hasMicPermission: Boolean,
        isListening: Boolean,
        statusText: String,
        onSelectLanguage: (KeyboardLanguage) -> Unit,
        onToggleListening: () -> Unit,
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(palette.background)
            setPadding(0, 0, 0, dp(context, 12))
        }
        root.addView(makeHeaderBar(context, palette, "Voice Typing", onBack))

        val langRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(context, 8), dp(context, 6), dp(context, 8), dp(context, 6))
        }
        KeyboardLanguage.entries.forEach { lang ->
            val active = lang == selectedLanguage
            langRow.addView(TextView(context).apply {
                text = lang.nativeName
                textSize = 11.5f
                typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (active) palette.pillActiveText else palette.pillInactiveText)
                background = roundedBg(
                    if (active) palette.pillActiveBg else palette.pillInactiveBg,
                    palette.border,
                    14f,
                    context
                )
                setPadding(dp(context, 12), dp(context, 6), dp(context, 12), dp(context, 6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(dp(context, 4), 0, dp(context, 4), 0) }
                setOnClickListener { onSelectLanguage(lang) }
            })
        }
        root.addView(langRow)

        val micBtn = TextView(context).apply {
            text = when {
                !hasMicPermission -> "GRANT MIC"
                isListening -> "STOP"
                else -> "TAP TO SPEAK"
            }
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (isListening) palette.pillActiveText else palette.textPrimary)
            gravity = Gravity.CENTER
            background = roundedBg(
                if (isListening) palette.pillActiveBg else palette.specialKeyBackground,
                palette.textPrimary,
                32f,
                context
            )
            setPadding(dp(context, 28), dp(context, 16), dp(context, 28), dp(context, 16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 12) }
            setOnClickListener { onToggleListening() }
        }
        root.addView(micBtn)

        root.addView(TextView(context).apply {
            text = statusText
            setTextColor(palette.textSecondary)
            textSize = 11.5f
            gravity = Gravity.CENTER
            setPadding(dp(context, 20), dp(context, 12), dp(context, 20), dp(context, 4))
        })

        if (selectedLanguage == KeyboardLanguage.SORANI) {
            root.addView(TextView(context).apply {
                text = "Note: Kurdish Sorani (ckb-IQ) recognition depends on your device's installed speech service."
                setTextColor(palette.textSecondary)
                textSize = 10.5f
                gravity = Gravity.CENTER
                setPadding(dp(context, 20), dp(context, 2), dp(context, 20), dp(context, 4))
            })
        }

        return root
    }
}
