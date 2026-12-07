package com.example.data.clipboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import com.example.data.local.ClipboardDao
import com.example.data.local.ClipboardEntity
import com.example.data.local.SnippetDao
import com.example.data.local.SnippetEntity
import com.example.data.prefs.SonicPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class ClipboardRepository(
  private val context: Context,
  private val clipboardDao: ClipboardDao,
  private val snippetDao: SnippetDao,
  private val prefsRepo: SonicPreferencesRepository,
) {
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val entries: Flow<List<ClipboardEntity>> = clipboardDao.observeAll()
  val snippets: Flow<List<SnippetEntity>> = snippetDao.observeAll()

  fun search(query: String): Flow<List<ClipboardEntity>> =
    if (query.isBlank()) clipboardDao.observeAll() else clipboardDao.search(query.trim())

  /**
   * Captures current system primary clip ONLY when:
   * - clipboard history is enabled
   * - NOT in Incognito mode
   * - clip is non-empty text
   * - clip is NOT marked sensitive (e.g., password manager copy on API 33+)
   */
  fun capturePrimaryClipIfAllowed(isIncognito: Boolean) {
    val cfg = prefsRepo.snapshot
    if (!cfg.clipboardEnabled || isIncognito) return

    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    if (!cm.hasPrimaryClip()) return

    val clip = runCatching { cm.primaryClip }.getOrNull() ?: return
    val desc = clip.description
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val isSensitive = desc.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
      if (isSensitive) return
    }
    if (clip.itemCount == 0) return

    val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
    if (text.isBlank() || text.length > 4000) return

    ioScope.launch {
      saveClipInternal(text, cfg.clipboardMaxItems, cfg.clipboardRetentionHours)
    }
  }

  private suspend fun saveClipInternal(text: String, maxItems: Int, retentionHours: Int) {
    val existing = clipboardDao.findByContent(text)
    if (existing != null) {
      clipboardDao.incrementUse(existing.id)
    } else {
      val category =
        when {
          text.startsWith("http://") || text.startsWith("https://") -> "LINK"
          else -> "TEXT"
        }
      clipboardDao.upsert(ClipboardEntity(content = text, category = category))
    }

    // Enforce retention expiration
    val cutoff = System.currentTimeMillis() - retentionHours.toLong() * 3600_000L
    clipboardDao.deleteExpired(cutoff)

    // Trim unpinned overflow beyond maxItems
    val all = clipboardDao.getRecent(maxItems + 30)
    val unpinned = all.filter { !it.pinned }
    if (unpinned.size > maxItems) {
      unpinned.drop(maxItems).forEach { clipboardDao.deleteById(it.id) }
    }
  }

  suspend fun togglePin(id: Long, currentlyPinned: Boolean) {
    clipboardDao.setPinned(id, !currentlyPinned)
  }

  suspend fun markUsed(id: Long) {
    clipboardDao.incrementUse(id)
  }

  suspend fun deleteEntry(id: Long) {
    clipboardDao.deleteById(id)
  }

  suspend fun clearUnpinned() {
    clipboardDao.clearUnpinned()
  }

  suspend fun clearAll() {
    clipboardDao.clearAll()
  }

  suspend fun saveSnippet(shortcut: String, expansion: String, folder: String = "General") {
    val cleanShortcut = shortcut.trim()
    val cleanExpansion = expansion.trim()
    if (cleanShortcut.isNotEmpty() && cleanExpansion.isNotEmpty()) {
      snippetDao.upsert(
        SnippetEntity(shortcut = cleanShortcut, expansion = cleanExpansion, folder = folder)
      )
    }
  }

  suspend fun deleteSnippet(id: Long) {
    snippetDao.deleteById(id)
  }

  suspend fun getSnippetsSnapshot(): List<SnippetEntity> = snippetDao.getAllSnapshot()

  fun copyToSystemClipboard(text: String, markSensitive: Boolean = false) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = android.content.ClipData.newPlainText("SONIC Clipboard", text)
    if (markSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      clip.description.extras =
        android.os.PersistableBundle().apply {
          putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
  }
}
