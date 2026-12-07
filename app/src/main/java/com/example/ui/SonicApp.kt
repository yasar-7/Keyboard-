package com.example.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.model.ThemePresets
import com.example.ui.screens.AboutRoadmapScreen
import com.example.ui.screens.AppWiseModesScreen
import com.example.ui.screens.AppearanceToolbarScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.ClipboardSettingsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GifStickersSettingsScreen
import com.example.ui.screens.KeyboardLayoutScreen
import com.example.ui.screens.LanguagesScreen
import com.example.ui.screens.PerformanceScreen
import com.example.ui.screens.PrivacyAutofillScreen
import com.example.ui.screens.SonicRoutes
import com.example.ui.screens.SuggestionsDictionaryScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.screens.VoiceTypingScreen
import com.example.ui.theme.SonicThemeWrapper

@Composable
fun SonicApp(
  initialRoute: String = SonicRoutes.DASHBOARD,
  vm: SonicViewModel = viewModel(),
) {
  val config by vm.config.collectAsStateWithLifecycle()
  val themes by vm.themes.collectAsStateWithLifecycle()
  val metrics by vm.metrics.collectAsStateWithLifecycle()
  val clipboardEntries by vm.clipboardEntries.collectAsStateWithLifecycle()
  val snippets by vm.snippets.collectAsStateWithLifecycle()
  val userDictionary by vm.userDictionary.collectAsStateWithLifecycle()
  val appRules by vm.appRules.collectAsStateWithLifecycle()
  val installedApps by vm.installedApps.collectAsStateWithLifecycle()
  val imeStatus by vm.imeStatus.collectAsStateWithLifecycle()
  val customStickers by vm.customStickers.collectAsStateWithLifecycle()
  val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()

  val activeTheme =
    remember(themes, config.activeThemeId) {
      themes.firstOrNull { it.id == config.activeThemeId } ?: ThemePresets.LIQUID_GLASS
    }

  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(initialRoute) {
    if (initialRoute != SonicRoutes.DASHBOARD) {
      navController.navigate(initialRoute) {
        launchSingleTop = true
      }
    }
  }

  LaunchedEffect(statusMsg) {
    val msg = statusMsg ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    vm.clearStatusMessage()
  }

  SonicThemeWrapper(
    themeModeSetting = config.appDarkThemeMode,
    dynamicColor = config.appDynamicColor,
  ) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
      NavHost(
        navController = navController,
        startDestination = SonicRoutes.DASHBOARD,
      ) {
        composable(SonicRoutes.DASHBOARD) {
          DashboardScreen(
            config = config,
            activeTheme = activeTheme,
            imeStatus = imeStatus,
            metrics = metrics,
            onRefreshImeStatus = vm::refreshImeStatus,
            onUpdateConfig = vm::updateConfig,
            onNavigate = { route -> navController.navigate(route) },
            contentPadding = innerPadding,
          )
        }
        composable(SonicRoutes.APPEARANCE) {
          AppearanceToolbarScreen(
            config = config,
            onUpdateConfig = vm::updateConfig,
            onMoveToolbarItem = vm::moveToolbarItem,
            onToggleToolbarItem = vm::toggleToolbarItem,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.THEMES) {
          ThemeStudioScreen(
            config = config,
            themes = themes,
            activeTheme = activeTheme,
            onSelectTheme = vm::selectTheme,
            onSaveCustomTheme = vm::saveCustomTheme,
            onImportThemeJson = vm::importThemeJson,
            onExportThemeJson = vm::exportThemeJson,
            onResetThemes = vm::resetThemes,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.PERFORMANCE) {
          PerformanceScreen(
            config = config,
            metrics = metrics,
            onUpdateConfig = vm::updateConfig,
            onClearMediaCache = vm::clearGifAndMediaCache,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.APP_MODES) {
          AppWiseModesScreen(
            config = config,
            installedApps = installedApps,
            appRules = appRules,
            themes = themes,
            onUpdateConfig = vm::updateConfig,
            onSetAppRule = vm::setAppRule,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.LANGUAGES) {
          LanguagesScreen(
            config = config,
            onUpdateConfig = vm::updateConfig,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.SUGGESTIONS) {
          SuggestionsDictionaryScreen(
            config = config,
            userWords = userDictionary,
            snippets = snippets,
            onUpdateConfig = vm::updateConfig,
            onAddWord = vm::addCustomWord,
            onDeleteWord = vm::deleteUserWord,
            onClearLearnedWords = vm::clearLearnedWords,
            onSaveSnippet = vm::saveSnippet,
            onDeleteSnippet = vm::deleteSnippet,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.CLIPBOARD) {
          ClipboardSettingsScreen(
            config = config,
            entries = clipboardEntries,
            onUpdateConfig = vm::updateConfig,
            onTogglePin = vm::toggleClipboardPin,
            onDeleteEntry = vm::deleteClipboardEntry,
            onClearUnpinned = vm::clearUnpinnedClipboard,
            onClearAll = vm::clearAllClipboard,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.GIF_STICKERS) {
          GifStickersSettingsScreen(
            config = config,
            isGifApiConfigured = vm.isGifApiConfigured(),
            customStickers = customStickers,
            onUpdateConfig = vm::updateConfig,
            onClearMediaCache = vm::clearGifAndMediaCache,
            onAddCustomSticker = vm::addCustomSticker,
            onDeleteCustomSticker = vm::deleteCustomSticker,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.LAYOUT) {
          KeyboardLayoutScreen(
            config = config,
            activeTheme = activeTheme,
            onUpdateConfig = vm::updateConfig,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.PRIVACY) {
          PrivacyAutofillScreen(
            config = config,
            onUpdateConfig = vm::updateConfig,
            onClearLearnedWords = vm::clearLearnedWords,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.VOICE) {
          VoiceTypingScreen(
            config = config,
            onUpdateConfig = vm::updateConfig,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.BACKUP) {
          BackupRestoreScreen(
            onBuildBackupJson = vm::buildFullBackupJson,
            onRestoreBackupJson = vm::restoreFullBackupJson,
            onResetAll = vm::resetAllSettings,
            onBack = { navController.popBackStack() },
          )
        }
        composable(SonicRoutes.ABOUT) {
          AboutRoadmapScreen(
            metrics = metrics,
            onBack = { navController.popBackStack() },
          )
        }
      }
    }
  }
}
