package com.example

import com.example.core.model.LanguageMode
import com.example.core.model.ThemeJsonSerializer
import com.example.core.model.ThemePresets
import com.example.data.dict.SuggestionEngine
import com.example.data.local.SnippetDao
import com.example.data.local.SnippetEntity
import com.example.data.local.UserDictionaryDao
import com.example.data.local.UserWordEntity
import com.example.ime.model.KeyboardLayouts
import com.example.ime.model.KeyboardPage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeUserDictionaryDao : UserDictionaryDao {
  private val words = linkedMapOf<String, UserWordEntity>()
  private val flow = MutableStateFlow<List<UserWordEntity>>(emptyList())

  override fun observeAll(): Flow<List<UserWordEntity>> = flow

  override suspend fun getAllSnapshot(): List<UserWordEntity> = words.values.toList()

  override suspend fun getWord(word: String): UserWordEntity? = words[word]

  override suspend fun upsert(entity: UserWordEntity) {
    words[entity.word.lowercase()] = entity
    flow.value = words.values.toList()
  }

  override suspend fun deleteWord(word: String) {
    words.remove(word)
    flow.value = words.values.toList()
  }

  override suspend fun clearLearnedWords() {
    words.entries.removeIf { !it.value.isCustomAdded }
    flow.value = words.values.toList()
  }

  override suspend fun clearAll() {
    words.clear()
    flow.value = emptyList()
  }
}

private class FakeSnippetDao : SnippetDao {
  private val items = mutableListOf<SnippetEntity>()
  private val flow = MutableStateFlow<List<SnippetEntity>>(emptyList())

  override fun observeAll(): Flow<List<SnippetEntity>> = flow

  override suspend fun getAllSnapshot(): List<SnippetEntity> = items.toList()

  override suspend fun upsert(snippet: SnippetEntity): Long {
    val withId = if (snippet.id == 0L) snippet.copy(id = items.size + 1L) else snippet
    items.removeAll { it.id == withId.id }
    items.add(withId)
    flow.value = items.toList()
    return withId.id
  }

  override suspend fun deleteById(id: Long) {
    items.removeAll { it.id == id }
    flow.value = items.toList()
  }

  override suspend fun clearAll() {
    items.clear()
    flow.value = emptyList()
  }
}

class SonicCoreUnitTest {

  @Test
  fun `tanglish suggestion engine predicts nan naan நான் and enaku theriyala`() {
    val engine = SuggestionEngine(FakeUserDictionaryDao(), FakeSnippetDao())

    val nanSuggestions =
      engine.suggest(
        currentWord = "nan",
        previousWord = null,
        languageMode = LanguageMode.ENGLISH_TANGLISH,
        isIncognito = false,
        enableTanglishScriptChips = true,
        enableNextWordPrediction = true,
        enableSpellCorrection = true,
      ).map { it.text }

    assertTrue("Expected 'nan' in $nanSuggestions", "nan" in nanSuggestions)
    assertTrue("Expected 'naan' in $nanSuggestions", "naan" in nanSuggestions)
    assertTrue("Expected 'நான்' in $nanSuggestions", "நான்" in nanSuggestions)

    val afterEnaku =
      engine.suggest(
        currentWord = "",
        previousWord = "enaku",
        languageMode = LanguageMode.ENGLISH_TANGLISH,
        isIncognito = false,
        enableTanglishScriptChips = true,
        enableNextWordPrediction = true,
        enableSpellCorrection = true,
      ).map { it.text }
    assertTrue("Expected 'theriyala' after 'enaku': $afterEnaku", "theriyala" in afterEnaku)

    val nalaikuSuggestions =
      engine.suggest(
        currentWord = "nalaiku",
        previousWord = null,
        languageMode = LanguageMode.ENGLISH_TANGLISH,
        isIncognito = false,
        enableTanglishScriptChips = true,
        enableNextWordPrediction = true,
        enableSpellCorrection = true,
      ).map { it.text }
    assertTrue("Expected 'நாளைக்கு' in $nalaikuSuggestions", "நாளைக்கு" in nalaikuSuggestions)

    // Must NOT force Tanglish word into English autocorrection
    assertNull(engine.autocorrectOnCommit("nalaiku", LanguageMode.ENGLISH_TANGLISH, true))
    assertNull(engine.autocorrectOnCommit("sapten", LanguageMode.ENGLISH_TANGLISH, true))
  }

