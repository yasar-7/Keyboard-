package com.example.core.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

enum class KeyShape(val label: String) {
  ROUNDED("Rounded"),
  SQUIRCLE("Squircle"),
  PILL("Pill"),
  SHARP("Precision"),
}

enum class BlurQuality(val label: String) {
  OFF("Off"),
  LOW("Low (Fast)"),
  HIGH("High (Glass)"),
}

data class SonicTheme(
  val id: String,
  val name: String,
  val subtitle: String = "",
  val isBuiltIn: Boolean = false,
  val isPremiumPack: Boolean = false,
  val backgroundColorHex: String = "#0B1220",
  val backgroundGradientEndHex: String = "#111B2E",
  val keyColorHex: String = "#1D2A42",
  val specialKeyColorHex: String = "#152036",
  val accentKeyColorHex: String = "#06B6D4",
  val keyPressedColorHex: String = "#2A3E63",
  val keyTextColorHex: String = "#F1F5F9",
  val secondaryTextColorHex: String = "#94A3B8",
  val accentTextColorHex: String = "#06121C",
  val keyBorderColorHex: String = "#38BDF8",
  val glassHighlightHex: String = "#67E8F9",
  val toolbarBackgroundHex: String = "#0E1729",
  val suggestionBarBackgroundHex: String = "#0B1323",
  val surfaceTransparency: Float = 0.90f,
  val keyTransparency: Float = 0.72f,
  val blurRadiusDp: Float = 14f,
  val blurQuality: BlurQuality = BlurQuality.LOW,
  val keyShape: KeyShape = KeyShape.ROUNDED,
  val cornerRadiusDp: Float = 10f,
  val keyBorderWidthDp: Float = 0.8f,
  val shadowElevationDp: Float = 3f,
  val fontFamilyName: String = "Plus Jakarta Sans",
  val hasGlassReflection: Boolean = true,
  val hasAnimatedRipple: Boolean = true,
)

