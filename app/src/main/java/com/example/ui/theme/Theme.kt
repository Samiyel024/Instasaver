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

private val DarkColorScheme = darkColorScheme(
  primary = CoralPrimary,
  onPrimary = OnCoralPrimary,
  primaryContainer = CoralPrimaryContainer,
  onPrimaryContainer = OnCoralContainer,
  secondary = AmberSecondary,
  onSecondary = OnCoralPrimary,
  secondaryContainer = AmberContainer,
  onSecondaryContainer = OnAmberContainer,
  tertiary = TealTertiary,
  onTertiary = ObsidianBackground,
  tertiaryContainer = TealContainer,
  onTertiaryContainer = OnTealContainer,
  background = ObsidianBackground,
  onBackground = OnObsidianText,
  surface = ObsidianSurface,
  onSurface = OnObsidianText,
  surfaceVariant = ObsidianSurfaceHigh,
  onSurfaceVariant = OnObsidianMuted,
  outline = ObsidianOutline,
  error = ErrorRed,
)

private val LightColorScheme = lightColorScheme(
  primary = CoralLightPrimary,
  onPrimary = OnCoralPrimary,
  primaryContainer = CoralLightContainer,
  onPrimaryContainer = OnCoralLightContainer,
  secondary = AmberLightSecondary,
  onSecondary = OnCoralPrimary,
  secondaryContainer = AmberLightContainer,
  onSecondaryContainer = OnAlabasterText,
  tertiary = TealLightTertiary,
  onTertiary = OnCoralPrimary,
  tertiaryContainer = TealLightContainer,
  onTertiaryContainer = OnAlabasterText,
  background = AlabasterBackground,
  onBackground = OnAlabasterText,
  surface = AlabasterSurface,
  onSurface = OnAlabasterText,
  surfaceVariant = AlabasterSurfaceHigh,
  onSurfaceVariant = OnAlabasterMuted,
  outline = AlabasterOutline,
  error = ErrorRed,
)

val AppShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun InstaSaveTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = AppShapes,
    content = content,
  )
}