  @Test
  fun `english autocorrect, next-word prediction, snippets, and swipe work`() = runBlocking {
    val snippetDao = FakeSnippetDao()
    snippetDao.upsert(SnippetEntity(shortcut = "omw", expansion = "On my way!"))
    val engine = SuggestionEngine(FakeUserDictionaryDao(), snippetDao)
    delay(80)

    assertEquals("the", engine.autocorrectOnCommit("teh", LanguageMode.ENGLISH, true))
    assertEquals("I'm", engine.autocorrectOnCommit("im", LanguageMode.ENGLISH, true))

    val nextAfterHow =
      engine.suggest(
        currentWord = "",
        previousWord = "how",
        languageMode = LanguageMode.ENGLISH,
        isIncognito = false,
        enableTanglishScriptChips = false,
        enableNextWordPrediction = true,
        enableSpellCorrection = true,
      ).map { it.text }
    assertTrue("Expected 'are' after 'how': $nextAfterHow", "are" in nextAfterHow)

    val snippetHits =
      engine.suggest(
        currentWord = "omw",
        previousWord = null,
        languageMode = LanguageMode.ENGLISH_TANGLISH,
        isIncognito = false,
        enableTanglishScriptChips = true,
        enableNextWordPrediction = true,
        enableSpellCorrection = true,
      ).map { it.text }
    assertTrue("Expected snippet expansion in $snippetHits", "On my way!" in snippetHits)

    val swipeHits = engine.matchSwipePath("hefllo", LanguageMode.ENGLISH_TANGLISH).map { it.text }
    assertTrue("Expected 'hello' in $swipeHits", "hello" in swipeHits)
  }

  @Test
  fun `incognito and sensitive fields strictly block dictionary learning`() = runBlocking {
    val dictDao = FakeUserDictionaryDao()
    val engine = SuggestionEngine(dictDao, FakeSnippetDao())

    engine.learnWord("secretword", LanguageMode.ENGLISH, isIncognito = true, isSensitiveField = false)
    engine.learnWord("mypassword", LanguageMode.ENGLISH, isIncognito = false, isSensitiveField = true)
    delay(120)

    assertTrue("Incognito & password fields must never store words", dictDao.getAllSnapshot().isEmpty())

    engine.learnWord("vanakkam", LanguageMode.ENGLISH_TANGLISH, isIncognito = false, isSensitiveField = false)
    delay(120)
    assertEquals(1, dictDao.getAllSnapshot().size)
  }

  @Test
  fun `theme presets count 12 and json validation prevents crashes`() {
    assertEquals(12, ThemePresets.ALL_BUILT_IN.size)
    assertEquals("Liquid Glass", ThemePresets.ALL_BUILT_IN.first().name)

    val json = ThemeJsonSerializer.toJson(ThemePresets.LIQUID_GLASS)
    val parsed = ThemeJsonSerializer.fromJson(json)
    assertTrue(parsed.isSuccess)
    assertEquals("Liquid Glass", parsed.getOrThrow().name)

    // Invalid hex falls back safely without crash; invalid JSON fails cleanly
    val badJson = ThemeJsonSerializer.fromJson("{broken")
    assertTrue(badJson.isFailure)

    val clamped =
      ThemeJsonSerializer.fromJson(
        """{"name": "Test", "surfaceTransparency": 9.9, "blurRadiusDp": -5.0, "backgroundColorHex": "NOT_HEX"}"""
      )
    assertTrue(clamped.isSuccess)
    assertEquals(1.0f, clamped.getOrThrow().surfaceTransparency)
    assertEquals(0.0f, clamped.getOrThrow().blurRadiusDp)
    assertEquals(ThemePresets.LIQUID_GLASS.backgroundColorHex, clamped.getOrThrow().backgroundColorHex)
  }

  @Test
  fun `keyboard layouts build expected rows for alpha symbols and tamil`() {
    val alphaWithNum = KeyboardLayouts.buildRows(KeyboardPage.ALPHA, true, "EN+TG", "@#₹")
    assertEquals(5, alphaWithNum.size)

    val alphaNoNum = KeyboardLayouts.buildRows(KeyboardPage.ALPHA, false, "EN", "@#₹")
    assertEquals(4, alphaNoNum.size)

    val tamilRows = KeyboardLayouts.buildRows(KeyboardPage.TAMIL_1, true, "தமிழ்", "@#₹")
    assertEquals(5, tamilRows.size)
  }
}
