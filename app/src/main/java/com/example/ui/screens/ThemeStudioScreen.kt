package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.BlurQuality
import com.example.core.model.KeyShape
import com.example.core.model.KeyboardConfig
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SonicTheme
import com.example.core.model.ThemeJsonSerializer
import com.example.ui.components.ColorPaletteRow
import com.example.ui.components.LiveKeyboardPreview
import com.example.ui.components.SonicSectionCard
import com.example.ui.components.SonicSliderRow
import com.example.ui.components.SonicSubTopBar
import com.example.ui.components.SonicToggleRow
import com.example.ui.components.format1

@Composable
fun ThemeStudioScreen(
  config: KeyboardConfig,
  themes: List<SonicTheme>,
  activeTheme: SonicTheme,
  onSelectTheme: (String) -> Unit,
  onSaveCustomTheme: (SonicTheme) -> SonicTheme,
  onImportThemeJson: (String) -> Result<SonicTheme>,
  onExportThemeJson: (SonicTheme) -> String,
  onResetThemes: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current

  var studioDraft by remember(activeTheme.id) { mutableStateOf(activeTheme) }
  var showImportDialog by remember { mutableStateOf(false) }
  var importJsonInput by remember { mutableStateOf("") }
  var showExportDialog by remember { mutableStateOf(false) }

  val openJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri ?: return@rememberLauncherForActivityResult
      runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
      }.getOrNull()?.let { text ->
        onImportThemeJson(text).onSuccess { saved -> studioDraft = saved }
      }
    }

  val saveJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      uri ?: return@rememberLauncherForActivityResult
      runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
          it.write(onExportThemeJson(studioDraft))
        }
      }
    }

  val bgSwatches =
    listOf("#0A111E", "#000000", "#090B1A", "#07191B", "#1B1F27", "#18181B", "#E6EFF8")
  val keySwatches =
    listOf("#1E2D45", "#14171F", "#151933", "#133238", "#2B313D", "#0B0B0D", "#FFFFFF")
  val accentSwatches =
    listOf("#22D3EE", "#38BDF8", "#00F5D4", "#34D399", "#60A5FA", "#A78BFA", "#F59E0B", "#FB7185")
  val textSwatches = listOf("#F1F5F9", "#FFFFFF", "#E0FBFC", "#ECFDF5", "#0F172A")

  Scaffold(
    topBar = {
      SonicSubTopBar(
        title = "Themes & Liquid Glass Studio",
        onBack = onBack,
        actions = {
          TextButton(onClick = onResetThemes) { Text("Reset") }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Live Preview
      item {
        LiveKeyboardPreview(
          config = config,
          theme = studioDraft,
          resolvedMode = ResolvedKeyboardMode.PREMIUM,
        )
      }

      // 12 Built-In + Custom Theme Selector
      item {
        SonicSectionCard(title = "THEME COLLECTION (${themes.size})") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            themes.chunked(2).forEach { pair ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                pair.forEach { t ->
                  val selected = t.id == activeTheme.id
                  val bg = Color(ThemeJsonSerializer.parseColorSafe(t.backgroundColorHex, android.graphics.Color.BLACK))
                  val acc = Color(ThemeJsonSerializer.parseColorSafe(t.accentKeyColorHex, android.graphics.Color.CYAN))
                  val txt = Color(ThemeJsonSerializer.parseColorSafe(t.keyTextColorHex, android.graphics.Color.WHITE))
                  Surface(
                    modifier =
                      Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                          onSelectTheme(t.id)
                          studioDraft = t
                        }
                        .testTag("theme_card_${t.id}"),
                    color = bg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) acc else acc.copy(alpha = 0.3f)),
                  ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(10.dp).height(10.dp).clip(RoundedCornerShape(3.dp)).background(acc))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = if (selected) "✓ ${t.name}" else t.name,
                          style = MaterialTheme.typography.titleMedium,
                          color = txt,
                          maxLines = 1,
                        )
                      }
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = t.subtitle.ifBlank { t.keyShape.label },
                        style = MaterialTheme.typography.bodyMedium,
                        color = txt.copy(alpha = 0.72f),
                        maxLines = 1,
                      )
                    }
                  }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }

      // Theme Customization Studio
      item {
        SonicSectionCard(title = "CUSTOMIZATION STUDIO") {
          OutlinedTextField(
            value = studioDraft.name,
            onValueChange = { studioDraft = studioDraft.copy(name = it.take(36)) },
            label = { Text("Theme Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
          )
          Spacer(modifier = Modifier.height(10.dp))

          ColorPaletteRow("Background Color", studioDraft.backgroundColorHex, bgSwatches) {
            studioDraft = studioDraft.copy(backgroundColorHex = it, toolbarBackgroundHex = it, suggestionBarBackgroundHex = it)
          }
          ColorPaletteRow("Gradient End", studioDraft.backgroundGradientEndHex, bgSwatches) {
            studioDraft = studioDraft.copy(backgroundGradientEndHex = it)
          }
          ColorPaletteRow("Keycap Surface", studioDraft.keyColorHex, keySwatches) {
            studioDraft = studioDraft.copy(keyColorHex = it)
          }
          ColorPaletteRow("Accent / Enter Key", studioDraft.accentKeyColorHex, accentSwatches) {
            studioDraft = studioDraft.copy(accentKeyColorHex = it, keyBorderColorHex = it)
          }
          ColorPaletteRow("Key Text Color", studioDraft.keyTextColorHex, textSwatches) {
            studioDraft = studioDraft.copy(keyTextColorHex = it)
          }

          SonicSliderRow(
            title = "Surface Transparency",
            valueLabel = "${(studioDraft.surfaceTransparency * 100).toInt()}%",
            value = studioDraft.surfaceTransparency,
            valueRange = 0.4f..1.0f,
            onValueChange = { studioDraft = studioDraft.copy(surfaceTransparency = it) },
          )
          SonicSliderRow(
            title = "Key Transparency",
            valueLabel = "${(studioDraft.keyTransparency * 100).toInt()}%",
            value = studioDraft.keyTransparency,
            valueRange = 0.3f..1.0f,
            onValueChange = { studioDraft = studioDraft.copy(keyTransparency = it) },
          )
          SonicSliderRow(
            title = "Blur Intensity",
            valueLabel = "${studioDraft.blurRadiusDp.format1()} dp",
            value = studioDraft.blurRadiusDp,
            valueRange = 0f..26f,
            onValueChange = { studioDraft = studioDraft.copy(blurRadiusDp = it) },
          )
          SonicSliderRow(
            title = "Key Corner Radius",
            valueLabel = "${studioDraft.cornerRadiusDp.format1()} dp",
            value = studioDraft.cornerRadiusDp,
            valueRange = 2f..22f,
            onValueChange = { studioDraft = studioDraft.copy(cornerRadiusDp = it) },
          )
          SonicSliderRow(
            title = "Key Border Width",
            valueLabel = "${studioDraft.keyBorderWidthDp.format1()} dp",
            value = studioDraft.keyBorderWidthDp,
            valueRange = 0f..2.5f,
            onValueChange = { studioDraft = studioDraft.copy(keyBorderWidthDp = it) },
          )
          SonicSliderRow(
            title = "Key Shadow Depth",
            valueLabel = "${studioDraft.shadowElevationDp.format1()} dp",
            value = studioDraft.shadowElevationDp,
            valueRange = 0f..10f,
            onValueChange = { studioDraft = studioDraft.copy(shadowElevationDp = it) },
          )

          Spacer(modifier = Modifier.height(6.dp))
          Text("Key Shape", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyShape.entries.forEach { shape ->
              FilterChip(
                selected = studioDraft.keyShape == shape,
                onClick = { studioDraft = studioDraft.copy(keyShape = shape) },
                label = { Text(shape.label) },
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Text("Blur Quality", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BlurQuality.entries.forEach { bq ->
              FilterChip(
                selected = studioDraft.blurQuality == bq,
                onClick = { studioDraft = studioDraft.copy(blurQuality = bq) },
                label = { Text(bq.label) },
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Text("Key Typography", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Plus Jakarta Sans", "Space Grotesk", "JetBrains Mono").forEach { font ->
              FilterChip(
                selected = studioDraft.fontFamilyName == font,
                onClick = { studioDraft = studioDraft.copy(fontFamilyName = font) },
                label = { Text(font.split(" ").first()) },
              )
            }
          }

          SonicToggleRow(
            title = "Glass Specular Reflections",
            subtitle = "Soft top-edge highlight on translucent keycaps",
            checked = studioDraft.hasGlassReflection,
            onCheckedChange = { studioDraft = studioDraft.copy(hasGlassReflection = it) },
          )
          SonicToggleRow(
            title = "Keypress Tactile Glow",
            subtitle = "Subtle keycap expansion & press response in Premium mode",
            checked = studioDraft.hasAnimatedRipple,
            onCheckedChange = { studioDraft = studioDraft.copy(hasAnimatedRipple = it) },
          )

          Spacer(modifier = Modifier.height(10.dp))
          Button(
            onClick = { studioDraft = onSaveCustomTheme(studioDraft) },
            modifier = Modifier.fillMaxWidth().testTag("save_custom_theme_button"),
          ) {
            Text("Save & Apply Theme Live", fontWeight = FontWeight.Bold)
          }
        }
      }

      // Live JSON Import / Export / Share
      item {
        SonicSectionCard(title = "LIVE THEME IMPORT & EXPORT (JSON)") {
          Text(
            text = "Share or load validated JSON theme configurations immediately without rebuilding the APK.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { showImportDialog = true },
              modifier = Modifier.weight(1f).testTag("import_theme_json_btn"),
            ) { Text("Paste JSON") }
            OutlinedButton(
              onClick = { openJsonLauncher.launch(arrayOf("application/json", "text/*")) },
              modifier = Modifier.weight(1f),
            ) { Text("Load File") }
          }
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { showExportDialog = true },
              modifier = Modifier.weight(1f).testTag("export_theme_json_btn"),
            ) { Text("View / Copy") }
            OutlinedButton(
              onClick = {
                saveJsonLauncher.launch("${studioDraft.id}.sonic-theme.json")
              },
              modifier = Modifier.weight(1f),
            ) { Text("Save File") }
            OutlinedButton(
              onClick = {
                val share =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "SONIC Theme: ${studioDraft.name}")
                    putExtra(Intent.EXTRA_TEXT, onExportThemeJson(studioDraft))
                  }
                context.startActivity(Intent.createChooser(share, "Share SONIC Theme"))
              },
              modifier = Modifier.weight(1f),
            ) { Text("Share") }
          }
        }
      }
    }
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      title = { Text("Import Theme JSON") },
      text = {
        OutlinedTextField(
          value = importJsonInput,
          onValueChange = { importJsonInput = it },
          label = { Text("Paste SONIC theme JSON") },
          minLines = 5,
          maxLines = 9,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onImportThemeJson(importJsonInput).onSuccess {
              studioDraft = it
              showImportDialog = false
              importJsonInput = ""
            }
          }
        ) { Text("Validate & Apply") }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showExportDialog) {
    val exported = remember(studioDraft) { onExportThemeJson(studioDraft) }
    AlertDialog(
      onDismissRequest = { showExportDialog = false },
      title = { Text("Exported Theme JSON") },
      text = {
        Text(
          text = exported,
          style = MaterialTheme.typography.labelMedium,
          maxLines = 14,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            clipboard.setText(AnnotatedString(exported))
            showExportDialog = false
          }
        ) { Text("Copy JSON") }
      },
      dismissButton = {
        TextButton(onClick = { showExportDialog = false }) { Text("Close") }
      },
    )
  }
}
