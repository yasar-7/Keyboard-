package com.example.ime.panel

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import coil.load
import com.example.core.model.KeyboardConfig
import com.example.core.model.KeyboardMode
import com.example.core.model.LanguageMode
import com.example.core.model.OneHandedMode
import com.example.core.model.SonicTheme
import com.example.core.model.ThemeJsonSerializer
import com.example.data.gif.GifCategory
import com.example.data.gif.GifItem
import com.example.data.gif.GifLoadState
import com.example.data.local.ClipboardEntity
import com.example.data.local.SnippetEntity
import com.example.data.media.EmojiCategory
import com.example.data.media.EmojiEntry
import com.example.data.media.StickerItem
import com.example.data.media.StickerPack

enum class ImePanelType {
  NONE,
  MORE_MENU,
  EMOJI,
  GIF,
  STICKERS,
  CLIPBOARD,
  TEXT_EDIT,
  RESIZE_LAYOUT,
  THEME_PICKER,
}

enum class MoreMenuAction(val title: String, val icon: String) {
  EMOJI("Emoji", "☺"),
  STICKERS("Stickers", "✦"),
  GIF_SEARCH("GIF Search", "GIF"),
  CLIPBOARD("Clipboard", "📋"),
  KEYBOARD_SIZE("Keyboard Size", "⤢"),
  FLOATING_MODE("Floating", "❐"),
  SETTINGS("Settings", "⚙"),
  AUTOFILL("Autofill", "🔑"),
  LANGUAGES("Languages", "🌐"),
  THEMES("Themes", "🎨"),
  ONE_HANDED("One-Handed", "✋"),
  TEXT_EDIT("Text Edit", "↔"),
}

enum class TextEditAction {
  LEFT,
  RIGHT,
  UP,
  DOWN,
  WORD_LEFT,
  WORD_RIGHT,
  HOME,
  END,
  TOGGLE_SELECT,
  SELECT_ALL,
  COPY,
  CUT,
  PASTE,
  UNDO_AUTOCORRECT,
}

class SonicPanelHostView(context: Context) : FrameLayout(context) {
  interface Listener {
    fun onClosePanel()
    fun onMoreAction(action: MoreMenuAction)
    fun onEmojiSelected(emoji: String)
    fun onEmojiFavoriteToggle(emoji: String)
    fun onEmojiBackspace()
    fun onSearchFocusRequested(panelType: ImePanelType, currentQuery: String)
    fun onGifCategorySelected(category: GifCategory, showRecents: Boolean, showFavorites: Boolean)
    fun onGifInsertConfirmed(item: GifItem)
    fun onGifFavoriteToggle(item: GifItem)
    fun onStickerInsertConfirmed(item: StickerItem)
    fun onStickerFavoriteToggle(item: StickerItem)
    fun onClipboardPaste(entry: ClipboardEntity)
    fun onClipboardPinToggle(entry: ClipboardEntity)
    fun onClipboardDelete(entry: ClipboardEntity)
    fun onClipboardClearAll()
    fun onSnippetInsert(snippet: SnippetEntity)
    fun onTextEditAction(action: TextEditAction)
    fun onTextEditInsertSymbol(symbol: String)
    fun onUpdateConfig(transform: (KeyboardConfig) -> KeyboardConfig)
    fun onResetFloatingPosition()
    fun onThemeSelected(themeId: String)
    fun onOpenMainAppSection(route: String)
  }

  var listener: Listener? = null

  private val contentContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
  private val previewOverlay = FrameLayout(context).apply { visibility = GONE }

  private var selectedEmojiCategory = EmojiCategory.SMILEYS
  private var selectedGifCategory = GifCategory.TRENDING
  private var gifViewMode = "CATEGORY" // CATEGORY, RECENTS, FAVORITES
  private var selectedStickerTab = 0
  private var clipboardTab = "HISTORY" // HISTORY, SNIPPETS
  private var activeSearchQuery = ""
  private var isSelectingText = false

