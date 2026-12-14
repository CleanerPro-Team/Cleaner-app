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
import com.nishant.cleanerpro.data.local.AppThemeMode

val DisplayBlackFamily = FontFamily(
  Font(R.font.archivo_black, FontWeight.Normal)
)

val InterTightFamily = FontFamily(
  Font(R.font.inter_tight, FontWeight.Normal)
)

val InterFamily = FontFamily(
  Font(R.font.inter, FontWeight.Normal)
)

val JetBrainsMonoFamily = FontFamily(
  Font(R.font.jetbrains_mono, FontWeight.Normal)
)

@Immutable
data class GlassTokens(
  val canvasBase: Color,
  val canvasWarm: Color,
  val auroraTopLeft: Color,
  val auroraTopRight: Color,
  val surfaceWhite: Color,
  val surfaceSoft: Color,
  val glassNav: Color,
  val glassCard: Color,
  val glassSheet: Color,
  val specularTop: Color,
  val hairline: Color,
  val hairlineStrong: Color,
  val brutalLip: Color,
  val cardRadius: Dp,
  val controlRadius: Dp,
  val borderWidth: Dp,
  val textPrimary: Color,
  val textSecondary: Color,
  val textTertiary: Color,
  val ctaFill: Color,
  val ctaText: Color,
  val accentBlue: Color,
  val accentCoral: Color,
  val accentCyan: Color,
  val accentMint: Color,
  val accentSky: Color,
  val accentLavender: Color,
  val accentPeach: Color,
  val accentRose: Color,
  val warningAmber: Color,
  val dangerRed: Color,
  val isDark: Boolean
)

@Immutable
data class SpacingTokens(
  val xxs: Dp = 2.dp,
  val xs: Dp = 4.dp,
  val sm: Dp = 8.dp,
  val md: Dp = 12.dp,
  val lg: Dp = 16.dp,
  val screenPadding: Dp = 20.dp,
  val xl: Dp = 24.dp,
  val sectionGap: Dp = 24.dp
)

private val LightGlassTokens = GlassTokens(
  canvasBase = Color(0xFFF5F5F7),
  canvasWarm = Color(0xFFF7F7FA),
  auroraTopLeft = Color(0xFFDDF1FF),
  auroraTopRight = Color(0xFFFFE9DE),
  surfaceWhite = Color(0xFFFFFFFF),
  surfaceSoft = Color(0xFFECEEF3),
  glassNav = Color(0xF5FFFFFF),
  glassCard = Color(0xFFFFFFFF),
  glassSheet = Color(0xFCFFFFFF),
  specularTop = Color(0xF5FFFFFF),
  hairline = Color(0x1C111114),
  hairlineStrong = Color(0x30111114),
  brutalLip = Color(0x18111114),
  cardRadius = 24.dp,
  controlRadius = 14.dp,
  borderWidth = 1.5.dp,
  textPrimary = Color(0xFF0C0C0F),
  textSecondary = Color(0xFF52525E),
  textTertiary = Color(0xFF7E7E8A),
  ctaFill = Color(0xFF0C0C0F),
  ctaText = Color(0xFFFFFFFF),
  accentBlue = Color(0xFF007AFF),
  accentCoral = Color(0xFFFF5500),
  accentCyan = Color(0xFF06B6D4),
  accentMint = Color(0xFF1DB954),
  accentSky = Color(0xFF38BDF8),
  accentLavender = Color(0xFF7C5DFA),
  accentPeach = Color(0xFFFF7A3D),
  accentRose = Color(0xFFFF3B6B),
  warningAmber = Color(0xFFFF9500),
  dangerRed = Color(0xFFFF3B30),
  isDark = false
)

private val DarkGlassTokens = GlassTokens(
  canvasBase = Color(0xFF0A0A0C),
  canvasWarm = Color(0xFF111115),
  auroraTopLeft = Color(0x28007AFF),
  auroraTopRight = Color(0x22FF5500),
  surfaceWhite = Color(0xFF161619),
  surfaceSoft = Color(0xFF202026),
  glassNav = Color(0xF2161619),
  glassCard = Color(0xFF161619),
  glassSheet = Color(0xFC161619),
  specularTop = Color(0x33FFFFFF),
  hairline = Color(0x24FFFFFF),
  hairlineStrong = Color(0x3DFFFFFF),
  brutalLip = Color(0x66000000),
  cardRadius = 24.dp,
  controlRadius = 14.dp,
  borderWidth = 1.5.dp,
  textPrimary = Color(0xFFF5F5F7),
  textSecondary = Color(0xFFA8A8B3),
  textTertiary = Color(0xFF787882),
  ctaFill = Color(0xFFF5F5F7),
  ctaText = Color(0xFF0C0C0F),
  accentBlue = Color(0xFF2997FF),
  accentCoral = Color(0xFFFF661A),
  accentCyan = Color(0xFF22D3EE),
  accentMint = Color(0xFF30D158),
  accentSky = Color(0xFF5AC8FA),
  accentLavender = Color(0xFFA78BFA),
  accentPeach = Color(0xFFFF9B60),
  accentRose = Color(0xFFFF5C7C),
  warningAmber = Color(0xFFFFAC30),
  dangerRed = Color(0xFFFF453A),
  isDark = true
)