object ThemeJsonSerializer {
  private val hexRegex = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val mapType =
    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
  private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType).indent("  ")

  fun parseColorSafe(hex: String, fallback: Int): Int {
    val clean = hex.trim()
    if (!hexRegex.matches(clean)) return fallback
    return try {
      val digits = clean.substring(1)
      val value = digits.toLong(16)
      if (digits.length == 6) {
        (0xFF000000L or value).toInt()
      } else {
        value.toInt()
      }
    } catch (_: Throwable) {
      fallback
    }
  }

  private fun sanitizeHex(raw: Any?, fallback: String): String {
    val trimmed = (raw as? String)?.trim().orEmpty()
    return if (hexRegex.matches(trimmed)) trimmed.uppercase() else fallback
  }

  private fun asFloat(raw: Any?, fallback: Float): Float {
    return when (raw) {
      is Number -> raw.toFloat()
      is String -> raw.toFloatOrNull() ?: fallback
      else -> fallback
    }
  }

  private fun asBool(raw: Any?, fallback: Boolean): Boolean {
    return when (raw) {
      is Boolean -> raw
      is String -> raw.toBooleanStrictOrNull() ?: fallback
      else -> fallback
    }
  }

  fun toJson(theme: SonicTheme): String {
    val map =
      linkedMapOf<String, Any?>(
        "schemaVersion" to 1,
        "id" to theme.id,
        "name" to theme.name,
        "subtitle" to theme.subtitle,
        "isBuiltIn" to false,
        "isPremiumPack" to theme.isPremiumPack,
        "backgroundColorHex" to theme.backgroundColorHex,
        "backgroundGradientEndHex" to theme.backgroundGradientEndHex,
        "keyColorHex" to theme.keyColorHex,
        "specialKeyColorHex" to theme.specialKeyColorHex,
        "accentKeyColorHex" to theme.accentKeyColorHex,
        "keyPressedColorHex" to theme.keyPressedColorHex,
        "keyTextColorHex" to theme.keyTextColorHex,
        "secondaryTextColorHex" to theme.secondaryTextColorHex,
        "accentTextColorHex" to theme.accentTextColorHex,
        "keyBorderColorHex" to theme.keyBorderColorHex,
        "glassHighlightHex" to theme.glassHighlightHex,
        "toolbarBackgroundHex" to theme.toolbarBackgroundHex,
        "suggestionBarBackgroundHex" to theme.suggestionBarBackgroundHex,
        "surfaceTransparency" to theme.surfaceTransparency.toDouble(),
        "keyTransparency" to theme.keyTransparency.toDouble(),
        "blurRadiusDp" to theme.blurRadiusDp.toDouble(),
        "blurQuality" to theme.blurQuality.name,
        "keyShape" to theme.keyShape.name,
        "cornerRadiusDp" to theme.cornerRadiusDp.toDouble(),
        "keyBorderWidthDp" to theme.keyBorderWidthDp.toDouble(),
        "shadowElevationDp" to theme.shadowElevationDp.toDouble(),
        "fontFamilyName" to theme.fontFamilyName,
        "hasGlassReflection" to theme.hasGlassReflection,
        "hasAnimatedRipple" to theme.hasAnimatedRipple,
      )
    return mapAdapter.toJson(map)
  }

  fun fromJson(json: String): Result<SonicTheme> {
    return runCatching {
      val obj = mapAdapter.fromJson(json) ?: error("Empty theme JSON")
      val base = ThemePresets.LIQUID_GLASS
      val name = (obj["name"] as? String)?.trim().orEmpty()
      require(name.isNotEmpty()) { "Theme JSON missing required 'name' field." }

      val rawId = (obj["id"] as? String)?.trim().orEmpty()
      val id =
        rawId.ifEmpty {
          "imported_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis() % 10000}"
        }
      val blurQuality =
        runCatching { BlurQuality.valueOf((obj["blurQuality"] as? String) ?: base.blurQuality.name) }
          .getOrDefault(base.blurQuality)
      val keyShape =
        runCatching { KeyShape.valueOf((obj["keyShape"] as? String) ?: base.keyShape.name) }
          .getOrDefault(base.keyShape)

      SonicTheme(
        id = id,
        name = name.take(40),
        subtitle = ((obj["subtitle"] as? String) ?: "Imported Theme").take(80),
        isBuiltIn = false,
        isPremiumPack = asBool(obj["isPremiumPack"], false),
        backgroundColorHex = sanitizeHex(obj["backgroundColorHex"], base.backgroundColorHex),
        backgroundGradientEndHex =
          sanitizeHex(obj["backgroundGradientEndHex"], base.backgroundGradientEndHex),
        keyColorHex = sanitizeHex(obj["keyColorHex"], base.keyColorHex),
        specialKeyColorHex = sanitizeHex(obj["specialKeyColorHex"], base.specialKeyColorHex),
        accentKeyColorHex = sanitizeHex(obj["accentKeyColorHex"], base.accentKeyColorHex),
        keyPressedColorHex = sanitizeHex(obj["keyPressedColorHex"], base.keyPressedColorHex),
        keyTextColorHex = sanitizeHex(obj["keyTextColorHex"], base.keyTextColorHex),
        secondaryTextColorHex =
          sanitizeHex(obj["secondaryTextColorHex"], base.secondaryTextColorHex),
        accentTextColorHex = sanitizeHex(obj["accentTextColorHex"], base.accentTextColorHex),
        keyBorderColorHex = sanitizeHex(obj["keyBorderColorHex"], base.keyBorderColorHex),
        glassHighlightHex = sanitizeHex(obj["glassHighlightHex"], base.glassHighlightHex),
        toolbarBackgroundHex =
          sanitizeHex(obj["toolbarBackgroundHex"], base.toolbarBackgroundHex),
        suggestionBarBackgroundHex =
          sanitizeHex(obj["suggestionBarBackgroundHex"], base.suggestionBarBackgroundHex),
        surfaceTransparency = asFloat(obj["surfaceTransparency"], base.surfaceTransparency).coerceIn(0.2f, 1.0f),
        keyTransparency = asFloat(obj["keyTransparency"], base.keyTransparency).coerceIn(0.15f, 1.0f),
        blurRadiusDp = asFloat(obj["blurRadiusDp"], base.blurRadiusDp).coerceIn(0f, 28f),
        blurQuality = blurQuality,
        keyShape = keyShape,
        cornerRadiusDp = asFloat(obj["cornerRadiusDp"], base.cornerRadiusDp).coerceIn(0f, 26f),
        keyBorderWidthDp = asFloat(obj["keyBorderWidthDp"], base.keyBorderWidthDp).coerceIn(0f, 3f),
        shadowElevationDp = asFloat(obj["shadowElevationDp"], base.shadowElevationDp).coerceIn(0f, 12f),
        fontFamilyName = ((obj["fontFamilyName"] as? String) ?: base.fontFamilyName).ifBlank { base.fontFamilyName },
        hasGlassReflection = asBool(obj["hasGlassReflection"], base.hasGlassReflection),
        hasAnimatedRipple = asBool(obj["hasAnimatedRipple"], base.hasAnimatedRipple),
      )
    }
  }
}

