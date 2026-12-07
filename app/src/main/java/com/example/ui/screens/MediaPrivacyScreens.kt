package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.model.KeyboardConfig
import com.example.core.model.KeyboardMode
import com.example.core.model.PerformanceMetrics
import com.example.data.local.ClipboardEntity
import com.example.data.media.StickerItem
import com.example.ui.components.SonicSectionCard
import com.example.ui.components.SonicSliderRow
import com.example.ui.components.SonicSubTopBar
import com.example.ui.components.SonicToggleRow
import com.example.ui.components.format1
import kotlinx.coroutines.launch

@Composable
fun PerformanceScreen(
  config: KeyboardConfig,
  metrics: PerformanceMetrics,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onClearMediaCache: () -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    topBar = { SonicSubTopBar(title = "Performance Engine", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "EXECUTION MODE") {
          KeyboardMode.entries.forEach { m ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = config.globalMode == m,
                onClick = { onUpdateConfig { it.copy(globalMode = m) } },
                label = { Text(m.label) },
              )
            }
            Text(
              text = m.subtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(bottom = 6.dp),
            )
          }
        }
      }

      item {
        SonicSectionCard(title = "LIVE DIAGNOSTICS (NO TYPED CONTENT LOGGED)") {
          MetricLine("Active Resolved Mode", metrics.activeMode.name)
          MetricLine("Target Package", metrics.activePackageName.ifBlank { "Idle" })
          MetricLine("Cold IME Startup", "${metrics.coldStartupMs} ms")
          MetricLine("Warm IME Startup", "${metrics.warmStartupMs} ms")
          MetricLine("Last Keyframe Render", "${metrics.lastKeyLatencyMicros} µs")
          MetricLine("Suggestion Engine Latency", "${metrics.lastSuggestionLatencyMicros} µs")
          MetricLine("Java Heap Used", "${metrics.javaHeapUsedMb.format1()} MB")
          MetricLine("Session Keystrokes", "${metrics.totalSessionKeystrokes}")
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(onClick = onClearMediaCache, modifier = Modifier.fillMaxWidth()) {
            Text("Clear Cached GIFs & Stickers")
          }
        }
      }
    }
  }
}

@Composable
private fun MetricLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
  }
}

@Composable
fun ClipboardSettingsScreen(
  config: KeyboardConfig,
  entries: List<ClipboardEntity>,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onTogglePin: (ClipboardEntity) -> Unit,
  onDeleteEntry: (Long) -> Unit,
  onClearUnpinned: () -> Unit,
  onClearAll: () -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    topBar = { SonicSubTopBar(title = "Clipboard Manager", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        SonicSectionCard(title = "RETENTION & PRIVACY") {
          SonicToggleRow(
            title = "Clipboard History",
            subtitle = "Automatically paused in Incognito mode & password/sensitive clips",
            checked = config.clipboardEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(clipboardEnabled = v) } },
          )
          SonicSliderRow(
            title = "Max Stored Clips",
            valueLabel = "${config.clipboardMaxItems}",
            value = config.clipboardMaxItems.toFloat(),
            valueRange = 10f..150f,
            onValueChange = { v -> onUpdateConfig { it.copy(clipboardMaxItems = v.toInt()) } },
          )
          SonicSliderRow(
            title = "Auto-Expiration (Unpinned)",
            valueLabel = "${config.clipboardRetentionHours} hrs",
            value = config.clipboardRetentionHours.toFloat(),
            valueRange = 1f..240f,
            onValueChange = { v -> onUpdateConfig { it.copy(clipboardRetentionHours = v.toInt()) } },
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onClearUnpinned, modifier = Modifier.weight(1f)) {
              Text("Clear Unpinned")
            }
            OutlinedButton(onClick = onClearAll, modifier = Modifier.weight(1f)) {
              Text("Clear All")
            }
          }
        }
      }

      items(entries, key = { it.id }) { item ->
        SonicSectionCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(item.content, style = MaterialTheme.typography.bodyLarge, maxLines = 3)
              Text(
                "${item.category} • used ${item.useCount}x",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onTogglePin(item) }) {
              Icon(
                Icons.Filled.PushPin,
                contentDescription = "Pin clip",
                tint = if (item.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onDeleteEntry(item.id) }) {
              Icon(Icons.Filled.Delete, contentDescription = "Delete clip")
            }
          }
        }
      }
    }
  }
}

