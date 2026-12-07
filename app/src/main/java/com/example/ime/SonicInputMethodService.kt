package com.example.ime

import android.Manifest
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.util.Size
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import android.widget.inline.InlinePresentationSpec
import androidx.annotation.RequiresApi
import androidx.autofill.inline.UiVersions
import androidx.autofill.inline.v1.InlineSuggestionUi
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.example.MainActivity
import com.example.SonicApplication
import com.example.core.model.KeyboardConfig
import com.example.core.model.KeyboardMode
import com.example.core.model.LanguageMode
import com.example.core.model.OneHandedMode
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SuggestionItem
import com.example.core.model.SuggestionType
import com.example.core.model.ToolbarItemId
import com.example.core.perf.PerformanceTracker
import com.example.data.gif.GifCategory
import com.example.data.gif.GifItem
import com.example.data.gif.GifLoadState
import com.example.data.local.ClipboardEntity
import com.example.data.local.SnippetEntity
import com.example.data.media.EmojiCategory
import com.example.data.media.StickerItem
import com.example.ime.model.KeySpec
import com.example.ime.model.KeyType
import com.example.ime.model.KeyboardPage
import com.example.ime.model.ShiftState
import com.example.ime.panel.ImePanelType
import com.example.ime.panel.MoreMenuAction
import com.example.ime.panel.SonicPanelHostView
import com.example.ime.panel.SonicSuggestionBarView
import com.example.ime.panel.SonicToolbarView
import com.example.ime.panel.TextEditAction
import com.example.ime.render.SonicKeyboardView
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SonicInputMethodService : InputMethodService() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val container by lazy { (application as SonicApplication).container }
  private val prefsRepo by lazy { container.preferencesRepository }
  private val themeRepo by lazy { container.themeRepository }
  private val clipboardRepo by lazy { container.clipboardRepository }
  private val appRulesRepo by lazy { container.appRulesRepository }
  private val suggestionEngine by lazy { container.suggestionEngine }
  private val gifRepo by lazy { container.gifRepository }
  private val mediaRepo by lazy { container.emojiStickerRepository }

  private var rootWrapper: FrameLayout? = null
  private var imeContainer: LinearLayout? = null
  private var toolbarView: SonicToolbarView? = null
  private var suggestionBarView: SonicSuggestionBarView? = null
  private var keyboardView: SonicKeyboardView? = null
  private var panelHostView: SonicPanelHostView? = null

  private var isColdStart = true
  private var activePackageName: String? = null
  private var resolvedMode: ResolvedKeyboardMode = ResolvedKeyboardMode.PREMIUM
  private var activeLanguage: LanguageMode = LanguageMode.ENGLISH_TANGLISH
  private var currentPage: KeyboardPage = KeyboardPage.ALPHA
  private var shiftState: ShiftState = ShiftState.OFF

  // Incognito & field sensitivity
  private var manualIncognito: Boolean? = null
  private var isFieldSensitive = false

  // Typing state
  private val currentComposingWord = StringBuilder(32)
  private var previousCommittedWord: String? = null
  private var lastAutocorrectOriginal: String? = null
  private var lastAutocorrectReplacement: String? = null
  private var lastSpaceTapMs: Long = 0L
  private var isSelectionMode = false

  // Panel & Mini-search state
  private var activePanel = ImePanelType.NONE
  private var isSearchTypingMode = false
  private var panelSearchQuery = ""
  private var gifState: GifLoadState = GifLoadState.Idle
  private var clipboardSnapshot: List<ClipboardEntity> = emptyList()
  private var snippetsSnapshot: List<SnippetEntity> = emptyList()

  // Voice Typing
  private var speechRecognizer: SpeechRecognizer? = null
  private var isVoiceListening = false
  private var voicePartialText = ""

  private val clipboardListener =
    ClipboardManager.OnPrimaryClipChangedListener {
      clipboardRepo.capturePrimaryClipIfAllowed(isIncognitoEffective())
    }

  override fun onCreate() {
    val startMs = SystemClock.elapsedRealtime()
    super.onCreate()

    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.addPrimaryClipChangedListener(clipboardListener)

    serviceScope.launch {
      clipboardRepo.entries.collect { list ->
        clipboardSnapshot = list
        if (activePanel == ImePanelType.CLIPBOARD) refreshPanelUi()
      }
    }
    serviceScope.launch {
      clipboardRepo.snippets.collect { list ->
        snippetsSnapshot = list
        if (activePanel == ImePanelType.CLIPBOARD) refreshPanelUi()
      }
    }
    serviceScope.launch {
      combine(prefsRepo.config, themeRepo.themes, appRulesRepo.rulesMap) { _, _, _ -> Unit }
        .collect {
          resolveContextAndRefresh()
        }
    }

    PerformanceTracker.recordStartup(isCold = true, durationMs = SystemClock.elapsedRealtime() - startMs)
    isColdStart = false
  }

  override fun onCreateInputView(): View {
    val startMs = SystemClock.elapsedRealtime()
    val wrapper = FrameLayout(this)
    val containerBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    val toolbar = SonicToolbarView(this).apply {
      listener =
        object : SonicToolbarView.Listener {
          override fun onToolbarItemClicked(id: ToolbarItemId) = handleToolbarClick(id)
          override fun onFloatingDragDelta(dx: Float, dy: Float) = handleFloatingDrag(dx, dy)
          override fun onCollapsePanelClicked() = closeOverlayPanel()
        }
    }

    val suggestionBar = SonicSuggestionBarView(this).apply {
      listener =
        object : SonicSuggestionBarView.Listener {
          override fun onSuggestionClicked(item: SuggestionItem) = handleSuggestionTap(item)
          override fun onVoiceStopClicked() = stopVoiceTyping()
        }
    }

    val kbView = SonicKeyboardView(this).apply {
      listener =
        object : SonicKeyboardView.Listener {
          override fun onKeyOutput(text: String, keySpec: KeySpec) = handleKeyOutput(text, keySpec)
          override fun onBackspace() = handleBackspace()
          override fun onBackspaceWord() = handleBackspaceWord()
          override fun onShiftToggle(longPress: Boolean) = handleShiftToggle(longPress)
          override fun onEnterPressed() = handleEnter()
          override fun onLanguageSwitch(longPress: Boolean) = handleLanguageSwitch(longPress)
          override fun onPageChange(page: KeyboardPage) {
            currentPage = page
            refreshKeyboardOnly()
          }
          override fun onSwipeCompleted(touchedChars: String) = handleSwipeWord(touchedChars)
          override fun onFrameRenderMeasured(micros: Long) {
            PerformanceTracker.recordKeystroke(micros, suggestionEngine.lastLatencyMicros)
          }
        }
    }

    val panelHost = SonicPanelHostView(this).apply {
      visibility = View.GONE
      listener = createPanelListener()
    }

    val cfg = prefsRepo.snapshot
    containerBox.addView(
      toolbar,
      LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(cfg.toolbarHeightDp)),
    )
    containerBox.addView(
      suggestionBar,
      LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(cfg.suggestionBarHeightDp)),
    )
    containerBox.addView(
      kbView,
      LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
    )
    containerBox.addView(
      panelHost,
      LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240)),
    )

    wrapper.addView(
      containerBox,
      FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM),
    )

    rootWrapper = wrapper
    imeContainer = containerBox
    toolbarView = toolbar
    suggestionBarView = suggestionBar
    keyboardView = kbView
    panelHostView = panelHost

    resolveContextAndRefresh()
    PerformanceTracker.recordStartup(isCold = false, durationMs = SystemClock.elapsedRealtime() - startMs)
    return wrapper
  }

  override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
    val startMs = SystemClock.elapsedRealtime()
    super.onStartInputView(info, restarting)

    activePackageName = info?.packageName
    isFieldSensitive = detectSensitiveField(info)
    if (manualIncognito == null) {
      manualIncognito = prefsRepo.snapshot.incognitoDefault
    }

    // Reset session typing buffers cleanly
    currentComposingWord.setLength(0)
    previousCommittedWord = null
    lastAutocorrectOriginal = null
    lastAutocorrectReplacement = null
    isSearchTypingMode = false
    panelSearchQuery = ""
    if (activePanel != ImePanelType.NONE) {
      activePanel = ImePanelType.NONE
    }

    // Apply per-app language override if present
    val pkgLang = appRulesRepo.resolveLanguageForPackage(activePackageName)
    activeLanguage = pkgLang ?: prefsRepo.snapshot.languageMode
    currentPage =
      if (activeLanguage == LanguageMode.TAMIL) KeyboardPage.TAMIL_1 else KeyboardPage.ALPHA

    updateAutoShiftForCursor()
    resolveContextAndRefresh()
    refreshSuggestions()

    if (!isColdStart) {
      PerformanceTracker.recordStartup(isCold = false, durationMs = SystemClock.elapsedRealtime() - startMs)
    }

    // Capture clipboard only if not incognito & not sensitive
    clipboardRepo.capturePrimaryClipIfAllowed(isIncognitoEffective())
  }

  override fun onFinishInputView(finishingInput: Boolean) {
    super.onFinishInputView(finishingInput)
    stopVoiceTyping()
    currentComposingWord.setLength(0)
    isSearchTypingMode = false
    if (isIncognitoEffective()) {
      // Clear any ephemeral session state immediately
      previousCommittedWord = null
      lastAutocorrectOriginal = null
      lastAutocorrectReplacement = null
    }
  }

  override fun onComputeInsets(outInsets: Insets) {
    super.onComputeInsets(outInsets)
    val box = imeContainer ?: return
    val cfg = prefsRepo.snapshot
    if (cfg.floatingEnabled && box.width > 0 && box.height > 0) {
      outInsets.contentTopInsets = resources.displayMetrics.heightPixels
      outInsets.visibleTopInsets = resources.displayMetrics.heightPixels
      outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
      val loc = IntArray(2)
      box.getLocationInWindow(loc)
      outInsets.touchableRegion.set(loc[0], loc[1], loc[0] + box.width, loc[1] + box.height)
    }
  }

  // Android Autofill Framework Inline Suggestions (API 30+)
  override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): android.view.inputmethod.InlineSuggestionsRequest? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    val styles = UiVersions.newStylesBuilder().addStyle(InlineSuggestionUi.newStyleBuilder().build()).build()
    val spec =
      InlinePresentationSpec.Builder(Size(dp(90), dp(34)), Size(dp(220), dp(40)))
        .setStyle(styles)
        .build()
    return android.view.inputmethod.InlineSuggestionsRequest.Builder(listOf(spec))
      .setMaxSuggestionCount(4)
      .build()
  }

  override fun onInlineSuggestionsResponse(response: android.view.inputmethod.InlineSuggestionsResponse): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val suggestions = response.inlineSuggestions
    if (suggestions.isEmpty()) {
      suggestionBarView?.setInlineAutofillViews(emptyList())
      return true
    }
    val inflatedViews = ArrayList<View>(suggestions.size)
    var remaining = suggestions.size
    for (suggestion in suggestions) {
      suggestion.inflate(
        this,
        Size(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)),
        ContextCompat.getMainExecutor(this),
      ) { inlineView ->
        if (inlineView != null) inflatedViews.add(inlineView)
        remaining--
        if (remaining <= 0) {
          suggestionBarView?.setInlineAutofillViews(inflatedViews)
        }
      }
    }
    return true
  }

  private fun isIncognitoEffective(): Boolean {
    val cfg = prefsRepo.snapshot
    return (manualIncognito ?: cfg.incognitoDefault) ||
      (cfg.autoIncognitoSensitiveFields && isFieldSensitive)
  }

  private fun detectSensitiveField(info: EditorInfo?): Boolean {
    if (info == null) return false
    if ((info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) return true
    val variation = info.inputType and InputType.TYPE_MASK_VARIATION
    return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
      variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
      variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
      variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
  }

  private fun resolveContextAndRefresh() {
    val cfg = prefsRepo.snapshot
    resolvedMode = appRulesRepo.resolveModeForPackage(activePackageName)
    val themeId = appRulesRepo.resolveThemeIdForPackage(activePackageName)
    val theme = themeRepo.getThemeById(themeId)
    val incognito = isIncognitoEffective()

    PerformanceTracker.updateContext(resolvedMode, activePackageName.orEmpty(), incognito)

    val box = imeContainer ?: return
    val wrapper = rootWrapper ?: return
    val lp = box.layoutParams as? FrameLayout.LayoutParams ?: FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.WRAP_CONTENT,
    )

    val screenW = resources.displayMetrics.widthPixels
    if (cfg.floatingEnabled) {
      lp.width = dp(cfg.floatingWidthDp).coerceAtMost(screenW - dp(16))
      lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
      lp.gravity = Gravity.TOP or Gravity.START
      lp.leftMargin = cfg.floatingOffsetX.coerceIn(0, (screenW - lp.width).coerceAtLeast(0))
      lp.topMargin = cfg.floatingOffsetY.coerceIn(0, (resources.displayMetrics.heightPixels - dp(240)).coerceAtLeast(0))
      wrapper.setBackgroundColor(android.graphics.Color.TRANSPARENT)
      box.clipToOutline = true
    } else {
      val baseW = (screenW * (cfg.widthPercent / 100f)).toInt()
      lp.width =
        when (cfg.oneHandedMode) {
          OneHandedMode.OFF -> baseW
          else -> (baseW * 0.84f).toInt()
        }
      lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
      lp.leftMargin = 0
      lp.topMargin = 0
      lp.gravity =
        when (cfg.oneHandedMode) {
          OneHandedMode.LEFT -> Gravity.BOTTOM or Gravity.START
          OneHandedMode.RIGHT -> Gravity.BOTTOM or Gravity.END
          OneHandedMode.OFF -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
    }
    box.layoutParams = lp

    toolbarView?.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(cfg.toolbarHeightDp))
    suggestionBarView?.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(cfg.suggestionBarHeightDp))

    val showPanelOnly = activePanel != ImePanelType.NONE && !isSearchTypingMode
    val showMiniKeyboardWithPanel = activePanel != ImePanelType.NONE && isSearchTypingMode
    keyboardView?.visibility = if (showPanelOnly) View.GONE else View.VISIBLE
    suggestionBarView?.visibility = if (showPanelOnly) View.GONE else View.VISIBLE
    panelHostView?.visibility = if (activePanel == ImePanelType.NONE) View.GONE else View.VISIBLE

    val panelHeightDp = if (showMiniKeyboardWithPanel) 145 else 245
    panelHostView?.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(panelHeightDp))

    toolbarView?.render(
      config = cfg,
      theme = theme,
      mode = resolvedMode,
      incognito = incognito,
      activePanel = activePanel,
      languageMode = activeLanguage,
      isVoiceListening = isVoiceListening,
    )

    keyboardView?.updateState(
      newConfig = cfg,
      newTheme = theme,
      mode = resolvedMode,
      page = currentPage,
      shift = shiftState,
      langLabel = activeLanguage.shortLabel,
      enterActionLabel = resolveEnterLabel(),
      incognito = incognito,
    )

    if (activePanel != ImePanelType.NONE) {
      refreshPanelUi()
    }
    refreshSuggestions()
  }

  private fun refreshKeyboardOnly() {
    val cfg = prefsRepo.snapshot
    val theme = themeRepo.getThemeById(appRulesRepo.resolveThemeIdForPackage(activePackageName))
    keyboardView?.updateState(
      newConfig = cfg,
      newTheme = theme,
      mode = resolvedMode,
      page = currentPage,
      shift = shiftState,
      langLabel = activeLanguage.shortLabel,
      enterActionLabel = resolveEnterLabel(),
      incognito = isIncognitoEffective(),
    )
  }

  private fun refreshSuggestions() {
    val cfg = prefsRepo.snapshot
    val theme = themeRepo.getThemeById(appRulesRepo.resolveThemeIdForPackage(activePackageName))
    val incognito = isIncognitoEffective()

    val list =
      if (isSearchTypingMode) {
        listOf(
          SuggestionItem(
            text = "__DONE_SEARCH__",
            displayLabel = if (panelSearchQuery.isBlank()) "Type to filter…" else "Done: \"$panelSearchQuery\"",
            type = SuggestionType.NEXT_WORD,
          )
        )
      } else {
        val base =
          suggestionEngine.suggest(
            currentWord = currentComposingWord.toString(),
            previousWord = previousCommittedWord,
            languageMode = activeLanguage,
            isIncognito = incognito,
            enableTanglishScriptChips = cfg.enableTanglishScriptChips,
            enableNextWordPrediction = cfg.enableNextWordPrediction,
            enableSpellCorrection = cfg.enableSpellCorrection,
          )
        if (lastAutocorrectOriginal != null && currentComposingWord.isEmpty()) {
          listOf(
            SuggestionItem(
              text = lastAutocorrectOriginal!!,
              displayLabel = lastAutocorrectOriginal!!,
              type = SuggestionType.UNDO,
              isUndoAutocorrect = true,
              originalTypedWord = lastAutocorrectOriginal,
            )
          ) + base
        } else base
      }

    suggestionBarView?.render(
      suggestions = list,
      theme = theme,
      mode = resolvedMode,
      incognito = incognito,
      isVoiceListening = isVoiceListening,
      voicePartialText = voicePartialText,
    )
  }

  private fun refreshPanelUi() {
    val cfg = prefsRepo.snapshot
    val theme = themeRepo.getThemeById(appRulesRepo.resolveThemeIdForPackage(activePackageName))
    val panel = panelHostView ?: return
    val emojis =
      if (panelSearchQuery.isNotBlank() && activePanel == ImePanelType.EMOJI) {
        mediaRepo.searchEmojis(panelSearchQuery)
      } else {
        mediaRepo.getEmojisForCategory(panel.getSelectedEmojiCategory())
      }

    panel.renderPanel(
      type = activePanel,
      theme = theme,
      config = cfg,
      incognito = isIncognitoEffective(),
      emojis = emojis,
      favoriteEmojis = mediaRepo.favoriteEmojis.value,
      gifState = gifState,
      recentGifs = gifRepo.recents.value,
      favoriteGifs = gifRepo.favorites.value,
      stickerPacks = mediaRepo.getBuiltInStickerPacks(),
      recentStickerIds = mediaRepo.recentStickers.value,
      favoriteStickerIds = mediaRepo.favoriteStickers.value,
      clipboardItems = clipboardSnapshot,
      snippets = snippetsSnapshot,
      allThemes = themeRepo.themes.value,
      searchQuery = panelSearchQuery,
      isMiniKeyboardSearchActive = isSearchTypingMode,
    )
  }

  private fun handleKeyOutput(text: String, spec: KeySpec) {
    if (isSearchTypingMode) {
      if (spec.type == KeyType.ENTER) {
        isSearchTypingMode = false
        resolveContextAndRefresh()
      } else {
        panelSearchQuery += text
        onPanelSearchChanged()
      }
      return
    }

    val ic = currentInputConnection ?: return
    val cfg = prefsRepo.snapshot
    val incognito = isIncognitoEffective()

    if (text == " ") {
      // Double-space period
      val now = SystemClock.elapsedRealtime()
      if (cfg.doubleSpacePeriod && currentComposingWord.isEmpty() && now - lastSpaceTapMs < 360L) {
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        if (before.length == 2 && before[0].isLetterOrDigit() && before[1] == ' ') {
          ic.deleteSurroundingText(1, 0)
          ic.commitText(". ", 1)
          lastSpaceTapMs = 0L
          updateAutoShiftForCursor()
          refreshSuggestions()
          return
        }
      }
      lastSpaceTapMs = now
      commitCurrentWordWithAutocorrect(trailing = " ")
      return
    }

    // Punctuation boundary commits current word cleanly
    if (text.length == 1 && !text[0].isLetterOrDigit() && text[0] != '\'') {
      if (cfg.smartPunctuation && text in listOf(".", ",", "!", "?", ";", ":")) {
        commitCurrentWordWithAutocorrect(trailing = "")
        val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        if (before == " ") {
          ic.deleteSurroundingText(1, 0)
        }
        ic.commitText("$text ", 1)
      } else {
        commitCurrentWordWithAutocorrect(trailing = text)
      }
      updateAutoShiftForCursor()
      refreshSuggestions()
      return
    }

    lastAutocorrectOriginal = null
    lastAutocorrectReplacement = null
    currentComposingWord.append(text)
    ic.setComposingText(currentComposingWord.toString(), 1)

    if (shiftState == ShiftState.SINGLE) {
      shiftState = ShiftState.OFF
      refreshKeyboardOnly()
    }
    refreshSuggestions()
  }

  private fun commitCurrentWordWithAutocorrect(trailing: String) {
    val ic = currentInputConnection ?: return
    val cfg = prefsRepo.snapshot
    val incognito = isIncognitoEffective()
    val typed = currentComposingWord.toString()

    if (typed.isNotEmpty()) {
      val corrected =
        if (trailing == " " || trailing.isEmpty()) {
          suggestionEngine.autocorrectOnCommit(typed, activeLanguage, cfg.enableSpellCorrection)
        } else null

      val finalWord = corrected ?: typed
      if (corrected != null && corrected != typed) {
        lastAutocorrectOriginal = typed
        lastAutocorrectReplacement = corrected
      } else {
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
      }

      ic.commitText(finalWord + trailing, 1)
      previousCommittedWord = finalWord
      suggestionEngine.learnWord(
        word = finalWord,
        languageMode = activeLanguage,
        isIncognito = incognito,
        isSensitiveField = isFieldSensitive,
      )
      currentComposingWord.setLength(0)
    } else if (trailing.isNotEmpty()) {
      ic.commitText(trailing, 1)
    }

    updateAutoShiftForCursor()
    refreshSuggestions()
  }

  private fun handleBackspace() {
    if (isSearchTypingMode) {
      if (panelSearchQuery.isNotEmpty()) {
        panelSearchQuery = panelSearchQuery.dropLast(1)
        onPanelSearchChanged()
      }
      return
    }

    val ic = currentInputConnection ?: return
    if (currentComposingWord.isNotEmpty()) {
      currentComposingWord.deleteCharAt(currentComposingWord.length - 1)
      if (currentComposingWord.isEmpty()) {
        ic.commitText("", 1)
      } else {
        ic.setComposingText(currentComposingWord.toString(), 1)
      }
      refreshSuggestions()
      return
    }

    // Undo autocorrection on immediate backspace if desired
    if (lastAutocorrectOriginal != null && lastAutocorrectReplacement != null) {
      val rep = lastAutocorrectReplacement!!
      val before = ic.getTextBeforeCursor(rep.length + 1, 0)?.toString().orEmpty()
      if (before == "$rep ") {
        ic.deleteSurroundingText(rep.length + 1, 0)
        ic.commitText("$lastAutocorrectOriginal ", 1)
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        refreshSuggestions()
        return
      }
    }

    val selected = ic.getSelectedText(0)
    if (!selected.isNullOrEmpty()) {
      ic.commitText("", 1)
    } else {
      ic.deleteSurroundingText(1, 0)
    }
    updateAutoShiftForCursor()
    refreshSuggestions()
  }

  private fun handleBackspaceWord() {
    if (isSearchTypingMode) {
      panelSearchQuery = ""
      onPanelSearchChanged()
      return
    }
    val ic = currentInputConnection ?: return
    if (currentComposingWord.isNotEmpty()) {
      currentComposingWord.setLength(0)
      ic.commitText("", 1)
    } else {
      val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
      var delCount = 0
      var i = before.length - 1
      while (i >= 0 && before[i].isWhitespace()) {
        delCount++
        i--
      }
      while (i >= 0 && !before[i].isWhitespace()) {
        delCount++
        i--
      }
      if (delCount > 0) ic.deleteSurroundingText(delCount, 0)
    }
    refreshSuggestions()
  }

  private fun handleShiftToggle(longPress: Boolean) {
    shiftState =
      if (longPress) {
        if (shiftState == ShiftState.CAPS_LOCK) ShiftState.OFF else ShiftState.CAPS_LOCK
      } else {
        when (shiftState) {
          ShiftState.OFF -> ShiftState.SINGLE
          ShiftState.SINGLE -> ShiftState.CAPS_LOCK
          ShiftState.CAPS_LOCK -> ShiftState.OFF
        }
      }
    refreshKeyboardOnly()
  }

  private fun handleEnter() {
    if (isSearchTypingMode) {
      isSearchTypingMode = false
      resolveContextAndRefresh()
      return
    }

    commitCurrentWordWithAutocorrect(trailing = "")
    val ic = currentInputConnection ?: return
    val info = currentInputEditorInfo
    val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
    if (
      actionId != EditorInfo.IME_ACTION_NONE &&
        actionId != EditorInfo.IME_ACTION_UNSPECIFIED &&
        (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0
    ) {
      ic.performEditorAction(actionId)
    } else {
      sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }
    updateAutoShiftForCursor()
  }

  private fun handleLanguageSwitch(longPress: Boolean) {
    if (longPress) {
      val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      imm?.showInputMethodPicker()
      return
    }
    activeLanguage =
      when (activeLanguage) {
        LanguageMode.ENGLISH_TANGLISH -> LanguageMode.ENGLISH
        LanguageMode.ENGLISH -> LanguageMode.TAMIL
        LanguageMode.TAMIL -> LanguageMode.ENGLISH_TANGLISH
      }
    prefsRepo.update { it.copy(languageMode = activeLanguage) }
    currentPage =
      if (activeLanguage == LanguageMode.TAMIL) KeyboardPage.TAMIL_1 else KeyboardPage.ALPHA
    resolveContextAndRefresh()
  }

  private fun handleSwipeWord(touchedChars: String) {
    if (isSearchTypingMode) return
    val matches = suggestionEngine.matchSwipePath(touchedChars, activeLanguage)
    val best = matches.firstOrNull() ?: return
    val ic = currentInputConnection ?: return
    commitCurrentWordWithAutocorrect(trailing = "")
    val textToCommit =
      if (shiftState != ShiftState.OFF) best.text.replaceFirstChar { it.uppercaseChar() }
      else best.text
    ic.commitText("$textToCommit ", 1)
    previousCommittedWord = textToCommit
    suggestionEngine.learnWord(
      word = textToCommit,
      languageMode = activeLanguage,
      isIncognito = isIncognitoEffective(),
      isSensitiveField = isFieldSensitive,
    )
    if (shiftState == ShiftState.SINGLE) shiftState = ShiftState.OFF
    refreshKeyboardOnly()
    refreshSuggestions()
  }

  private fun handleSuggestionTap(item: SuggestionItem) {
    if (item.text == "__DONE_SEARCH__") {
      isSearchTypingMode = false
      resolveContextAndRefresh()
      return
    }

    val ic = currentInputConnection ?: return
    if (item.isUndoAutocorrect && lastAutocorrectOriginal != null && lastAutocorrectReplacement != null) {
      val rep = lastAutocorrectReplacement!!
      val before = ic.getTextBeforeCursor(rep.length + 1, 0)?.toString().orEmpty()
      if (before == "$rep ") {
        ic.deleteSurroundingText(rep.length + 1, 0)
        ic.commitText("$lastAutocorrectOriginal ", 1)
      }
      lastAutocorrectOriginal = null
      lastAutocorrectReplacement = null
      refreshSuggestions()
      return
    }

    currentComposingWord.setLength(0)
    ic.commitText("${item.text} ", 1)
    previousCommittedWord = item.text
    suggestionEngine.learnWord(
      word = item.text,
      languageMode = activeLanguage,
      isIncognito = isIncognitoEffective(),
      isSensitiveField = isFieldSensitive,
    )
    updateAutoShiftForCursor()
    refreshSuggestions()
  }

  private fun handleToolbarClick(id: ToolbarItemId) {
    when (id) {
      ToolbarItemId.EMOJI -> togglePanel(ImePanelType.EMOJI)
      ToolbarItemId.GIF -> {
        togglePanel(ImePanelType.GIF)
        if (activePanel == ImePanelType.GIF) loadGifCategory(GifCategory.TRENDING)
      }
      ToolbarItemId.STICKERS -> togglePanel(ImePanelType.STICKERS)
      ToolbarItemId.CLIPBOARD -> togglePanel(ImePanelType.CLIPBOARD)
      ToolbarItemId.MORE -> togglePanel(ImePanelType.MORE_MENU)
      ToolbarItemId.LANGUAGE -> handleLanguageSwitch(longPress = false)
      ToolbarItemId.INCOGNITO -> {
        val next = !isIncognitoEffective()
        manualIncognito = next
        if (next) {
          previousCommittedWord = null
          lastAutocorrectOriginal = null
          lastAutocorrectReplacement = null
        }
        resolveContextAndRefresh()
      }
      ToolbarItemId.VOICE -> toggleVoiceTyping()
      ToolbarItemId.SETTINGS -> openMainAppRoute("dashboard")
    }
  }

  private fun togglePanel(target: ImePanelType) {
    isSearchTypingMode = false
    panelSearchQuery = ""
    activePanel = if (activePanel == target) ImePanelType.NONE else target
    resolveContextAndRefresh()
  }

  private fun closeOverlayPanel() {
    isSearchTypingMode = false
    panelSearchQuery = ""
    activePanel = ImePanelType.NONE
    resolveContextAndRefresh()
  }

  private fun handleFloatingDrag(dx: Float, dy: Float) {
    val cfg = prefsRepo.snapshot
    if (!cfg.floatingEnabled) return
    prefsRepo.update {
      it.copy(
        floatingOffsetX = (it.floatingOffsetX + dx.toInt()).coerceAtLeast(0),
        floatingOffsetY = (it.floatingOffsetY + dy.toInt()).coerceAtLeast(0),
      )
    }
  }

  private fun onPanelSearchChanged() {
    if (activePanel == ImePanelType.GIF && panelSearchQuery.isNotBlank()) {
      serviceScope.launch {
        gifState = GifLoadState.Loading
        refreshPanelUi()
        gifState = gifRepo.searchGifs(panelSearchQuery)
        refreshPanelUi()
      }
    } else {
      refreshPanelUi()
    }
    refreshSuggestions()
  }

  private fun loadGifCategory(cat: GifCategory) {
    serviceScope.launch {
      gifState = GifLoadState.Loading
      refreshPanelUi()
      gifState = gifRepo.fetchByCategory(cat)
      refreshPanelUi()
    }
  }

  private fun createPanelListener(): SonicPanelHostView.Listener =
    object : SonicPanelHostView.Listener {
      override fun onClosePanel() = closeOverlayPanel()

      override fun onMoreAction(action: MoreMenuAction) {
        when (action) {
          MoreMenuAction.EMOJI -> togglePanel(ImePanelType.EMOJI)
          MoreMenuAction.STICKERS -> togglePanel(ImePanelType.STICKERS)
          MoreMenuAction.GIF_SEARCH -> {
            activePanel = ImePanelType.GIF
            resolveContextAndRefresh()
            loadGifCategory(GifCategory.TRENDING)
          }
          MoreMenuAction.CLIPBOARD -> togglePanel(ImePanelType.CLIPBOARD)
          MoreMenuAction.KEYBOARD_SIZE -> togglePanel(ImePanelType.RESIZE_LAYOUT)
          MoreMenuAction.FLOATING_MODE -> {
            prefsRepo.update { it.copy(floatingEnabled = !it.floatingEnabled) }
          }
          MoreMenuAction.SETTINGS -> openMainAppRoute("dashboard")
          MoreMenuAction.AUTOFILL -> openMainAppRoute("privacy")
          MoreMenuAction.LANGUAGES -> openMainAppRoute("languages")
          MoreMenuAction.THEMES -> togglePanel(ImePanelType.THEME_PICKER)
          MoreMenuAction.ONE_HANDED -> {
            prefsRepo.update {
              val next =
                when (it.oneHandedMode) {
                  OneHandedMode.OFF -> OneHandedMode.RIGHT
                  OneHandedMode.RIGHT -> OneHandedMode.LEFT
                  OneHandedMode.LEFT -> OneHandedMode.OFF
                }
              it.copy(oneHandedMode = next)
            }
          }
          MoreMenuAction.TEXT_EDIT -> togglePanel(ImePanelType.TEXT_EDIT)
        }
      }

      override fun onEmojiSelected(emoji: String) {
        currentInputConnection?.commitText(emoji, 1)
        mediaRepo.recordEmojiUsed(emoji, isIncognitoEffective())
      }

      override fun onEmojiFavoriteToggle(emoji: String) {
        mediaRepo.toggleFavoriteEmoji(emoji)
        refreshPanelUi()
      }

      override fun onEmojiBackspace() = handleBackspace()

      override fun onSearchFocusRequested(panelType: ImePanelType, currentQuery: String) {
        if (currentQuery == "__CATEGORY_REFRESH__" || currentQuery == "__TAB_REFRESH__") {
          panelSearchQuery = ""
          isSearchTypingMode = false
          refreshPanelUi()
          return
        }
        isSearchTypingMode = !isSearchTypingMode
        resolveContextAndRefresh()
      }

      override fun onGifCategorySelected(
        category: GifCategory,
        showRecents: Boolean,
        showFavorites: Boolean,
      ) {
        panelSearchQuery = ""
        isSearchTypingMode = false
        if (showRecents || showFavorites) {
          resolveContextAndRefresh()
        } else {
          resolveContextAndRefresh()
          loadGifCategory(category)
        }
      }

      override fun onGifInsertConfirmed(item: GifItem) {
        serviceScope.launch {
          val file = gifRepo.downloadGifToCache(item)
          if (file != null && commitRichFile(file, "image/gif", item.title)) {
            gifRepo.recordRecent(item, isIncognitoEffective())
            closeOverlayPanel()
          } else {
            // Graceful fallback when target text field does not accept image/gif
            currentInputConnection?.commitText(item.fullGifUrl, 1)
            Toast.makeText(
              this@SonicInputMethodService,
              "App doesn't accept direct GIFs — inserted GIF link",
              Toast.LENGTH_SHORT,
            ).show()
          }
        }
      }

      override fun onGifFavoriteToggle(item: GifItem) {
        gifRepo.toggleFavorite(item)
        refreshPanelUi()
      }

      override fun onStickerInsertConfirmed(item: StickerItem) {
        serviceScope.launch {
          val file = mediaRepo.prepareStickerPngFile(item)
          if (file != null && commitRichFile(file, "image/png", item.title)) {
            mediaRepo.recordStickerUsed(item.id, isIncognitoEffective())
            closeOverlayPanel()
          } else {
            val fallback = if (item.badgeEmoji.isNotBlank()) item.badgeEmoji else "⚡ ${item.title}"
            currentInputConnection?.commitText(fallback, 1)
            Toast.makeText(
              this@SonicInputMethodService,
              "App doesn't support sticker images — inserted sticker text",
              Toast.LENGTH_SHORT,
            ).show()
          }
        }
      }

      override fun onStickerFavoriteToggle(item: StickerItem) {
        mediaRepo.toggleFavoriteSticker(item.id)
        refreshPanelUi()
      }

      override fun onClipboardPaste(entry: ClipboardEntity) {
        currentInputConnection?.commitText(entry.content, 1)
        serviceScope.launch(Dispatchers.IO) { clipboardRepo.markUsed(entry.id) }
      }

      override fun onClipboardPinToggle(entry: ClipboardEntity) {
        serviceScope.launch(Dispatchers.IO) { clipboardRepo.togglePin(entry.id, entry.pinned) }
      }

      override fun onClipboardDelete(entry: ClipboardEntity) {
        serviceScope.launch(Dispatchers.IO) { clipboardRepo.deleteEntry(entry.id) }
      }

      override fun onClipboardClearAll() {
        serviceScope.launch(Dispatchers.IO) { clipboardRepo.clearAll() }
      }

      override fun onSnippetInsert(snippet: SnippetEntity) {
        currentInputConnection?.commitText(snippet.expansion, 1)
      }

      override fun onTextEditAction(action: TextEditAction) = handleTextEdit(action)

      override fun onTextEditInsertSymbol(symbol: String) {
        currentInputConnection?.commitText(symbol, 1)
      }

      override fun onUpdateConfig(transform: (KeyboardConfig) -> KeyboardConfig) {
        prefsRepo.update(transform)
      }

      override fun onResetFloatingPosition() {
        prefsRepo.update { it.copy(floatingOffsetX = 24, floatingOffsetY = 140) }
      }

      override fun onThemeSelected(themeId: String) {
        prefsRepo.update { it.copy(activeThemeId = themeId) }
      }

      override fun onOpenMainAppSection(route: String) = openMainAppRoute(route)
    }

  private fun handleTextEdit(action: TextEditAction) {
    val ic = currentInputConnection ?: return
    when (action) {
      TextEditAction.LEFT ->
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
      TextEditAction.RIGHT ->
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
      TextEditAction.UP ->
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
      TextEditAction.DOWN ->
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
      TextEditAction.WORD_LEFT -> {
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        var steps = 0
        var i = before.length - 1
        while (i >= 0 && before[i].isWhitespace()) { steps++; i-- }
        while (i >= 0 && !before[i].isWhitespace()) { steps++; i-- }
        repeat(steps.coerceAtLeast(1)) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) }
      }
      TextEditAction.WORD_RIGHT -> {
        val after = ic.getTextAfterCursor(40, 0)?.toString().orEmpty()
        var steps = 0
        var i = 0
        while (i < after.length && !after[i].isWhitespace()) { steps++; i++ }
        while (i < after.length && after[i].isWhitespace()) { steps++; i++ }
        repeat(steps.coerceAtLeast(1)) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) }
      }
      TextEditAction.HOME -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME)
      TextEditAction.END -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END)
      TextEditAction.TOGGLE_SELECT -> {
        isSelectionMode = !isSelectionMode
        refreshPanelUi()
      }
      TextEditAction.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
      TextEditAction.COPY -> ic.performContextMenuAction(android.R.id.copy)
      TextEditAction.CUT -> ic.performContextMenuAction(android.R.id.cut)
      TextEditAction.PASTE -> ic.performContextMenuAction(android.R.id.paste)
      TextEditAction.UNDO_AUTOCORRECT -> {
        val orig = lastAutocorrectOriginal
        val rep = lastAutocorrectReplacement
        if (orig != null && rep != null) {
          val before = ic.getTextBeforeCursor(rep.length + 1, 0)?.toString().orEmpty()
          if (before.endsWith("$rep ")) {
            ic.deleteSurroundingText(rep.length + 1, 0)
            ic.commitText("$orig ", 1)
          } else if (before.endsWith(rep)) {
            ic.deleteSurroundingText(rep.length, 0)
            ic.commitText(orig, 1)
          }
          lastAutocorrectOriginal = null
          lastAutocorrectReplacement = null
        }
      }
    }
  }

  private fun commitRichFile(file: File, mimeType: String, description: String): Boolean {
    val ic = currentInputConnection ?: return false
    val info = currentInputEditorInfo ?: return false
    val acceptedMimes = EditorInfoCompat.getContentMimeTypes(info)
    val supportsMime =
      acceptedMimes.any { pattern -> ClipDescription.compareMimeTypes(mimeType, pattern) }
    if (!supportsMime) return false

    val contentUri: Uri =
      runCatching {
          FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        }
        .getOrNull() ?: return false

    val inputContent =
      InputContentInfoCompat(contentUri, ClipDescription(description, arrayOf(mimeType)), null)
    val flags = InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
    return InputConnectionCompat.commitContent(ic, info, inputContent, flags, null)
  }

  private fun toggleVoiceTyping() {
    if (isVoiceListening) {
      stopVoiceTyping()
      return
    }
    val cfg = prefsRepo.snapshot
    if (!cfg.voiceTypingEnabled) {
      Toast.makeText(this, "Enable Voice Typing in SONIC Settings", Toast.LENGTH_SHORT).show()
      return
    }
    if (isIncognitoEffective()) {
      Toast.makeText(this, "Voice typing disabled in Incognito mode for privacy", Toast.LENGTH_SHORT).show()
      return
    }
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      Toast.makeText(this, "Grant Microphone permission in SONIC Voice Settings", Toast.LENGTH_SHORT).show()
      openMainAppRoute("voice")
      return
    }
    if (!SpeechRecognizer.isRecognitionAvailable(this)) {
      Toast.makeText(this, "Speech recognition service unavailable on this device", Toast.LENGTH_SHORT).show()
      return
    }

    val recognizer =
      speechRecognizer
        ?: SpeechRecognizer.createSpeechRecognizer(this).also { sr ->
          sr.setRecognitionListener(
            object : RecognitionListener {
              override fun onReadyForSpeech(params: Bundle?) {
                isVoiceListening = true
                voicePartialText = ""
                resolveContextAndRefresh()
              }
              override fun onBeginningOfSpeech() {}
              override fun onRmsChanged(rmsdB: Float) {}
              override fun onBufferReceived(buffer: ByteArray?) {}
              override fun onEndOfSpeech() {}
              override fun onError(error: Int) {
                isVoiceListening = false
                voicePartialText = ""
                resolveContextAndRefresh()
              }
              override fun onResults(results: Bundle?) {
                val text =
                  results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!text.isNullOrEmpty()) {
                  currentInputConnection?.commitText("$text ", 1)
                }
                isVoiceListening = false
                voicePartialText = ""
                resolveContextAndRefresh()
              }
              override fun onPartialResults(partialResults: Bundle?) {
                voicePartialText =
                  partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                refreshSuggestions()
              }
              override fun onEvent(eventType: Int, params: Bundle?) {}
            }
          )
          speechRecognizer = sr
        }

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(
          RecognizerIntent.EXTRA_LANGUAGE,
          if (activeLanguage == LanguageMode.TAMIL) "ta-IN" else cfg.voiceLanguageTag,
        )
      }
    isVoiceListening = true
    voicePartialText = ""
    resolveContextAndRefresh()
    runCatching { recognizer.startListening(intent) }.onFailure {
      isVoiceListening = false
      resolveContextAndRefresh()
    }
  }

  private fun stopVoiceTyping() {
    if (!isVoiceListening) return
    isVoiceListening = false
    voicePartialText = ""
    runCatching { speechRecognizer?.stopListening() }
    resolveContextAndRefresh()
  }

  private fun updateAutoShiftForCursor() {
    if (shiftState == ShiftState.CAPS_LOCK) return
    val cfg = prefsRepo.snapshot
    val ic = currentInputConnection
    val info = currentInputEditorInfo
    if (!cfg.autoCapitalization || ic == null || info == null || activeLanguage == LanguageMode.TAMIL) {
      shiftState = ShiftState.OFF
      refreshKeyboardOnly()
      return
    }
    val caps = ic.getCursorCapsMode(info.inputType)
    shiftState = if (caps != 0) ShiftState.SINGLE else ShiftState.OFF
    refreshKeyboardOnly()
  }

  private fun resolveEnterLabel(): String {
    val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
    return when (action) {
      EditorInfo.IME_ACTION_SEARCH -> "🔍"
      EditorInfo.IME_ACTION_SEND -> "➤"
      EditorInfo.IME_ACTION_NEXT -> "⇥"
      EditorInfo.IME_ACTION_DONE -> "✓"
      EditorInfo.IME_ACTION_GO -> "→"
      else -> "↵"
    }
  }

  private fun openMainAppRoute(route: String) {
    val intent =
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        putExtra(EXTRA_START_ROUTE, route)
      }
    startActivity(intent)
  }

  private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

  override fun onDestroy() {
    super.onDestroy()
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    runCatching { cm?.removePrimaryClipChangedListener(clipboardListener) }
    runCatching { speechRecognizer?.destroy() }
    speechRecognizer = null
    serviceScope.cancel()
  }

  companion object {
    const val EXTRA_START_ROUTE = "sonic_start_route"
  }
}