object ThemePresets {
  val LIQUID_GLASS =
    SonicTheme(
      id = "liquid_glass",
      name = "Liquid Glass",
      subtitle = "Translucent obsidian glass with soft cyan highlights",
      isBuiltIn = true,
      backgroundColorHex = "#0A111E",
      backgroundGradientEndHex = "#121E33",
      keyColorHex = "#1E2D45",
      specialKeyColorHex = "#152136",
      accentKeyColorHex = "#22D3EE",
      keyPressedColorHex = "#2D466B",
      keyTextColorHex = "#F1F5F9",
      secondaryTextColorHex = "#93C5FD",
      accentTextColorHex = "#06131D",
      keyBorderColorHex = "#4CC9F0",
      glassHighlightHex = "#A5F3FC",
      toolbarBackgroundHex = "#0D1626",
      suggestionBarBackgroundHex = "#0A1220",
      surfaceTransparency = 0.92f,
      keyTransparency = 0.72f,
      blurRadiusDp = 16f,
      blurQuality = BlurQuality.HIGH,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 11f,
      keyBorderWidthDp = 0.8f,
      shadowElevationDp = 3f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = true,
      hasAnimatedRipple = true,
    )

  val CRYSTAL_GLASS =
    SonicTheme(
      id = "crystal_glass",
      name = "Crystal Glass",
      subtitle = "Frosted glacier glass with crisp azure edges",
      isBuiltIn = true,
      backgroundColorHex = "#E6EFF8",
      backgroundGradientEndHex = "#D2E3F3",
      keyColorHex = "#FFFFFF",
      specialKeyColorHex = "#D9E7F5",
      accentKeyColorHex = "#0284C7",
      keyPressedColorHex = "#BAE6FD",
      keyTextColorHex = "#0F172A",
      secondaryTextColorHex = "#475569",
      accentTextColorHex = "#FFFFFF",
      keyBorderColorHex = "#93C5FD",
      glassHighlightHex = "#FFFFFF",
      toolbarBackgroundHex = "#DFECF8",
      suggestionBarBackgroundHex = "#E7F0F9",
      surfaceTransparency = 0.90f,
      keyTransparency = 0.80f,
      blurRadiusDp = 18f,
      blurQuality = BlurQuality.HIGH,
      keyShape = KeyShape.SQUIRCLE,
      cornerRadiusDp = 12f,
      keyBorderWidthDp = 0.9f,
      shadowElevationDp = 2.5f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = true,
      hasAnimatedRipple = true,
    )

