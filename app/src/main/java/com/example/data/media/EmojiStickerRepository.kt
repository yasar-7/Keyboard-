package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import com.example.R
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class EmojiEntry(
  val char: String,
  val keywords: String,
  val category: EmojiCategory,
)

enum class EmojiCategory(val label: String, val icon: String) {
  RECENT("Recent", "🕒"),
  FREQUENT("Frequent", "⭐"),
  FAVORITES("Favorites", "❤️"),
  SMILEYS("Smileys", "😀"),
  GESTURES("Gestures", "👍"),
  HEARTS("Hearts", "🩵"),
  GAMING("Gaming & Vibes", "🎮"),
  FOOD("Food", "🍛"),
  TRAVEL("Travel", "🚀"),
  SYMBOLS("Symbols", "✨"),
}

data class StickerItem(
  val id: String,
  val title: String,
  val packId: String,
  val keywords: String,
  @DrawableRes val drawableResId: Int? = null,
  val badgeEmoji: String = "",
  val badgeLabel: String = "",
  val primaryHex: String = "#06B6D4",
  val secondaryHex: String = "#0F172A",
  val customImagePath: String? = null,
)

data class StickerPack(
  val id: String,
  val name: String,
  val subtitle: String,
  val isCustom: Boolean = false,
  val stickers: List<StickerItem>,
)

class EmojiStickerRepository(private val context: Context) {
  private val metaFile = File(context.applicationContext.filesDir, "emoji_sticker_meta.json")
  private val customStickerDir =
    File(context.applicationContext.filesDir, "custom_stickers").apply { mkdirs() }
  private val richCacheDir =
    File(context.applicationContext.cacheDir, "rich_media/stickers").apply { mkdirs() }

  private val _recentEmojis = MutableStateFlow<List<String>>(listOf("😂", "❤️", "🔥", "👍", "🙏", "😎", "🥳", "⚡"))
  val recentEmojis: StateFlow<List<String>> = _recentEmojis.asStateFlow()

  private val _frequentCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
  private val _favoriteEmojis = MutableStateFlow<Set<String>>(setOf("🔥", "❤️", "⚡", "🙏"))
  val favoriteEmojis: StateFlow<Set<String>> = _favoriteEmojis.asStateFlow()

  private val _recentStickers = MutableStateFlow<List<String>>(emptyList())
  val recentStickers: StateFlow<List<String>> = _recentStickers.asStateFlow()

  private val _favoriteStickers = MutableStateFlow<Set<String>>(setOf("sonic_gg", "sonic_fire"))
  val favoriteStickers: StateFlow<Set<String>> = _favoriteStickers.asStateFlow()

  private val _customStickers = MutableStateFlow<List<StickerItem>>(emptyList())
  val customStickers: StateFlow<List<StickerItem>> = _customStickers.asStateFlow()

  init {
    loadMeta()
  }

  val allEmojis: List<EmojiEntry> = buildEmojiCatalog()

