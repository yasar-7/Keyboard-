package com.example.ime.panel

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.core.model.KeyboardConfig
import com.example.core.model.LanguageMode
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SonicTheme
import com.example.core.model.SuggestionItem
import com.example.core.model.SuggestionType
import com.example.core.model.ThemeJsonSerializer
import com.example.core.model.ToolbarItemId

class SonicToolbarView(context: Context) : LinearLayout(context) {
  interface Listener {
    fun onToolbarItemClicked(id: ToolbarItemId)
    fun onFloatingDragDelta(dx: Float, dy: Float)
    fun onCollapsePanelClicked()
  }

  var listener: Listener? = null

  private val scrollView = HorizontalScrollView(context).apply {
    isHorizontalScrollBarEnabled = false
    overScrollMode = OVER_SCROLL_NEVER
  }
  private val itemsRow = LinearLayout(context).apply {
    orientation = HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
  }
  private val incognitoBadge = TextView(context).apply {
    text = "🕶 INCOGNITO"
    textSize = 10.5f
    typeface = Typeface.DEFAULT_BOLD
    setPadding(dp(8), dp(3), dp(8), dp(3))
    visibility = GONE
  }
  private val dragHandle = TextView(context).apply {
    text = "⋮⋮"
    textSize = 14f
    gravity = Gravity.CENTER
    setPadding(dp(8), 0, dp(6), 0)
    visibility = GONE
  }

  private var lastDragX = 0f
  private var lastDragY = 0f

  init {
    orientation = HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(dp(6), dp(2), dp(6), dp(2))

    dragHandle.setOnTouchListener { _, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          lastDragX = event.rawX
          lastDragY = event.rawY
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = event.rawX - lastDragX
          val dy = event.rawY - lastDragY
          lastDragX = event.rawX
          lastDragY = event.rawY
          listener?.onFloatingDragDelta(dx, dy)
          true
        }
        else -> false
      }
    }

    scrollView.addView(itemsRow)
    addView(dragHandle, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    addView(incognitoBadge, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
      marginEnd = dp(4)
    })
    addView(scrollView, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
  }

  fun render(
    config: KeyboardConfig,
    theme: SonicTheme,
    mode: ResolvedKeyboardMode,
    incognito: Boolean,
    activePanel: ImePanelType,
    languageMode: LanguageMode,
    isVoiceListening: Boolean,
  ) {
    val bgColor =
      if (incognito) 0xFF1A102B.toInt()
      else ThemeJsonSerializer.parseColorSafe(theme.toolbarBackgroundHex, 0xFF0E1729.toInt())
    val textColor = ThemeJsonSerializer.parseColorSafe(theme.keyTextColorHex, Color.WHITE)
    val accentColor =
      if (incognito) 0xFFA78BFA.toInt()
      else ThemeJsonSerializer.parseColorSafe(theme.accentKeyColorHex, Color.CYAN)

    setBackgroundColor(
      if (mode == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT) withAlpha(bgColor, 250)
      else withAlpha(bgColor, (theme.surfaceTransparency * 255).toInt().coerceIn(140, 255))
    )

    dragHandle.visibility = if (config.floatingEnabled) VISIBLE else GONE
    dragHandle.setTextColor(accentColor)

    incognitoBadge.visibility = if (incognito) VISIBLE else GONE
    incognitoBadge.setTextColor(Color.WHITE)
    incognitoBadge.background = GradientDrawable().apply {
      cornerRadius = dp(10).toFloat()
      setColor(0xFF7C3AED.toInt())
    }

    itemsRow.removeAllViews()
    val enabledItems = config.toolbarItems.filter { it.enabled }.sortedBy { it.order }
    for (item in enabledItems) {
      val isActive =
        when (item.id) {
          ToolbarItemId.EMOJI -> activePanel == ImePanelType.EMOJI
          ToolbarItemId.GIF -> activePanel == ImePanelType.GIF
          ToolbarItemId.STICKERS -> activePanel == ImePanelType.STICKERS
          ToolbarItemId.CLIPBOARD -> activePanel == ImePanelType.CLIPBOARD
          ToolbarItemId.MORE -> activePanel == ImePanelType.MORE_MENU
          ToolbarItemId.INCOGNITO -> incognito
          ToolbarItemId.VOICE -> isVoiceListening
          else -> false
        }

      val btn = TextView(context).apply {
        text = iconForToolbarItem(item.id, languageMode, isVoiceListening)
        contentDescription = item.id.label
        textSize = if (item.id == ToolbarItemId.LANGUAGE) 11f else 15f
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (isActive) accentColor else textColor)
        setPadding(dp(9), dp(4), dp(9), dp(4))
        minimumWidth = dp(40)
        minimumHeight = dp(36)
        if (isActive) {
          background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(withAlpha(accentColor, 42))
          }
        }
        setOnClickListener { listener?.onToolbarItemClicked(item.id) }
      }
      itemsRow.addView(btn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }
  }

  private fun iconForToolbarItem(
    id: ToolbarItemId,
    lang: LanguageMode,
    voiceActive: Boolean,
  ): String {
    return when (id) {
      ToolbarItemId.EMOJI -> "☺"
      ToolbarItemId.GIF -> "GIF"
      ToolbarItemId.STICKERS -> "✦"
      ToolbarItemId.CLIPBOARD -> "📋"
      ToolbarItemId.INCOGNITO -> "🕶"
      ToolbarItemId.LANGUAGE -> lang.shortLabel
      ToolbarItemId.VOICE -> if (voiceActive) "● MIC" else "🎤"
      ToolbarItemId.SETTINGS -> "⚙"
      ToolbarItemId.MORE -> "⊞"
    }
  }

  private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
  private fun withAlpha(color: Int, alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
}

