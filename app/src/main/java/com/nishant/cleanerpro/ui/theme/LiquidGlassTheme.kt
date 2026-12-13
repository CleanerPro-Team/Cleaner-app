package com.nishant.cleanerpro.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaFamily = FontFamily(
  Font(R.font.plus_jakarta_sans, FontWeight.Normal),
  Font(R.font.plus_jakarta_sans, FontWeight.Medium),
  Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
  Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val InterFamily = FontFamily(
  Font(R.font.inter, FontWeight.Normal),
  Font(R.font.inter, FontWeight.Medium),
  Font(R.font.inter, FontWeight.SemiBold)
)

val JetBrainsMonoFamily = FontFamily(
  Font(R.font.jetbrains_mono, FontWeight.Normal),
  Font(R.font.jetbrains_mono, FontWeight.Medium)
)

@Immutable
data class GlassTokens(
  val canvasTop: Color,
  val canvasBottom: Color,
  val radialBlue: Color,
  val radialViolet: Color,
  val glassSurface: Color,
  val glassSurfaceElevated: Color,
  val glassSurfaceSubtle: Color,
  val glassBorderOuter: Color,
  val glassBorderHairline: Color,
  val accentBlue: Color,
  val accentIndigo: Color,
  val safeTeal: Color,
  val safeTealContainer: Color,
  val reviewAmber: Color,
  val reviewAmberContainer: Color,
  val protectedSlate: Color,
  val protectedContainer: Color,
  val dangerRose: Color,
  val dangerContainer: Color,
  val isDark: Boolean
)

@Immutable
data class SpacingTokens(
  val xs: Dp = 4.dp,
  val sm: Dp = 8.dp,
  val md: Dp = 16.dp,
  val lg: Dp = 24.dp,
  val xl: Dp = 32.dp
)

private val LightGlassTokens = GlassTokens(
  canvasTop = Color(0xFFF7F9FD),
  canvasBottom = Color(0xFFEDF2F9),
  radialBlue = Color(0x283B82F6),
  radialViolet = Color(0x1F6366F1),
  glassSurface = Color(0xCCFFFFFF),
  glassSurfaceElevated = Color(0xEBFFFFFF),
  glassSurfaceSubtle = Color(0x99F1F5FB),
  glassBorderOuter = Color(0xE6FFFFFF),
  glassBorderHairline = Color(0x1A0F172A),
  accentBlue = Color(0xFF2563EB),
  accentIndigo = Color(0xFF5B5CE6),
  safeTeal = Color(0xFF0D9488),
  safeTealContainer = Color(0x1A0D9488),
  reviewAmber = Color(0xFFB45309),
  reviewAmberContainer = Color(0x1AF59E0B),
  protectedSlate = Color(0xFF475569),
  protectedContainer = Color(0x1A64748B),
  dangerRose = Color(0xFFDC2626),
  dangerContainer = Color(0x1ADC2626),
  isDark = false
)

private val DarkGlassTokens = GlassTokens(
  canvasTop = Color(0xFF0C1220),
  canvasBottom = Color(0xFF121A2C),
  radialBlue = Color(0x2E3B82F6),
  radialViolet = Color(0x266366F1),
  glassSurface = Color(0xB8182235),
  glassSurfaceElevated = Color(0xD91E293E),
  glassSurfaceSubtle = Color(0x80162032),
  glassBorderOuter = Color(0x2EFFFFFF),
  glassBorderHairline = Color(0x1FFFFFFF),
  accentBlue = Color(0xFF60A5FA),
  accentIndigo = Color(0xFF818CF8),
  safeTeal = Color(0xFF2DD4BF),
  safeTealContainer = Color(0x262DD4BF),
  reviewAmber = Color(0xFFFBBF24),
  reviewAmberContainer = Color(0x26FBBF24),
  protectedSlate = Color(0xFF94A3B8),
  protectedContainer = Color(0x2694A3B8),
  dangerRose = Color(0xFFF87171),
  dangerContainer = Color(0x26F87171),
  isDark = true
)

val LocalGlassTokens = staticCompositionLocalOf { LightGlassTokens }
val LocalSpacing = staticCompositionLocalOf { SpacingTokens() }

private val LightColors = lightColorScheme(
  primary = Color(0xFF2563EB),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFDBEAFE),
  onPrimaryContainer = Color(0xFF1E3A8A),
  secondary = Color(0xFF5B5CE6),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFE0E7FF),
  onSecondaryContainer = Color(0xFF312E81),
  tertiary = Color(0xFF0D9488),
  onTertiary = Color.White,
  background = Color(0xFFF4F7FC),
  onBackground = Color(0xFF0F172A),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF0F172A),
  surfaceVariant = Color(0xFFE8EEF7),
  onSurfaceVariant = Color(0xFF475569),
  outline = Color(0xFFD0D9E8),
  outlineVariant = Color(0xFFE2E8F0),
  error = Color(0xFFDC2626),
  onError = Color.White
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF60A5FA),
  onPrimary = Color(0xFF091B3C),
  primaryContainer = Color(0xFF1E3A8A),
  onPrimaryContainer = Color(0xFFDBEAFE),
  secondary = Color(0xFF818CF8),
  onSecondary = Color(0xFF1E1B4B),
  secondaryContainer = Color(0xFF312E81),
  onSecondaryContainer = Color(0xFFE0E7FF),
  tertiary = Color(0xFF2DD4BF),
  onTertiary = Color(0xFF042F2E),
  background = Color(0xFF0C1220),
  onBackground = Color(0xFFF1F5F9),
  surface = Color(0xFF162033),
  onSurface = Color(0xFFF1F5F9),
  surfaceVariant = Color(0xFF1E293B),
  onSurfaceVariant = Color(0xFF94A3B8),
  outline = Color(0xFF334155),
  outlineVariant = Color(0xFF1E293B),
  error = Color(0xFFF87171),
  onError = Color(0xFF450A0A)
)

val CleanerTypography = Typography(
  displaySmall = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 32.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.5).sp
  ),
  headlineMedium = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 30.sp,
    letterSpacing = (-0.25).sp
  ),
  headlineSmall = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 20.sp,
    lineHeight = 26.sp
  ),
  titleLarge = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp
  ),
  titleMedium = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 21.sp
  ),
  bodyLarge = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 22.sp
  ),
  bodyMedium = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 19.sp
  ),
  bodySmall = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp
  ),
  labelLarge = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 18.sp
  ),
  labelMedium = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp
  ),
  labelSmall = TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp
  )
)

val CleanerShapes = Shapes(
  extraSmall = RoundedCornerShape(10.dp),
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(20.dp),
  large = RoundedCornerShape(26.dp),
  extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CleanerProTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  val tokens = if (darkTheme) DarkGlassTokens else LightGlassTokens
  val colorScheme = if (darkTheme) DarkColors else LightColors

  CompositionLocalProvider(
    LocalGlassTokens provides tokens,
    LocalSpacing provides SpacingTokens()
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = CleanerTypography,
      shapes = CleanerShapes,
      content = content
    )
  }
}
