package com.example.ui

import android.app.Application
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SonicApplication
import com.example.core.model.InstalledAppInfo
import com.example.core.model.KeyboardConfig
import com.example.core.model.KeyboardMode
import com.example.core.model.LanguageMode
import com.example.core.model.PerformanceMetrics
import com.example.core.model.SonicTheme
import com.example.core.model.ThemePresets
import com.example.core.model.ToolbarItemId
import com.example.core.perf.PerformanceTracker
import com.example.data.local.AppRuleEntity
import com.example.data.local.ClipboardEntity
import com.example.data.local.SnippetEntity
import com.example.data.local.UserWordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class ImeStatus(
  val isEnabledInSystem: Boolean = false,
  val isDefaultIme: Boolean = false,
)

class SonicViewModel(application: Application) : AndroidViewModel(application) {
  private val container = (application as SonicApplication).container
  private val prefsRepo = container.preferencesRepository
  private val themeRepo = container.themeRepository
  private val clipboardRepo = container.clipboardRepository
  private val appRulesRepo = container.appRulesRepository
  private val suggestionEngine = container.suggestionEngine
  private val gifRepo = container.gifRepository
  private val mediaRepo = container.emojiStickerRepository
  private val db = container.database

  val config: StateFlow<KeyboardConfig> = prefsRepo.config
  val themes: StateFlow<List<SonicTheme>> = themeRepo.themes
  val metrics: StateFlow<PerformanceMetrics> = PerformanceTracker.metrics

  val clipboardEntries: StateFlow<List<ClipboardEntity>> =
    clipboardRepo.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val snippets: StateFlow<List<SnippetEntity>> =
    clipboardRepo.snippets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val userDictionary: StateFlow<List<UserWordEntity>> =
    db.userDictionaryDao()
      .observeAll()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val appRules: StateFlow<Map<String, AppRuleEntity>> = appRulesRepo.rulesMap

  val customStickers = mediaRepo.customStickers

  private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

