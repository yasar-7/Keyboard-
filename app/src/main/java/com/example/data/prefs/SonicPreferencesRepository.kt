package com.example.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.example.core.model.KeyboardConfig
import com.example.core.model.KeyboardMode
import com.example.core.model.LanguageMode
import com.example.core.model.OneHandedMode
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.ToolbarItemConfig
import com.example.core.model.ToolbarItemId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class SonicPreferencesRepository(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _config = MutableStateFlow(loadConfig())
  val config: StateFlow<KeyboardConfig> = _config.asStateFlow()

  // Lightweight in-memory snapshot for zero-allocation fast reads inside IME
  @Volatile
  var snapshot: KeyboardConfig = _config.value
    private set

  fun update(transform: (KeyboardConfig) -> KeyboardConfig) {
    val updated = transform(_config.value)
    saveConfig(updated)
    snapshot = updated
    _config.value = updated
  }

  fun resetAll() {
    prefs.edit().clear().apply()
    val defaults = KeyboardConfig()
    saveConfig(defaults)
    snapshot = defaults
    _config.value = defaults
  }

  fun exportConfigJson(): String {
    val c = snapshot
    return JSONObject()
      .apply {
        put("globalMode", c.globalMode.name)
        put("fallbackDefaultMode", c.fallbackDefaultMode.name)
        put("activeThemeId", c.activeThemeId)
        put("languageMode", c.languageMode.name)
        put("enableTanglishScriptChips", c.enableTanglishScriptChips)
        put("enableNextWordPrediction", c.enableNextWordPrediction)
        put("enableSpellCorrection", c.enableSpellCorrection)
        put("autoCapitalization", c.autoCapitalization)
        put("smartPunctuation", c.smartPunctuation)
        put("doubleSpacePeriod", c.doubleSpacePeriod)
        put("swipeTypingEnabled", c.swipeTypingEnabled)
        put("numberRowEnabled", c.numberRowEnabled)
        put("longPressSymbolsEnabled", c.longPressSymbolsEnabled)
        put("keyPopupEnabled", c.keyPopupEnabled)
        put("keyLabelsEnabled", c.keyLabelsEnabled)
        put("portraitHeightDp", c.portraitHeightDp)
        put("landscapeHeightDp", c.landscapeHeightDp)
        put("widthPercent", c.widthPercent)
        put("keyHeightDp", c.keyHeightDp)
        put("keySpacingDp", c.keySpacingDp.toDouble())
        put("keyCornerRadiusDp", c.keyCornerRadiusDp.toDouble())
        put("keyFontSizeSp", c.keyFontSizeSp.toDouble())
        put("toolbarHeightDp", c.toolbarHeightDp)
        put("suggestionBarHeightDp", c.suggestionBarHeightDp)
        put("hapticStrength", c.hapticStrength.toDouble())
        put("soundVolume", c.soundVolume.toDouble())
        put("oneHandedMode", c.oneHandedMode.name)
        put("floatingEnabled", c.floatingEnabled)
        put("floatingWidthDp", c.floatingWidthDp)
        put("floatingHeightDp", c.floatingHeightDp)
        put("floatingOffsetX", c.floatingOffsetX)
        put("floatingOffsetY", c.floatingOffsetY)
        put("incognitoDefault", c.incognitoDefault)
        put("autoIncognitoSensitiveFields", c.autoIncognitoSensitiveFields)
        put("clipboardEnabled", c.clipboardEnabled)
        put("clipboardMaxItems", c.clipboardMaxItems)
        put("clipboardRetentionHours", c.clipboardRetentionHours)
        put("voiceTypingEnabled", c.voiceTypingEnabled)
        put("voiceLanguageTag", c.voiceLanguageTag)
        put("gifSafeSearch", c.gifSafeSearch)
        put("appDarkThemeMode", c.appDarkThemeMode)
        put("appDynamicColor", c.appDynamicColor)
        put("customSymbolOverrides", c.customSymbolOverrides)
        put("toolbarItems", serializeToolbarItems(c.toolbarItems))
      }
      .toString()
  }

  fun importConfigJson(json: String): Result<KeyboardConfig> {
    return runCatching {
      val obj = JSONObject(json)
      val def = KeyboardConfig()
      val imported =
        KeyboardConfig(
          globalMode =
            runCatching { KeyboardMode.valueOf(obj.optString("globalMode", def.globalMode.name)) }
              .getOrDefault(def.globalMode),
          fallbackDefaultMode =
            runCatching {
                ResolvedKeyboardMode.valueOf(
                  obj.optString("fallbackDefaultMode", def.fallbackDefaultMode.name)
                )
              }
              .getOrDefault(def.fallbackDefaultMode),
          activeThemeId = obj.optString("activeThemeId", def.activeThemeId).ifBlank { def.activeThemeId },
          languageMode =
            runCatching { LanguageMode.valueOf(obj.optString("languageMode", def.languageMode.name)) }
              .getOrDefault(def.languageMode),
          enableTanglishScriptChips = obj.optBoolean("enableTanglishScriptChips", def.enableTanglishScriptChips),
          enableNextWordPrediction = obj.optBoolean("enableNextWordPrediction", def.enableNextWordPrediction),
          enableSpellCorrection = obj.optBoolean("enableSpellCorrection", def.enableSpellCorrection),
          autoCapitalization = obj.optBoolean("autoCapitalization", def.autoCapitalization),
          smartPunctuation = obj.optBoolean("smartPunctuation", def.smartPunctuation),
          doubleSpacePeriod = obj.optBoolean("doubleSpacePeriod", def.doubleSpacePeriod),
          swipeTypingEnabled = obj.optBoolean("swipeTypingEnabled", def.swipeTypingEnabled),
          numberRowEnabled = obj.optBoolean("numberRowEnabled", def.numberRowEnabled),
          longPressSymbolsEnabled = obj.optBoolean("longPressSymbolsEnabled", def.longPressSymbolsEnabled),
          keyPopupEnabled = obj.optBoolean("keyPopupEnabled", def.keyPopupEnabled),
          keyLabelsEnabled = obj.optBoolean("keyLabelsEnabled", def.keyLabelsEnabled),
          portraitHeightDp = obj.optInt("portraitHeightDp", def.portraitHeightDp).coerceIn(200, 380),
          landscapeHeightDp = obj.optInt("landscapeHeightDp", def.landscapeHeightDp).coerceIn(150, 290),
          widthPercent = obj.optInt("widthPercent", def.widthPercent).coerceIn(70, 100),
          keyHeightDp = obj.optInt("keyHeightDp", def.keyHeightDp).coerceIn(34, 64),
          keySpacingDp = obj.optDouble("keySpacingDp", def.keySpacingDp.toDouble()).toFloat().coerceIn(1f, 12f),
          keyCornerRadiusDp =
            obj.optDouble("keyCornerRadiusDp", def.keyCornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 24f),
          keyFontSizeSp =
            obj.optDouble("keyFontSizeSp", def.keyFontSizeSp.toDouble()).toFloat().coerceIn(13f, 28f),
          toolbarHeightDp = obj.optInt("toolbarHeightDp", def.toolbarHeightDp).coerceIn(32, 58),
          suggestionBarHeightDp = obj.optInt("suggestionBarHeightDp", def.suggestionBarHeightDp).coerceIn(28, 54),
          hapticStrength = obj.optDouble("hapticStrength", def.hapticStrength.toDouble()).toFloat().coerceIn(0f, 1f),
          soundVolume = obj.optDouble("soundVolume", def.soundVolume.toDouble()).toFloat().coerceIn(0f, 1f),
          oneHandedMode =
            runCatching { OneHandedMode.valueOf(obj.optString("oneHandedMode", def.oneHandedMode.name)) }
              .getOrDefault(def.oneHandedMode),
          floatingEnabled = obj.optBoolean("floatingEnabled", def.floatingEnabled),
          floatingWidthDp = obj.optInt("floatingWidthDp", def.floatingWidthDp).coerceIn(240, 380),
          floatingHeightDp = obj.optInt("floatingHeightDp", def.floatingHeightDp).coerceIn(190, 340),
          floatingOffsetX = obj.optInt("floatingOffsetX", def.floatingOffsetX),
          floatingOffsetY = obj.optInt("floatingOffsetY", def.floatingOffsetY),
          incognitoDefault = obj.optBoolean("incognitoDefault", def.incognitoDefault),
          autoIncognitoSensitiveFields =
            obj.optBoolean("autoIncognitoSensitiveFields", def.autoIncognitoSensitiveFields),
          clipboardEnabled = obj.optBoolean("clipboardEnabled", def.clipboardEnabled),
          clipboardMaxItems = obj.optInt("clipboardMaxItems", def.clipboardMaxItems).coerceIn(10, 200),
          clipboardRetentionHours = obj.optInt("clipboardRetentionHours", def.clipboardRetentionHours).coerceIn(1, 720),
          voiceTypingEnabled = obj.optBoolean("voiceTypingEnabled", def.voiceTypingEnabled),
          voiceLanguageTag = obj.optString("voiceLanguageTag", def.voiceLanguageTag).ifBlank { def.voiceLanguageTag },
          gifSafeSearch = obj.optString("gifSafeSearch", def.gifSafeSearch).ifBlank { def.gifSafeSearch },
          appDarkThemeMode = obj.optString("appDarkThemeMode", def.appDarkThemeMode),
          appDynamicColor = obj.optBoolean("appDynamicColor", def.appDynamicColor),
          customSymbolOverrides = obj.optString("customSymbolOverrides", def.customSymbolOverrides),
          toolbarItems = parseToolbarItems(obj.optString("toolbarItems", "")),
        )
      saveConfig(imported)
      snapshot = imported
      _config.value = imported
      imported
    }
  }

  private fun loadConfig(): KeyboardConfig {
    val rawJson = prefs.getString(KEY_CONFIG_JSON, null) ?: return KeyboardConfig()
    return importConfigJsonSilent(rawJson) ?: KeyboardConfig()
  }

  private fun importConfigJsonSilent(json: String): KeyboardConfig? {
    return runCatching {
      val obj = JSONObject(json)
      val def = KeyboardConfig()
      KeyboardConfig(
        globalMode =
          runCatching { KeyboardMode.valueOf(obj.optString("globalMode", def.globalMode.name)) }
            .getOrDefault(def.globalMode),
        fallbackDefaultMode =
          runCatching {
              ResolvedKeyboardMode.valueOf(
                obj.optString("fallbackDefaultMode", def.fallbackDefaultMode.name)
              )
            }
            .getOrDefault(def.fallbackDefaultMode),
        activeThemeId = obj.optString("activeThemeId", def.activeThemeId).ifBlank { def.activeThemeId },
        languageMode =
          runCatching { LanguageMode.valueOf(obj.optString("languageMode", def.languageMode.name)) }
            .getOrDefault(def.languageMode),
        enableTanglishScriptChips = obj.optBoolean("enableTanglishScriptChips", def.enableTanglishScriptChips),
        enableNextWordPrediction = obj.optBoolean("enableNextWordPrediction", def.enableNextWordPrediction),
        enableSpellCorrection = obj.optBoolean("enableSpellCorrection", def.enableSpellCorrection),
        autoCapitalization = obj.optBoolean("autoCapitalization", def.autoCapitalization),
        smartPunctuation = obj.optBoolean("smartPunctuation", def.smartPunctuation),
        doubleSpacePeriod = obj.optBoolean("doubleSpacePeriod", def.doubleSpacePeriod),
        swipeTypingEnabled = obj.optBoolean("swipeTypingEnabled", def.swipeTypingEnabled),
        numberRowEnabled = obj.optBoolean("numberRowEnabled", def.numberRowEnabled),
        longPressSymbolsEnabled = obj.optBoolean("longPressSymbolsEnabled", def.longPressSymbolsEnabled),
        keyPopupEnabled = obj.optBoolean("keyPopupEnabled", def.keyPopupEnabled),
        keyLabelsEnabled = obj.optBoolean("keyLabelsEnabled", def.keyLabelsEnabled),
        portraitHeightDp = obj.optInt("portraitHeightDp", def.portraitHeightDp).coerceIn(200, 380),
        landscapeHeightDp = obj.optInt("landscapeHeightDp", def.landscapeHeightDp).coerceIn(150, 290),
        widthPercent = obj.optInt("widthPercent", def.widthPercent).coerceIn(70, 100),
        keyHeightDp = obj.optInt("keyHeightDp", def.keyHeightDp).coerceIn(34, 64),
        keySpacingDp = obj.optDouble("keySpacingDp", def.keySpacingDp.toDouble()).toFloat().coerceIn(1f, 12f),
        keyCornerRadiusDp =
          obj.optDouble("keyCornerRadiusDp", def.keyCornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 24f),
        keyFontSizeSp =
          obj.optDouble("keyFontSizeSp", def.keyFontSizeSp.toDouble()).toFloat().coerceIn(13f, 28f),
        toolbarHeightDp = obj.optInt("toolbarHeightDp", def.toolbarHeightDp).coerceIn(32, 58),
        suggestionBarHeightDp = obj.optInt("suggestionBarHeightDp", def.suggestionBarHeightDp).coerceIn(28, 54),
        hapticStrength = obj.optDouble("hapticStrength", def.hapticStrength.toDouble()).toFloat().coerceIn(0f, 1f),
        soundVolume = obj.optDouble("soundVolume", def.soundVolume.toDouble()).toFloat().coerceIn(0f, 1f),
        oneHandedMode =
          runCatching { OneHandedMode.valueOf(obj.optString("oneHandedMode", def.oneHandedMode.name)) }
            .getOrDefault(def.oneHandedMode),
        floatingEnabled = obj.optBoolean("floatingEnabled", def.floatingEnabled),
        floatingWidthDp = obj.optInt("floatingWidthDp", def.floatingWidthDp).coerceIn(240, 380),
        floatingHeightDp = obj.optInt("floatingHeightDp", def.floatingHeightDp).coerceIn(190, 340),
        floatingOffsetX = obj.optInt("floatingOffsetX", def.floatingOffsetX),
        floatingOffsetY = obj.optInt("floatingOffsetY", def.floatingOffsetY),
        incognitoDefault = obj.optBoolean("incognitoDefault", def.incognitoDefault),
        autoIncognitoSensitiveFields =
          obj.optBoolean("autoIncognitoSensitiveFields", def.autoIncognitoSensitiveFields),
        clipboardEnabled = obj.optBoolean("clipboardEnabled", def.clipboardEnabled),
        clipboardMaxItems = obj.optInt("clipboardMaxItems", def.clipboardMaxItems).coerceIn(10, 200),
        clipboardRetentionHours = obj.optInt("clipboardRetentionHours", def.clipboardRetentionHours).coerceIn(1, 720),
        voiceTypingEnabled = obj.optBoolean("voiceTypingEnabled", def.voiceTypingEnabled),
        voiceLanguageTag = obj.optString("voiceLanguageTag", def.voiceLanguageTag).ifBlank { def.voiceLanguageTag },
        gifSafeSearch = obj.optString("gifSafeSearch", def.gifSafeSearch).ifBlank { def.gifSafeSearch },
        appDarkThemeMode = obj.optString("appDarkThemeMode", def.appDarkThemeMode),
        appDynamicColor = obj.optBoolean("appDynamicColor", def.appDynamicColor),
        customSymbolOverrides = obj.optString("customSymbolOverrides", def.customSymbolOverrides),
        toolbarItems = parseToolbarItems(obj.optString("toolbarItems", "")),
      )
    }.getOrNull()
  }

  private fun saveConfig(config: KeyboardConfig) {
    val json =
      JSONObject()
        .apply {
          put("globalMode", config.globalMode.name)
          put("fallbackDefaultMode", config.fallbackDefaultMode.name)
          put("activeThemeId", config.activeThemeId)
          put("languageMode", config.languageMode.name)
          put("enableTanglishScriptChips", config.enableTanglishScriptChips)
          put("enableNextWordPrediction", config.enableNextWordPrediction)
          put("enableSpellCorrection", config.enableSpellCorrection)
          put("autoCapitalization", config.autoCapitalization)
          put("smartPunctuation", config.smartPunctuation)
          put("doubleSpacePeriod", config.doubleSpacePeriod)
          put("swipeTypingEnabled", config.swipeTypingEnabled)
          put("numberRowEnabled", config.numberRowEnabled)
          put("longPressSymbolsEnabled", config.longPressSymbolsEnabled)
          put("keyPopupEnabled", config.keyPopupEnabled)
          put("keyLabelsEnabled", config.keyLabelsEnabled)
          put("portraitHeightDp", config.portraitHeightDp)
          put("landscapeHeightDp", config.landscapeHeightDp)
          put("widthPercent", config.widthPercent)
          put("keyHeightDp", config.keyHeightDp)
          put("keySpacingDp", config.keySpacingDp.toDouble())
          put("keyCornerRadiusDp", config.keyCornerRadiusDp.toDouble())
          put("keyFontSizeSp", config.keyFontSizeSp.toDouble())
          put("toolbarHeightDp", config.toolbarHeightDp)
          put("suggestionBarHeightDp", config.suggestionBarHeightDp)
          put("hapticStrength", config.hapticStrength.toDouble())
          put("soundVolume", config.soundVolume.toDouble())
          put("oneHandedMode", config.oneHandedMode.name)
          put("floatingEnabled", config.floatingEnabled)
          put("floatingWidthDp", config.floatingWidthDp)
          put("floatingHeightDp", config.floatingHeightDp)
          put("floatingOffsetX", config.floatingOffsetX)
          put("floatingOffsetY", config.floatingOffsetY)
          put("incognitoDefault", config.incognitoDefault)
          put("autoIncognitoSensitiveFields", config.autoIncognitoSensitiveFields)
          put("clipboardEnabled", config.clipboardEnabled)
          put("clipboardMaxItems", config.clipboardMaxItems)
          put("clipboardRetentionHours", config.clipboardRetentionHours)
          put("voiceTypingEnabled", config.voiceTypingEnabled)
          put("voiceLanguageTag", config.voiceLanguageTag)
          put("gifSafeSearch", config.gifSafeSearch)
          put("appDarkThemeMode", config.appDarkThemeMode)
          put("appDynamicColor", config.appDynamicColor)
          put("customSymbolOverrides", config.customSymbolOverrides)
          put("toolbarItems", serializeToolbarItems(config.toolbarItems))
        }
        .toString()
    prefs.edit().putString(KEY_CONFIG_JSON, json).apply()
  }

  private fun serializeToolbarItems(items: List<ToolbarItemConfig>): String {
    val arr = JSONArray()
    items.sortedBy { it.order }.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id.name)
          put("enabled", item.enabled)
          put("order", item.order)
        }
      )
    }
    return arr.toString()
  }

  private fun parseToolbarItems(raw: String): List<ToolbarItemConfig> {
    if (raw.isBlank()) return KeyboardConfig.defaultToolbarItems()
    return runCatching {
      val arr = JSONArray(raw)
      val parsed = mutableListOf<ToolbarItemConfig>()
      val seen = mutableSetOf<ToolbarItemId>()
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        val id = runCatching { ToolbarItemId.valueOf(o.getString("id")) }.getOrNull() ?: continue
        if (seen.add(id)) {
          parsed.add(ToolbarItemConfig(id = id, enabled = o.optBoolean("enabled", true), order = i))
        }
      }
      ToolbarItemId.entries.forEach { id ->
        if (seen.add(id)) {
          parsed.add(ToolbarItemConfig(id = id, enabled = true, order = parsed.size))
        }
      }
      parsed
    }.getOrDefault(KeyboardConfig.defaultToolbarItems())
  }

  companion object {
    private const val PREFS_NAME = "sonic_keyboard_prefs"
    private const val KEY_CONFIG_JSON = "keyboard_config_v1"
  }
}
