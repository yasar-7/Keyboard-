package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.model.KeyboardConfig
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SonicTheme
import com.example.core.model.ThemeJsonSerializer
import com.example.ime.model.KeySpec
import com.example.ime.model.KeyboardPage
import com.example.ime.model.ShiftState
import com.example.ime.render.SonicKeyboardView
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonicSubTopBar(
  title: String,
  onBack: () -> Unit,
  actions: @Composable () -> Unit = {},
) {
  TopAppBar(
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    navigationIcon = {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("nav_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
        )
      }
    },
    actions = { actions() },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
      ),
  )
}

@Composable
fun SonicSectionCard(
  modifier: Modifier = Modifier,
  title: String? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      if (!title.isNullOrBlank()) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(10.dp))
      }
      content()
    }
  }
}

@Composable
fun SonicToggleRow(
  title: String,
  subtitle: String? = null,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String? = null,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 8.dp)
        .let { if (tag != null) it.testTag(tag) else it },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
fun SonicSliderRow(
  title: String,
  valueLabel: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = valueLabel,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      value = value.coerceIn(valueRange.start, valueRange.endInclusive),
      onValueChange = onValueChange,
      valueRange = valueRange,
    )
  }
}

@Composable
fun SonicNavTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  tag: String,
  onClick: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).testTag(tag),
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = accentColor,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun ColorPaletteRow(
  label: String,
  selectedHex: String,
  swatches: List<String>,
  onSelected: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(selectedHex.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    Spacer(modifier = Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      swatches.forEach { hex ->
        val c = Color(ThemeJsonSerializer.parseColorSafe(hex, android.graphics.Color.CYAN))
        val isSel = hex.equals(selectedHex, ignoreCase = true)
        Box(
          modifier =
            Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(c)
              .border(
                width = if (isSel) 2.5.dp else 1.dp,
                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = CircleShape,
              )
              .clickable { onSelected(hex) }
        )
      }
    }
  }
}

/**
 * Interactive live keyboard preview powered directly by SonicKeyboardView so users can test
 * themes, Liquid Glass, Ultra Lightweight mode, number row, key corner radius, and Tanglish/Alpha
 * layouts in real time without rebuilding the APK.
 */
@Composable
fun LiveKeyboardPreview(
  config: KeyboardConfig,
  theme: SonicTheme,
  resolvedMode: ResolvedKeyboardMode,
  modifier: Modifier = Modifier,
) {
  var previewTyped by remember { mutableStateOf("nan sapten • ") }
  var previewPage by remember { mutableStateOf(KeyboardPage.ALPHA) }
  var previewShift by remember { mutableStateOf(ShiftState.OFF) }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = previewTyped.ifBlank { "Tap keys below to test live…" },
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = if (resolvedMode == ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT) "LITE" else "GLASS",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }

    AndroidView(
      modifier = Modifier.fillMaxWidth(),
      factory = { ctx ->
        SonicKeyboardView(ctx).apply {
          listener =
            object : SonicKeyboardView.Listener {
              override fun onKeyOutput(text: String, keySpec: KeySpec) {
                previewTyped = (previewTyped + text).takeLast(48)
                if (previewShift == ShiftState.SINGLE) previewShift = ShiftState.OFF
              }
              override fun onBackspace() {
                if (previewTyped.isNotEmpty()) previewTyped = previewTyped.dropLast(1)
              }
              override fun onBackspaceWord() {
                previewTyped = ""
              }
              override fun onShiftToggle(longPress: Boolean) {
                previewShift =
                  if (previewShift == ShiftState.OFF) ShiftState.SINGLE else ShiftState.OFF
              }
              override fun onEnterPressed() {
                previewTyped = "$previewTyped ↵ "
              }
              override fun onLanguageSwitch(longPress: Boolean) {
                previewPage =
                  if (previewPage == KeyboardPage.TAMIL_1) KeyboardPage.ALPHA
                  else KeyboardPage.TAMIL_1
              }
              override fun onPageChange(page: KeyboardPage) {
                previewPage = page
              }
              override fun onSwipeCompleted(touchedChars: String) {
                previewTyped = (previewTyped + touchedChars).takeLast(48)
              }
            }
        }
      },
      update = { view ->
        view.updateState(
          newConfig = config.copy(keyHeightDp = config.keyHeightDp.coerceIn(36, 48)),
          newTheme = theme,
          mode = resolvedMode,
          page = previewPage,
          shift = previewShift,
          langLabel = config.languageMode.shortLabel,
          enterActionLabel = "↵",
          incognito = config.incognitoDefault,
        )
      },
    )
  }
}

fun Float.format1(): String = ((this * 10f).roundToInt() / 10f).toString()