  init {
    addView(contentContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    addView(previewOverlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
  }

  fun setSearchQuery(query: String) {
    activeSearchQuery = query
  }

  fun renderPanel(
    type: ImePanelType,
    theme: SonicTheme,
    config: KeyboardConfig,
    incognito: Boolean,
    emojis: List<EmojiEntry>,
    favoriteEmojis: Set<String>,
    gifState: GifLoadState,
    recentGifs: List<GifItem>,
    favoriteGifs: List<GifItem>,
    stickerPacks: List<StickerPack>,
    recentStickerIds: List<String>,
    favoriteStickerIds: Set<String>,
    clipboardItems: List<ClipboardEntity>,
    snippets: List<SnippetEntity>,
    allThemes: List<SonicTheme>,
    searchQuery: String,
    isMiniKeyboardSearchActive: Boolean,
  ) {
    activeSearchQuery = searchQuery
    previewOverlay.visibility = GONE
    contentContainer.removeAllViews()

    val bgColor =
      if (incognito) 0xFF120B21.toInt()
      else ThemeJsonSerializer.parseColorSafe(theme.backgroundColorHex, 0xFF0B1220.toInt())
    val cardColor = ThemeJsonSerializer.parseColorSafe(theme.keyColorHex, 0xFF1D2A42.toInt())
    val textColor = ThemeJsonSerializer.parseColorSafe(theme.keyTextColorHex, Color.WHITE)
    val subColor = ThemeJsonSerializer.parseColorSafe(theme.secondaryTextColorHex, Color.LTGRAY)
    val accentColor =
      if (incognito) 0xFFA78BFA.toInt()
      else ThemeJsonSerializer.parseColorSafe(theme.accentKeyColorHex, Color.CYAN)

    setBackgroundColor(withAlpha(bgColor, 245))

    when (type) {
      ImePanelType.NONE -> return
      ImePanelType.MORE_MENU ->
        renderMoreMenu(cardColor, textColor, accentColor, config)
      ImePanelType.EMOJI ->
        renderEmojiPanel(
          emojis,
          favoriteEmojis,
          cardColor,
          textColor,
          subColor,
          accentColor,
          isMiniKeyboardSearchActive,
        )
      ImePanelType.GIF ->
        renderGifPanel(
          gifState,
          recentGifs,
          favoriteGifs,
          cardColor,
          textColor,
          subColor,
          accentColor,
          isMiniKeyboardSearchActive,
        )
      ImePanelType.STICKERS ->
        renderStickersPanel(
          stickerPacks,
          recentStickerIds,
          favoriteStickerIds,
          cardColor,
          textColor,
          subColor,
          accentColor,
          isMiniKeyboardSearchActive,
        )
      ImePanelType.CLIPBOARD ->
        renderClipboardPanel(
          clipboardItems,
          snippets,
          incognito,
          cardColor,
          textColor,
          subColor,
          accentColor,
          isMiniKeyboardSearchActive,
        )
      ImePanelType.TEXT_EDIT ->
        renderTextEditPanel(cardColor, textColor, accentColor)
      ImePanelType.RESIZE_LAYOUT ->
        renderResizePanel(config, cardColor, textColor, subColor, accentColor)
      ImePanelType.THEME_PICKER ->
        renderThemePicker(allThemes, config.activeThemeId, cardColor, textColor, subColor, accentColor)
    }
  }

  private fun buildPanelHeader(
    title: String,
    textColor: Int,
    accentColor: Int,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null,
  ): LinearLayout {
    return LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(dp(10), dp(6), dp(10), dp(4))

      addView(
        TextView(context).apply {
          text = "← Keys"
          textSize = 12.5f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(accentColor)
          setPadding(dp(8), dp(4), dp(10), dp(4))
          setOnClickListener { listener?.onClosePanel() }
        },
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
      )

      addView(
        TextView(context).apply {
          text = title
          textSize = 14f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(textColor)
          gravity = Gravity.CENTER
        },
        LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
      )

      if (extraActionLabel != null && onExtraAction != null) {
        addView(
          TextView(context).apply {
            text = extraActionLabel
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener { onExtraAction() }
          },
          LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
      }
    }
  }

  private fun buildSearchBarRow(
    panelType: ImePanelType,
    hint: String,
    cardColor: Int,
    textColor: Int,
    subColor: Int,
    accentColor: Int,
    isMiniKeyboardActive: Boolean,
  ): LinearLayout {
    return LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(dp(10), dp(2), dp(10), dp(6))

      val bar = TextView(context).apply {
        text =
          if (activeSearchQuery.isBlank()) "🔍 $hint"
          else "🔍 $activeSearchQuery"
        textSize = 13f
        setTextColor(if (activeSearchQuery.isBlank()) subColor else textColor)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
          cornerRadius = dp(10).toFloat()
          setColor(cardColor)
          if (isMiniKeyboardActive) setStroke(dp(1), accentColor)
        }
        setOnClickListener { listener?.onSearchFocusRequested(panelType, activeSearchQuery) }
      }
      addView(bar, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
    }
  }

  private fun renderMoreMenu(
    cardColor: Int,
    textColor: Int,
    accentColor: Int,
    config: KeyboardConfig,
  ) {
    contentContainer.addView(buildPanelHeader("SONIC Tools", textColor, accentColor))

    val scroll = ScrollView(context)
    val grid = GridLayout(context).apply {
      columnCount = 4
      setPadding(dp(8), dp(4), dp(8), dp(8))
    }

    for (action in MoreMenuAction.entries) {
      val subtitle =
        when (action) {
          MoreMenuAction.FLOATING_MODE -> if (config.floatingEnabled) "ON" else "OFF"
          MoreMenuAction.ONE_HANDED -> config.oneHandedMode.label
          else -> null
        }

      val tile = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(4), dp(10), dp(4), dp(10))
        background = GradientDrawable().apply {
          cornerRadius = dp(12).toFloat()
          setColor(cardColor)
        }
        setOnClickListener { listener?.onMoreAction(action) }

        addView(
          TextView(context).apply {
            text = action.icon
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(accentColor)
          }
        )
        addView(
          TextView(context).apply {
            text = action.title
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setTextColor(textColor)
            setPadding(0, dp(3), 0, 0)
          }
        )
        if (subtitle != null) {
          addView(
            TextView(context).apply {
              text = subtitle
              textSize = 9.5f
              gravity = Gravity.CENTER
              setTextColor(accentColor)
            }
          )
        }
      }

      val lp = GridLayout.LayoutParams().apply {
        width = 0
        height = GridLayout.LayoutParams.WRAP_CONTENT
        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
        setMargins(dp(4), dp(4), dp(4), dp(4))
      }
      grid.addView(tile, lp)
    }

