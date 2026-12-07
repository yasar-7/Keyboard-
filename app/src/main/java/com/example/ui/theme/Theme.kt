package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val SonicDarkColorScheme =
  darkColorScheme(
    primary = SonicCyan,
    onPrimary = SonicObsidianBg,
    primaryContainer = SonicCardElevatedDark,
    onPrimaryContainer = SonicTextPrimaryDark,
    secondary = SonicCobalt,
    onSecondary = SonicTextPrimaryDark,
    secondaryContainer = SonicCardDark,
    onSecondaryContainer = SonicTextPrimaryDark,
    tertiary = SonicViolet,
    background = SonicObsidianBg,
    onBackground = SonicTextPrimaryDark,
    surface = SonicSurfaceDark,
    onSurface = SonicTextPrimaryDark,
    surfaceVariant = SonicCardDark,
    onSurfaceVariant = SonicTextSecondaryDark,
    outline = SonicOutlineDark,
    error = SonicRose,
  )

private val SonicLightColorScheme =
  lightColorScheme(
    primary = SonicCyanDeep,
    onPrimary = SonicSurfaceLight,
    primaryContainer = SonicCardLight,
    onPrimaryContainer = SonicTextPrimaryLight,
    secondary = SonicCobaltDeep,
    onSecondary = SonicSurfaceLight,
    secondaryContainer = SonicCardLight,
    onSecondaryContainer = SonicTextPrimaryLight,
    tertiary = SonicViolet,
    background = SonicGlacierBg,
    onBackground = SonicTextPrimaryLight,
    surface = SonicSurfaceLight,
    onSurface = SonicTextPrimaryLight,
    surfaceVariant = SonicCardLight,
    onSurfaceVariant = SonicTextSecondaryLight,
    outline = SonicOutlineLight,
    error = SonicRose,
  )

val SonicShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
  )

@Composable
fun SonicThemeWrapper(
  themeModeSetting: String = "SYSTEM",
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val darkTheme =
    when (themeModeSetting) {
      "DARK" -> true
      "LIGHT" -> false
      else -> isSystemInDarkTheme()
    }

  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> SonicDarkColorScheme
      else -> SonicLightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = SonicTypography,
    shapes = SonicShapes,
    content = content,
  )
}