  val PIXEL_MATERIAL =
    SonicTheme(
      id = "pixel_material",
      name = "Pixel Material",
      subtitle = "Clean Material 3 tonal surface with pill accents",
      isBuiltIn = true,
      backgroundColorHex = "#1B1F27",
      backgroundGradientEndHex = "#1B1F27",
      keyColorHex = "#2B313D",
      specialKeyColorHex = "#222731",
      accentKeyColorHex = "#A8C7FA",
      keyPressedColorHex = "#3D4657",
      keyTextColorHex = "#E3E8F0",
      secondaryTextColorHex = "#A8B3C4",
      accentTextColorHex = "#062E6F",
      keyBorderColorHex = "#3A4252",
      glassHighlightHex = "#4B5568",
      toolbarBackgroundHex = "#1F242E",
      suggestionBarBackgroundHex = "#1B1F27",
      surfaceTransparency = 1.0f,
      keyTransparency = 1.0f,
      blurRadiusDp = 0f,
      blurQuality = BlurQuality.OFF,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 9f,
      keyBorderWidthDp = 0f,
      shadowElevationDp = 1.5f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = false,
      hasAnimatedRipple = true,
    )

  val ONE_UI_STYLE =
    SonicTheme(
      id = "one_ui_style",
      name = "One UI Style",
      subtitle = "Balanced soft-edge dark slate with cobalt enter key",
      isBuiltIn = true,
      backgroundColorHex = "#141619",
      backgroundGradientEndHex = "#181B20",
      keyColorHex = "#2A2E35",
      specialKeyColorHex = "#1F2329",
      accentKeyColorHex = "#3E8BFF",
      keyPressedColorHex = "#3B424D",
      keyTextColorHex = "#F5F7FA",
      secondaryTextColorHex = "#9AA2AE",
      accentTextColorHex = "#FFFFFF",
      keyBorderColorHex = "#353A44",
      glassHighlightHex = "#464C58",
      toolbarBackgroundHex = "#16181C",
      suggestionBarBackgroundHex = "#141619",
      surfaceTransparency = 1.0f,
      keyTransparency = 0.98f,
      blurRadiusDp = 0f,
      blurQuality = BlurQuality.OFF,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 8f,
      keyBorderWidthDp = 0.3f,
      shadowElevationDp = 2f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = false,
      hasAnimatedRipple = true,
    )

  val AMOLED_PRO =
    SonicTheme(
      id = "amoled_pro",
      name = "AMOLED Pro",
      subtitle = "True OLED black canvas with crisp slate keycaps",
      isBuiltIn = true,
      backgroundColorHex = "#000000",
      backgroundGradientEndHex = "#000000",
      keyColorHex = "#14171F",
      specialKeyColorHex = "#0C0E14",
      accentKeyColorHex = "#38BDF8",
      keyPressedColorHex = "#222938",
      keyTextColorHex = "#F8FAFC",
      secondaryTextColorHex = "#64748B",
      accentTextColorHex = "#031019",
      keyBorderColorHex = "#1E293B",
      glassHighlightHex = "#334155",
      toolbarBackgroundHex = "#040507",
      suggestionBarBackgroundHex = "#000000",
      surfaceTransparency = 1.0f,
      keyTransparency = 1.0f,
      blurRadiusDp = 0f,
      blurQuality = BlurQuality.OFF,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 9f,
      keyBorderWidthDp = 0.7f,
      shadowElevationDp = 0f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = false,
      hasAnimatedRipple = false,
    )

  val NEON_FUSION =
    SonicTheme(
      id = "neon_fusion",
      name = "Neon Fusion",
      subtitle = "Esports dark indigo with electric cyan rim glow",
      isBuiltIn = true,
      backgroundColorHex = "#090B1A",
      backgroundGradientEndHex = "#140D26",
      keyColorHex = "#151933",
      specialKeyColorHex = "#0F1226",
      accentKeyColorHex = "#00F5D4",
      keyPressedColorHex = "#242B54",
      keyTextColorHex = "#E0FBFC",
      secondaryTextColorHex = "#F472B6",
      accentTextColorHex = "#051412",
      keyBorderColorHex = "#06B6D4",
      glassHighlightHex = "#22D3EE",
      toolbarBackgroundHex = "#0B0E20",
      suggestionBarBackgroundHex = "#090B1A",
      surfaceTransparency = 0.96f,
      keyTransparency = 0.84f,
      blurRadiusDp = 10f,
      blurQuality = BlurQuality.LOW,
      keyShape = KeyShape.SQUIRCLE,
      cornerRadiusDp = 10f,
      keyBorderWidthDp = 1.1f,
      shadowElevationDp = 3f,
      fontFamilyName = "Space Grotesk",
      hasGlassReflection = true,
      hasAnimatedRipple = true,
    )

