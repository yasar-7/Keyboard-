package com.example.data.theme

import android.content.Context
import com.example.core.model.SonicTheme
import com.example.core.model.ThemeJsonSerializer
import com.example.core.model.ThemePresets
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ThemeRepository(context: Context) {
  private val themesDir = File(context.applicationContext.filesDir, "themes").apply { mkdirs() }

  private val _themes = MutableStateFlow<List<SonicTheme>>(loadAllThemes())
  val themes: StateFlow<List<SonicTheme>> = _themes.asStateFlow()

  fun getThemeById(id: String): SonicTheme {
    return _themes.value.firstOrNull { it.id == id } ?: ThemePresets.LIQUID_GLASS
  }

  fun saveCustomTheme(theme: SonicTheme): SonicTheme {
    val sanitized =
      if (theme.isBuiltIn && theme.id != ThemePresets.CUSTOM_THEME.id) {
        theme.copy(
          id = "custom_${theme.id}_${System.currentTimeMillis() % 10000}",
          name = "${theme.name} Custom",
          isBuiltIn = false,
        )
      } else {
        theme.copy(isBuiltIn = theme.id == ThemePresets.CUSTOM_THEME.id)
      }
    val file = File(themesDir, "${sanitized.id}.json")
    file.writeText(ThemeJsonSerializer.toJson(sanitized))
    _themes.value = loadAllThemes()
    return sanitized
  }

  fun importThemeJson(json: String): Result<SonicTheme> {
    val result = ThemeJsonSerializer.fromJson(json)
    result.onSuccess { theme ->
      val saved = saveCustomTheme(theme.copy(isBuiltIn = false))
      return Result.success(saved)
    }
    return result
  }

  fun exportThemeJson(theme: SonicTheme): String = ThemeJsonSerializer.toJson(theme)

  fun deleteCustomTheme(id: String) {
    if (ThemePresets.ALL_BUILT_IN.any { it.id == id } && id != ThemePresets.CUSTOM_THEME.id) return
    val file = File(themesDir, "$id.json")
    if (file.exists()) file.delete()
    _themes.value = loadAllThemes()
  }

  fun resetBuiltInThemes() {
    val customOverride = File(themesDir, "${ThemePresets.CUSTOM_THEME.id}.json")
    if (customOverride.exists()) customOverride.delete()
    _themes.value = loadAllThemes()
  }

  fun exportAllUserThemesJson(): List<String> {
    return themesDir
      .listFiles { f -> f.extension == "json" }
      ?.mapNotNull { runCatching { it.readText() }.getOrNull() }
      ?: emptyList()
  }

  private fun loadAllThemes(): List<SonicTheme> {
    val overrides = mutableMapOf<String, SonicTheme>()
    themesDir
      .listFiles { f -> f.extension == "json" }
      ?.forEach { file ->
        runCatching {
          val text = file.readText()
          ThemeJsonSerializer.fromJson(text).getOrNull()?.let { parsed ->
            overrides[parsed.id] = parsed
          }
        }
      }

    val merged =
      ThemePresets.ALL_BUILT_IN.map { builtIn ->
        if (builtIn.id == ThemePresets.CUSTOM_THEME.id) {
          overrides.remove(builtIn.id)?.copy(isBuiltIn = true) ?: builtIn
        } else {
          builtIn
        }
      }
    return merged + overrides.values.sortedBy { it.name }
  }
}
