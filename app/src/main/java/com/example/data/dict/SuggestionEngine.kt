package com.example.data.dict

import com.example.core.model.LanguageMode
import com.example.core.model.SuggestionItem
import com.example.core.model.SuggestionType
import com.example.data.local.SnippetDao
import com.example.data.local.SnippetEntity
import com.example.data.local.UserDictionaryDao
import com.example.data.local.UserWordEntity
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SuggestionEngine(
  private val userDictionaryDao: UserDictionaryDao,
  private val snippetDao: SnippetDao,
) {
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val userWords = ConcurrentHashMap<String, UserWordEntity>()
  @Volatile private var snippetsSnapshot: List<SnippetEntity> = emptyList()

  // Reusable scratch buffers for edit distance to avoid per-keystroke allocations
  private val dpRowPrev = IntArray(64)
  private val dpRowCurr = IntArray(64)

  @Volatile
  var lastLatencyMicros: Long = 0L
    private set

  init {
    ioScope.launch {
      userDictionaryDao.observeAll().collect { list ->
        userWords.clear()
        list.forEach { userWords[it.word.lowercase()] = it }
      }
    }
    ioScope.launch {
      snippetDao.observeAll().collect { list -> snippetsSnapshot = list }
    }
  }

  fun suggest(
    currentWord: String,
    previousWord: String?,
    languageMode: LanguageMode,
    isIncognito: Boolean,
    enableTanglishScriptChips: Boolean,
    enableNextWordPrediction: Boolean,
    enableSpellCorrection: Boolean,
    maxResults: Int = 5,
  ): List<SuggestionItem> {
    val startNs = System.nanoTime()
    val cleanWord = currentWord.trim()
    val lower = cleanWord.lowercase()
    val results = ArrayList<SuggestionItem>(maxResults + 2)
    val seen = HashSet<String>(12)

    fun addUnique(item: SuggestionItem) {
      val key = item.text.lowercase()
      if (results.size < maxResults && seen.add(key)) {
        results.add(item)
      }
    }

    if (lower.isEmpty()) {
      if (enableNextWordPrediction && !previousWord.isNullOrBlank()) {
        val prevLower = previousWord.trim().lowercase()
        val prevTanglishNext =
          if (languageMode == LanguageMode.ENGLISH_TANGLISH) TanglishLexicon.bigrams[prevLower]
          else null
        val prevEnglishNext = EnglishLexicon.bigrams[prevLower]

        prevTanglishNext?.forEach { next ->
          addUnique(SuggestionItem(next, next, SuggestionType.NEXT_WORD, 0.96f))
          if (enableTanglishScriptChips) {
            TanglishLexicon.tamilScriptByWord[next]?.let { script ->
              addUnique(SuggestionItem(script, script, SuggestionType.TAMIL_SCRIPT, 0.90f))
            }
          }
        }
        prevEnglishNext?.forEach { next ->
          addUnique(SuggestionItem(next, next, SuggestionType.NEXT_WORD, 0.92f))
        }
      }
      if (results.isEmpty()) {
        val defaults =
          when (languageMode) {
            LanguageMode.ENGLISH_TANGLISH -> listOf("nan", "epdi", "I", "Hello", "seri")
            LanguageMode.ENGLISH -> listOf("I", "The", "Hello", "Thanks", "Okay")
            LanguageMode.TAMIL -> listOf("வணக்கம்", "நான்", "எப்படி", "நன்றி", "சரி")
          }
        defaults.forEach { addUnique(SuggestionItem(it, it, SuggestionType.NEXT_WORD, 0.8f)) }
      }
      lastLatencyMicros = (System.nanoTime() - startNs) / 1000L
      return results
    }

    // 1. Snippet expansion match
    for (snippet in snippetsSnapshot) {
      if (snippet.shortcut.equals(lower, ignoreCase = true)) {
        addUnique(
          SuggestionItem(
            text = snippet.expansion,
            displayLabel = "${snippet.shortcut} → ${snippet.expansion.take(18)}",
            type = SuggestionType.SNIPPET,
            confidence = 1.0f,
          )
        )
      }
    }

    // 2. Keep exact user typed token available as primary Tanglish/custom option when appropriate
    if (languageMode == LanguageMode.ENGLISH_TANGLISH) {
      val exactTanglish = TanglishLexicon.entries.firstOrNull { it.word == lower || lower in it.variants }
      if (exactTanglish != null) {
        addUnique(SuggestionItem(cleanWord, cleanWord, SuggestionType.TANGLISH, 0.99f))
        for (variant in exactTanglish.variants) {
          addUnique(SuggestionItem(variant, variant, SuggestionType.TANGLISH, 0.94f))
        }
        if (exactTanglish.word != lower) {
          addUnique(SuggestionItem(exactTanglish.word, exactTanglish.word, SuggestionType.TANGLISH, 0.95f))
        }
        if (enableTanglishScriptChips && exactTanglish.tamilScript != null) {
          addUnique(
            SuggestionItem(
              text = exactTanglish.tamilScript,
              displayLabel = exactTanglish.tamilScript,
              type = SuggestionType.TAMIL_SCRIPT,
              confidence = 0.93f,
            )
          )
        }
      }
    }

    // 3. User-learned words (skipped in Incognito so session data never influences predictions)
    if (!isIncognito) {
      userWords.values
        .asSequence()
        .filter { it.word.lowercase().startsWith(lower) }
        .sortedByDescending { it.frequency }
        .take(3)
        .forEach { uw ->
          addUnique(
            SuggestionItem(
              text = uw.word,
              type = if (uw.languageTag == "TG") SuggestionType.TANGLISH else SuggestionType.ENGLISH,
              confidence = 0.97f,
            )
          )
        }
    }

    // 4. Contraction / quick autocorrections for English
    if (enableSpellCorrection && languageMode != LanguageMode.TAMIL) {
      EnglishLexicon.contractionCorrections[lower]?.let { fixed ->
        addUnique(SuggestionItem(fixed, fixed, SuggestionType.AUTOCORRECT, 0.95f))
      }
    }

    // 5. Prefix matching across Tanglish & English
    if (languageMode == LanguageMode.ENGLISH_TANGLISH) {
      for (entry in TanglishLexicon.entries) {
        if (entry.word.startsWith(lower)) {
          addUnique(SuggestionItem(entry.word, entry.word, SuggestionType.TANGLISH, entry.weight / 1000f))
          if (enableTanglishScriptChips && entry.tamilScript != null && entry.word == lower) {
            addUnique(
              SuggestionItem(entry.tamilScript, entry.tamilScript, SuggestionType.TAMIL_SCRIPT, 0.9f)
            )
          }
        }
        if (results.size >= maxResults) break
      }
    } else if (languageMode == LanguageMode.TAMIL) {
      // Tamil script prefix & Tanglish-helper matching without forcing conversion
      for (entry in TanglishLexicon.entries) {
        val script = entry.tamilScript ?: continue
        if (script.startsWith(cleanWord) || entry.word.startsWith(lower)) {
          addUnique(SuggestionItem(script, script, SuggestionType.TAMIL_SCRIPT, entry.weight / 1000f))
        }
        if (results.size >= maxResults) break
      }
    }

    // English prefix matches
    if (languageMode != LanguageMode.TAMIL) {
      for (entry in EnglishLexicon.words) {
        if (entry.word.startsWith(lower)) {
          val cased = if (cleanWord.firstOrNull()?.isUpperCase() == true) {
            entry.word.replaceFirstChar { it.uppercaseChar() }
          } else entry.word
          addUnique(SuggestionItem(cased, cased, SuggestionType.ENGLISH, entry.weight / 1000f))
        }
        if (results.size >= maxResults) break
      }
    }

    // 6. Fuzzy spelling correction when few prefix matches found
    if (enableSpellCorrection && results.size < maxResults && lower.length >= 3) {
      var bestCandidate: String? = null
      var bestScore = Int.MAX_VALUE
      var bestWeight = 0

      if (languageMode == LanguageMode.ENGLISH_TANGLISH) {
        for (entry in TanglishLexicon.entries) {
          if (abs(entry.word.length - lower.length) > 2) continue
          if (entry.word.firstOrNull() != lower.firstOrNull()) continue
          val dist = boundedLevenshtein(lower, entry.word, 2)
          if (dist in 1..2 && (dist < bestScore || (dist == bestScore && entry.weight > bestWeight))) {
            bestScore = dist
            bestWeight = entry.weight
            bestCandidate = entry.word
          }
        }
      }

      if (languageMode != LanguageMode.TAMIL) {
        for (entry in EnglishLexicon.words) {
          if (abs(entry.word.length - lower.length) > 2) continue
          if (entry.word.firstOrNull() != lower.firstOrNull()) continue
          val dist = boundedLevenshtein(lower, entry.word, 2)
          if (dist in 1..2 && (dist < bestScore || (dist == bestScore && entry.weight > bestWeight))) {
            bestScore = dist
            bestWeight = entry.weight
            bestCandidate = entry.word
          }
        }
      }

      if (bestCandidate != null) {
        addUnique(SuggestionItem(bestCandidate, bestCandidate, SuggestionType.AUTOCORRECT, 0.85f))
      }
    }

    lastLatencyMicros = (System.nanoTime() - startNs) / 1000L
    return results
  }

  /**
   * Matches a swipe/glide gesture key-sequence (e.g., "h e l l o" with intermediate keys)
   * against English and Tanglish lexicons.
   */
  fun matchSwipePath(
    touchedChars: String,
    languageMode: LanguageMode,
    maxResults: Int = 4,
  ): List<SuggestionItem> {
    if (touchedChars.length < 2) return emptyList()
    val path = touchedChars.lowercase()
    val firstChar = path.first()
    val lastChar = path.last()

    val candidates = mutableListOf<Pair<String, Int>>()

    fun scoreCandidate(word: String, weight: Int) {
      if (word.length < 2 || word.first() != firstChar || word.last() != lastChar) return
      if (isSubsequence(word, path)) {
        val lenDiff = abs(word.length - deduplicateConsecutive(path).length)
        val score = weight - lenDiff * 65
        candidates.add(word to score)
      }
    }

    if (languageMode == LanguageMode.ENGLISH_TANGLISH) {
      TanglishLexicon.entries.forEach { scoreCandidate(it.word, it.weight + 40) }
    }
    EnglishLexicon.words.forEach { scoreCandidate(it.word, it.weight) }

    return candidates
      .distinctBy { it.first }
      .sortedByDescending { it.second }
      .take(maxResults)
      .map { SuggestionItem(it.first, it.first, SuggestionType.AUTOCORRECT, 0.9f) }
  }

  fun autocorrectOnCommit(
    typedWord: String,
    languageMode: LanguageMode,
    enableSpellCorrection: Boolean,
  ): String? {
    if (!enableSpellCorrection || typedWord.length < 2) return null
    val lower = typedWord.lowercase()

    // Preserve valid Tanglish words without forcing English replacement!
    if (languageMode == LanguageMode.ENGLISH_TANGLISH) {
      val isTanglish =
        TanglishLexicon.entries.any { it.word == lower || lower in it.variants }
      if (isTanglish) return null
    }

    // Exact contraction fix
    EnglishLexicon.contractionCorrections[lower]?.let { return it }

    // If it's already a valid English or user word, do not autocorrect
    if (EnglishLexicon.words.any { it.word == lower } || userWords.containsKey(lower)) {
      return null
    }

    if (lower.length >= 3) {
      var bestWord: String? = null
      var bestWeight = 0
      for (entry in EnglishLexicon.words) {
        if (abs(entry.word.length - lower.length) > 1) continue
        if (entry.word.first() != lower.first()) continue
        if (boundedLevenshtein(lower, entry.word, 1) == 1 && entry.weight > bestWeight) {
          bestWeight = entry.weight
          bestWord = entry.word
        }
      }
      if (bestWord != null && bestWeight >= 200) {
        return if (typedWord.first().isUpperCase()) {
          bestWord.replaceFirstChar { it.uppercaseChar() }
        } else bestWord
      }
    }
    return null
  }

  /**
   * Learns a committed word ONLY when Incognito is inactive and field is not sensitive/password.
   */
  fun learnWord(
    word: String,
    languageMode: LanguageMode,
    isIncognito: Boolean,
    isSensitiveField: Boolean,
    isCustomAdded: Boolean = false,
  ) {
    if (isIncognito || isSensitiveField) return
    val clean = word.trim()
    if (clean.length < 2 || clean.length > 32 || clean.any { it.isDigit() }) return
    val key = clean.lowercase()
    val isTanglish =
      languageMode == LanguageMode.ENGLISH_TANGLISH &&
        TanglishLexicon.entries.any { it.word == key || key in it.variants }
    val tag =
      when {
        languageMode == LanguageMode.TAMIL -> "TA"
        isTanglish -> "TG"
        else -> "EN"
      }

    ioScope.launch {
      val existing = userDictionaryDao.getWord(key)
      val updated =
        UserWordEntity(
          word = existing?.word ?: clean,
          languageTag = existing?.languageTag ?: tag,
          frequency = (existing?.frequency ?: 0) + 1,
          isCustomAdded = existing?.isCustomAdded == true || isCustomAdded,
          updatedAtMs = System.currentTimeMillis(),
        )
      userDictionaryDao.upsert(updated)
    }
  }

  suspend fun deleteWord(word: String) {
    userDictionaryDao.deleteWord(word.lowercase())
  }

  suspend fun clearLearnedWords() {
    userDictionaryDao.clearLearnedWords()
    userWords.entries.removeIf { !it.value.isCustomAdded }
  }

  private fun isSubsequence(word: String, path: String): Boolean {
    var wi = 0
    var pi = 0
    while (wi < word.length && pi < path.length) {
      if (word[wi] == path[pi]) wi++
      pi++
    }
    return wi == word.length
  }

  private fun deduplicateConsecutive(s: String): String {
    if (s.length <= 1) return s
    val sb = StringBuilder(s.length)
    var prev = '\u0000'
    for (c in s) {
      if (c != prev) {
        sb.append(c)
        prev = c
      }
    }
    return sb.toString()
  }

  private fun boundedLevenshtein(a: String, b: String, maxDist: Int): Int {
    val n = a.length
    val m = b.length
    if (abs(n - m) > maxDist) return maxDist + 1
    if (n >= 63 || m >= 63) return maxDist + 1

    for (j in 0..m) dpRowPrev[j] = j
    for (i in 1..n) {
      dpRowCurr[0] = i
      var rowMin = dpRowCurr[0]
      val ca = a[i - 1]
      for (j in 1..m) {
        val cost = if (ca == b[j - 1]) 0 else 1
        val del = dpRowPrev[j] + 1
        val ins = dpRowCurr[j - 1] + 1
        val sub = dpRowPrev[j - 1] + cost
        val v = min(min(del, ins), sub)
        dpRowCurr[j] = v
        if (v < rowMin) rowMin = v
      }
      if (rowMin > maxDist) return maxDist + 1
      System.arraycopy(dpRowCurr, 0, dpRowPrev, 0, m + 1)
    }
    return dpRowPrev[m]
  }
}
