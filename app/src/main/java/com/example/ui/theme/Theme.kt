package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FieldStatusColors(
  val verified: Color,
  val verifiedBg: Color,
  val tdc: Color,
  val tdcBg: Color,
  val alert: Color,
  val alertBg: Color,
  val pending: Color,
  val pendingBg: Color
)

private val LightFieldStatusColors = FieldStatusColors(
  verified = VerifiedGreen,
  verifiedBg = VerifiedGreenBg,
  tdc = TdcOrange,
  tdcBg = TdcOrangeBg,
  alert = AlertRed,
  alertBg = AlertRedBg,
  pending = PendingSlate,
  pendingBg = PendingSlateBg
)

private val DarkFieldStatusColors = FieldStatusColors(
  verified = VerifiedGreenDark,
  verifiedBg = VerifiedGreenBgDark,
  tdc = TdcOrangeDark,
  tdcBg = TdcOrangeBgDark,
  alert = AlertRedDark,
  alertBg = AlertRedBgDark,
  pending = PendingSlateDark,
  pendingBg = PendingSlateBgDark
)

val LocalFieldStatusColors = staticCompositionLocalOf { LightFieldStatusColors }

private val DarkColorScheme = darkColorScheme(
  primary = UtilityTealDark,
  onPrimary = OnUtilityTealDark,
  primaryContainer = UtilityTealContainerDark,
  onPrimaryContainer = OnUtilityTealContainerDark,
  secondary = SafetyAmberDark,
  onSecondary = OnSafetyAmberDark,
  secondaryContainer = SafetyAmberContainerDark,
  onSecondaryContainer = OnSafetyAmberContainerDark,
  tertiary = GridCyanDark,
  onTertiary = OnGridCyanDark,
  tertiaryContainer = GridCyanContainerDark,
  onTertiaryContainer = OnGridCyanContainerDark,
  background = FieldBackgroundDark,
  onBackground = FieldOnSurfaceDark,
  surface = FieldSurfaceDark,
  onSurface = FieldOnSurfaceDark,
  surfaceVariant = FieldSurfaceVariantDark,
  onSurfaceVariant = FieldOnSurfaceVariantDark,
  outline = FieldOutlineDark,
  error = AlertRedDark,
  onError = Color(0xFF450A0A)
)

private val LightColorScheme = lightColorScheme(
  primary = UtilityTeal,
  onPrimary = OnUtilityTeal,
  primaryContainer = UtilityTealContainer,
  onPrimaryContainer = OnUtilityTealContainer,
  secondary = SafetyAmber,
  onSecondary = OnSafetyAmber,
  secondaryContainer = SafetyAmberContainer,
  onSecondaryContainer = OnSafetyAmberContainer,
  tertiary = GridCyan,
  onTertiary = OnGridCyan,
  tertiaryContainer = GridCyanContainer,
  onTertiaryContainer = OnGridCyanContainer,
  background = FieldBackgroundLight,
  onBackground = FieldOnSurfaceLight,
  surface = FieldSurfaceLight,
  onSurface = FieldOnSurfaceLight,
  surfaceVariant = FieldSurfaceVariantLight,
  onSurfaceVariant = FieldOnSurfaceVariantLight,
  outline = FieldOutlineLight,
  error = AlertRed,
  onError = Color.White
)

val GridPulseShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun GridPulseTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val statusColors = if (darkTheme) DarkFieldStatusColors else LightFieldStatusColors

  CompositionLocalProvider(LocalFieldStatusColors provides statusColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = GridPulseTypography,
      shapes = GridPulseShapes,
      content = content
    )
  }
}
