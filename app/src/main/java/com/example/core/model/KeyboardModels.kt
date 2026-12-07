package com.example.core.model

enum class KeyboardMode(val label: String, val subtitle: String) {
  AUTO("Adaptive Auto", "Uses per-app rules or defaults to Premium"),
  ULTRA_LIGHTWEIGHT("Ultra Lightweight", "Zero blur or animations — built for gaming"),
  PREMIUM("Premium Liquid Glass", "Translucent glass, reflections & smooth motion"),
}

enum class ResolvedKeyboardMode {
  ULTRA_LIGHTWEIGHT,
  PREMIUM,
}

enum class LanguageMode(val shortLabel: String, val displayName: String, val localeTag: String) {
  ENGLISH_TANGLISH("EN+TG", "English + Tanglish", "en_IN"),
  ENGLISH("EN", "English", "en_US"),
  TAMIL("தமிழ்", "Tamil (தமிழ்)", "ta_IN"),
}

enum class OneHandedMode(val label: String) {
  OFF("Standard"),
  LEFT("Left-Handed"),
  RIGHT("Right-Handed"),
}

enum class ToolbarItemId(val label: String) {
  EMOJI("Emoji"),
  GIF("GIF"),
  STICKERS("Stickers"),
  CLIPBOARD("Clipboard"),
  INCOGNITO("Incognito"),
  LANGUAGE("Language"),
  VOICE("Voice"),
  SETTINGS("Settings"),
  MORE("More"),
}

data class ToolbarItemConfig(
  val id: ToolbarItemId,
  val enabled: Boolean = true,
  val order: Int = id.ordinal,
)

enum class SuggestionType {
  ENGLISH,
  TANGLISH,
  TAMIL_SCRIPT,
  NEXT_WORD,
  AUTOCORRECT,
  UNDO,
  SNIPPET,
}

data class SuggestionItem(
  val text: String,
  val displayLabel: String = text,
  val type: SuggestionType = SuggestionType.ENGLISH,
  val confidence: Float = 1f,
  val isUndoAutocorrect: Boolean = false,
  val originalTypedWord: String? = null,
)

data class KeyboardConfig(
  val globalMode: KeyboardMode = KeyboardMode.AUTO,
  val fallbackDefaultMode: ResolvedKeyboardMode = ResolvedKeyboardMode.PREMIUM,
  val activeThemeId: String = "liquid_glass",
  val languageMode: LanguageMode = LanguageMode.ENGLISH_TANGLISH,
  val enableTanglishScriptChips: Boolean = true,
  val enableNextWordPrediction: Boolean = true,
  val enableSpellCorrection: Boolean = true,
  val autoCapitalization: Boolean = true,
  val smartPunctuation: Boolean = true,
  val doubleSpacePeriod: Boolean = true,
  val swipeTypingEnabled: Boolean = true,
  val numberRowEnabled: Boolean = true,
  val longPressSymbolsEnabled: Boolean = true,
  val keyPopupEnabled: Boolean = true,
  val keyLabelsEnabled: Boolean = true,
  val portraitHeightDp: Int = 278,
  val landscapeHeightDp: Int = 205,
  val widthPercent: Int = 100,
  val keyHeightDp: Int = 46,
  val keySpacingDp: Float = 5f,
  val keyCornerRadiusDp: Float = 10f,
  val keyFontSizeSp: Float = 20f,
  val toolbarHeightDp: Int = 44,
  val suggestionBarHeightDp: Int = 38,
  val hapticStrength: Float = 0.55f,
  val soundVolume: Float = 0.0f,
  val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
  val floatingEnabled: Boolean = false,
  val floatingWidthDp: Int = 310,
  val floatingHeightDp: Int = 248,
  val floatingOffsetX: Int = 24,
  val floatingOffsetY: Int = 140,
  val incognitoDefault: Boolean = false,
  val autoIncognitoSensitiveFields: Boolean = true,
  val clipboardEnabled: Boolean = true,
  val clipboardMaxItems: Int = 40,
  val clipboardRetentionHours: Int = 72,
  val voiceTypingEnabled: Boolean = true,
  val voiceLanguageTag: String = "en-IN",
  val gifSafeSearch: String = "pg-13",
  val appDarkThemeMode: String = "SYSTEM", // SYSTEM, DARK, LIGHT
  val appDynamicColor: Boolean = false,
  val toolbarItems: List<ToolbarItemConfig> = defaultToolbarItems(),
  val customSymbolOverrides: String = "@#₹%&-+()/*\"':;!?~",
) {
  companion object {
    fun defaultToolbarItems(): List<ToolbarItemConfig> =
      listOf(
        ToolbarItemConfig(ToolbarItemId.EMOJI, true, 0),
        ToolbarItemConfig(ToolbarItemId.GIF, true, 1),
        ToolbarItemConfig(ToolbarItemId.STICKERS, true, 2),
        ToolbarItemConfig(ToolbarItemId.CLIPBOARD, true, 3),
        ToolbarItemConfig(ToolbarItemId.LANGUAGE, true, 4),
        ToolbarItemConfig(ToolbarItemId.VOICE, true, 5),
        ToolbarItemConfig(ToolbarItemId.SETTINGS, true, 6),
        ToolbarItemConfig(ToolbarItemId.MORE, true, 7),
        ToolbarItemConfig(ToolbarItemId.INCOGNITO, true, 8),
      )
  }
}

data class PerformanceMetrics(
  val coldStartupMs: Long = 0L,
  val warmStartupMs: Long = 0L,
  val lastKeyLatencyMicros: Long = 0L,
  val lastSuggestionLatencyMicros: Long = 0L,
  val activeMode: ResolvedKeyboardMode = ResolvedKeyboardMode.PREMIUM,
  val activePackageName: String = "",
  val javaHeapUsedMb: Float = 0f,
  val totalSessionKeystrokes: Long = 0L,
  val incognitoActive: Boolean = false,
)

data class InstalledAppInfo(
  val packageName: String,
  val appName: String,
)