  fun getBuiltInStickerPacks(): List<StickerPack> {
    val sonicPack =
      StickerPack(
        id = "sonic_core",
        name = "SONIC Liquid",
        subtitle = "High-contrast esports & glass badges",
        stickers =
          listOf(
            StickerItem(
              id = "sonic_gg",
              title = "GG Pro",
              packId = "sonic_core",
              keywords = "gg game gaming pro win esports",
              drawableResId = R.drawable.img_sticker_gg,
            ),
            StickerItem(
              id = "sonic_fire",
              title = "Hyper Flame",
              packId = "sonic_core",
              keywords = "fire lit flame hype mass energy",
              drawableResId = R.drawable.img_sticker_fire,
            ),
            StickerItem(
              id = "sonic_heart",
              title = "Glass Heart",
              packId = "sonic_core",
              keywords = "heart love crystal glass cute",
              drawableResId = R.drawable.img_sticker_heart,
            ),
            StickerItem(
              id = "sonic_clutch",
              title = "CLUTCH!",
              packId = "sonic_core",
              keywords = "clutch win gaming mvp",
              badgeEmoji = "⚡",
              badgeLabel = "CLUTCH!",
              primaryHex = "#22D3EE",
              secondaryHex = "#0B162C",
            ),
            StickerItem(
              id = "sonic_booyah",
              title = "BOOYAH!",
              packId = "sonic_core",
              keywords = "booyah free fire win victory",
              badgeEmoji = "🏆",
              badgeLabel = "BOOYAH!",
              primaryHex = "#F59E0B",
              secondaryHex = "#1A1205",
            ),
          ),
      )

    val tanglishPack =
      StickerPack(
        id = "tanglish_vibes",
        name = "Tanglish Vibes",
        subtitle = "Everyday Tamil-English expression stickers",
        stickers =
          listOf(
            StickerItem(
              id = "tg_semma",
              title = "Semma!",
              packId = "tanglish_vibes",
              keywords = "semma super mass tamil awesome",
              badgeEmoji = "🔥",
              badgeLabel = "SEMMA!",
              primaryHex = "#F97316",
              secondaryHex = "#1E1008",
            ),
            StickerItem(
              id = "tg_vanakkam",
              title = "Vanakkam",
              packId = "tanglish_vibes",
              keywords = "vanakkam hello namaste tamil greet",
              badgeEmoji = "🙏",
              badgeLabel = "VANAKKAM",
              primaryHex = "#34D399",
              secondaryHex = "#071D17",
            ),
            StickerItem(
              id = "tg_machi",
              title = "Machi!",
              packId = "tanglish_vibes",
              keywords = "machi machan bro friend da",
              badgeEmoji = "😎",
              badgeLabel = "MACHI!",
              primaryHex = "#38BDF8",
              secondaryHex = "#0A1829",
            ),
            StickerItem(
              id = "tg_veralevel",
              title = "Vera Level",
              packId = "tanglish_vibes",
              keywords = "vera level mass ultimate",
              badgeEmoji = "🚀",
              badgeLabel = "VERA LEVEL",
              primaryHex = "#A78BFA",
              secondaryHex = "#160F29",
            ),
            StickerItem(
              id = "tg_seri",
              title = "Seri Ok",
              packId = "tanglish_vibes",
              keywords = "seri ok okay done",
              badgeEmoji = "👌",
              badgeLabel = "SERI OK",
              primaryHex = "#2DD4BF",
              secondaryHex = "#091E1C",
            ),
          ),
      )

    val packs = mutableListOf(sonicPack, tanglishPack)
    val custom = _customStickers.value
    if (custom.isNotEmpty()) {
      packs.add(
        StickerPack(
          id = "custom_pack",
          name = "My Stickers",
          subtitle = "Your custom sticker pack",
          isCustom = true,
          stickers = custom,
        )
      )
    }
    return packs
  }

  fun allStickers(): List<StickerItem> = getBuiltInStickerPacks().flatMap { it.stickers }

