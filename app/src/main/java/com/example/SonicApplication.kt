package com.example

import android.app.Application
import com.example.data.apps.AppRulesRepository
import com.example.data.clipboard.ClipboardRepository
import com.example.data.dict.SuggestionEngine
import com.example.data.gif.GifRepository
import com.example.data.local.SonicDatabase
import com.example.data.media.EmojiStickerRepository
import com.example.data.prefs.SonicPreferencesRepository
import com.example.data.theme.ThemeRepository

class AppContainer(application: Application) {
  val preferencesRepository by lazy { SonicPreferencesRepository(application) }
  val themeRepository by lazy { ThemeRepository(application) }
  val database by lazy { SonicDatabase.getInstance(application) }
  val clipboardRepository by lazy {
    ClipboardRepository(
      context = application,
      clipboardDao = database.clipboardDao(),
      snippetDao = database.snippetDao(),
      prefsRepo = preferencesRepository,
    )
  }
  val appRulesRepository by lazy {
    AppRulesRepository(
      context = application,
      appRuleDao = database.appRuleDao(),
      prefsRepo = preferencesRepository,
    )
  }
  val suggestionEngine by lazy {
    SuggestionEngine(
      userDictionaryDao = database.userDictionaryDao(),
      snippetDao = database.snippetDao(),
    )
  }
  val gifRepository by lazy { GifRepository(application, preferencesRepository) }
  val emojiStickerRepository by lazy { EmojiStickerRepository(application) }
}

class SonicApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
  }
}
