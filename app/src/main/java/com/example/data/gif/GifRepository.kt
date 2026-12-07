package com.example.data.gif

import android.content.Context
import com.example.BuildConfig
import com.example.data.prefs.SonicPreferencesRepository
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class GifItem(
  val id: String,
  val title: String,
  val previewUrl: String,
  val fullGifUrl: String,
  val width: Int = 200,
  val height: Int = 150,
)

enum class GifCategory(val label: String, val queryTerm: String) {
  TRENDING("Trending", ""),
  POPULAR("Popular", "viral"),
  REACTIONS("Reactions", "reaction"),
  MEMES("Memes", "meme"),
  HAPPY("Happy", "happy"),
  LOVE("Love", "love"),
  SAD("Sad", "sad"),
  GAMING("Gaming", "gg gaming"),
  TAMIL("Tamil Vibes", "tamil mass"),
}

@JsonClass(generateAdapter = true)
data class GiphyResponse(val data: List<GiphyGifDto> = emptyList())

@JsonClass(generateAdapter = true)
data class GiphyGifDto(
  val id: String,
  val title: String = "",
  val images: GiphyImagesDto,
)

@JsonClass(generateAdapter = true)
data class GiphyImagesDto(
  @Json(name = "fixed_width_small") val fixedWidthSmall: GiphyRenditionDto? = null,
  @Json(name = "fixed_width") val fixedWidth: GiphyRenditionDto? = null,
  @Json(name = "downsized") val downsized: GiphyRenditionDto? = null,
)

@JsonClass(generateAdapter = true)
data class GiphyRenditionDto(
  val url: String = "",
  val width: String? = null,
  val height: String? = null,
)

interface GiphyApiService {
  @GET("v1/gifs/trending")
  suspend fun trending(
    @Query("api_key") apiKey: String,
    @Query("limit") limit: Int = 24,
    @Query("rating") rating: String = "pg-13",
  ): GiphyResponse

  @GET("v1/gifs/search")
  suspend fun search(
    @Query("api_key") apiKey: String,
    @Query("q") query: String,
    @Query("limit") limit: Int = 24,
    @Query("rating") rating: String = "pg-13",
  ): GiphyResponse
}

sealed class GifLoadState {
  data object Idle : GifLoadState()

  data object Loading : GifLoadState()

  data class Ready(val items: List<GifItem>) : GifLoadState()

  data class MissingApiKey(val message: String) : GifLoadState()

  data class Error(val message: String) : GifLoadState()
}

