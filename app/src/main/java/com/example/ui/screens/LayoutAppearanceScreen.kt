package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.KeyboardConfig
import com.example.core.model.OneHandedMode
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SonicTheme
import com.example.core.model.ToolbarItemId
import com.example.ui.components.LiveKeyboardPreview
import com.example.ui.components.SonicSectionCard
import com.example.ui.components.SonicSliderRow
import com.example.ui.components.SonicSubTopBar
import com.example.ui.components.SonicToggleRow
import com.example.ui.components.format1

@Composable
fun AppearanceToolbarScreen(
  config: KeyboardConfig,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onMoveToolbarItem: (ToolbarItemId, Int) -> Unit,
  onToggleToolbarItem: (ToolbarItemId) -> Unit,
  onBack: () -> Unit,
) {
  val sortedToolbar = config.toolbarItems.sortedBy { it.order }

  Scaffold(
    topBar = { SonicSubTopBar(title = "Appearance & Pixel Toolbar", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "COMPANION APP APPEARANCE") {
          Text("App Color Mode", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("SYSTEM" to "System", "DARK" to "Dark", "LIGHT" to "Light").forEach { (key, label) ->
              FilterChip(
                selected = config.appDarkThemeMode == key,
                onClick = { onUpdateConfig { it.copy(appDarkThemeMode = key) } },
                label = { Text(label) },
              )
            }
          }
          SonicToggleRow(
            title = "Material You Dynamic Color",
            subtitle = "Use wallpaper palette for companion settings app (Android 12+)",
            checked = config.appDynamicColor,
            onCheckedChange = { v -> onUpdateConfig { it.copy(appDynamicColor = v) } },
          )
        }
      }

      item {
        SonicSectionCard(title = "PIXEL TOOLBAR CUSTOMIZER") {
          Text(
            text = "Reorder or hide toolbar shortcuts. Changes apply live to the keyboard toolbar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(8.dp))
          sortedToolbar.forEachIndexed { idx, item ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(item.id.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
              IconButton(
                onClick = { onMoveToolbarItem(item.id, -1) },
                enabled = idx > 0,
              ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
              }
              IconButton(
                onClick = { onMoveToolbarItem(item.id, 1) },
                enabled = idx < sortedToolbar.lastIndex,
              ) {
                Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
              }
              Switch(
                checked = item.enabled,
                onCheckedChange = { onToggleToolbarItem(item.id) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun KeyboardLayoutScreen(
  config: KeyboardConfig,
  activeTheme: SonicTheme,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    topBar = { SonicSubTopBar(title = "Keyboard Size & Layout", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        LiveKeyboardPreview(
          config = config,
          theme = activeTheme,
          resolvedMode = ResolvedKeyboardMode.PREMIUM,
        )
      }

      item {
        SonicSectionCard(title = "DIMENSIONS & SPACING") {
          SonicSliderRow(
            title = "Key Height",
            valueLabel = "${config.keyHeightDp} dp",
            value = config.keyHeightDp.toFloat(),
            valueRange = 36f..60f,
            onValueChange = { v -> onUpdateConfig { it.copy(keyHeightDp = v.toInt()) } },
          )
          SonicSliderRow(
            title = "Keyboard Width",
            valueLabel = "${config.widthPercent}%",
            value = config.widthPercent.toFloat(),
            valueRange = 75f..100f,
            onValueChange = { v -> onUpdateConfig { it.copy(widthPercent = v.toInt()) } },
          )
          SonicSliderRow(
            title = "Portrait Height",
            valueLabel = "${config.portraitHeightDp} dp",
            value = config.portraitHeightDp.toFloat(),
            valueRange = 220f..360f,
            onValueChange = { v -> onUpdateConfig { it.copy(portraitHeightDp = v.toInt()) } },
          )
          SonicSliderRow(
            title = "Landscape Height",
            valueLabel = "${config.landscapeHeightDp} dp",
            value = config.landscapeHeightDp.toFloat(),
            valueRange = 160f..270f,
            onValueChange = { v -> onUpdateConfig { it.copy(landscapeHeightDp = v.toInt()) } },
          )
          SonicSliderRow(
            title = "Key Spacing",
            valueLabel = "${config.keySpacingDp.format1()} dp",
            value = config.keySpacingDp,
            valueRange = 2f..10f,
            onValueChange = { v -> onUpdateConfig { it.copy(keySpacingDp = v) } },
          )
          SonicSliderRow(
            title = "Key Corner Radius",
            valueLabel = "${config.keyCornerRadiusDp.format1()} dp",
            value = config.keyCornerRadiusDp,
            valueRange = 2f..20f,
            onValueChange = { v -> onUpdateConfig { it.copy(keyCornerRadiusDp = v) } },
          )
          SonicSliderRow(
            title = "Key Label Font Size",
            valueLabel = "${config.keyFontSizeSp.format1()} sp",
            value = config.keyFontSizeSp,
            valueRange = 14f..26f,
            onValueChange = { v -> onUpdateConfig { it.copy(keyFontSizeSp = v) } },
          )
          SonicSliderRow(
            title = "Toolbar Height",
            valueLabel = "${config.toolbarHeightDp} dp",
            value = config.toolbarHeightDp.toFloat(),
            valueRange = 34f..54f,
            onValueChange = { v -> onUpdateConfig { it.copy(toolbarHeightDp = v.toInt()) } },
          )
          SonicSliderRow(
            title = "Suggestion Bar Height",
            valueLabel = "${config.suggestionBarHeightDp} dp",
            value = config.suggestionBarHeightDp.toFloat(),
            valueRange = 30f..50f,
            onValueChange = { v -> onUpdateConfig { it.copy(suggestionBarHeightDp = v.toInt()) } },
          )
        }
      }

      item {
        SonicSectionCard(title = "KEYS, FEEDBACK & MODES") {
          SonicToggleRow(
            title = "Number Row",
            subtitle = "Dedicated 1–0 row above QWERTY",
            checked = config.numberRowEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(numberRowEnabled = v) } },
          )
          SonicToggleRow(
            title = "Long-Press Symbols",
            subtitle = "Hold keys for numbers, accents & punctuation alternates",
            checked = config.longPressSymbolsEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(longPressSymbolsEnabled = v) } },
          )
          SonicToggleRow(
            title = "Key Popup Preview",
            subtitle = "Show enlarged character popup on key touch in Premium mode",
            checked = config.keyPopupEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(keyPopupEnabled = v) } },
          )
          SonicToggleRow(
            title = "Show Key Labels",
            subtitle = "Display character legends on letter keys",
            checked = config.keyLabelsEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(keyLabelsEnabled = v) } },
          )
          SonicSliderRow(
            title = "Haptic Vibration Strength",
            valueLabel = "${(config.hapticStrength * 100).toInt()}%",
            value = config.hapticStrength,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdateConfig { it.copy(hapticStrength = v) } },
          )

          OutlinedTextField(
            value = config.customSymbolOverrides,
            onValueChange = { v -> onUpdateConfig { it.copy(customSymbolOverrides = v.take(20)) } },
            label = { Text("Period Long-Press Quick Symbols") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
          )
          Spacer(modifier = Modifier.height(10.dp))

          Text("One-Handed Mode", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OneHandedMode.entries.forEach { oh ->
              FilterChip(
                selected = config.oneHandedMode == oh,
                onClick = { onUpdateConfig { it.copy(oneHandedMode = oh) } },
                label = { Text(oh.label) },
              )
            }
          }

          SonicToggleRow(
            title = "Floating Keyboard",
            subtitle = "Draggable keyboard inside IME window without overlay permission",
            checked = config.floatingEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(floatingEnabled = v) } },
          )
          if (config.floatingEnabled) {
            SonicSliderRow(
              title = "Floating Width",
              valueLabel = "${config.floatingWidthDp} dp",
              value = config.floatingWidthDp.toFloat(),
              valueRange = 250f..370f,
              onValueChange = { v -> onUpdateConfig { it.copy(floatingWidthDp = v.toInt()) } },
            )
            OutlinedButton(
              onClick = {
                onUpdateConfig { it.copy(floatingOffsetX = 24, floatingOffsetY = 140) }
              },
              modifier = Modifier.fillMaxWidth(),
            ) { Text("Restore Default Floating Position") }
          }
        }
      }
    }
  }
}