  val AURORA =
    SonicTheme(
      id = "aurora",
      name = "Aurora",
      subtitle = "Nordic emerald and teal northern lights glass",
      isBuiltIn = true,
      backgroundColorHex = "#07191B",
      backgroundGradientEndHex = "#0D242E",
      keyColorHex = "#133238",
      specialKeyColorHex = "#0D2429",
      accentKeyColorHex = "#34D399",
      keyPressedColorHex = "#1D4A52",
      keyTextColorHex = "#ECFDF5",
      secondaryTextColorHex = "#6EE7B7",
      accentTextColorHex = "#042016",
      keyBorderColorHex = "#2DD4BF",
      glassHighlightHex = "#99F6E4",
      toolbarBackgroundHex = "#091D20",
      suggestionBarBackgroundHex = "#07191B",
      surfaceTransparency = 0.92f,
      keyTransparency = 0.74f,
      blurRadiusDp = 14f,
      blurQuality = BlurQuality.LOW,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 12f,
      keyBorderWidthDp = 0.7f,
      shadowElevationDp = 2.5f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = true,
      hasAnimatedRipple = true,
    )

  val MINIMAL_PRO =
    SonicTheme(
      id = "minimal_pro",
      name = "Minimal Pro",
      subtitle = "Borderless matte stone for distraction-free focus",
      isBuiltIn = true,
      backgroundColorHex = "#18181B",
      backgroundGradientEndHex = "#18181B",
      keyColorHex = "#27272A",
      specialKeyColorHex = "#202023",
      accentKeyColorHex = "#E4E4E7",
      keyPressedColorHex = "#3F3F46",
      keyTextColorHex = "#FAFAFA",
      secondaryTextColorHex = "#A1A1AA",
      accentTextColorHex = "#18181B",
      keyBorderColorHex = "#27272A",
      glassHighlightHex = "#3F3F46",
      toolbarBackgroundHex = "#18181B",
      suggestionBarBackgroundHex = "#18181B",
      surfaceTransparency = 1.0f,
      keyTransparency = 1.0f,
      blurRadiusDp = 0f,
      blurQuality = BlurQuality.OFF,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 7f,
      keyBorderWidthDp = 0f,
      shadowElevationDp = 0f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = false,
      hasAnimatedRipple = false,
    )

  val GRADIENT_GLASS =
    SonicTheme(
      id = "gradient_glass",
      name = "Gradient Glass",
      subtitle = "Deep sapphire-to-violet layered translucent glass",
      isBuiltIn = true,
      backgroundColorHex = "#0F172A",
      backgroundGradientEndHex = "#1E1B4B",
      keyColorHex = "#23294D",
      specialKeyColorHex = "#181D38",
      accentKeyColorHex = "#60A5FA",
      keyPressedColorHex = "#333D70",
      keyTextColorHex = "#F8FAFC",
      secondaryTextColorHex = "#A5B4FC",
      accentTextColorHex = "#081229",
      keyBorderColorHex = "#818CF8",
      glassHighlightHex = "#C7D2FE",
      toolbarBackgroundHex = "#121936",
      suggestionBarBackgroundHex = "#0F172A",
      surfaceTransparency = 0.90f,
      keyTransparency = 0.70f,
      blurRadiusDp = 16f,
      blurQuality = BlurQuality.HIGH,
      keyShape = KeyShape.PILL,
      cornerRadiusDp = 16f,
      keyBorderWidthDp = 0.7f,
      shadowElevationDp = 3f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = true,
      hasAnimatedRipple = true,
    )