  private val _imeStatus = MutableStateFlow(ImeStatus())
  val imeStatus: StateFlow<ImeStatus> = _imeStatus.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  init {
    refreshImeStatus()
    loadInstalledApps()
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun postMessage(msg: String) {
    _statusMessage.value = msg
  }

  fun refreshImeStatus() {
    val ctx = getApplication<Application>()
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    val enabled =
      imm?.enabledInputMethodList?.any { it.packageName == ctx.packageName } == true
    val defaultIme =
      runCatching {
          Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }
        .getOrNull()
        .orEmpty()
    val isDefault = defaultIme.startsWith("${ctx.packageName}/")
    _imeStatus.value = ImeStatus(isEnabledInSystem = enabled, isDefaultIme = isDefault)
  }

  fun loadInstalledApps() {
    viewModelScope.launch {
      _installedApps.value = appRulesRepo.loadInstalledLauncherApps()
    }
  }

  fun updateConfig(transform: (KeyboardConfig) -> KeyboardConfig) {
    prefsRepo.update(transform)
  }

  fun moveToolbarItem(id: ToolbarItemId, direction: Int) {
    prefsRepo.update { cfg ->
      val sorted = cfg.toolbarItems.sortedBy { it.order }.toMutableList()
      val idx = sorted.indexOfFirst { it.id == id }
      val target = idx + direction
      if (idx in sorted.indices && target in sorted.indices) {
        val item = sorted.removeAt(idx)
        sorted.add(target, item)
        cfg.copy(toolbarItems = sorted.mapIndexed { i, t -> t.copy(order = i) })
      } else cfg
    }
  }

  fun toggleToolbarItem(id: ToolbarItemId) {
    prefsRepo.update { cfg ->
      cfg.copy(
        toolbarItems =
          cfg.toolbarItems.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
      )
    }
  }

  fun selectTheme(themeId: String) {
    prefsRepo.update { it.copy(activeThemeId = themeId) }
  }

  fun saveCustomTheme(theme: SonicTheme): SonicTheme {
    val saved = themeRepo.saveCustomTheme(theme)
    prefsRepo.update { it.copy(activeThemeId = saved.id) }
    postMessage("Saved theme \"${saved.name}\"")
    return saved
  }

  fun importThemeJson(json: String): Result<SonicTheme> {
    val res = themeRepo.importThemeJson(json)
    res.onSuccess { t ->
      prefsRepo.update { it.copy(activeThemeId = t.id) }
      postMessage("Imported theme \"${t.name}\"")
    }.onFailure { err ->
      postMessage("Invalid theme JSON: ${err.localizedMessage}")
    }
    return res
  }

  fun exportThemeJson(theme: SonicTheme): String = themeRepo.exportThemeJson(theme)

  fun resetThemes() {
    themeRepo.resetBuiltInThemes()
    prefsRepo.update { it.copy(activeThemeId = ThemePresets.LIQUID_GLASS.id) }
    postMessage("Themes reset to defaults")
  }

  fun setAppRule(
    packageName: String,
    mode: KeyboardMode,
    themeIdOverride: String? = null,
    languageOverride: LanguageMode? = null,
  ) {
    viewModelScope.launch(Dispatchers.IO) {
      appRulesRepo.setAppRule(packageName, mode, themeIdOverride, languageOverride)
    }
  }

  fun addCustomWord(word: String, languageTag: String) {
    val clean = word.trim()
    if (clean.length < 2) return
    val lang =
      when (languageTag) {
        "TA" -> LanguageMode.TAMIL
        "TG" -> LanguageMode.ENGLISH_TANGLISH
        else -> LanguageMode.ENGLISH
      }
    suggestionEngine.learnWord(
      word = clean,
      languageMode = lang,
      isIncognito = false,
      isSensitiveField = false,
      isCustomAdded = true,
    )
    postMessage("Added \"$clean\" to dictionary")
  }

  fun deleteUserWord(word: String) {
    viewModelScope.launch(Dispatchers.IO) { suggestionEngine.deleteWord(word) }
  }

  fun clearLearnedWords() {
    viewModelScope.launch(Dispatchers.IO) {
      suggestionEngine.clearLearnedWords()
      postMessage("Cleared auto-learned words")
    }
  }

  fun saveSnippet(shortcut: String, expansion: String) {
    viewModelScope.launch(Dispatchers.IO) {
      clipboardRepo.saveSnippet(shortcut, expansion)
      postMessage("Saved snippet /$shortcut")
    }
  }

  fun deleteSnippet(id: Long) {
    viewModelScope.launch(Dispatchers.IO) { clipboardRepo.deleteSnippet(id) }
  }

  fun toggleClipboardPin(entry: ClipboardEntity) {
    viewModelScope.launch(Dispatchers.IO) { clipboardRepo.togglePin(entry.id, entry.pinned) }
  }

  fun deleteClipboardEntry(id: Long) {
    viewModelScope.launch(Dispatchers.IO) { clipboardRepo.deleteEntry(id) }
  }

  fun clearUnpinnedClipboard() {
    viewModelScope.launch(Dispatchers.IO) {
      clipboardRepo.clearUnpinned()
      postMessage("Cleared unpinned clipboard items")
    }
  }

  fun clearAllClipboard() {
    viewModelScope.launch(Dispatchers.IO) {
      clipboardRepo.clearAll()
      postMessage("Cleared all clipboard history")
    }
  }

  fun addCustomSticker(title: String, emoji: String, hex: String) {
    mediaRepo.addCustomTextSticker(title, emoji, hex)
    postMessage("Added sticker \"$title\"")
  }

  fun deleteCustomSticker(id: String) {
    mediaRepo.deleteCustomSticker(id)
  }

  fun isGifApiConfigured(): Boolean = gifRepo.isApiKeyConfigured()

  fun clearGifAndMediaCache() {
    val freed = gifRepo.clearCache()
    val kb = freed / 1024L
    postMessage("Cleared ${kb} KB of cached media")
  }

  fun getActiveTheme(): SonicTheme {
    val activeId = config.value.activeThemeId
    return themes.value.firstOrNull { it.id == activeId } ?: ThemePresets.LIQUID_GLASS
  }

  suspend fun buildFullBackupJson(): String {
    val cfgJson = JSONObject(prefsRepo.exportConfigJson())
    val themesArr = JSONArray().apply {
      themeRepo.exportAllUserThemesJson().forEach { put(JSONObject(it)) }
    }
    val rulesArr = JSONArray().apply {
      db.appRuleDao().getAllSnapshot().forEach { r ->
        put(
          JSONObject().apply {
            put("packageName", r.packageName)
            put("modeName", r.modeName)
            put("themeIdOverride", r.themeIdOverride ?: "")
            put("languageOverride", r.languageOverride ?: "")
          }
        )
      }
    }
    val snippetsArr = JSONArray().apply {
      db.snippetDao().getAllSnapshot().forEach { s ->
        put(
          JSONObject().apply {
            put("shortcut", s.shortcut)
            put("expansion", s.expansion)
            put("folder", s.folder)
          }
        )
      }
    }
    return JSONObject()
      .apply {
        put("app", "SONIC Keyboard")
        put("backupVersion", 1)
        put("exportedAtMs", System.currentTimeMillis())
        put("config", cfgJson)
        put("customThemes", themesArr)
        put("appRules", rulesArr)
        put("snippets", snippetsArr)
      }
      .toString(2)
  }

  fun restoreFullBackupJson(rawJson: String) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
          val root = JSONObject(rawJson)
          val cfgObj = root.getJSONObject("config")
          prefsRepo.importConfigJson(cfgObj.toString()).getOrThrow()

          root.optJSONArray("customThemes")?.let { arr ->
            for (i in 0 until arr.length()) {
              themeRepo.importThemeJson(arr.getJSONObject(i).toString())
            }
          }
          root.optJSONArray("appRules")?.let { arr ->
            for (i in 0 until arr.length()) {
              val o = arr.getJSONObject(i)
              val pkg = o.optString("packageName")
              if (pkg.isNotBlank()) {
                val mode =
                  runCatching { KeyboardMode.valueOf(o.optString("modeName", "AUTO")) }
                    .getOrDefault(KeyboardMode.AUTO)
                val themeOv = o.optString("themeIdOverride").takeIf { it.isNotBlank() }
                val langOv =
                  o.optString("languageOverride")
                    .takeIf { it.isNotBlank() }
                    ?.let { runCatching { LanguageMode.valueOf(it) }.getOrNull() }
                appRulesRepo.setAppRule(pkg, mode, themeOv, langOv)
              }
            }
          }
          root.optJSONArray("snippets")?.let { arr ->
            for (i in 0 until arr.length()) {
              val o = arr.getJSONObject(i)
              clipboardRepo.saveSnippet(
                o.optString("shortcut"),
                o.optString("expansion"),
                o.optString("folder", "General"),
              )
            }
          }
        }
        .onSuccess { postMessage("Configuration backup restored") }
        .onFailure { err -> postMessage("Restore failed: ${err.localizedMessage}") }
    }
  }

  fun resetAllSettings() {
    prefsRepo.resetAll()
    themeRepo.resetBuiltInThemes()
    postMessage("All keyboard settings reset to factory defaults")
  }
}