class GifRepository(
  private val context: Context,
  private val prefsRepo: SonicPreferencesRepository,
) {
  private val gifCacheDir =
    File(context.applicationContext.cacheDir, "rich_media/gifs").apply { mkdirs() }
  private val metaFile = File(context.applicationContext.filesDir, "gif_saved.json")

  private val okHttp =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .build()

  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val api: GiphyApiService =
    Retrofit.Builder()
      .baseUrl("https://api.giphy.com/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(GiphyApiService::class.java)

  private val _recents = MutableStateFlow<List<GifItem>>(emptyList())
  val recents: StateFlow<List<GifItem>> = _recents.asStateFlow()

  private val _favorites = MutableStateFlow<List<GifItem>>(emptyList())
  val favorites: StateFlow<List<GifItem>> = _favorites.asStateFlow()

  private val memoryCache = LinkedHashMap<String, List<GifItem>>(12, 0.75f, true)

  init {
    loadSavedMeta()
  }

  fun isApiKeyConfigured(): Boolean {
    val key = BuildConfig.GIPHY_API_KEY.trim()
    return key.isNotEmpty() && key != "MY_GIPHY_API_KEY"
  }

  suspend fun fetchTrending(): GifLoadState = fetchByCategory(GifCategory.TRENDING)

  suspend fun fetchByCategory(category: GifCategory): GifLoadState {
    return if (category == GifCategory.TRENDING) {
      fetchInternal(cacheKey = "__trending__", query = null)
    } else {
      fetchInternal(cacheKey = "cat:${category.name}", query = category.queryTerm)
    }
  }

  suspend fun searchGifs(query: String): GifLoadState {
    val clean = query.trim()
    if (clean.isEmpty()) return fetchTrending()
    return fetchInternal(cacheKey = "q:$clean", query = clean)
  }

  private suspend fun fetchInternal(cacheKey: String, query: String?): GifLoadState {
    if (!isApiKeyConfigured()) {
      return GifLoadState.MissingApiKey(
        "Configure GIPHY_API_KEY in AI Studio Secrets to enable live GIF search."
      )
    }
    synchronized(memoryCache) {
      memoryCache[cacheKey]?.let { return GifLoadState.Ready(it) }
    }

    return withContext(Dispatchers.IO) {
      runCatching {
          val key = BuildConfig.GIPHY_API_KEY.trim()
          val rating = prefsRepo.snapshot.gifSafeSearch
          val response =
            if (query == null) api.trending(apiKey = key, rating = rating)
            else api.search(apiKey = key, query = query, rating = rating)
          val mapped =
            response.data.mapNotNull { dto ->
              val preview =
                dto.images.fixedWidthSmall?.url?.takeIf { it.isNotBlank() }
                  ?: dto.images.fixedWidth?.url?.takeIf { it.isNotBlank() }
                  ?: return@mapNotNull null
              val full =
                dto.images.downsized?.url?.takeIf { it.isNotBlank() }
                  ?: dto.images.fixedWidth?.url?.takeIf { it.isNotBlank() }
                  ?: preview
              GifItem(
                id = dto.id,
                title = dto.title.ifBlank { "GIF" },
                previewUrl = preview,
                fullGifUrl = full,
                width = dto.images.fixedWidth?.width?.toIntOrNull() ?: 200,
                height = dto.images.fixedWidth?.height?.toIntOrNull() ?: 150,
              )
            }
          synchronized(memoryCache) {
            if (memoryCache.size >= 16) {
              val firstKey = memoryCache.keys.firstOrNull()
              if (firstKey != null) memoryCache.remove(firstKey)
            }
            memoryCache[cacheKey] = mapped
          }
          GifLoadState.Ready(mapped)
        }
        .getOrElse { err ->
          GifLoadState.Error(err.localizedMessage ?: "Unable to load GIFs. Check connection.")
        }
    }
  }

  suspend fun downloadGifToCache(item: GifItem): File? =
    withContext(Dispatchers.IO) {
      val safeId = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
      val target = File(gifCacheDir, "$safeId.gif")
      if (target.exists() && target.length() > 0L) return@withContext target

      pruneDiskCacheIfNeeded()

      runCatching {
          val req = Request.Builder().url(item.fullGifUrl).build()
          okHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val bytes = resp.body?.bytes() ?: return@runCatching null
            target.writeBytes(bytes)
            target
          }
        }
        .getOrNull()
    }

  fun recordRecent(item: GifItem, isIncognito: Boolean) {
    if (isIncognito) return
    val updated = (listOf(item) + _recents.value.filterNot { it.id == item.id }).take(24)
    _recents.value = updated
    persistSavedMeta()
  }

  fun toggleFavorite(item: GifItem) {
    val exists = _favorites.value.any { it.id == item.id }
    val updated =
      if (exists) _favorites.value.filterNot { it.id == item.id }
      else (listOf(item) + _favorites.value).take(40)
    _favorites.value = updated
    persistSavedMeta()
  }

  fun isFavorite(id: String): Boolean = _favorites.value.any { it.id == id }

  fun clearCache(): Long {
    synchronized(memoryCache) { memoryCache.clear() }
    var freed = 0L
    gifCacheDir.listFiles()?.forEach { file ->
      freed += file.length()
      file.delete()
    }
    return freed
  }

  private fun pruneDiskCacheIfNeeded() {
    val files = gifCacheDir.listFiles()?.sortedBy { it.lastModified() } ?: return
    var totalSize = files.sumOf { it.length() }
    val maxBytes = 18L * 1024L * 1024L // 18 MB cap for Realme 8 5G friendly storage
    for (file in files) {
      if (totalSize <= maxBytes) break
      val len = file.length()
      if (file.delete()) totalSize -= len
    }
  }

  private fun loadSavedMeta() {
    if (!metaFile.exists()) return
    runCatching {
      val obj = JSONObject(metaFile.readText())
      _recents.value = parseGifArray(obj.optJSONArray("recents"))
      _favorites.value = parseGifArray(obj.optJSONArray("favorites"))
    }
  }

  private fun persistSavedMeta() {
    runCatching {
      val obj =
        JSONObject().apply {
          put("recents", toJsonArray(_recents.value))
          put("favorites", toJsonArray(_favorites.value))
        }
      metaFile.writeText(obj.toString())
    }
  }

  private fun parseGifArray(arr: JSONArray?): List<GifItem> {
    if (arr == null) return emptyList()
    val list = mutableListOf<GifItem>()
    for (i in 0 until arr.length()) {
      val o = arr.optJSONObject(i) ?: continue
      list.add(
        GifItem(
          id = o.optString("id"),
          title = o.optString("title", "GIF"),
          previewUrl = o.optString("previewUrl"),
          fullGifUrl = o.optString("fullGifUrl"),
          width = o.optInt("width", 200),
          height = o.optInt("height", 150),
        )
      )
    }
    return list
  }

  private fun toJsonArray(items: List<GifItem>): JSONArray {
    val arr = JSONArray()
    items.forEach { g ->
      arr.put(
        JSONObject().apply {
          put("id", g.id)
          put("title", g.title)
          put("previewUrl", g.previewUrl)
          put("fullGifUrl", g.fullGifUrl)
          put("width", g.width)
          put("height", g.height)
        }
      )
    }
    return arr
  }
}
