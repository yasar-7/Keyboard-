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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.KeyboardConfig
import com.example.core.model.LanguageMode
import com.example.data.local.SnippetEntity
import com.example.data.local.UserWordEntity
import com.example.ui.components.SonicSectionCard
import com.example.ui.components.SonicSubTopBar
import com.example.ui.components.SonicToggleRow

@Composable
fun LanguagesScreen(
  config: KeyboardConfig,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    topBar = { SonicSubTopBar(title = "Languages & Tanglish", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "ACTIVE TYPING MODE") {
          LanguageMode.entries.forEach { lang ->
            val selected = config.languageMode == lang
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = selected,
                onClick = { onUpdateConfig { it.copy(languageMode = lang) } },
                label = { Text(lang.displayName) },
                modifier = Modifier.testTag("lang_chip_${lang.name}"),
              )
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text =
              "English + Tanglish recognizes natural Tamil written in English letters (nan sapten, enaku theriyala, nalaiku varen) alongside English without forcing Tamil script conversion.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        SonicSectionCard(title = "TANGLISH COMPANION OPTIONS") {
          SonicToggleRow(
            title = "Tamil Script Companion Chips",
            subtitle = "Show optional Tamil script chips (நான், எனக்கு, நாளைக்கு) alongside Tanglish suggestions",
            checked = config.enableTanglishScriptChips,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableTanglishScriptChips = v) } },
            tag = "tanglish_script_chips_toggle",
          )
        }
      }

      item {
        SonicSectionCard(title = "FUTURE ROADMAP NOTE") {
          Text(
            text = "Advanced PixelBoard/Rambler-inspired full Tanglish-to-Tamil transliteration engine is scheduled for a future release and is intentionally kept separate from standard Tanglish typing.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun SuggestionsDictionaryScreen(
  config: KeyboardConfig,
  userWords: List<UserWordEntity>,
  snippets: List<SnippetEntity>,
  onUpdateConfig: ((KeyboardConfig) -> KeyboardConfig) -> Unit,
  onAddWord: (String, String) -> Unit,
  onDeleteWord: (String) -> Unit,
  onClearLearnedWords: () -> Unit,
  onSaveSnippet: (String, String) -> Unit,
  onDeleteSnippet: (Long) -> Unit,
  onBack: () -> Unit,
) {
  var newWord by remember { mutableStateOf("") }
  var newWordLang by remember { mutableStateOf("TG") }
  var newShortcut by remember { mutableStateOf("") }
  var newExpansion by remember { mutableStateOf("") }

  Scaffold(
    topBar = { SonicSubTopBar(title = "Suggestions, Dictionary & Snippets", onBack = onBack) }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SonicSectionCard(title = "PREDICTION & AUTOCORRECT") {
          SonicToggleRow(
            title = "Next-Word Prediction",
            subtitle = "Context-aware English and Tanglish phrase prediction",
            checked = config.enableNextWordPrediction,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableNextWordPrediction = v) } },
          )
          SonicToggleRow(
            title = "Spelling Correction",
            subtitle = "Correct common English typos while preserving Tanglish words",
            checked = config.enableSpellCorrection,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableSpellCorrection = v) } },
          )
          SonicToggleRow(
            title = "Auto-Capitalization",
            subtitle = "Capitalize the first word of every sentence",
            checked = config.autoCapitalization,
            onCheckedChange = { v -> onUpdateConfig { it.copy(autoCapitalization = v) } },
          )
          SonicToggleRow(
            title = "Smart Punctuation",
            subtitle = "Clean spacing around periods, commas, and question marks",
            checked = config.smartPunctuation,
            onCheckedChange = { v -> onUpdateConfig { it.copy(smartPunctuation = v) } },
          )
          SonicToggleRow(
            title = "Double-Space Period",
            subtitle = "Tap Space twice quickly to insert a period and space",
            checked = config.doubleSpacePeriod,
            onCheckedChange = { v -> onUpdateConfig { it.copy(doubleSpacePeriod = v) } },
          )
          SonicToggleRow(
            title = "Swipe / Glide Typing",
            subtitle = "Slide across letters to enter English and Tanglish words",
            checked = config.swipeTypingEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(swipeTypingEnabled = v) } },
          )
        }
      }

      item {
        SonicSectionCard(title = "PERSONAL DICTIONARY (${userWords.size})") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = newWord,
              onValueChange = { newWord = it },
              label = { Text("Add English or Tanglish word") },
              modifier = Modifier.weight(1f).testTag("custom_word_input"),
              singleLine = true,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = {
                onAddWord(newWord, newWordLang)
                newWord = ""
              },
              modifier = Modifier.testTag("add_custom_word_btn"),
            ) { Text("Add") }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("TG" to "Tanglish", "EN" to "English").forEach { (tag, label) ->
                FilterChip(
                  selected = newWordLang == tag,
                  onClick = { newWordLang = tag },
                  label = { Text(label) },
                )
              }
            }
            OutlinedButton(onClick = onClearLearnedWords) { Text("Clear Learned") }
          }
        }
      }

      items(userWords.take(25), key = { it.word }) { entry ->
        SonicSectionCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(entry.word, style = MaterialTheme.typography.titleMedium)
              Text(
                "${entry.languageTag} • used ${entry.frequency}x${if (entry.isCustomAdded) " • custom" else ""}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onDeleteWord(entry.word) }) {
              Icon(Icons.Filled.Delete, contentDescription = "Delete word")
            }
          }
        }
      }

      item {
        SonicSectionCard(title = "TEXT SNIPPETS & SHORTCUTS (${snippets.size})") {
          OutlinedTextField(
            value = newShortcut,
            onValueChange = { newShortcut = it },
            label = { Text("Shortcut (e.g. omw, addr)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = newExpansion,
            onValueChange = { newExpansion = it },
            label = { Text("Expanded phrase") },
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(modifier = Modifier.height(8.dp))
          Button(
            onClick = {
              onSaveSnippet(newShortcut, newExpansion)
              newShortcut = ""
              newExpansion = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Save Snippet Shortcut") }
        }
      }

      items(snippets, key = { it.id }) { snip ->
        SonicSectionCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("/${snip.shortcut}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
              Text(snip.expansion, style = MaterialTheme.typography.bodyLarge)
            }
            IconButton(onClick = { onDeleteSnippet(snip.id) }) {
              Icon(Icons.Filled.Delete, contentDescription = "Delete snippet")
            }
          }
        }
      }
    }
  }
}