val LocalGlassTokens = staticCompositionLocalOf { LightGlassTokens }
val LocalSpacing = staticCompositionLocalOf { SpacingTokens() }

private val LightColors = lightColorScheme(
  primary = Color(0xFF007AFF),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE0F0FF),
  onPrimaryContainer = Color(0xFF003266),
  secondary = Color(0xFFFF5500),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFFFECE3),
  onSecondaryContainer = Color(0xFF5C1D00),
  tertiary = Color(0xFF1DB954),
  onTertiary = Color(0xFF04381B),
  background = Color(0xFFF5F5F7),
  onBackground = Color(0xFF0C0C0F),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF0C0C0F),
  surfaceVariant = Color(0xFFECEEF3),
  onSurfaceVariant = Color(0xFF52525E),
  outline = Color(0x30111114),
  outlineVariant = Color(0x1C111114),
  error = Color(0xFFFF3B30),
  onError = Color.White
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF2997FF),
  onPrimary = Color(0xFF001E3C),
  primaryContainer = Color(0xFF0D2847),
  onPrimaryContainer = Color(0xFFD6EBFF),
  secondary = Color(0xFFFF661A),
  onSecondary = Color(0xFF2D0D00),
  secondaryContainer = Color(0xFF3D1A09),
  onSecondaryContainer = Color(0xFFFFDFD1),
  tertiary = Color(0xFF30D158),
  onTertiary = Color(0xFF042914),
  background = Color(0xFF0A0A0C),
  onBackground = Color(0xFFF5F5F7),
  surface = Color(0xFF161619),
  onSurface = Color(0xFFF5F5F7),
  surfaceVariant = Color(0xFF202026),
  onSurfaceVariant = Color(0xFFA8A8B3),
  outline = Color(0x3DFFFFFF),
  outlineVariant = Color(0x24FFFFFF),
  error = Color(0xFFFF453A),
  onError = Color(0xFF3B0906)
)

val CleanerTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = DisplayBlackFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 42.sp,
    lineHeight = 46.sp,
    letterSpacing = (-1.4).sp,
    fontFeatureSettings = "tnum"
  ),
  displaySmall = TextStyle(
    fontFamily = InterTightFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 36.sp,
    lineHeight = 40.sp,
    letterSpacing = (-1.15).sp,
    fontFeatureSettings = "tnum"
  ),
  headlineMedium = TextStyle(
    fontFamily = InterTightFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 28.sp,
    lineHeight = 34.sp,
    letterSpacing = (-0.85).sp,
    fontFeatureSettings = "tnum"
  ),
  headlineSmall = TextStyle(
    fontFamily = InterTightFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.55).sp,
    fontFeatureSettings = "tnum"
  ),
  titleLarge = TextStyle(
    fontFamily = InterTightFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.35).sp,
    fontFeatureSettings = "tnum"
  ),
  titleMedium = TextStyle(
    fontFamily = InterTightFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    letterSpacing = (-0.25).sp,
    fontFeatureSettings = "tnum"
  ),
  titleSmall = TextStyle(
    fontFamily = InterTightFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.15).sp,
    fontFeatureSettings = "tnum"
  ),
  bodyLarge = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.1).sp,
    fontFeatureSettings = "tnum"
  ),
  bodyMedium = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    fontFeatureSettings = "tnum"
  ),
  bodySmall = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontFeatureSettings = "tnum"
  ),
  labelLarge = TextStyle(
    fontFamily = InterTightFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 15.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.1).sp,
    fontFeatureSettings = "tnum"
  ),
  labelMedium = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontFeatureSettings = "tnum"
  ),
  labelSmall = TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    fontFeatureSettings = "tnum"
  )
)

val CleanerShapes = Shapes(
  extraSmall = RoundedCornerShape(12.dp),
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(24.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CleanerProTheme(
  themeMode: AppThemeMode = AppThemeMode.LIGHT,
  content: @Composable () -> Unit
) {
  val systemDark = isSystemInDarkTheme()
  val isDark = when (themeMode) {
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
    AppThemeMode.SYSTEM -> systemDark
  }
  val tokens = if (isDark) DarkGlassTokens else LightGlassTokens
  val colorScheme = if (isDark) DarkColors else LightColors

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