@Composable
fun GifStickersSettingsScreen(
  config: KeyboardConfig,
  isGifApiConfigured: Boolean,
  customStickers: List<StickerItem>,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onClearMediaCache: () -> Unit,
  onAddCustomSticker: (String, String, String) -> Unit,
  onDeleteCustomSticker: (String) -> Unit,
  onBack: () -> Unit,
) {
  var stickerTitle by remember { mutableStateOf("") }
  var stickerEmoji by remember { mutableStateOf("⚡") }
  var stickerHex by remember { mutableStateOf("#22D3EE") }

  Scaffold(
    topBar = { SonicSubTopBar(title = "GIFs & Custom Stickers", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "GIF SEARCH ENGINE (GIPHY)") {
          Text(
            text =
              if (isGifApiConfigured) "GIPHY API key active via BuildConfig."
              else "GIPHY API key placeholder detected. Configure GIPHY_API_KEY in the AI Studio Secrets panel to enable live GIF search & trending feeds.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text("Content Rating Filter", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("g", "pg", "pg-13").forEach { rating ->
              FilterChip(
                selected = config.gifSafeSearch == rating,
                onClick = { onUpdateConfig { it.copy(gifSafeSearch = rating) } },
                label = { Text(rating.uppercase()) },
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(onClick = onClearMediaCache, modifier = Modifier.fillMaxWidth()) {
            Text("Clear GIF & Sticker Disk Cache")
          }
        }
      }

      item {
        SonicSectionCard(title = "CUSTOM STICKER PACK CREATOR") {
          OutlinedTextField(
            value = stickerTitle,
            onValueChange = { stickerTitle = it.take(16) },
            label = { Text("Sticker Caption (e.g. MASS, GG, OK)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = stickerEmoji,
            onValueChange = { stickerEmoji = it.take(4) },
            label = { Text("Badge Emoji") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("#22D3EE", "#F59E0B", "#34D399", "#FB7185", "#A78BFA").forEach { hex ->
              FilterChip(
                selected = stickerHex == hex,
                onClick = { stickerHex = hex },
                label = { Text(hex.takeLast(4)) },
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          Button(
            onClick = {
              if (stickerTitle.isNotBlank()) {
                onAddCustomSticker(stickerTitle, stickerEmoji, stickerHex)
                stickerTitle = ""
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Create Sticker in My Pack") }
        }
      }

      items(customStickers, key = { it.id }) { st ->
        SonicSectionCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${st.badgeEmoji}  ${st.title}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { onDeleteCustomSticker(st.id) }) {
              Icon(Icons.Filled.Delete, contentDescription = "Delete sticker")
            }
          }
        }
      }
    }
  }
}

@Composable
fun PrivacyAutofillScreen(
  config: KeyboardConfig,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onClearLearnedWords: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var showPolicyDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = { SonicSubTopBar(title = "Privacy, Incognito & Autofill", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "INCOGNITO PRIVACY ENGINE") {
          SonicToggleRow(
            title = "Start in Incognito by Default",
            subtitle = "Disables word learning, prediction history, and clipboard capture",
            checked = config.incognitoDefault,
            onCheckedChange = { v -> onUpdateConfig { it.copy(incognitoDefault = v) } },
          )
          SonicToggleRow(
            title = "Auto-Incognito in Sensitive Fields",
            subtitle = "Enforces Incognito on passwords, OTPs, and IME_FLAG_NO_PERSONALIZED_LEARNING",
            checked = config.autoIncognitoSensitiveFields,
            onCheckedChange = { v -> onUpdateConfig { it.copy(autoIncognitoSensitiveFields = v) } },
          )
          Spacer(modifier = Modifier.height(6.dp))
          OutlinedButton(onClick = onClearLearnedWords, modifier = Modifier.fillMaxWidth()) {
            Text("Wipe Auto-Learned Words")
          }
        }
      }

      item {
        SonicSectionCard(title = "ANDROID AUTOFILL COMPATIBILITY") {
          Text(
            text = "SONIC implements Android's InlineSuggestionsRequest API so your system Autofill provider (Google Password Manager, Bitwarden, etc.) renders credential chips inside the keyboard bar without SONIC ever reading or storing passwords.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(8.dp))
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            OutlinedButton(
              onClick = {
                runCatching {
                  context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                      data = android.net.Uri.parse("package:${context.packageName}")
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                  )
                }.onFailure {
                  context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }
              },
              modifier = Modifier.fillMaxWidth(),
            ) { Text("Inspect System Autofill Settings") }
          }
        }
      }

      item {
        SonicSectionCard(title = "PRIVACY POLICY") {
          Text(
            text = "SONIC never transmits typed keystrokes to external servers. Local dictionary learning and clipboard history remain strictly on your device and are disabled automatically in Incognito and sensitive fields.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))
          TextButton(onClick = { showPolicyDialog = true }) { Text("Read Full Privacy Commitment") }
        }
      }
    }
  }

  if (showPolicyDialog) {
    AlertDialog(
      onDismissRequest = { showPolicyDialog = false },
      title = { Text("SONIC Privacy Commitment") },
      text = {
        Text(
          "1. Zero keystroke telemetry: SONIC never uploads typed text.\n" +
            "2. Genuine Incognito: Disables word learning, clipboard capture, and session logs.\n" +
            "3. Autofill isolation: Passwords stay between the target app and Android's Autofill Service.\n" +
            "4. Network calls happen only when you explicitly open GIF Search."
        )
      },
      confirmButton = { Button(onClick = { showPolicyDialog = false }) { Text("OK") } },
    )
  }
}

@Composable
fun VoiceTypingScreen(
  config: KeyboardConfig,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var micGranted by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val recognizerAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }

  val permLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      micGranted = granted
    }

  Scaffold(
    topBar = { SonicSubTopBar(title = "Voice Typing", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "ON-DEMAND VOICE DICTATION") {
          SonicToggleRow(
            title = "Enable Voice Typing Button",
            subtitle = "Listens only while actively tapped; blocked in Incognito mode",
            checked = config.voiceTypingEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(voiceTypingEnabled = v) } },
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text("Recognition Language", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("en-IN" to "English (IN)", "en-US" to "English (US)", "ta-IN" to "Tamil (ta-IN)").forEach { (tag, label) ->
              FilterChip(
                selected = config.voiceLanguageTag == tag,
                onClick = { onUpdateConfig { it.copy(voiceLanguageTag = tag) } },
                label = { Text(label) },
              )
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text =
              when {
                !recognizerAvailable -> "System SpeechRecognizer is unavailable on this device."
                micGranted -> "Microphone permission granted."
                else -> "Microphone permission is requested only if you choose to use Voice Typing."
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (!micGranted && recognizerAvailable) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
              onClick = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
              modifier = Modifier.fillMaxWidth().testTag("grant_mic_button"),
            ) { Text("Grant Microphone Permission") }
          }
        }
      }
    }
  }
}

@Composable
fun BackupRestoreScreen(
  onBuildBackupJson: suspend () -> String,
  onRestoreBackupJson: (String) -> Unit,
  onResetAll: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var confirmReset by remember { mutableStateOf(false) }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      uri ?: return@rememberLauncherForActivityResult
      scope.launch {
        val json = onBuildBackupJson()
        runCatching {
          context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
        }
      }
    }

  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri ?: return@rememberLauncherForActivityResult
      runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
      }.getOrNull()?.let(onRestoreBackupJson)
    }

  Scaffold(
    topBar = { SonicSubTopBar(title = "Backup & Restore", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "PORTABLE CONFIGURATION BACKUP") {
          Text(
            text = "Exports all keyboard preferences, custom themes, app-wise mode rules, and saved snippets into a single JSON file.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))
          Button(
            onClick = { exportLauncher.launch("sonic-keyboard-backup.json") },
            modifier = Modifier.fillMaxWidth().testTag("export_backup_btn"),
          ) { Text("Export Full Backup (.json)") }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
            modifier = Modifier.fillMaxWidth().testTag("restore_backup_btn"),
          ) { Text("Restore From Backup File") }
        }
      }

      item {
        SonicSectionCard(title = "FACTORY RESET") {
          OutlinedButton(
            onClick = { confirmReset = true },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Reset All Settings & Themes") }
        }
      }
    }
  }

  if (confirmReset) {
    AlertDialog(
      onDismissRequest = { confirmReset = false },
      title = { Text("Reset All Settings?") },
      text = { Text("Restores layout, preferences, and built-in themes to default values.") },
      confirmButton = {
        Button(
          onClick = {
            onResetAll()
            confirmReset = false
          }
        ) { Text("Reset") }
      },
      dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
    )
  }
}

@Composable
fun AboutRoadmapScreen(
  metrics: PerformanceMetrics,
  onBack: () -> Unit,
) {
  Scaffold(
    topBar = { SonicSubTopBar(title = "About SONIC Keyboard", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "BUILD & ENGINE PROFILE") {
          MetricLine("Application", "SONIC Keyboard")
          MetricLine("Version", "1.0.0")
          MetricLine("Target Optimization", "Android 8.0–15 • Dimensity 700 / 4 GB")
          MetricLine("Rendering Engine", "Native Canvas (Zero WebView)")
          MetricLine("Cold Startup Measured", "${metrics.coldStartupMs} ms")
        }
      }

      item {
        SonicSectionCard(title = "FUTURE DEVELOPMENT ROADMAP") {
          Text(
            text = "Planned optional future modules (excluded from initial release to keep core typing instant and offline-first):",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(8.dp))
          listOf(
            "• PixelBoard/Rambler-inspired advanced Tanglish-to-Tamil transliteration",
            "• Optional AI grammar correction & sentence rewriting",
            "• Smart replies & multilingual prediction",
            "• Online theme marketplace & optional theme packs",
          ).forEach { line ->
            Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
          }
        }
      }
    }
  }
}
