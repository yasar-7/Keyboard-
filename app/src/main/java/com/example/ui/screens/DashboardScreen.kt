package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.model.KeyboardConfig
import com.example.core.model.KeyboardMode
import com.example.core.model.PerformanceMetrics
import com.example.core.model.ResolvedKeyboardMode
import com.example.core.model.SonicTheme
import com.example.ui.ImeStatus
import com.example.ui.components.LiveKeyboardPreview
import com.example.ui.components.SonicNavTile
import com.example.ui.components.SonicSectionCard
import com.example.ui.components.SonicToggleRow
import com.example.ui.components.format1
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCobalt
import com.example.ui.theme.SonicCyan
import com.example.ui.theme.SonicTeal
import com.example.ui.theme.SonicViolet

object SonicRoutes {
  const val DASHBOARD = "dashboard"
  const val APPEARANCE = "appearance"
  const val THEMES = "themes"
  const val PERFORMANCE = "performance"
  const val APP_MODES = "app_modes"
  const val LANGUAGES = "languages"
  const val SUGGESTIONS = "suggestions"
  const val CLIPBOARD = "clipboard"
  const val GIF_STICKERS = "gif_stickers"
  const val LAYOUT = "layout"
  const val PRIVACY = "privacy"
  const val VOICE = "voice"
  const val BACKUP = "backup"
  const val ABOUT = "about"
}