    scroll.addView(grid)
    contentContainer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  private fun renderEmojiPanel(
    emojis: List<EmojiEntry>,
    favorites: Set<String>,
    cardColor: Int,
    textColor: Int,
    subColor: Int,
    accentColor: Int,
    isMiniKeyboardActive: Boolean,
  ) {
    contentContainer.addView(
      buildPanelHeader("Emoji", textColor, accentColor, "⌫") { listener?.onEmojiBackspace() }
    )
    contentContainer.addView(
      buildSearchBarRow(
        ImePanelType.EMOJI,
        "Search emojis (tap to type)",
        cardColor,
        textColor,
        subColor,
        accentColor,
        isMiniKeyboardActive,
      )
    )

    // Category tabs
    val catScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
    val catRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(dp(8), 0, dp(8), dp(4))
    }
    for (cat in EmojiCategory.entries) {
      val selected = cat == selectedEmojiCategory && activeSearchQuery.isBlank()
      catRow.addView(
        TextView(context).apply {
          text = "${cat.icon} ${cat.label}"
          textSize = 11.5f
          setTextColor(if (selected) accentColor else subColor)
          setPadding(dp(8), dp(4), dp(8), dp(4))
          background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(if (selected) withAlpha(accentColor, 36) else Color.TRANSPARENT)
          }
          setOnClickListener {
            selectedEmojiCategory = cat
            activeSearchQuery = ""
            listener?.onSearchFocusRequested(ImePanelType.EMOJI, "__CATEGORY_REFRESH__")
          }
        }
      )
    }
    catScroll.addView(catRow)
    contentContainer.addView(catScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

    val filtered =
      if (activeSearchQuery.isNotBlank()) emojis
      else {
        when (selectedEmojiCategory) {
          EmojiCategory.FAVORITES -> emojis
          else -> emojis
        }
      }

    val scroll = ScrollView(context)
    val grid = GridLayout(context).apply {
      columnCount = 8
      setPadding(dp(8), dp(4), dp(8), dp(8))
    }
    for (entry in filtered) {
      val tv = TextView(context).apply {
        text = entry.char
        textSize = 23f
        gravity = Gravity.CENTER
        setPadding(dp(2), dp(6), dp(2), dp(6))
        if (favorites.contains(entry.char) && selectedEmojiCategory == EmojiCategory.FAVORITES) {
          background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(withAlpha(accentColor, 26))
          }
        }
        setOnClickListener { listener?.onEmojiSelected(entry.char) }
        setOnLongClickListener {
          listener?.onEmojiFavoriteToggle(entry.char)
          true
        }
      }
      grid.addView(
        tv,
        GridLayout.LayoutParams().apply {
          width = 0
          columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
        },
      )
    }
    scroll.addView(grid)
    contentContainer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  fun getSelectedEmojiCategory(): EmojiCategory = selectedEmojiCategory

  private fun renderGifPanel(
    gifState: GifLoadState,
    recentGifs: List<GifItem>,
    favoriteGifs: List<GifItem>,
    cardColor: Int,
    textColor: Int,
    subColor: Int,
    accentColor: Int,
    isMiniKeyboardActive: Boolean,
  ) {
    contentContainer.addView(buildPanelHeader("GIFs (GIPHY)", textColor, accentColor))
    contentContainer.addView(
      buildSearchBarRow(
        ImePanelType.GIF,
        "Search GIFs (tap to type)",
        cardColor,
        textColor,
        subColor,
        accentColor,
        isMiniKeyboardActive,
      )
    )

    val catScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
    val catRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(dp(8), 0, dp(8), dp(4))
    }

    fun addCatChip(label: String, active: Boolean, onClick: () -> Unit) {
      catRow.addView(
        TextView(context).apply {
          text = label
          textSize = 11.5f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(if (active) accentColor else subColor)
          setPadding(dp(10), dp(4), dp(10), dp(4))
          background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(if (active) withAlpha(accentColor, 36) else cardColor)
          }
          setOnClickListener { onClick() }
        },
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) },
      )
    }

    addCatChip("Recent", gifViewMode == "RECENTS") {
      gifViewMode = "RECENTS"
      listener?.onGifCategorySelected(selectedGifCategory, showRecents = true, showFavorites = false)
    }
    addCatChip("★ Favs", gifViewMode == "FAVORITES") {
      gifViewMode = "FAVORITES"
      listener?.onGifCategorySelected(selectedGifCategory, showRecents = false, showFavorites = true)
    }
    for (cat in GifCategory.entries) {
      addCatChip(cat.label, gifViewMode == "CATEGORY" && selectedGifCategory == cat) {
        gifViewMode = "CATEGORY"
        selectedGifCategory = cat
        listener?.onGifCategorySelected(cat, showRecents = false, showFavorites = false)
      }
    }
    catScroll.addView(catRow)
    contentContainer.addView(catScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

    val bodyContainer = FrameLayout(context)
    val itemsToShow: List<GifItem>? =
      when (gifViewMode) {
        "RECENTS" -> recentGifs
        "FAVORITES" -> favoriteGifs
        else -> (gifState as? GifLoadState.Ready)?.items
      }

    when {
      gifViewMode == "CATEGORY" && gifState is GifLoadState.Loading -> {
        bodyContainer.addView(
          ProgressBar(context),
          FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER),
        )
      }
      gifViewMode == "CATEGORY" && gifState is GifLoadState.MissingApiKey -> {
        bodyContainer.addView(
          LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(
              TextView(context).apply {
                text = "GIF API Key Needed"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
                gravity = Gravity.CENTER
              }
            )
            addView(
              TextView(context).apply {
                text = gifState.message
                textSize = 12f
                setTextColor(subColor)
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(8))
              }
            )
            addView(
              Button(context).apply {
                text = "Open GIF Settings"
                setOnClickListener { listener?.onOpenMainAppSection("gif_stickers") }
              }
            )
          }
        )
      }
      gifViewMode == "CATEGORY" && gifState is GifLoadState.Error -> {
        bodyContainer.addView(
          LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(
              TextView(context).apply {
                text = gifState.message
                textSize = 12.5f
                setTextColor(subColor)
                gravity = Gravity.CENTER
              }
            )
            addView(
              Button(context).apply {
                text = "Retry"
                setOnClickListener {
                  listener?.onGifCategorySelected(selectedGifCategory, false, false)
                }
              }
            )
          }
        )
      }
      itemsToShow.isNullOrEmpty() -> {
        bodyContainer.addView(
          TextView(context).apply {
            text = "No GIFs yet in this section."
            textSize = 13f
            setTextColor(subColor)
            gravity = Gravity.CENTER
          },
          FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
      }
      else -> {
        val scroll = ScrollView(context)
        val grid = GridLayout(context).apply {
          columnCount = 3
          setPadding(dp(6), dp(4), dp(6), dp(8))
        }
        for (gif in itemsToShow) {
          val thumb = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
              cornerRadius = dp(8).toFloat()
              setColor(cardColor)
            }
            clipToOutline = true
            load(gif.previewUrl) { crossfade(false) }
            setOnClickListener {
              showGifPreviewModal(gif, favoriteGifs.any { it.id == gif.id }, cardColor, textColor, accentColor)
            }
          }
          grid.addView(
            thumb,
            GridLayout.LayoutParams().apply {
              width = 0
              height = dp(86)
              columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
              setMargins(dp(3), dp(3), dp(3), dp(3))
            },
          )
        }
        scroll.addView(grid)
        bodyContainer.addView(scroll, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
      }
    }

    contentContainer.addView(bodyContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  private fun showGifPreviewModal(
    gif: GifItem,
    isFav: Boolean,
    cardColor: Int,
    textColor: Int,
    accentColor: Int,
  ) {
    previewOverlay.removeAllViews()
    previewOverlay.setBackgroundColor(0xE6060A14.toInt())
    previewOverlay.visibility = VISIBLE

    val box = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER
      setPadding(dp(14), dp(10), dp(14), dp(10))
      background = GradientDrawable().apply {
        cornerRadius = dp(14).toFloat()
        setColor(cardColor)
      }

      addView(
        ImageView(context).apply {
          scaleType = ImageView.ScaleType.FIT_CENTER
          load(gif.fullGifUrl)
        },
        LayoutParams(dp(200), dp(125)),
      )
      addView(
        TextView(context).apply {
          text = gif.title
          textSize = 12f
          maxLines = 1
          ellipsize = TextUtils.TruncateAt.END
          setTextColor(textColor)
          setPadding(0, dp(6), 0, dp(8))
        }
      )
      addView(
        LinearLayout(context).apply {
          orientation = LinearLayout.HORIZONTAL
          gravity = Gravity.CENTER
          addView(
            Button(context).apply {
              text = "Close"
              setOnClickListener { previewOverlay.visibility = GONE }
            }
          )
          addView(
            Button(context).apply {
              text = if (isFav) "★ Saved" else "☆ Fav"
              setOnClickListener {
                listener?.onGifFavoriteToggle(gif)
                text = if (text == "★ Saved") "☆ Fav" else "★ Saved"
              }
            }
          )
          addView(
            Button(context).apply {
              text = "Insert GIF"
              setBackgroundColor(accentColor)
              setTextColor(Color.BLACK)
              setOnClickListener {
                previewOverlay.visibility = GONE
                listener?.onGifInsertConfirmed(gif)
              }
            }
          )
        }
      )
    }

    previewOverlay.addView(
      box,
      FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
    )
  }

  private fun renderStickersPanel(
    packs: List<StickerPack>,
    recentIds: List<String>,
    favoriteIds: Set<String>,
    cardColor: Int,
    textColor: Int,
    subColor: Int,
    accentColor: Int,
    isMiniKeyboardActive: Boolean,
  ) {
    contentContainer.addView(
      buildPanelHeader("Stickers", textColor, accentColor, "+ Custom") {
        listener?.onOpenMainAppSection("gif_stickers")
      }
    )
    contentContainer.addView(
      buildSearchBarRow(
        ImePanelType.STICKERS,
        "Search stickers",
        cardColor,
        textColor,
        subColor,
        accentColor,
        isMiniKeyboardActive,
      )
    )

    val allStickers = packs.flatMap { it.stickers }
    val tabScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
    val tabRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(dp(8), 0, dp(8), dp(4))
    }
    val tabs = mutableListOf<Pair<String, List<StickerItem>>>()
    packs.forEach { tabs.add(it.name to it.stickers) }
    tabs.add("Recent" to recentIds.mapNotNull { id -> allStickers.firstOrNull { it.id == id } })
    tabs.add("★ Favs" to allStickers.filter { it.id in favoriteIds })

    if (selectedStickerTab > tabs.lastIndex) selectedStickerTab = 0
    tabs.forEachIndexed { idx, (label, _) ->
      val active = idx == selectedStickerTab && activeSearchQuery.isBlank()
      tabRow.addView(
        TextView(context).apply {
          text = label
          textSize = 11.5f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(if (active) accentColor else subColor)
          setPadding(dp(10), dp(4), dp(10), dp(4))
          background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(if (active) withAlpha(accentColor, 36) else cardColor)
          }
          setOnClickListener {
            selectedStickerTab = idx
            activeSearchQuery = ""
            listener?.onSearchFocusRequested(ImePanelType.STICKERS, "__TAB_REFRESH__")
          }
        },
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) },
      )
    }
    tabScroll.addView(tabRow)
    contentContainer.addView(tabScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

    val items =
      if (activeSearchQuery.isNotBlank()) {
        val q = activeSearchQuery.lowercase()
        allStickers.filter { it.title.lowercase().contains(q) || it.keywords.lowercase().contains(q) }
      } else {
        tabs.getOrNull(selectedStickerTab)?.second.orEmpty()
      }

    if (items.isEmpty()) {
      contentContainer.addView(
        TextView(context).apply {
          text = "No stickers found."
          textSize = 13f
          setTextColor(subColor)
          gravity = Gravity.CENTER
        },
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f),
      )
      return
    }

    val scroll = ScrollView(context)
    val grid = GridLayout(context).apply {
      columnCount = 3
      setPadding(dp(8), dp(4), dp(8), dp(8))
    }
    for (sticker in items) {
      val tile = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(6), dp(8), dp(6), dp(8))
        background = GradientDrawable().apply {
          cornerRadius = dp(12).toFloat()
          setColor(cardColor)
        }
        setOnClickListener {
          showStickerPreviewModal(sticker, sticker.id in favoriteIds, cardColor, textColor, accentColor)
        }

        if (sticker.drawableResId != null) {
          addView(
            ImageView(context).apply {
              scaleType = ImageView.ScaleType.CENTER_CROP
              setImageResource(sticker.drawableResId)
              clipToOutline = true
            },
            LayoutParams(dp(62), dp(62)),
          )
        } else {
          addView(
            TextView(context).apply {
              text = sticker.badgeEmoji
              textSize = 26f
              gravity = Gravity.CENTER
            }
          )
          addView(
            TextView(context).apply {
              text = sticker.badgeLabel.ifBlank { sticker.title }
              textSize = 10.5f
              typeface = Typeface.DEFAULT_BOLD
              gravity = Gravity.CENTER
              setTextColor(
                runCatching { Color.parseColor(sticker.primaryHex) }.getOrDefault(accentColor)
              )
            }
          )
        }
        addView(
          TextView(context).apply {
            text = sticker.title
            textSize = 10.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(textColor)
            setPadding(0, dp(3), 0, 0)
          }
        )
      }
      grid.addView(
        tile,
        GridLayout.LayoutParams().apply {
          width = 0
          columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
          setMargins(dp(4), dp(4), dp(4), dp(4))
        },
      )
    }
    scroll.addView(grid)
    contentContainer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  private fun showStickerPreviewModal(
    sticker: StickerItem,
    isFav: Boolean,
    cardColor: Int,
    textColor: Int,
    accentColor: Int,
  ) {
    previewOverlay.removeAllViews()
    previewOverlay.setBackgroundColor(0xE6060A14.toInt())
    previewOverlay.visibility = VISIBLE

    val box = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER
      setPadding(dp(16), dp(12), dp(16), dp(12))
      background = GradientDrawable().apply {
        cornerRadius = dp(14).toFloat()
        setColor(cardColor)
      }

      if (sticker.drawableResId != null) {
        addView(
          ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(BitmapFactory.decodeResource(resources, sticker.drawableResId))
          },
          LayoutParams(dp(120), dp(120)),
        )
      } else {
        addView(
          TextView(context).apply {
            text = "${sticker.badgeEmoji}\n${sticker.badgeLabel}"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(accentColor)
          }
        )
      }

      addView(
        TextView(context).apply {
          text = sticker.title
          textSize = 13f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(textColor)
          setPadding(0, dp(6), 0, dp(8))
        }
      )

      addView(
        LinearLayout(context).apply {
          orientation = LinearLayout.HORIZONTAL
          gravity = Gravity.CENTER
          addView(
            Button(context).apply {
              text = "Close"
              setOnClickListener { previewOverlay.visibility = GONE }
            }
          )
          addView(
            Button(context).apply {
              text = if (isFav) "★ Saved" else "☆ Fav"
              setOnClickListener {
                listener?.onStickerFavoriteToggle(sticker)
                text = if (text == "★ Saved") "☆ Fav" else "★ Saved"
              }
            }
          )
          addView(
            Button(context).apply {
              text = "Insert"
              setBackgroundColor(accentColor)
              setTextColor(Color.BLACK)
              setOnClickListener {
                previewOverlay.visibility = GONE
                listener?.onStickerInsertConfirmed(sticker)
              }
            }
          )
        }
      )
    }

    previewOverlay.addView(
      box,
      FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
    )
  }

  private fun renderClipboardPanel(
    items: List<ClipboardEntity>,
    snippets: List<SnippetEntity>,
    incognito: Boolean,
    cardColor: Int,
    textColor: Int,
    subColor: Int,
    accentColor: Int,
    isMiniKeyboardActive: Boolean,
  ) {
    contentContainer.addView(
      buildPanelHeader("Clipboard", textColor, accentColor, "Clear All") {
        listener?.onClipboardClearAll()
      }
    )

    if (incognito) {
      contentContainer.addView(
        TextView(context).apply {
          text = "🕶 Incognito active — new copies are NOT recorded."
          textSize = 11.5f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(0xFFC4B5FD.toInt())
          setPadding(dp(12), dp(4), dp(12), dp(4))
        }
      )
    }

    contentContainer.addView(
      buildSearchBarRow(
        ImePanelType.CLIPBOARD,
        "Search clipboard & snippets",
        cardColor,
        textColor,
        subColor,
        accentColor,
        isMiniKeyboardActive,
      )
    )

    // History vs Snippets tabs
    val tabRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(dp(10), 0, dp(10), dp(4))
      addView(
        TextView(context).apply {
          text = "History (${items.size})"
          textSize = 12f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(if (clipboardTab == "HISTORY") accentColor else subColor)
          setPadding(dp(10), dp(4), dp(10), dp(4))
          setOnClickListener {
            clipboardTab = "HISTORY"
            listener?.onSearchFocusRequested(ImePanelType.CLIPBOARD, "__TAB_REFRESH__")
          }
        }
      )
      addView(
        TextView(context).apply {
          text = "Snippets (${snippets.size})"
          textSize = 12f
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(if (clipboardTab == "SNIPPETS") accentColor else subColor)
          setPadding(dp(10), dp(4), dp(10), dp(4))
          setOnClickListener {
            clipboardTab = "SNIPPETS"
            listener?.onSearchFocusRequested(ImePanelType.CLIPBOARD, "__TAB_REFRESH__")
          }
        }
      )
    }
    contentContainer.addView(tabRow)

    val scroll = ScrollView(context)
    val list = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(10), dp(2), dp(10), dp(8))
    }

    if (clipboardTab == "SNIPPETS") {
      val filteredSnippets =
        if (activeSearchQuery.isBlank()) snippets
        else snippets.filter {
          it.shortcut.contains(activeSearchQuery, true) || it.expansion.contains(activeSearchQuery, true)
        }
      if (filteredSnippets.isEmpty()) {
        list.addView(
          TextView(context).apply {
            text = "No snippets saved yet. Add shortcuts in Settings → Suggestions."
            textSize = 12.5f
            setTextColor(subColor)
            setPadding(dp(6), dp(16), dp(6), dp(16))
          }
        )
      } else {
        for (snip in filteredSnippets) {
          val row = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
              cornerRadius = dp(10).toFloat()
              setColor(cardColor)
            }
            setOnClickListener { listener?.onSnippetInsert(snip) }
            addView(
              TextView(context).apply {
                text = "/${snip.shortcut}"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(accentColor)
              }
            )
            addView(
              TextView(context).apply {
                text = snip.expansion
                textSize = 13f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(textColor)
              }
            )
          }
          list.addView(
            row,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) },
          )
        }
      }
    } else {
      val filtered =
        if (activeSearchQuery.isBlank()) items
        else items.filter { it.content.contains(activeSearchQuery, ignoreCase = true) }
      if (filtered.isEmpty()) {
        list.addView(
          TextView(context).apply {
            text = "Clipboard history is empty."
            textSize = 12.5f
            setTextColor(subColor)
            setPadding(dp(6), dp(16), dp(6), dp(16))
          }
        )
      } else {
        for (entry in filtered) {
          val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
              cornerRadius = dp(10).toFloat()
              setColor(cardColor)
            }
            addView(
              TextView(context).apply {
                text = entry.content
                textSize = 12.5f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(textColor)
                setOnClickListener { listener?.onClipboardPaste(entry) }
              },
              LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
            )
            addView(
              TextView(context).apply {
                text = if (entry.pinned) "📌" else "📍"
                textSize = 15f
                setPadding(dp(8), dp(4), dp(6), dp(4))
                setOnClickListener { listener?.onClipboardPinToggle(entry) }
              }
            )
            addView(
              TextView(context).apply {
                text = "✕"
                textSize = 14f
                setTextColor(subColor)
                setPadding(dp(6), dp(4), dp(6), dp(4))
                setOnClickListener { listener?.onClipboardDelete(entry) }
              }
            )
          }
          list.addView(
            row,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) },
          )
        }
      }
    }
    scroll.addView(list)
    contentContainer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  private fun renderTextEditPanel(cardColor: Int, textColor: Int, accentColor: Int) {
    contentContainer.addView(buildPanelHeader("Text Editing Tools", textColor, accentColor))

    val body = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(10), dp(4), dp(10), dp(8))
    }

    fun editBtn(label: String, active: Boolean = false, onClick: () -> Unit): TextView {
      return TextView(context).apply {
        text = label
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(if (active) Color.BLACK else textColor)
        setPadding(dp(6), dp(11), dp(6), dp(11))
        background = GradientDrawable().apply {
          cornerRadius = dp(10).toFloat()
          setColor(if (active) accentColor else cardColor)
        }
        setOnClickListener { onClick() }
      }
    }

    // Row 1: Navigation + Select
    val row1 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    val row1Items =
      listOf(
        "⇤ Word" to { listener?.onTextEditAction(TextEditAction.WORD_LEFT) },
        "↑" to { listener?.onTextEditAction(TextEditAction.UP) },
        "Word ⇥" to { listener?.onTextEditAction(TextEditAction.WORD_RIGHT) },
        (if (isSelectingText) "Selecting ✓" else "Select") to {
          isSelectingText = !isSelectingText
          listener?.onTextEditAction(TextEditAction.TOGGLE_SELECT)
        },
      )
    row1Items.forEach { (label, fn) ->
      row1.addView(
        editBtn(label, label.startsWith("Selecting"), { fn() }),
        LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) },
      )
    }
    body.addView(row1, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

    // Row 2: D-pad Left/Down/Right + Home/End
    val row2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    listOf(
      "Home" to TextEditAction.HOME,
      "←" to TextEditAction.LEFT,
      "↓" to TextEditAction.DOWN,
      "→" to TextEditAction.RIGHT,
      "End" to TextEditAction.END,
    ).forEach { (label, act) ->
      row2.addView(
        editBtn(label) { listener?.onTextEditAction(act) },
        LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) },
      )
    }
    body.addView(row2, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

    // Row 3: Select All, Cut, Copy, Paste, Undo
    val row3 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    listOf(
      "All" to TextEditAction.SELECT_ALL,
      "Cut" to TextEditAction.CUT,
      "Copy" to TextEditAction.COPY,
      "Paste" to TextEditAction.PASTE,
      "↩ Fix" to TextEditAction.UNDO_AUTOCORRECT,
    ).forEach { (label, act) ->
      row3.addView(
        editBtn(label) { listener?.onTextEditAction(act) },
        LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) },
      )
    }
    body.addView(row3, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

    // Row 4: Quick punctuation shortcuts
    val punctRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("@", ".com", "_", "-", "/", "!", "?").forEach { sym ->
      punctRow.addView(
        editBtn(sym) { listener?.onTextEditInsertSymbol(sym) },
        LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) },
      )
    }
    body.addView(punctRow)

    contentContainer.addView(body, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  private fun renderResizePanel(
    config: KeyboardConfig,
    cardColor: Int,
    textColor: Int,
    subColor: Int,
    accentColor: Int,
  ) {
    contentContainer.addView(
      buildPanelHeader("Size, Mode & Floating", textColor, accentColor, "Reset") {
        listener?.onResetFloatingPosition()
        listener?.onUpdateConfig {
          it.copy(
            portraitHeightDp = 278,
            widthPercent = 100,
            keyHeightDp = 46,
            oneHandedMode = OneHandedMode.OFF,
            floatingEnabled = false,
          )
        }
      }
    )

    val scroll = ScrollView(context)
    val col = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(12), dp(4), dp(12), dp(10))
    }

    fun addSlider(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
      col.addView(
        TextView(context).apply {
          text = "$label: $value"
          textSize = 12f
          setTextColor(textColor)
        }
      )
      col.addView(
        SeekBar(context).apply {
          this.max = max - min
          progress = (value - min).coerceIn(0, max - min)
          setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
              override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) onChange(min + p)
              }
              override fun onStartTrackingTouch(sb: SeekBar?) {}
              override fun onStopTrackingTouch(sb: SeekBar?) {}
            }
          )
        }
      )
    }

    addSlider("Key Height (dp)", config.keyHeightDp, 34, 62) { v ->
      listener?.onUpdateConfig { it.copy(keyHeightDp = v) }
    }
    addSlider("Width (%)", config.widthPercent, 75, 100) { v ->
      listener?.onUpdateConfig { it.copy(widthPercent = v) }
    }

    // Mode & Floating chips
    val modeRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(0, dp(6), 0, dp(6))
    }
    for (m in KeyboardMode.entries) {
      val active = config.globalMode == m
      modeRow.addView(
        TextView(context).apply {
          text = m.label.split(" ").first()
          textSize = 11.5f
          gravity = Gravity.CENTER
          typeface = Typeface.DEFAULT_BOLD
          setTextColor(if (active) Color.BLACK else textColor)
          setPadding(dp(8), dp(8), dp(8), dp(8))
          background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(if (active) accentColor else cardColor)
          }
          setOnClickListener { listener?.onUpdateConfig { it.copy(globalMode = m) } }
        },
        LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) },
      )
    }
    col.addView(modeRow)

    val layoutRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(0, dp(4), 0, dp(4))
    }
    val toggles =
      listOf(
        (if (config.floatingEnabled) "Floating: ON" else "Floating: OFF") to {
          listener?.onUpdateConfig { it.copy(floatingEnabled = !it.floatingEnabled) }
        },
        "1-Hand: ${config.oneHandedMode.label}" to {
          val next =
            when (config.oneHandedMode) {
              OneHandedMode.OFF -> OneHandedMode.RIGHT
              OneHandedMode.RIGHT -> OneHandedMode.LEFT
              OneHandedMode.LEFT -> OneHandedMode.OFF
            }
          listener?.onUpdateConfig { it.copy(oneHandedMode = next) }
        },
        (if (config.numberRowEnabled) "Nums: ON" else "Nums: OFF") to {
          listener?.onUpdateConfig { it.copy(numberRowEnabled = !it.numberRowEnabled) }
        },
      )
    toggles.forEach { (label, fn) ->
      layoutRow.addView(
        TextView(context).apply {
          text = label
          textSize = 11f
          gravity = Gravity.CENTER
          setTextColor(subColor)
          setPadding(dp(6), dp(8), dp(6), dp(8))
          background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(cardColor)
          }
          setOnClickListener { fn() }
        },
        LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) },
      )
    }
    col.addView(layoutRow)

    scroll.addView(col)
    contentContainer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  private fun renderThemePicker(
    allThemes: List<SonicTheme>,
    activeThemeId: String,
    cardColor: Int,
    textColor: Int,
    subColor: Int,
    accentColor: Int,
  ) {
    contentContainer.addView(
      buildPanelHeader("Live Themes", textColor, accentColor, "Studio") {
        listener?.onOpenMainAppSection("themes")
      }
    )

    val scroll = ScrollView(context)
    val grid = GridLayout(context).apply {
      columnCount = 2
      setPadding(dp(8), dp(4), dp(8), dp(8))
    }
    for (t in allThemes) {
      val selected = t.id == activeThemeId
      val tBg = ThemeJsonSerializer.parseColorSafe(t.backgroundColorHex, cardColor)
      val tAcc = ThemeJsonSerializer.parseColorSafe(t.accentKeyColorHex, accentColor)
      val tTxt = ThemeJsonSerializer.parseColorSafe(t.keyTextColorHex, textColor)

      val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(10), dp(10), dp(10), dp(10))
        background = GradientDrawable().apply {
          cornerRadius = dp(10).toFloat()
          setColor(tBg)
          setStroke(dp(if (selected) 2 else 1), if (selected) accentColor else withAlpha(tAcc, 90))
        }
        setOnClickListener { listener?.onThemeSelected(t.id) }

        addView(
          TextView(context).apply {
            text = if (selected) "✓ ${t.name}" else t.name
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(tTxt)
          }
        )
        addView(
          TextView(context).apply {
            text = t.subtitle.ifBlank { t.keyShape.label }
            textSize = 10f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(withAlpha(tTxt, 175))
          }
        )
      }

      grid.addView(
        card,
        GridLayout.LayoutParams().apply {
          width = 0
          columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
          setMargins(dp(4), dp(4), dp(4), dp(4))
        },
      )
    }
    scroll.addView(grid)
    contentContainer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
  private fun withAlpha(color: Int, alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
}
