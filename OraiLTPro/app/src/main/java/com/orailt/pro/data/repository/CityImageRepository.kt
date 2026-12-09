package com.orailt.pro.data.repository

import android.content.Context
import coil.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * One shared source for city thumbnails and the home-screen background.
 * Wikimedia requires an identifiable User-Agent for both API and image-file requests.
 */
object CityImageRepository {
    private const val USER_AGENT =
        "OraiLTPro/1.0 (https://github.com/regimantaslemezis-stack/orai)"
    private val cache = ConcurrentHashMap<String, String>()
    private val slots = Semaphore(2)
    private val http = OkHttpClient.Builder()
        .callTimeout(18, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", USER_AGENT)
                .header("Api-User-Agent", USER_AGENT)
                .build()
            chain.proceed(request)
        }
        .build()

    @Volatile private var sharedImageLoader: ImageLoader? = null

    fun imageLoader(context: Context): ImageLoader {
        return sharedImageLoader ?: synchronized(this) {
            sharedImageLoader ?: ImageLoader.Builder(context.applicationContext)
                .okHttpClient { http }
                .crossfade(true)
                .build()
                .also { sharedImageLoader = it }
        }
    }

    suspend fun imageUrl(cityName: String): String? = withContext(Dispatchers.IO) {
        cache[cityName]?.let { return@withContext it }
        slots.withPermit {
            cache[cityName]?.let { return@withPermit it }
            val found = findCityImage(cityName)
            if (found != null) cache[cityName] = found
            found
        }
    }

    private fun findCityImage(cityName: String): String? {
        val englishTitle = when (cityName) {
            "Klaipėda" -> "Klaipeda"
            "Šiauliai" -> "Siauliai"
            "Panevėžys" -> "Panevezys"
            "Marijampolė" -> "Marijampole"
            "Mažeikiai" -> "Mazeikiai"
            else -> cityName
        }

        val wikiUrl = "https://en.wikipedia.org/w/api.php?action=query&format=json&redirects=1" +
            "&prop=pageimages&piprop=thumbnail&pithumbsize=720&titles=" +
            URLEncoder.encode(englishTitle, "UTF-8")
        val wikiImage = requestJson(wikiUrl)?.let { json ->
            val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return@let null
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val image = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
                if (image.startsWith("https://")) return@let image
            }
            null
        }
        if (wikiImage != null) return wikiImage

        for (query in listOf("$cityName Lithuania", "$cityName Lithuania city")) {
            val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search" +
                "&gsrsearch=" + URLEncoder.encode(query, "UTF-8") +
                "&gsrnamespace=6&gsrlimit=10&prop=imageinfo&iiprop=url&iiurlwidth=720&format=json"
            val json = requestJson(url) ?: continue
            val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: continue
            val candidates = mutableListOf<Pair<Int, String>>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val title = page.optString("title")
                val normalized = title.lowercase(Locale.ROOT)
                if (listOf("flag", "coat of arms", "logo", "map", "herb", "seal").any { it in normalized }) continue
                if (!listOf(".jpg", ".jpeg", ".png", ".webp").any { normalized.endsWith(it) }) continue
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val image = info.optString("thumburl").ifBlank { info.optString("url") }
                if (!image.startsWith("https://")) continue
                val token = cityName.lowercase(Locale.ROOT).replace(" ", "_")
                val score = (if (token in normalized) 3 else 0) +
                    (if ("lithuania" in normalized) 2 else 0) +
                    (if (listOf("city", "panorama", "view").any { it in normalized }) 1 else 0)
                candidates.add(score to image)
            }
            candidates.maxByOrNull { it.first }?.second?.let { return it }
        }
        return null
    }

    private fun requestJson(url: String): JSONObject? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null
            else JSONObject(response.body?.string().orEmpty())
        }
    }.getOrNull()
}