@Composable
fun DashboardScreen(
  config: KeyboardConfig,
  activeTheme: SonicTheme,
  imeStatus: ImeStatus,
  metrics: PerformanceMetrics,
  onRefreshImeStatus: () -> Unit,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onNavigate: (String) -> Unit,
  contentPadding: PaddingValues,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var testInput by remember { mutableStateOf("") }

  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) onRefreshImeStatus()
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(contentPadding),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // SONIC Hero Banner
    item {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(22.dp))
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_sonic_hero),
          contentDescription = "SONIC Keyboard hero banner",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(Color(0x55070B14), Color(0xDF070B14))
                )
              )
              .padding(18.dp),
          contentAlignment = Alignment.BottomStart,
        ) {
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = SonicCyan,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "SONIC KEYBOARD",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Liquid Glass Precision • Ultra-Lightweight Gaming • Tanglish + English",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFCBD5E1),
            )
          }
        }
      }
    }

    // Activation & Setup Wizard Card
    item {
      SonicSectionCard(title = "KEYBOARD ACTIVATION") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                when {
                  imeStatus.isDefaultIme -> "Active & Default Keyboard"
                  imeStatus.isEnabledInSystem -> "Enabled — Tap Select Default"
                  else -> "Setup Required (2 quick steps)"
                },
              style = MaterialTheme.typography.titleMedium,
              color =
                if (imeStatus.isDefaultIme) SonicTeal
                else MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Enable SONIC in System Input Methods, then choose it as your active keyboard.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = {
              context.startActivity(
                Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            },
            modifier = Modifier.weight(1f).testTag("enable_ime_button"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (imeStatus.isEnabledInSystem) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                contentColor = if (imeStatus.isEnabledInSystem) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            Text(if (imeStatus.isEnabledInSystem) "1. Enabled ✓" else "1. Enable SONIC")
          }
          Button(
            onClick = {
              val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
              imm?.showInputMethodPicker()
            },
            modifier = Modifier.weight(1f).testTag("select_ime_button"),
          ) {
            Text(if (imeStatus.isDefaultIme) "2. Default ✓" else "2. Select Input")
          }
        }
      }
    }

    // Status Pills: Current Theme, Mode, Performance, Privacy
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        StatusPillCard(
          label = "THEME",
          value = activeTheme.name,
          accent = SonicCyan,
          modifier = Modifier.weight(1f),
          onClick = { onNavigate(SonicRoutes.THEMES) },
        )
        StatusPillCard(
          label = "MODE",
          value = config.globalMode.label.split(" ").first(),
          accent = SonicCobalt,
          modifier = Modifier.weight(1f),
          onClick = { onNavigate(SonicRoutes.PERFORMANCE) },
        )
        StatusPillCard(
          label = "PRIVACY",
          value = if (config.incognitoDefault) "Incognito" else "Protected",
          accent = SonicViolet,
          modifier = Modifier.weight(1f),
          onClick = { onNavigate(SonicRoutes.PRIVACY) },
        )
      }
    }

    // Performance Snapshot & Quick Mode Switch
    item {
      SonicSectionCard(title = "PERFORMANCE & MODE") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          KeyboardMode.entries.forEach { mode ->
            FilterChip(
              selected = config.globalMode == mode,
              onClick = { onUpdateConfig { it.copy(globalMode = mode) } },
              label = { Text(mode.label.split(" ").first()) },
              modifier = Modifier.weight(1f),
            )
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            "Cold: ${metrics.coldStartupMs} ms • Key draw: ${metrics.lastKeyLatencyMicros} µs • " +
              "Predict: ${metrics.lastSuggestionLatencyMicros} µs • Heap: ${metrics.javaHeapUsedMb.format1()} MB",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        SonicToggleRow(
          title = "Default Incognito Privacy",
          subtitle = "Never learn typed words or record clipboard history",
          checked = config.incognitoDefault,
          onCheckedChange = { v -> onUpdateConfig { it.copy(incognitoDefault = v) } },
          tag = "quick_incognito_toggle",
        )
        SonicToggleRow(
          title = "Floating Keyboard",
          subtitle = "Draggable window inside IME without overlay permissions",
          checked = config.floatingEnabled,
          onCheckedChange = { v -> onUpdateConfig { it.copy(floatingEnabled = v) } },
          tag = "quick_floating_toggle",
        )
      }
    }

    // Live Keyboard Preview + Real Typing Test Sandbox
    item {
      SonicSectionCard(title = "LIVE INTERACTIVE PREVIEW & TEST") {
        val resolved =
          if (config.globalMode == KeyboardMode.ULTRA_LIGHTWEIGHT) ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT
          else if (config.globalMode == KeyboardMode.PREMIUM) ResolvedKeyboardMode.PREMIUM
          else config.fallbackDefaultMode

        LiveKeyboardPreview(
          config = config,
          theme = activeTheme,
          resolvedMode = resolved,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = testInput,
          onValueChange = { testInput = it },
          label = { Text("Tap here to test active system SONIC Keyboard") },
          placeholder = { Text("Try Tanglish: nan sapten, enaku theriyala…") },
          modifier = Modifier.fillMaxWidth().testTag("sandbox_text_field"),
          singleLine = true,
        )
      }
    }

    // Complete 13-Section Directory
    item {
      Text(
        text = "CONFIGURATION STUDIO",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
      )
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SonicNavTile(
          icon = Icons.Filled.Style,
          title = "1. Appearance & Toolbar",
          subtitle = "App dark/light mode, reorder & hide Pixel toolbar icons",
          accentColor = SonicCyan,
          tag = "nav_appearance",
          onClick = { onNavigate(SonicRoutes.APPEARANCE) },
        )
        SonicNavTile(
          icon = Icons.Filled.Palette,
          title = "2. Themes & Liquid Glass Studio",
          subtitle = "12 themes, blur/transparency studio, JSON import & export",
          accentColor = SonicCobalt,
          tag = "nav_themes",
          onClick = { onNavigate(SonicRoutes.THEMES) },
        )
        SonicNavTile(
          icon = Icons.Filled.Speed,
          title = "3. Performance Engine",
          subtitle = "Gaming Lightweight mode, telemetry & cache diagnostics",
          accentColor = SonicTeal,
          tag = "nav_performance",
          onClick = { onNavigate(SonicRoutes.PERFORMANCE) },
        )
        SonicNavTile(
          icon = Icons.Filled.Apps,
          title = "4. App-Wise Modes",
          subtitle = "Per-app Lightweight or Premium rules (Free Fire, WhatsApp…)",
          accentColor = SonicAmber,
          tag = "nav_app_modes",
          onClick = { onNavigate(SonicRoutes.APP_MODES) },
        )
        SonicNavTile(
          icon = Icons.Filled.Language,
          title = "5. Languages",
          subtitle = "English + Tanglish prediction, English & Tamil layouts",
          accentColor = SonicCyan,
          tag = "nav_languages",
          onClick = { onNavigate(SonicRoutes.LANGUAGES) },
        )
        SonicNavTile(
          icon = Icons.Filled.Psychology,
          title = "6. Suggestions, Dictionary & Snippets",
          subtitle = "Autocorrect, Tanglish script chips, custom words & shortcuts",
          accentColor = SonicCobalt,
          tag = "nav_suggestions",
          onClick = { onNavigate(SonicRoutes.SUGGESTIONS) },
        )
        SonicNavTile(
          icon = Icons.Filled.ContentPaste,
          title = "7. Clipboard Manager",
          subtitle = "History retention, pinned clips & saved snippets",
          accentColor = SonicTeal,
          tag = "nav_clipboard",
          onClick = { onNavigate(SonicRoutes.CLIPBOARD) },
        )
        SonicNavTile(
          icon = Icons.Filled.Gif,
          title = "8. GIF & Stickers",
          subtitle = "GIPHY search status, safe search & custom sticker pack studio",
          accentColor = SonicAmber,
          tag = "nav_gif_stickers",
          onClick = { onNavigate(SonicRoutes.GIF_STICKERS) },
        )
        SonicNavTile(
          icon = Icons.Filled.AspectRatio,
          title = "9. Keyboard Layout & Size",
          subtitle = "Height, width, corner radius, number row, haptics & floating",
          accentColor = SonicCyan,
          tag = "nav_layout",
          onClick = { onNavigate(SonicRoutes.LAYOUT) },
        )
        SonicNavTile(
          icon = Icons.Filled.Security,
          title = "10. Privacy & Autofill",
          subtitle = "Incognito controls, password field protection & Autofill",
          accentColor = SonicViolet,
          tag = "nav_privacy",
          onClick = { onNavigate(SonicRoutes.PRIVACY) },
        )
        SonicNavTile(
          icon = Icons.Filled.Mic,
          title = "11. Voice Typing",
          subtitle = "On-demand Tamil & English speech-to-text & mic permission",
          accentColor = SonicTeal,
          tag = "nav_voice",
          onClick = { onNavigate(SonicRoutes.VOICE) },
        )
        SonicNavTile(
          icon = Icons.Filled.Backup,
          title = "12. Backup & Restore",
          subtitle = "Export/import full JSON configuration or factory reset",
          accentColor = SonicCobalt,
          tag = "nav_backup",
          onClick = { onNavigate(SonicRoutes.BACKUP) },
        )
        SonicNavTile(
          icon = Icons.Filled.Info,
          title = "13. About & Roadmap",
          subtitle = "Version info, Realme 8 5G optimization & future modules",
          accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          tag = "nav_about",
          onClick = { onNavigate(SonicRoutes.ABOUT) },
        )
      }
    }
  }
}

@Composable
private fun StatusPillCard(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    modifier = modifier.clip(RoundedCornerShape(16.dp)),
    onClick = onClick,
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = accent)
      Spacer(modifier = Modifier.height(4.dp))
      Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
  }
}
