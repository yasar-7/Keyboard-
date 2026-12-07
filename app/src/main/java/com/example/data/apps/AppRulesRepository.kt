package com.example.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.core.model.InstalledAppInfo
import com.example.core.model.KeyboardMode
import com.example.core.model.LanguageMode
import com.example.core.model.ResolvedKeyboardMode
import com.example.data.local.AppRuleDao
import com.example.data.local.AppRuleEntity
import com.example.data.prefs.SonicPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppRulesRepository(
  private val context: Context,
  private val appRuleDao: AppRuleDao,
  private val prefsRepo: SonicPreferencesRepository,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val rulesFlow: Flow<List<AppRuleEntity>> = appRuleDao.observeAll()

  private val _rulesMap = MutableStateFlow<Map<String, AppRuleEntity>>(emptyMap())
  val rulesMap: StateFlow<Map<String, AppRuleEntity>> = _rulesMap.asStateFlow()

  init {
    scope.launch {
      seedRecommendedDefaultsIfEmpty()
      appRuleDao.observeAll().collect { list ->
        _rulesMap.value = list.associateBy { it.packageName }
      }
    }
  }

  private suspend fun seedRecommendedDefaultsIfEmpty() {
    val existing = appRuleDao.getAllSnapshot()
    if (existing.isNotEmpty()) return
    // Sensible initial per-app presets aligned with user examples (can be edited/removed anytime)
    val defaults =
      listOf(
        AppRuleEntity("com.dts.freefireth", KeyboardMode.ULTRA_LIGHTWEIGHT.name),
        AppRuleEntity("com.dts.freefiremax", KeyboardMode.ULTRA_LIGHTWEIGHT.name),
        AppRuleEntity("com.pubg.imobile", KeyboardMode.ULTRA_LIGHTWEIGHT.name),
        AppRuleEntity("com.activision.callofduty.shooter", KeyboardMode.ULTRA_LIGHTWEIGHT.name),
        AppRuleEntity("com.android.chrome", KeyboardMode.ULTRA_LIGHTWEIGHT.name),
        AppRuleEntity("com.whatsapp", KeyboardMode.PREMIUM.name),
        AppRuleEntity("com.instagram.android", KeyboardMode.PREMIUM.name),
      )
    defaults.forEach { appRuleDao.upsert(it) }
  }

  fun resolveModeForPackage(packageName: String?): ResolvedKeyboardMode {
    val cfg = prefsRepo.snapshot
    return when (cfg.globalMode) {
      KeyboardMode.ULTRA_LIGHTWEIGHT -> ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT
      KeyboardMode.PREMIUM -> ResolvedKeyboardMode.PREMIUM
      KeyboardMode.AUTO -> {
        val rule = packageName?.let { _rulesMap.value[it] }
        when (rule?.modeName) {
          KeyboardMode.ULTRA_LIGHTWEIGHT.name -> ResolvedKeyboardMode.ULTRA_LIGHTWEIGHT
          KeyboardMode.PREMIUM.name -> ResolvedKeyboardMode.PREMIUM
          else -> cfg.fallbackDefaultMode
        }
      }
    }
  }

  fun resolveThemeIdForPackage(packageName: String?): String {
    val cfg = prefsRepo.snapshot
    val overrideId = packageName?.let { _rulesMap.value[it]?.themeIdOverride }
    return if (!overrideId.isNullOrBlank()) overrideId else cfg.activeThemeId
  }

  fun resolveLanguageForPackage(packageName: String?): LanguageMode? {
    val overrideLang = packageName?.let { _rulesMap.value[it]?.languageOverride } ?: return null
    return runCatching { LanguageMode.valueOf(overrideLang) }.getOrNull()
  }

  suspend fun setAppRule(
    packageName: String,
    mode: KeyboardMode,
    themeIdOverride: String? = null,
    languageOverride: LanguageMode? = null,
  ) {
    appRuleDao.upsert(
      AppRuleEntity(
        packageName = packageName,
        modeName = mode.name,
        themeIdOverride = themeIdOverride,
        languageOverride = languageOverride?.name,
      )
    )
  }

  suspend fun removeAppRule(packageName: String) {
    appRuleDao.deleteByPackage(packageName)
  }

  suspend fun loadInstalledLauncherApps(): List<InstalledAppInfo> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val intent =
        Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
      val resolveInfos =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION") pm.queryIntentActivities(intent, 0)
        }
      resolveInfos
        .mapNotNull { info ->
          val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
          if (pkg == context.packageName) return@mapNotNull null
          val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
          InstalledAppInfo(packageName = pkg, appName = label)
        }
        .distinctBy { it.packageName }
        .sortedBy { it.appName.lowercase() }
    }
}