  val CLASSIC_DARK =
    SonicTheme(
      id = "classic_dark",
      name = "Classic Dark",
      subtitle = "Crisp mechanical graphite with clear key separation",
      isBuiltIn = true,
      backgroundColorHex = "#1C1E22",
      backgroundGradientEndHex = "#1C1E22",
      keyColorHex = "#31353D",
      specialKeyColorHex = "#25282E",
      accentKeyColorHex = "#38BDF8",
      keyPressedColorHex = "#474D59",
      keyTextColorHex = "#FFFFFF",
      secondaryTextColorHex = "#9CA3AF",
      accentTextColorHex = "#081521",
      keyBorderColorHex = "#404550",
      glassHighlightHex = "#4B5260",
      toolbarBackgroundHex = "#202328",
      suggestionBarBackgroundHex = "#1C1E22",
      surfaceTransparency = 1.0f,
      keyTransparency = 1.0f,
      blurRadiusDp = 0f,
      blurQuality = BlurQuality.OFF,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 6f,
      keyBorderWidthDp = 0.5f,
      shadowElevationDp = 2f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = false,
      hasAnimatedRipple = true,
    )

  val PURE_BLACK =
    SonicTheme(
      id = "pure_black",
      name = "Pure Black",
      subtitle = "Zero-distraction pitch black gaming & battery saver",
      isBuiltIn = true,
      backgroundColorHex = "#000000",
      backgroundGradientEndHex = "#000000",
      keyColorHex = "#0B0B0D",
      specialKeyColorHex = "#050507",
      accentKeyColorHex = "#22D3EE",
      keyPressedColorHex = "#191B22",
      keyTextColorHex = "#E2E8F0",
      secondaryTextColorHex = "#64748B",
      accentTextColorHex = "#000000",
      keyBorderColorHex = "#18181B",
      glassHighlightHex = "#27272A",
      toolbarBackgroundHex = "#000000",
      suggestionBarBackgroundHex = "#000000",
      surfaceTransparency = 1.0f,
      keyTransparency = 1.0f,
      blurRadiusDp = 0f,
      blurQuality = BlurQuality.OFF,
      keyShape = KeyShape.SHARP,
      cornerRadiusDp = 4f,
      keyBorderWidthDp = 0.6f,
      shadowElevationDp = 0f,
      fontFamilyName = "JetBrains Mono",
      hasGlassReflection = false,
      hasAnimatedRipple = false,
    )

  val CUSTOM_THEME =
    SonicTheme(
      id = "custom_theme",
      name = "Custom Theme",
      subtitle = "Your personalized studio theme configuration",
      isBuiltIn = true,
      backgroundColorHex = "#0D1524",
      backgroundGradientEndHex = "#15233B",
      keyColorHex = "#1F304A",
      specialKeyColorHex = "#172438",
      accentKeyColorHex = "#38BDF8",
      keyPressedColorHex = "#2E476E",
      keyTextColorHex = "#F8FAFC",
      secondaryTextColorHex = "#94A3B8",
      accentTextColorHex = "#04121E",
      keyBorderColorHex = "#38BDF8",
      glassHighlightHex = "#BAE6FD",
      toolbarBackgroundHex = "#101A2B",
      suggestionBarBackgroundHex = "#0D1524",
      surfaceTransparency = 0.94f,
      keyTransparency = 0.78f,
      blurRadiusDp = 12f,
      blurQuality = BlurQuality.LOW,
      keyShape = KeyShape.ROUNDED,
      cornerRadiusDp = 10f,
      keyBorderWidthDp = 0.8f,
      shadowElevationDp = 2.5f,
      fontFamilyName = "Plus Jakarta Sans",
      hasGlassReflection = true,
      hasAnimatedRipple = true,
    )

  val ALL_BUILT_IN: List<SonicTheme> =
    listOf(
      LIQUID_GLASS,
      CRYSTAL_GLASS,
      PIXEL_MATERIAL,
      ONE_UI_STYLE,
      AMOLED_PRO,
      NEON_FUSION,
      AURORA,
      MINIMAL_PRO,
      GRADIENT_GLASS,
      CLASSIC_DARK,
      PURE_BLACK,
      CUSTOM_THEME,
    )
}