class SonicSuggestionBarView(context: Context) : LinearLayout(context) {
  interface Listener {
    fun onSuggestionClicked(item: SuggestionItem)
    fun onVoiceStopClicked()
  }

  var listener: Listener? = null

  private val scrollView = HorizontalScrollView(context).apply {
    isHorizontalScrollBarEnabled = false
    overScrollMode = OVER_SCROLL_NEVER
  }
  private val chipsRow = LinearLayout(context).apply {
    orientation = HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
  }
  private val inlineAutofillHost = LinearLayout(context).apply {
    orientation = HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    visibility = GONE
  }
  private val voiceBanner = TextView(context).apply {
    text = "🎤 Listening… Tap to stop"
    textSize = 13f
    typeface = Typeface.DEFAULT_BOLD
    gravity = Gravity.CENTER
    visibility = GONE
    setPadding(dp(12), dp(4), dp(12), dp(4))
  }

  init {
    orientation = HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(dp(6), dp(2), dp(6), dp(2))

    voiceBanner.setOnClickListener { listener?.onVoiceStopClicked() }

    scrollView.addView(chipsRow)
    addView(voiceBanner, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    addView(inlineAutofillHost, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    addView(scrollView, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
  }

  fun setInlineAutofillViews(views: List<View>) {
    inlineAutofillHost.removeAllViews()
    if (views.isEmpty()) {
      inlineAutofillHost.visibility = GONE
    } else {
      views.forEach { v ->
        inlineAutofillHost.addView(
          v,
          LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(6)
          },
        )
      }
      inlineAutofillHost.visibility = VISIBLE
    }
  }

  fun render(
    suggestions: List<SuggestionItem>,
    theme: SonicTheme,
    mode: ResolvedKeyboardMode,
    incognito: Boolean,
    isVoiceListening: Boolean,
    voicePartialText: String,
  ) {
    val bgColor =
      if (incognito) 0xFF140D22.toInt()
      else ThemeJsonSerializer.parseColorSafe(theme.suggestionBarBackgroundHex, 0xFF0A1220.toInt())
    val textColor = ThemeJsonSerializer.parseColorSafe(theme.keyTextColorHex, Color.WHITE)
    val accentColor =
      if (incognito) 0xFFA78BFA.toInt()
      else ThemeJsonSerializer.parseColorSafe(theme.accentKeyColorHex, Color.CYAN)

    setBackgroundColor(
      if (mode == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT) withAlpha(bgColor, 250)
      else withAlpha(bgColor, (theme.surfaceTransparency * 255).toInt().coerceIn(140, 255))
    )

    if (isVoiceListening) {
      voiceBanner.visibility = VISIBLE
      scrollView.visibility = GONE
      voiceBanner.setTextColor(accentColor)
      voiceBanner.text =
        if (voicePartialText.isBlank()) "🎤 Listening… speak now (tap to stop)"
        else "🎤 \"$voicePartialText\" (tap to stop)"
      return
    }

    voiceBanner.visibility = GONE
    scrollView.visibility = VISIBLE
    chipsRow.removeAllViews()

    suggestions.forEachIndexed { idx, item ->
      val chip = TextView(context).apply {
        text =
          if (item.isUndoAutocorrect) "↩ ${item.displayLabel}"
          else item.displayLabel
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        textSize = 13.5f
        gravity = Gravity.CENTER
        typeface = if (idx == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        setTextColor(
          when {
            item.isUndoAutocorrect -> accentColor
            item.type == SuggestionType.TAMIL_SCRIPT -> accentColor
            idx == 0 -> textColor
            else -> withAlpha(textColor, 215)
          }
        )
        setPadding(dp(12), dp(4), dp(12), dp(4))
        background = GradientDrawable().apply {
          cornerRadius = dp(8).toFloat()
          setColor(
            when {
              item.isUndoAutocorrect -> withAlpha(accentColor, 38)
              idx == 0 -> withAlpha(textColor, 22)
              else -> Color.TRANSPARENT
            }
          )
        }
        setOnClickListener { listener?.onSuggestionClicked(item) }
      }
      chipsRow.addView(
        chip,
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply {
          marginEnd = dp(4)
        },
      )
    }
  }

  private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
  private fun withAlpha(color: Int, alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
}