  fun searchStickers(query: String): List<StickerItem> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return allStickers()
    return allStickers().filter {
      it.title.lowercase().contains(q) || it.keywords.lowercase().contains(q)
    }
  }

  fun getEmojisForCategory(category: EmojiCategory): List<EmojiEntry> {
    return when (category) {
      EmojiCategory.RECENT ->
        _recentEmojis.value.map { EmojiEntry(it, "recent", EmojiCategory.RECENT) }
      EmojiCategory.FREQUENT -> {
        val sorted =
          _frequentCounts.value.entries.sortedByDescending { it.value }.map { it.key }
        val base = if (sorted.isNotEmpty()) sorted else _recentEmojis.value
        base.map { EmojiEntry(it, "frequent", EmojiCategory.FREQUENT) }
      }
      EmojiCategory.FAVORITES ->
        _favoriteEmojis.value.map { EmojiEntry(it, "favorite", EmojiCategory.FAVORITES) }
      else -> allEmojis.filter { it.category == category }
    }
  }

  fun searchEmojis(query: String): List<EmojiEntry> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return allEmojis
    return allEmojis.filter { it.keywords.contains(q) || it.char == q }
  }

  fun recordEmojiUsed(emoji: String, isIncognito: Boolean) {
    if (isIncognito) return
    _recentEmojis.value = (listOf(emoji) + _recentEmojis.value.filterNot { it == emoji }).take(32)
    val counts = _frequentCounts.value.toMutableMap()
    counts[emoji] = (counts[emoji] ?: 0) + 1
    _frequentCounts.value = counts
    saveMeta()
  }

  fun toggleFavoriteEmoji(emoji: String) {
    val set = _favoriteEmojis.value.toMutableSet()
    if (!set.add(emoji)) set.remove(emoji)
    _favoriteEmojis.value = set
    saveMeta()
  }

  fun recordStickerUsed(stickerId: String, isIncognito: Boolean) {
    if (isIncognito) return
    _recentStickers.value =
      (listOf(stickerId) + _recentStickers.value.filterNot { it == stickerId }).take(20)
    saveMeta()
  }

  fun toggleFavoriteSticker(stickerId: String) {
    val set = _favoriteStickers.value.toMutableSet()
    if (!set.add(stickerId)) set.remove(stickerId)
    _favoriteStickers.value = set
    saveMeta()
  }

  fun addCustomTextSticker(title: String, emoji: String, primaryHex: String) {
    val cleanTitle = title.trim().ifEmpty { "SONIC" }.take(16)
    val id = "custom_${System.currentTimeMillis()}"
    val item =
      StickerItem(
        id = id,
        title = cleanTitle,
        packId = "custom_pack",
        keywords = "${cleanTitle.lowercase()} custom $emoji",
        badgeEmoji = emoji.ifBlank { "⚡" },
        badgeLabel = cleanTitle.uppercase(),
        primaryHex = primaryHex,
        secondaryHex = "#0B1220",
      )
    _customStickers.value = listOf(item) + _customStickers.value
    saveMeta()
  }

  fun deleteCustomSticker(id: String) {
    _customStickers.value = _customStickers.value.filterNot { it.id == id }
    saveMeta()
  }

  /**
   * Renders or copies the sticker to a high-res PNG file in cacheDir/rich_media/stickers
   * ready for InputConnectionCompat.commitContent().
   */
  suspend fun prepareStickerPngFile(sticker: StickerItem): File? =
    withContext(Dispatchers.IO) {
      val safeId = sticker.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
      val outFile = File(richCacheDir, "$safeId.png")
      if (outFile.exists() && outFile.length() > 0L) return@withContext outFile

      runCatching {
          val bmp: Bitmap =
            if (sticker.drawableResId != null) {
              BitmapFactory.decodeResource(context.resources, sticker.drawableResId)
                ?: renderBadgeStickerBitmap(sticker)
            } else if (!sticker.customImagePath.isNullOrBlank() && File(sticker.customImagePath).exists()) {
              BitmapFactory.decodeFile(sticker.customImagePath) ?: renderBadgeStickerBitmap(sticker)
            } else {
              renderBadgeStickerBitmap(sticker)
            }
          FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
          }
          outFile
        }
        .getOrNull()
    }

  private fun renderBadgeStickerBitmap(sticker: StickerItem): Bitmap {
    val size = 512
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val primary = runCatching { Color.parseColor(sticker.primaryHex) }.getOrDefault(Color.CYAN)
    val secondary =
      runCatching { Color.parseColor(sticker.secondaryHex) }.getOrDefault(0xFF0B1220.toInt())

    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            0f,
            0f,
            size.toFloat(),
            size.toFloat(),
            secondary,
            Color.BLACK,
            Shader.TileMode.CLAMP,
          )
      }
    val rect = RectF(24f, 24f, size - 24f, size - 24f)
    canvas.drawRoundRect(rect, 96f, 96f, bgPaint)

    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 12f
        color = primary
      }
    canvas.drawRoundRect(rect, 96f, 96f, borderPaint)

    val emojiPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 175f
      }
    canvas.drawText(sticker.badgeEmoji.ifBlank { "⚡" }, size / 2f, size * 0.48f, emojiPaint)

    val labelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 62f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = Color.WHITE
      }
    canvas.drawText(sticker.badgeLabel.ifBlank { sticker.title }, size / 2f, size * 0.78f, labelPaint)
    return bmp
  }

  private fun loadMeta() {
    if (!metaFile.exists()) return
    runCatching {
      val obj = JSONObject(metaFile.readText())
      obj.optJSONArray("recentEmojis")?.let { arr ->
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) list.add(arr.getString(i))
        if (list.isNotEmpty()) _recentEmojis.value = list
      }
      obj.optJSONArray("favoriteEmojis")?.let { arr ->
        val set = mutableSetOf<String>()
        for (i in 0 until arr.length()) set.add(arr.getString(i))
        _favoriteEmojis.value = set
      }
      obj.optJSONObject("frequentCounts")?.let { countsObj ->
        val map = mutableMapOf<String, Int>()
        countsObj.keys().forEach { k -> map[k] = countsObj.optInt(k, 1) }
        _frequentCounts.value = map
      }
      obj.optJSONArray("recentStickers")?.let { arr ->
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) list.add(arr.getString(i))
        _recentStickers.value = list
      }
      obj.optJSONArray("favoriteStickers")?.let { arr ->
        val set = mutableSetOf<String>()
        for (i in 0 until arr.length()) set.add(arr.getString(i))
        _favoriteStickers.value = set
      }
      obj.optJSONArray("customStickers")?.let { arr ->
        val list = mutableListOf<StickerItem>()
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          list.add(
            StickerItem(
              id = o.getString("id"),
              title = o.getString("title"),
              packId = "custom_pack",
              keywords = o.optString("keywords", ""),
              badgeEmoji = o.optString("badgeEmoji", "⚡"),
              badgeLabel = o.optString("badgeLabel", ""),
              primaryHex = o.optString("primaryHex", "#22D3EE"),
              secondaryHex = o.optString("secondaryHex", "#0B1220"),
            )
          )
        }
        _customStickers.value = list
      }
    }
  }

  private fun saveMeta() {
    runCatching {
      val obj =
        JSONObject().apply {
          put("recentEmojis", JSONArray(_recentEmojis.value))
          put("favoriteEmojis", JSONArray(_favoriteEmojis.value.toList()))
          put(
            "frequentCounts",
            JSONObject().apply {
              _frequentCounts.value.forEach { (k, v) -> put(k, v) }
            },
          )
          put("recentStickers", JSONArray(_recentStickers.value))
          put("favoriteStickers", JSONArray(_favoriteStickers.value.toList()))
          put(
            "customStickers",
            JSONArray().apply {
              _customStickers.value.forEach { s ->
                put(
                  JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("keywords", s.keywords)
                    put("badgeEmoji", s.badgeEmoji)
                    put("badgeLabel", s.badgeLabel)
                    put("primaryHex", s.primaryHex)
                    put("secondaryHex", s.secondaryHex)
                  }
                )
              }
            },
          )
        }
      metaFile.writeText(obj.toString())
    }
  }

  private fun buildEmojiCatalog(): List<EmojiEntry> =
    listOf(
      // Smileys
      EmojiEntry("😀", "grinning happy smile face", EmojiCategory.SMILEYS),
      EmojiEntry("😃", "smile happy joy", EmojiCategory.SMILEYS),
      EmojiEntry("😄", "laugh happy grin", EmojiCategory.SMILEYS),
      EmojiEntry("😁", "beam grin teeth", EmojiCategory.SMILEYS),
      EmojiEntry("😆", "laugh lol haha", EmojiCategory.SMILEYS),
      EmojiEntry("😅", "sweat laugh relief", EmojiCategory.SMILEYS),
      EmojiEntry("🤣", "rofl laugh cry lol", EmojiCategory.SMILEYS),
      EmojiEntry("😂", "joy laugh tears lol", EmojiCategory.SMILEYS),
      EmojiEntry("🙂", "slight smile ok", EmojiCategory.SMILEYS),
      EmojiEntry("😉", "wink flirt", EmojiCategory.SMILEYS),
      EmojiEntry("😊", "blush happy warm", EmojiCategory.SMILEYS),
      EmojiEntry("😇", "angel innocent halo", EmojiCategory.SMILEYS),
      EmojiEntry("🥰", "love hearts adore", EmojiCategory.SMILEYS),
      EmojiEntry("😍", "heart eyes love", EmojiCategory.SMILEYS),
      EmojiEntry("🤩", "star struck wow", EmojiCategory.SMILEYS),
      EmojiEntry("😘", "kiss love", EmojiCategory.SMILEYS),
      EmojiEntry("😋", "yummy food delicious", EmojiCategory.SMILEYS),
      EmojiEntry("😜", "wink tongue crazy", EmojiCategory.SMILEYS),
      EmojiEntry("🤪", "zany silly goofy", EmojiCategory.SMILEYS),
      EmojiEntry("😎", "cool sunglasses mass machi", EmojiCategory.SMILEYS),
      EmojiEntry("🥳", "party celebrate birthday", EmojiCategory.SMILEYS),
      EmojiEntry("🤔", "think hmm wonder", EmojiCategory.SMILEYS),
      EmojiEntry("🫡", "salute respect", EmojiCategory.SMILEYS),
      EmojiEntry("🤫", "shh quiet secret", EmojiCategory.SMILEYS),
      EmojiEntry("😴", "sleep tired zzz", EmojiCategory.SMILEYS),
      EmojiEntry("😔", "sad pensive down", EmojiCategory.SMILEYS),
      EmojiEntry("😢", "cry sad tear", EmojiCategory.SMILEYS),
      EmojiEntry("😭", "sob cry loud", EmojiCategory.SMILEYS),
      EmojiEntry("😤", "angry huff", EmojiCategory.SMILEYS),
      EmojiEntry("😡", "mad angry rage", EmojiCategory.SMILEYS),
      EmojiEntry("🤯", "mind blown shock", EmojiCategory.SMILEYS),
      EmojiEntry("🥺", "pleading puppy eyes", EmojiCategory.SMILEYS),
      // Gestures
      EmojiEntry("👍", "thumbs up ok good seri", EmojiCategory.GESTURES),
      EmojiEntry("👎", "thumbs down bad no", EmojiCategory.GESTURES),
      EmojiEntry("👌", "ok super perfect", EmojiCategory.GESTURES),
      EmojiEntry("✌️", "peace victory two", EmojiCategory.GESTURES),
      EmojiEntry("🤞", "fingers crossed luck", EmojiCategory.GESTURES),
      EmojiEntry("🤟", "love you rock", EmojiCategory.GESTURES),
      EmojiEntry("🤙", "call me shaka", EmojiCategory.GESTURES),
      EmojiEntry("👏", "clap applause bravo", EmojiCategory.GESTURES),
      EmojiEntry("🙌", "hands celebrate praise", EmojiCategory.GESTURES),
      EmojiEntry("🙏", "pray vanakkam nandri thanks please", EmojiCategory.GESTURES),
      EmojiEntry("🤝", "handshake deal agree", EmojiCategory.GESTURES),
      EmojiEntry("💪", "muscle strong power gym", EmojiCategory.GESTURES),
      EmojiEntry("👋", "wave hi bye hello", EmojiCategory.GESTURES),
      EmojiEntry("🫶", "heart hands love", EmojiCategory.GESTURES),
      // Hearts
      EmojiEntry("❤️", "red heart love", EmojiCategory.HEARTS),
      EmojiEntry("🩷", "pink heart love", EmojiCategory.HEARTS),
      EmojiEntry("🩵", "cyan light blue heart", EmojiCategory.HEARTS),
      EmojiEntry("💙", "blue heart", EmojiCategory.HEARTS),
      EmojiEntry("💜", "purple heart", EmojiCategory.HEARTS),
      EmojiEntry("🖤", "black heart dark", EmojiCategory.HEARTS),
      EmojiEntry("🤍", "white heart pure", EmojiCategory.HEARTS),
      EmojiEntry("💔", "broken heart sad", EmojiCategory.HEARTS),
      EmojiEntry("❤️‍🔥", "heart on fire passion", EmojiCategory.HEARTS),
      EmojiEntry("💖", "sparkling heart", EmojiCategory.HEARTS),
      EmojiEntry("💘", "cupid arrow heart", EmojiCategory.HEARTS),
      // Gaming & Vibes
      EmojiEntry("🎮", "game controller gaming", EmojiCategory.GAMING),
      EmojiEntry("🕹️", "joystick arcade", EmojiCategory.GAMING),
      EmojiEntry("🏆", "trophy win champion booyah", EmojiCategory.GAMING),
      EmojiEntry("🥇", "first medal gold", EmojiCategory.GAMING),
      EmojiEntry("🎯", "target aim headshot", EmojiCategory.GAMING),
      EmojiEntry("⚡", "lightning sonic fast energy", EmojiCategory.GAMING),
      EmojiEntry("🔥", "fire lit semma mass", EmojiCategory.GAMING),
      EmojiEntry("💥", "boom explosion", EmojiCategory.GAMING),
      EmojiEntry("🚀", "rocket launch fast vera level", EmojiCategory.GAMING),
      EmojiEntry("🎧", "headphones music gaming", EmojiCategory.GAMING),
      EmojiEntry("💎", "diamond gem pro", EmojiCategory.GAMING),
      EmojiEntry("👑", "crown king queen thala", EmojiCategory.GAMING),
      // Food
      EmojiEntry("🍛", "curry biryani rice sapadu", EmojiCategory.FOOD),
      EmojiEntry("🍕", "pizza slice", EmojiCategory.FOOD),
      EmojiEntry("🍔", "burger food", EmojiCategory.FOOD),
      EmojiEntry("🍟", "fries", EmojiCategory.FOOD),
      EmojiEntry("☕", "coffee tea chai", EmojiCategory.FOOD),
      EmojiEntry("🍵", "tea green tea", EmojiCategory.FOOD),
      EmojiEntry("🍦", "ice cream dessert", EmojiCategory.FOOD),
      EmojiEntry("🎂", "birthday cake", EmojiCategory.FOOD),
      EmojiEntry("🍫", "chocolate sweet", EmojiCategory.FOOD),
      EmojiEntry("🥤", "drink juice", EmojiCategory.FOOD),
      // Travel
      EmojiEntry("🚗", "car drive", EmojiCategory.TRAVEL),
      EmojiEntry("🏍️", "bike motorcycle", EmojiCategory.TRAVEL),
      EmojiEntry("✈️", "plane flight travel", EmojiCategory.TRAVEL),
      EmojiEntry("🚆", "train metro", EmojiCategory.TRAVEL),
      EmojiEntry("🌍", "earth world globe", EmojiCategory.TRAVEL),
      EmojiEntry("🏖️", "beach vacation", EmojiCategory.TRAVEL),
      EmojiEntry("🌙", "moon night iravu", EmojiCategory.TRAVEL),
      EmojiEntry("☀️", "sun morning kaalai", EmojiCategory.TRAVEL),
      // Symbols
      EmojiEntry("✨", "sparkles magic", EmojiCategory.SYMBOLS),
      EmojiEntry("💯", "100 percent perfect", EmojiCategory.SYMBOLS),
      EmojiEntry("✅", "check done yes", EmojiCategory.SYMBOLS),
      EmojiEntry("❌", "cross no cancel", EmojiCategory.SYMBOLS),
      EmojiEntry("⭐", "star favorite", EmojiCategory.SYMBOLS),
      EmojiEntry("🔒", "lock secure privacy incognito", EmojiCategory.SYMBOLS),
      EmojiEntry("🛡️", "shield privacy protect", EmojiCategory.SYMBOLS),
      EmojiEntry("💬", "chat message", EmojiCategory.SYMBOLS),
      EmojiEntry("🎶", "music song paatu", EmojiCategory.SYMBOLS),
      EmojiEntry("🎉", "celebrate party", EmojiCategory.SYMBOLS),
    )
}
