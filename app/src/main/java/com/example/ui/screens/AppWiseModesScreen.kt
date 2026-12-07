package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.InstalledAppInfo
import com.example.core.model.KeyboardConfig
import com.example.core.model.KeyboardMode
import com.example.core.model.LanguageMode
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SonicTheme
import com.example.data.local.AppRuleEntity
import com.example.ui.components.SonicSectionCard
import com.example.ui.components.SonicSubTopBar

@Composable
fun AppWiseModesScreen(
  config: KeyboardConfig,
  installedApps: List<InstalledAppInfo>,
  appRules: Map<String, AppRuleEntity>,
  themes: List<SonicTheme>,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onSetAppRule: (String, KeyboardMode, String?, LanguageMode?) -> Unit,
  onBack: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val filteredApps =
    remember(installedApps, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) installedApps
      else
        installedApps.filter {
          it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

  Scaffold(
    topBar = { SonicSubTopBar(title = "App-Wise Modes & Rules", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        SonicSectionCard(title = "GLOBAL FALLBACK & OVERRIDE") {
          Text(
            text = "SONIC automatically switches between Ultra Lightweight and Premium using Android's EditorInfo package name—no background app-polling service needed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text("Global Keyboard Mode", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyboardMode.entries.forEach { m ->
              FilterChip(
                selected = config.globalMode == m,
                onClick = { onUpdateConfig { it.copy(globalMode = m) } },
                label = { Text(m.label.split(" ").first()) },
              )
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text("Default Mode for Unlisted Apps", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ResolvedKeyboardMode.entries.forEach { rm ->
              FilterChip(
                selected = config.fallbackDefaultMode == rm,
                onClick = { onUpdateConfig { it.copy(fallbackDefaultMode = rm) } },
                label = {
                  Text(if (rm == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT) "Lightweight" else "Premium")
                },
              )
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          label = { Text("Search installed applications") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("app_search_input"),
        )
      }

      if (filteredApps.isEmpty()) {
        item {
          SonicSectionCard {
            Text(
              text = "No matching installed applications found.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        items(filteredApps, key = { it.packageName }) { app ->
          val rule = appRules[app.packageName]
          val currentMode =
            runCatching {
                KeyboardMode.valueOf(rule?.modeName ?: KeyboardMode.AUTO.name)
              }
              .getOrDefault(KeyboardMode.AUTO)
          val currentLang =
            rule?.languageOverride?.let { runCatching { LanguageMode.valueOf(it) }.getOrNull() }

          AppRuleRow(
            app = app,
            currentMode = currentMode,
            currentThemeOverride = rule?.themeIdOverride,
            currentLangOverride = currentLang,
            themes = themes,
            onModeChanged = { newMode ->
              onSetAppRule(app.packageName, newMode, rule?.themeIdOverride, currentLang)
            },
            onThemeCycle = {
              val ids = listOf(null) + themes.map { it.id }
              val nextIdx = (ids.indexOf(rule?.themeIdOverride) + 1) % ids.size
              onSetAppRule(app.packageName, currentMode, ids[nextIdx], currentLang)
            },
            onLangCycle = {
              val langs = listOf(null) + LanguageMode.entries
              val nextIdx = (langs.indexOf(currentLang) + 1) % langs.size
              onSetAppRule(app.packageName, currentMode, rule?.themeIdOverride, langs[nextIdx])
            },
          )
        }
      }
    }
  }
}

@Composable
private fun AppRuleRow(
  app: InstalledAppInfo,
  currentMode: KeyboardMode,
  currentThemeOverride: String?,
  currentLangOverride: LanguageMode?,
  themes: List<SonicTheme>,
  onModeChanged: (KeyboardMode) -> Unit,
  onThemeCycle: () -> Unit,
  onLangCycle: () -> Unit,
) {
  val context = LocalContext.current
  val iconBitmap =
    remember(app.packageName) {
      runCatching {
          drawableToBitmap(context.packageManager.getApplicationIcon(app.packageName))
        }
        .getOrNull()
    }
  val themeName =
    themes.firstOrNull { it.id == currentThemeOverride }?.name ?: "Global Theme"

  SonicSectionCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (iconBitmap != null) {
        Image(
          bitmap = iconBitmap.asImageBitmap(),
          contentDescription = app.appName,
          modifier = Modifier.size(38.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(app.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(
          app.packageName,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      listOf(
        KeyboardMode.AUTO to "Default",
        KeyboardMode.ULTRA_LIGHTWEIGHT to "Lightweight",
        KeyboardMode.PREMIUM to "Premium",
      ).forEach { (mode, label) ->
        FilterChip(
          selected = currentMode == mode,
          onClick = { onModeChanged(mode) },
          label = { Text(label) },
        )
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilterChip(
        selected = currentThemeOverride != null,
        onClick = onThemeCycle,
        label = { Text("Theme: $themeName") },
      )
      FilterChip(
        selected = currentLangOverride != null,
        onClick = onLangCycle,
        label = { Text("Lang: ${currentLangOverride?.shortLabel ?: "Default"}") },
      )
    }
  }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
  if (drawable is BitmapDrawable && drawable.bitmap != null) {
    return drawable.bitmap
  }
  val width = drawable.intrinsicWidth.coerceAtLeast(64)
  val height = drawable.intrinsicHeight.coerceAtLeast(64)
  val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  drawable.setBounds(0, 0, canvas.width, canvas.height)
  drawable.draw(canvas)
  return bitmap
}
