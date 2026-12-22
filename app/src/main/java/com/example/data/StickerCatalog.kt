package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.io.FileOutputStream

enum class StickerCategory(val label: String) {
    ALL("All"),
    FAVORITES("Fav"),
    RECENT("Recent"),
    KURDISH("کوردی"),
    ARABIC("عربي"),
    GREETINGS("Hi"),
    REACTIONS("React"),
    DAILY("Daily")
}

data class StickerItem(
    val id: String,
    val label: String,
    val category: StickerCategory,
    val keywords: List<String>,
    @DrawableRes val drawableRes: Int? = null,
    val badgeText: String? = null,
    val badgeSubtext: String? = null,
    val darkBg: Boolean = true
)

object StickerCatalog {

    val all: List<StickerItem> = listOf(
        // Bundled generated die-cut PNG artwork stickers
        StickerItem(
            id = "art_hello_tea",
            label = "Hello Tea",
            category = StickerCategory.GREETINGS,
            keywords = listOf("hello", "hi", "wave", "tea", "سڵاو", "چا", "مرحباً"),
            drawableRes = R.drawable.img_sticker_hello
        ),
        StickerItem(
            id = "art_love_heart",
            label = "Heart",
            category = StickerCategory.REACTIONS,
            keywords = listOf("love", "heart", "thanks", "دڵ", "خۆشەویستی", "حب"),
            drawableRes = R.drawable.img_sticker_love
        ),
        StickerItem(
            id = "art_sunrise_peaks",
            label = "New Day",
            category = StickerCategory.DAILY,
            keywords = listOf("sun", "mountains", "newroz", "celebrate", "خۆر", "چیا", "نەورۆز", "صباح"),
            drawableRes = R.drawable.img_sticker_celebrate
        ),
        StickerItem(
            id = "art_tea_glass",
            label = "Warm Tea",
            category = StickerCategory.DAILY,
            keywords = listOf("tea", "chai", "coffee", "warm", "چا", "شاي", "قهوة"),
            drawableRes = R.drawable.img_sticker_coffee
        ),

        // Bundled offline Kurdish Sorani badge stickers
        StickerItem("ckb_slaw", "سڵاو", StickerCategory.KURDISH, listOf("slaw", "hello", "hi", "سڵاو"), badgeText = "سڵاو", badgeSubtext = "HELLO", darkBg = true),
        StickerItem("ckb_supas", "سوپاس", StickerCategory.KURDISH, listOf("supas", "thanks", "سوپاس"), badgeText = "سوپاس", badgeSubtext = "THANKS", darkBg = false),
        StickerItem("ckb_dastxosh", "دەستت خۆش", StickerCategory.KURDISH, listOf("dastxosh", "bravo", "nice", "دەستت خۆش"), badgeText = "دەستت خۆش", badgeSubtext = "WELL DONE", darkBg = true),
        StickerItem("ckb_bzhit", "بژیت", StickerCategory.KURDISH, listOf("bzhit", "cheers", "بژیت"), badgeText = "بژیت", badgeSubtext = "BRAVO", darkBg = false),
        StickerItem("ckb_basha", "باشە", StickerCategory.KURDISH, listOf("basha", "ok", "good", "باشە"), badgeText = "باشە", badgeSubtext = "OK", darkBg = true),
        StickerItem("ckb_choni", "چۆنیت؟", StickerCategory.KURDISH, listOf("choni", "how are you", "چۆنیت"), badgeText = "چۆنیت؟", badgeSubtext = "HOW R U", darkBg = false),
        StickerItem("ckb_piroz", "پیرۆزە", StickerCategory.KURDISH, listOf("piroz", "congrats", "پیرۆز"), badgeText = "پیرۆزە", badgeSubtext = "CONGRATS", darkBg = true),
        StickerItem("ckb_newroz", "نەورۆز پیرۆز", StickerCategory.KURDISH, listOf("newroz", "نەورۆز", "پیرۆز"), badgeText = "نەورۆز پیرۆز", badgeSubtext = "NEWROZ", darkBg = false),

        // Bundled offline Arabic badge stickers
        StickerItem("ar_salam", "سلام", StickerCategory.ARABIC, listOf("salam", "peace", "hello", "سلام"), badgeText = "سلام", badgeSubtext = "PEACE", darkBg = true),
        StickerItem("ar_ahlan", "أهلاً", StickerCategory.ARABIC, listOf("ahlan", "welcome", "أهلاً"), badgeText = "أهلاً", badgeSubtext = "WELCOME", darkBg = false),
        StickerItem("ar_shukran", "شكراً", StickerCategory.ARABIC, listOf("shukran", "thanks", "شكراً"), badgeText = "شكراً", badgeSubtext = "THANKS", darkBg = true),
        StickerItem("ar_mumtaz", "ممتاز", StickerCategory.ARABIC, listOf("mumtaz", "excellent", "ممتاز"), badgeText = "ممتاز", badgeSubtext = "GREAT", darkBg = false),
        StickerItem("ar_sabah", "صباح الخير", StickerCategory.ARABIC, listOf("sabah", "morning", "صباح"), badgeText = "صباح الخير", badgeSubtext = "MORNING", darkBg = true),
        StickerItem("ar_mabrook", "مبروك", StickerCategory.ARABIC, listOf("mabrook", "congrats", "مبروك"), badgeText = "مبروك", badgeSubtext = "CONGRATS", darkBg = false),

        // English Greetings & Reactions
        StickerItem("en_hello", "HELLO", StickerCategory.GREETINGS, listOf("hello", "hi", "hey"), badgeText = "HELLO", badgeSubtext = "—", darkBg = true),
        StickerItem("en_gm", "MORNING", StickerCategory.GREETINGS, listOf("good morning", "morning", "gm"), badgeText = "GOOD\nMORNING", badgeSubtext = null, darkBg = false),
        StickerItem("en_gn", "NIGHT", StickerCategory.GREETINGS, listOf("good night", "night", "sleep"), badgeText = "GOOD\nNIGHT", badgeSubtext = null, darkBg = true),
        StickerItem("en_brb", "BRB", StickerCategory.GREETINGS, listOf("brb", "right back", "soon"), badgeText = "BRB", badgeSubtext = "BE RIGHT BACK", darkBg = false),
        StickerItem("en_ok", "OK", StickerCategory.REACTIONS, listOf("ok", "okay", "yes", "sure"), badgeText = "OK.", badgeSubtext = "NOTED", darkBg = true),
        StickerItem("en_thanks", "THANKS", StickerCategory.REACTIONS, listOf("thanks", "thank you", "ty"), badgeText = "THANKS", badgeSubtext = "MUCH APPRECIATED", darkBg = false),
        StickerItem("en_nice", "NICE", StickerCategory.REACTIONS, listOf("nice", "cool", "awesome"), badgeText = "NICE!", badgeSubtext = "★", darkBg = true),
        StickerItem("en_gg", "GG", StickerCategory.REACTIONS, listOf("gg", "good game", "win"), badgeText = "GG", badgeSubtext = "GOOD GAME", darkBg = false),
        StickerItem("en_lol", "HAHA", StickerCategory.REACTIONS, listOf("lol", "haha", "funny", "laugh"), badgeText = "HAHA", badgeSubtext = "XD", darkBg = true),
        StickerItem("en_wow", "WOW", StickerCategory.REACTIONS, listOf("wow", "amazing", "omg"), badgeText = "WOW", badgeSubtext = "!!", darkBg = false),
        StickerItem("en_onmyway", "OMW", StickerCategory.DAILY, listOf("omw", "on my way", "coming"), badgeText = "ON MY\nWAY", badgeSubtext = null, darkBg = true),
        StickerItem("en_chai", "TEA TIME", StickerCategory.DAILY, listOf("tea", "coffee", "break", "chai"), badgeText = "TEA\nTIME", badgeSubtext = null, darkBg = false)
    )

