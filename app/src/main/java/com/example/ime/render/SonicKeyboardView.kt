package com.example.ime.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.model.KeyShape
import com.example.core.model.KeyboardConfig
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SonicTheme
import com.example.core.model.ThemeJsonSerializer
import com.example.core.model.ThemePresets
import com.example.ime.model.KeySpec
import com.example.ime.model.KeyType
import com.example.ime.model.KeyboardLayouts
import com.example.ime.model.KeyboardPage
import com.example.ime.model.ShiftState
import kotlin.math.hypot
import kotlin.math.min

class SonicKeyboardView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
) : View(context, attrs) {

  interface Listener {
    fun onKeyOutput(text: String, keySpec: KeySpec)
    fun onBackspace()
    fun onBackspaceWord()
    fun onShiftToggle(longPress: Boolean)
    fun onEnterPressed()
    fun onLanguageSwitch(longPress: Boolean)
    fun onPageChange(page: KeyboardPage)
    fun onSwipeCompleted(touchedChars: String)
    fun onFrameRenderMeasured(micros: Long) {}
  }

  var listener: Listener? = null

  private var config: KeyboardConfig = KeyboardConfig()
  private var theme: SonicTheme = ThemePresets.LIQUID_GLASS
  private var resolvedMode: ResolvedKeyboardMode = ResolvedKeyboardMode.PREMIUM
  private var currentPage: KeyboardPage = KeyboardPage.ALPHA
  private var shiftState: ShiftState = ShiftState.OFF
  private var languageLabel: String = "EN+TG"
  private var enterLabel: String = "↵"
  private var isIncognito: Boolean = false

  // Cached layout geometry to avoid allocations during touch & draw
  private data class KeyBound(
    val spec: KeySpec,
    val rect: RectF = RectF(),
    val rowIndex: Int = 0,
  )

  private val keyBounds = ArrayList<KeyBound>(48)
  private var rows: List<List<KeySpec>> = emptyList()

  // Reusable drawing objects (zero GC pressure during typing)
  private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val keyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
  private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }
  private val popupBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
  private val swipeTrailPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
  private val swipePath = Path()
  private val scratchRect = RectF()
  private val popupRect = RectF()

  // Offscreen cached background for Premium Liquid Glass (rebuilt only on resize/theme change)
  private var cachedBgBitmap: Bitmap? = null
  private var cachedBgW = 0
  private var cachedBgH = 0
  private var cachedBgKey = ""

  // Pre-parsed colors
  private var bgStartColor = Color.BLACK
  private var bgEndColor = Color.BLACK
  private var keyFillColor = Color.DKGRAY
  private var specialKeyFillColor = Color.GRAY
  private var accentKeyFillColor = Color.CYAN
  private var keyPressedColor = Color.LTGRAY
  private var keyTextColor = Color.WHITE
  private var secondaryTextColor = Color.GRAY
  private var accentTextColor = Color.BLACK
  private var borderColor = Color.CYAN
  private var glassHighlightColor = Color.WHITE

  private var activeKeyIndex = -1
  private var downX = 0f
  private var downY = 0f
  private var isSwiping = false
  private val swipeCharBuffer = StringBuilder(24)
  private var lastSwipeKeyIndex = -1

  // Long-press & alternate popup state
  private var longPressTriggered = false
  private var alternateOptions: List<String> = emptyList()
  private var alternateSelectedIndex = 0
  private val alternateRect = RectF()

  private val mainHandler = Handler(Looper.getMainLooper())
  private val backspaceRepeatRunnable =
    object : Runnable {
      override fun run() {
        if (activeKeyIndex in keyBounds.indices && keyBounds[activeKeyIndex].spec.type == KeyType.BACKSPACE) {
          listener?.onBackspace()
          mainHandler.postDelayed(this, 55L)
        }
      }
    }

  private val longPressRunnable =
    Runnable {
      val idx = activeKeyIndex
      if (idx !in keyBounds.indices || isSwiping) return@Runnable
      val spec = keyBounds[idx].spec
      longPressTriggered = true
      when {
        spec.type == KeyType.BACKSPACE -> {
          performLightHaptic()
          listener?.onBackspaceWord()
          mainHandler.postDelayed(backspaceRepeatRunnable, 120L)
        }
        spec.type == KeyType.SHIFT -> {
          performLightHaptic()
          listener?.onShiftToggle(longPress = true)
        }
        spec.type == KeyType.LANGUAGE_SWITCH || spec.type == KeyType.SPACE -> {
          performLightHaptic()
          listener?.onLanguageSwitch(longPress = true)
        }
        config.longPressSymbolsEnabled && spec.longPressAlternates.isNotEmpty() -> {
          performLightHaptic()
          alternateOptions = spec.longPressAlternates
          alternateSelectedIndex = 0
          invalidate()
        }
      }
    }

  private val vibrator: Vibrator? by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      vm?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }

  private val density = resources.displayMetrics.density
  private val scaledDensity = resources.displayMetrics.scaledDensity

  init {
    isClickable = true
    isFocusable = false
    rebuildRows()
    applyThemeColors()
  }

  fun updateState(
    newConfig: KeyboardConfig,
    newTheme: SonicTheme,
    mode: ResolvedKeyboardMode,
    page: KeyboardPage,
    shift: ShiftState,
    langLabel: String,
    enterActionLabel: String,
    incognito: Boolean,
  ) {
    val layoutChanged =
      config.numberRowEnabled != newConfig.numberRowEnabled ||
        config.keyHeightDp != newConfig.keyHeightDp ||
        config.keySpacingDp != newConfig.keySpacingDp ||
        config.customSymbolOverrides != newConfig.customSymbolOverrides ||
        currentPage != page ||
        languageLabel != langLabel

    val themeChanged =
      theme != newTheme || resolvedMode != mode || isIncognito != incognito || config.keyFontSizeSp != newConfig.keyFontSizeSp

    config = newConfig
    theme = newTheme
    resolvedMode = mode
    currentPage = page
    shiftState = shift
    languageLabel = langLabel
    enterLabel = enterActionLabel
    isIncognito = incognito

    if (layoutChanged) {
      rebuildRows()
      computeKeyBounds(width, height)
      requestLayout()
    }
    if (themeChanged) {
      applyThemeColors()
      cachedBgKey = ""
    }
    invalidate()
  }

  private fun rebuildRows() {
    rows =
      KeyboardLayouts.buildRows(
        page = currentPage,
        includeNumberRow = config.numberRowEnabled && (currentPage == KeyboardPage.ALPHA || currentPage == KeyboardPage.TAMIL_1 || currentPage == KeyboardPage.TAMIL_2),
        languageLabel = languageLabel,
        customSymbols = config.customSymbolOverrides,
      )
    keyBounds.clear()
    rows.forEachIndexed { rIdx, row ->
      row.forEach { spec -> keyBounds.add(KeyBound(spec = spec, rowIndex = rIdx)) }
    }
  }

  private fun applyThemeColors() {
    val isUltra = resolvedMode == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT
    bgStartColor = ThemeJsonSerializer.parseColorSafe(theme.backgroundColorHex, Color.BLACK)
    bgEndColor = ThemeJsonSerializer.parseColorSafe(theme.backgroundGradientEndHex, bgStartColor)
    keyFillColor = ThemeJsonSerializer.parseColorSafe(theme.keyColorHex, Color.DKGRAY)
    specialKeyFillColor = ThemeJsonSerializer.parseColorSafe(theme.specialKeyColorHex, Color.GRAY)
    accentKeyFillColor = ThemeJsonSerializer.parseColorSafe(theme.accentKeyColorHex, Color.CYAN)
    keyPressedColor = ThemeJsonSerializer.parseColorSafe(theme.keyPressedColorHex, Color.LTGRAY)
    keyTextColor = ThemeJsonSerializer.parseColorSafe(theme.keyTextColorHex, Color.WHITE)
    secondaryTextColor = ThemeJsonSerializer.parseColorSafe(theme.secondaryTextColorHex, Color.GRAY)
    accentTextColor = ThemeJsonSerializer.parseColorSafe(theme.accentTextColorHex, Color.BLACK)
    borderColor = ThemeJsonSerializer.parseColorSafe(theme.keyBorderColorHex, Color.CYAN)
    glassHighlightColor = ThemeJsonSerializer.parseColorSafe(theme.glassHighlightHex, Color.WHITE)

    if (!isUltra) {
      val surfAlpha = (theme.surfaceTransparency * 255).toInt().coerceIn(70, 255)
      bgStartColor = withAlpha(bgStartColor, surfAlpha)
      bgEndColor = withAlpha(bgEndColor, surfAlpha)
      val keyAlpha = (theme.keyTransparency * 255).toInt().coerceIn(55, 255)
      keyFillColor = withAlpha(keyFillColor, keyAlpha)
      specialKeyFillColor = withAlpha(specialKeyFillColor, keyAlpha)
    } else {
      // Lightweight gaming approximation: crisp opaque/semi-opaque keys, zero blur
      bgStartColor = withAlpha(bgStartColor, 248)
      bgEndColor = bgStartColor
    }

    if (isIncognito) {
      // Subtle unmistakable obsidian-violet privacy tint on accent/special surfaces
      borderColor = withAlpha(0xFFA78BFA.toInt(), 180)
      accentKeyFillColor = 0xFF8B5CF6.toInt()
      accentTextColor = Color.WHITE
    }

    val typeface = resolveTypeface(theme.fontFamilyName)
    textPaint.typeface = typeface
    textPaint.textSize = config.keyFontSizeSp * scaledDensity
    hintPaint.typeface = typeface
    hintPaint.textSize = (config.keyFontSizeSp * 0.52f) * scaledDensity
    hintPaint.color = secondaryTextColor
    popupTextPaint.typeface = Typeface.create(typeface, Typeface.BOLD)
    popupTextPaint.textSize = (config.keyFontSizeSp * 1.35f) * scaledDensity
    popupTextPaint.color = keyTextColor
    popupBgPaint.color = keyPressedColor

    keyBorderPaint.strokeWidth = (if (isUltra) 0.5f else theme.keyBorderWidthDp) * density
    keyBorderPaint.color = withAlpha(borderColor, if (isUltra) 80 else 135)
    highlightPaint.strokeWidth = 1f * density
    highlightPaint.color = withAlpha(glassHighlightColor, 95)
    shadowPaint.color = Color.argb(64, 0, 0, 0)

    swipeTrailPaint.color = withAlpha(accentKeyFillColor, 190)
    swipeTrailPaint.strokeWidth = 4.5f * density
  }

  private fun resolveTypeface(name: String): Typeface {
    val fontRes =
      when {
        name.contains("Space", ignoreCase = true) -> R.font.space_grotesk
        name.contains("JetBrains", ignoreCase = true) -> R.font.jetbrains_mono
        name.contains("Plus Jakarta", ignoreCase = true) -> R.font.plus_jakarta_sans
        else -> 0
      }
    return if (fontRes != 0) {
      runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull() ?: Typeface.DEFAULT
    } else {
      Typeface.DEFAULT
    }
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    val desiredWidth = MeasureSpec.getSize(widthMeasureSpec)
    val rowCount = rows.size.coerceAtLeast(4)
    val keyH = config.keyHeightDp * density
    val spacing = config.keySpacingDp * density
    val desiredHeight = (rowCount * keyH + (rowCount + 1) * spacing + 10 * density).toInt()
    val measuredH =
      when (MeasureSpec.getMode(heightMeasureSpec)) {
        MeasureSpec.EXACTLY -> MeasureSpec.getSize(heightMeasureSpec)
        MeasureSpec.AT_MOST -> min(desiredHeight, MeasureSpec.getSize(heightMeasureSpec))
        else -> desiredHeight
      }
    setMeasuredDimension(desiredWidth, measuredH)
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    computeKeyBounds(w, h)
    cachedBgKey = ""
  }

  private fun computeKeyBounds(w: Int, h: Int) {
    if (w <= 0 || h <= 0 || rows.isEmpty()) return
    val padX = 5f * density
    val padY = 5f * density
    val gap = config.keySpacingDp * density
    val availW = w - padX * 2f
    val availH = h - padY * 2f
    val rowCount = rows.size
    val rowHeight = (availH - gap * (rowCount - 1)) / rowCount

    var idx = 0
    rows.forEachIndexed { rIdx, row ->
      val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
      val rowTotalGap = gap * (row.size - 1)
      val unitW = (availW - rowTotalGap) / totalWeight
      var curX = padX
      val top = padY + rIdx * (rowHeight + gap)
      val bottom = top + rowHeight

      for (spec in row) {
        val kw = unitW * spec.weight
        if (idx < keyBounds.size) {
          keyBounds[idx].rect.set(curX, top, curX + kw, bottom)
        }
        curX += kw + gap
        idx++
      }
    }
  }

  private fun ensureBackgroundCache(w: Int, h: Int) {
    if (resolvedMode == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT) return
    val cacheKey = "${theme.id}_${bgStartColor}_${bgEndColor}_${theme.hasGlassReflection}_${w}x$h"
    if (cachedBgBitmap != null && cachedBgW == w && cachedBgH == h && cachedBgKey == cacheKey) {
      return
    }
    cachedBgBitmap?.recycle()
    val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    bgPaint.shader =
      LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgStartColor, bgEndColor, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
    if (theme.hasGlassReflection) {
      // Subtle top-left glass sheen across keyboard surface without clutter
      val sheenPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader =
            LinearGradient(
              0f,
              0f,
              0f,
              h * 0.45f,
              withAlpha(glassHighlightColor, 26),
              Color.TRANSPARENT,
              Shader.TileMode.CLAMP,
            )
        }
      c.drawRect(0f, 0f, w.toFloat(), h * 0.45f, sheenPaint)
    }
    cachedBgBitmap = bmp
    cachedBgW = w
    cachedBgH = h
    cachedBgKey = cacheKey
  }

  override fun onDraw(canvas: Canvas) {
    val drawStartNs = System.nanoTime()
    val w = width
    val h = height
    if (w <= 0 || h <= 0) return

    val isUltra = resolvedMode == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT

    // 1. Background
    if (isUltra) {
      canvas.drawColor(bgStartColor)
    } else {
      ensureBackgroundCache(w, h)
      cachedBgBitmap?.let { canvas.drawBitmap(it, 0f, 0f, null) }
    }

    val radiusPx =
      when (theme.keyShape) {
        KeyShape.SHARP -> 3f * density
        KeyShape.PILL -> 22f * density
        KeyShape.SQUIRCLE -> (config.keyCornerRadiusDp + 3f) * density
        KeyShape.ROUNDED -> config.keyCornerRadiusDp * density
      }

    // 2. Keys
    for (i in 0 until keyBounds.size) {
      val kb = keyBounds[i]
      val r = kb.rect
      val spec = kb.spec
      val pressed = (i == activeKeyIndex && !isSwiping)

      // Drop shadow only in Premium mode when configured
      if (!isUltra && theme.shadowElevationDp > 0.2f && !pressed) {
        scratchRect.set(r.left, r.top + 1.5f * density, r.right, r.bottom + 1.8f * density)
        canvas.drawRoundRect(scratchRect, radiusPx, radiusPx, shadowPaint)
      }

      // Key surface fill
      keyPaint.color =
        when {
          pressed -> keyPressedColor
          spec.type == KeyType.ENTER -> accentKeyFillColor
          spec.type != KeyType.CHAR -> specialKeyFillColor
          else -> keyFillColor
        }

      if (pressed && !isUltra && theme.hasAnimatedRipple) {
        scratchRect.set(r.left - 1f * density, r.top - 1f * density, r.right + 1f * density, r.bottom + 1f * density)
        canvas.drawRoundRect(scratchRect, radiusPx, radiusPx, keyPaint)
      } else {
        canvas.drawRoundRect(r, radiusPx, radiusPx, keyPaint)
      }

      // Key border & liquid glass top specular highlight
      if (!isUltra && theme.keyBorderWidthDp > 0f) {
        canvas.drawRoundRect(r, radiusPx, radiusPx, keyBorderPaint)
      }
      if (!isUltra && theme.hasGlassReflection && spec.type != KeyType.ENTER) {
        canvas.drawLine(
          r.left + radiusPx * 0.7f,
          r.top + 1.2f * density,
          r.right - radiusPx * 0.7f,
          r.top + 1.2f * density,
          highlightPaint,
        )
      }

      // Key label
      if (config.keyLabelsEnabled || spec.type != KeyType.CHAR) {
        val displayLabel = resolveKeyLabel(spec)
        textPaint.color =
          when {
            spec.type == KeyType.ENTER -> accentTextColor
            spec.type == KeyType.SHIFT && shiftState != ShiftState.OFF -> accentKeyFillColor
            else -> keyTextColor
          }
        val baseSize = config.keyFontSizeSp * scaledDensity
        textPaint.textSize =
          when {
            spec.type == KeyType.SPACE -> baseSize * 0.62f
            displayLabel.length > 2 -> baseSize * 0.66f
            else -> baseSize
          }
        val baselineY = r.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(displayLabel, r.centerX(), baselineY, textPaint)

        // Secondary long-press hint
        if (config.longPressSymbolsEnabled && !spec.secondaryHint.isNullOrEmpty() && !isUltra) {
          canvas.drawText(
            spec.secondaryHint,
            r.right - 4f * density,
            r.top + 10.5f * density,
            hintPaint,
          )
        }
      }
    }

    // 3. Swipe trail (Premium / when swiping)
    if (isSwiping && !isUltra) {
      canvas.drawPath(swipePath, swipeTrailPaint)
    }

    // 4. Key Popup Preview OR Long-Press Alternates Strip
    if (alternateOptions.isNotEmpty() && activeKeyIndex in keyBounds.indices) {
      val anchor = keyBounds[activeKeyIndex].rect
      val itemW = 36f * density
      val totalW = itemW * alternateOptions.size
      val left = (anchor.centerX() - totalW / 2f).coerceIn(6f * density, w - totalW - 6f * density)
      val bottom = (anchor.top - 6f * density).coerceAtLeast(46f * density)
      val top = bottom - 42f * density
      alternateRect.set(left, top, left + totalW, bottom)
      canvas.drawRoundRect(alternateRect, 12f * density, 12f * density, popupBgPaint)
      canvas.drawRoundRect(alternateRect, 12f * density, 12f * density, keyBorderPaint)

      alternateOptions.forEachIndexed { idx, opt ->
        val itemLeft = left + idx * itemW
        if (idx == alternateSelectedIndex) {
          scratchRect.set(itemLeft + 2f * density, top + 2f * density, itemLeft + itemW - 2f * density, bottom - 2f * density)
          keyPaint.color = accentKeyFillColor
          canvas.drawRoundRect(scratchRect, 9f * density, 9f * density, keyPaint)
          popupTextPaint.color = accentTextColor
        } else {
          popupTextPaint.color = keyTextColor
        }
        val by = alternateRect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
        canvas.drawText(opt, itemLeft + itemW / 2f, by, popupTextPaint)
      }
    } else if (
      config.keyPopupEnabled &&
        !isUltra &&
        !isSwiping &&
        activeKeyIndex in keyBounds.indices &&
        keyBounds[activeKeyIndex].spec.type == KeyType.CHAR
    ) {
      val kb = keyBounds[activeKeyIndex]
      val r = kb.rect
      val popW = r.width() * 1.25f
      val popH = r.height() * 1.15f
      val popLeft = (r.centerX() - popW / 2f).coerceIn(4f * density, w - popW - 4f * density)
      val popTop = (r.top - popH * 0.92f).coerceAtLeast(2f * density)
      popupRect.set(popLeft, popTop, popLeft + popW, popTop + popH)
      canvas.drawRoundRect(popupRect, radiusPx + 3f * density, radiusPx + 3f * density, popupBgPaint)
      canvas.drawRoundRect(popupRect, radiusPx + 3f * density, radiusPx + 3f * density, keyBorderPaint)
      popupTextPaint.color = keyTextColor
      val by = popupRect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
      canvas.drawText(resolveKeyLabel(kb.spec), popupRect.centerX(), by, popupTextPaint)
    }

    val elapsedMicros = (System.nanoTime() - drawStartNs) / 1000L
    listener?.onFrameRenderMeasured(elapsedMicros)
  }

  private fun resolveKeyLabel(spec: KeySpec): String {
    return when (spec.type) {
      KeyType.SPACE -> "SONIC"
      KeyType.ENTER -> enterLabel
      KeyType.SHIFT ->
        when (shiftState) {
          ShiftState.OFF -> "⇧"
          ShiftState.SINGLE -> "⬆"
          ShiftState.CAPS_LOCK -> "⇪"
        }
      KeyType.CHAR -> {
        if (shiftState != ShiftState.OFF && spec.label.length == 1 && spec.label[0].isLetter()) {
          spec.label.uppercase()
        } else spec.label
      }
      else -> spec.label
    }
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        val idx = findKeyAt(event.x, event.y)
        activeKeyIndex = idx
        downX = event.x
        downY = event.y
        isSwiping = false
        longPressTriggered = false
        alternateOptions = emptyList()
        swipeCharBuffer.setLength(0)
        swipePath.reset()

        if (idx in keyBounds.indices) {
          performLightHaptic()
          val spec = keyBounds[idx].spec
          if (spec.type == KeyType.CHAR && spec.output.length == 1 && spec.output[0].isLetter()) {
            swipeCharBuffer.append(spec.output)
            lastSwipeKeyIndex = idx
            swipePath.moveTo(event.x, event.y)
          }
          mainHandler.removeCallbacks(longPressRunnable)
          mainHandler.postDelayed(longPressRunnable, 420L)
        }
        invalidate()
        return true
      }

      MotionEvent.ACTION_MOVE -> {
        if (alternateOptions.isNotEmpty()) {
          val itemW = alternateRect.width() / alternateOptions.size.coerceAtLeast(1)
          val sel = ((event.x - alternateRect.left) / itemW).toInt().coerceIn(0, alternateOptions.lastIndex)
          if (sel != alternateSelectedIndex) {
            alternateSelectedIndex = sel
            invalidate()
          }
          return true
        }

        val dist = hypot(event.x - downX, event.y - downY)
        val allowSwipe =
          config.swipeTypingEnabled &&
            resolvedMode == ResolvedKeyboardMode.PREMIUM &&
            (currentPage == KeyboardPage.ALPHA) &&
            !longPressTriggered

        if (allowSwipe && dist > 26f * density && swipeCharBuffer.isNotEmpty()) {
          if (!isSwiping) {
            isSwiping = true
            mainHandler.removeCallbacks(longPressRunnable)
          }
          swipePath.lineTo(event.x, event.y)
          val idx = findKeyAt(event.x, event.y)
          if (idx != lastSwipeKeyIndex && idx in keyBounds.indices) {
            val spec = keyBounds[idx].spec
            if (spec.type == KeyType.CHAR && spec.output.length == 1 && spec.output[0].isLetter()) {
              swipeCharBuffer.append(spec.output)
              lastSwipeKeyIndex = idx
            }
          }
          invalidate()
        }
        return true
      }

      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
        mainHandler.removeCallbacks(longPressRunnable)
        mainHandler.removeCallbacks(backspaceRepeatRunnable)

        if (event.actionMasked == MotionEvent.ACTION_UP) {
          if (alternateOptions.isNotEmpty()) {
            val chosen = alternateOptions.getOrNull(alternateSelectedIndex)
            if (!chosen.isNullOrEmpty()) {
              listener?.onKeyOutput(chosen, keyBounds[activeKeyIndex].spec)
            }
          } else if (isSwiping && swipeCharBuffer.length >= 2) {
            listener?.onSwipeCompleted(swipeCharBuffer.toString())
          } else if (!longPressTriggered && activeKeyIndex in keyBounds.indices) {
            dispatchTap(keyBounds[activeKeyIndex].spec)
          }
        }

        activeKeyIndex = -1
        isSwiping = false
        longPressTriggered = false
        alternateOptions = emptyList()
        swipePath.reset()
        invalidate()
        return true
      }
    }
    return super.onTouchEvent(event)
  }

  private fun dispatchTap(spec: KeySpec) {
    when (spec.type) {
      KeyType.CHAR -> {
        val out =
          if (shiftState != ShiftState.OFF && spec.output.length == 1 && spec.output[0].isLetter()) {
            spec.output.uppercase()
          } else spec.output
        listener?.onKeyOutput(out, spec)
      }
      KeyType.SPACE -> listener?.onKeyOutput(" ", spec)
      KeyType.BACKSPACE -> listener?.onBackspace()
      KeyType.SHIFT -> listener?.onShiftToggle(longPress = false)
      KeyType.ENTER -> listener?.onEnterPressed()
      KeyType.LANGUAGE_SWITCH -> listener?.onLanguageSwitch(longPress = false)
      KeyType.MODE_SYMBOLS -> {
        val next =
          if (currentPage == KeyboardPage.TAMIL_2) KeyboardPage.TAMIL_1 else KeyboardPage.SYMBOLS_1
        listener?.onPageChange(next)
      }
      KeyType.MODE_SYMBOLS_ALT -> {
        val next =
          if (currentPage == KeyboardPage.TAMIL_1) KeyboardPage.TAMIL_2 else KeyboardPage.SYMBOLS_2
        listener?.onPageChange(next)
      }
      KeyType.MODE_ALPHA -> {
        val next =
          if (languageLabel == "தமிழ்") KeyboardPage.TAMIL_1 else KeyboardPage.ALPHA
        listener?.onPageChange(next)
      }
    }
  }

  private fun findKeyAt(x: Float, y: Float): Int {
    for (i in 0 until keyBounds.size) {
      if (keyBounds[i].rect.contains(x, y)) return i
    }
    // Nearest key fallback inside padding gaps
    var bestIdx = -1
    var bestDist = Float.MAX_VALUE
    for (i in 0 until keyBounds.size) {
      val r = keyBounds[i].rect
      val dx = (x - r.centerX()).let { if (x in r.left..r.right) 0f else it }
      val dy = (y - r.centerY()).let { if (y in r.top..r.bottom) 0f else it }
      val d = dx * dx + dy * dy
      if (d < bestDist && d < (32f * density) * (32f * density)) {
        bestDist = d
        bestIdx = i
      }
    }
    return bestIdx
  }

  private fun performLightHaptic() {
    val strength = config.hapticStrength
    if (strength <= 0.02f) return
    val vib = vibrator ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val amp = (strength * 140f).toInt().coerceIn(20, 180)
      val ms = if (resolvedMode == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT) 8L else 14L
      runCatching { vib.vibrate(VibrationEffect.createOneShot(ms, amp)) }
    } else {
      @Suppress("DEPRECATION")
      runCatching { vib.vibrate(10L) }
    }
  }

  private fun withAlpha(color: Int, alpha: Int): Int {
    return (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    mainHandler.removeCallbacksAndMessages(null)
    cachedBgBitmap?.recycle()
    cachedBgBitmap = null
  }
}
