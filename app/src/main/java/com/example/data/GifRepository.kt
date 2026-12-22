package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GifItem(
    val id: String,
    val title: String,
    val previewUrl: String,
    val fullUrl: String
)

sealed class GifSearchResult {
    data object NotConfigured : GifSearchResult()
    data class Success(val items: List<GifItem>) : GifSearchResult()
    data class Error(val message: String) : GifSearchResult()
}

/**
 * Configurable GIF provider client supporting Tenor API v2 and GIPHY API v1.
 * Never fabricates results when no API key is configured.
 * Sends ONLY the user's explicit GIF search query (never regular typing).
 */
class GifRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun searchGifs(
        query: String,
        provider: GifProviderType,
        apiKey: String,
        limit: Int = 18
    ): GifSearchResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return@withContext GifSearchResult.NotConfigured

        val trimmed = query.trim()
        val url = when (provider) {
            GifProviderType.TENOR -> {
                val keyEnc = URLEncoder.encode(cleanKey, "UTF-8")
                if (trimmed.isEmpty()) {
                    "https://tenor.googleapis.com/v2/featured?key=$keyEnc&limit=$limit&media_filter=gif,tinygif"
                } else {
                    val qEnc = URLEncoder.encode(trimmed, "UTF-8")
                    "https://tenor.googleapis.com/v2/search?q=$qEnc&key=$keyEnc&limit=$limit&media_filter=gif,tinygif"
                }
            }
            GifProviderType.GIPHY -> {
                val keyEnc = URLEncoder.encode(cleanKey, "UTF-8")
                if (trimmed.isEmpty()) {
                    "https://api.giphy.com/v1/gifs/trending?api_key=$keyEnc&limit=$limit&rating=pg"
                } else {
                    val qEnc = URLEncoder.encode(trimmed, "UTF-8")
                    "https://api.giphy.com/v1/gifs/search?api_key=$keyEnc&q=$qEnc&limit=$limit&rating=pg"
                }
            }
        }

        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext GifSearchResult.Error(
                        "Provider returned HTTP ${response.code}. Check your API key."
                    )
                }
                val items = when (provider) {
                    GifProviderType.TENOR -> parseTenor(body)
                    GifProviderType.GIPHY -> parseGiphy(body)
                }
                GifSearchResult.Success(items)
            }
        } catch (e: Exception) {
            GifSearchResult.Error(e.localizedMessage ?: "Network error while loading GIFs.")
        }
    }

    private fun parseTenor(json: String): List<GifItem> {
        val root = JSONObject(json)
        val results = root.optJSONArray("results") ?: return emptyList()
        val list = mutableListOf<GifItem>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val title = obj.optString("content_description").ifBlank { "GIF" }
            val media = obj.optJSONObject("media_formats") ?: continue
            val tiny = media.optJSONObject("tinygif")?.optString("url").orEmpty()
            val full = media.optJSONObject("gif")?.optString("url").orEmpty().ifBlank { tiny }
            if (id.isNotBlank() && tiny.isNotBlank()) {
                list.add(GifItem(id = id, title = title, previewUrl = tiny, fullUrl = full))
            }
        }
        return list
    }

    private fun parseGiphy(json: String): List<GifItem> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<GifItem>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val title = obj.optString("title").ifBlank { "GIF" }
            val images = obj.optJSONObject("images") ?: continue
            val preview = images.optJSONObject("fixed_width_small")?.optString("url").orEmpty()
                .ifBlank { images.optJSONObject("fixed_width")?.optString("url").orEmpty() }
            val full = images.optJSONObject("original")?.optString("url").orEmpty().ifBlank { preview }
            if (id.isNotBlank() && preview.isNotBlank()) {
                list.add(GifItem(id = id, title = title, previewUrl = preview, fullUrl = full))
            }
        }
        return list
    }

    suspend fun downloadGifToCache(context: Context, item: GifItem): Uri? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "gifs").apply { mkdirs() }
            val safeId = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(dir, "$safeId.gif")
            if (!file.exists()) {
                val request = Request.Builder().url(item.fullUrl).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val bytes = response.body?.bytes() ?: return@withContext null
                    FileOutputStream(file).use { it.write(bytes) }
                }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }
}