    fun filter(
        category: StickerCategory,
        query: String,
        recentIds: List<String>,
        favoriteIds: Set<String>
    ): List<StickerItem> {
        val base = when (category) {
            StickerCategory.ALL -> all
            StickerCategory.FAVORITES -> all.filter { it.id in favoriteIds }
            StickerCategory.RECENT -> recentIds.mapNotNull { id -> all.find { it.id == id } }
            else -> all.filter { it.category == category }
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        return base.filter { item ->
            item.label.lowercase().contains(q) ||
                item.keywords.any { it.lowercase().contains(q) } ||
                item.category.label.lowercase().contains(q)
        }
    }

    /**
     * Renders or decodes a sticker to a crisp transparent PNG file inside cacheDir/stickers/
     * and returns its FileProvider content:// URI for safe CommitContent or Share Intent.
     */
    fun getShareableUri(context: Context, item: StickerItem): Uri? {
        return try {
            val dir = File(context.cacheDir, "stickers").apply { mkdirs() }
            val outFile = File(dir, "${item.id}.png")
            if (!outFile.exists()) {
                val bitmap = renderBitmap(context, item, 384)
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                bitmap.recycle()
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            null
        }
    }

    fun renderBitmap(context: Context, item: StickerItem, sizePx: Int): Bitmap {
        if (item.drawableRes != null) {
            val raw = BitmapFactory.decodeResource(context.resources, item.drawableRes)
            if (raw != null) {
                return if (raw.width == sizePx && raw.height == sizePx) raw
                else Bitmap.createScaledBitmap(raw, sizePx, sizePx, true).also { raw.recycle() }
            }
        }

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pad = sizePx * 0.08f
        val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)
        val radius = sizePx * 0.16f

        val bgColor = if (item.darkBg) Color.parseColor("#111111") else Color.parseColor("#FFFFFF")
        val fgColor = if (item.darkBg) Color.parseColor("#FFFFFF") else Color.parseColor("#111111")
        val borderColor = if (item.darkBg) Color.parseColor("#FFFFFF") else Color.parseColor("#111111")

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.025f
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        val text = item.badgeText ?: item.label
        val lines = text.split("\n")
        val longestLen = lines.maxOfOrNull { it.length } ?: 1
        val textSize = when {
            lines.size > 1 -> sizePx * 0.19f
            longestLen >= 9 -> sizePx * 0.145f
            longestLen >= 6 -> sizePx * 0.175f
            else -> sizePx * 0.24f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            textAlign = Paint.Align.CENTER
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val lineHeight = textSize * 1.18f
        val totalHeight = lineHeight * lines.size
        val centerY = if (item.badgeSubtext != null) sizePx * 0.48f else sizePx * 0.52f
        var baseline = centerY - totalHeight / 2f + textSize * 0.85f
        for (line in lines) {
            canvas.drawText(line, sizePx / 2f, baseline, textPaint)
            baseline += lineHeight
        }

        val sub = item.badgeSubtext
        if (!sub.isNullOrBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (item.darkBg) Color.parseColor("#B0B0B0") else Color.parseColor("#555555")
                textAlign = Paint.Align.CENTER
                this.textSize = sizePx * 0.075f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                letterSpacing = 0.12f
            }
            canvas.drawText(sub, sizePx / 2f, sizePx * 0.77f, subPaint)
        }

        return bitmap
    }
}
