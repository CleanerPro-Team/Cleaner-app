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
  val textPrimary: Color,
  val textSecondary: Color,
  val textTertiary: Color,
  val ctaFill: Color,
  val ctaText: Color,
  val accentBlue: Color,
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
  val sectionGap: Dp = 28.dp
)

private val LightGlassTokens = GlassTokens(
  canvasBase = Color(0xFFF4F6F9),
  canvasWarm = Color(0xFFF8F7F5),
  auroraTopLeft = Color(0xFFE6F4FF),
  auroraTopRight = Color(0xFFF0E9FF),
  surfaceWhite = Color(0xFFFFFFFF),
  surfaceSoft = Color(0xFFF0F3F7),
  glassNav = Color(0xB8FFFFFF),
  glassCard = Color(0x94FFFFFF),
  glassSheet = Color(0xC7FFFFFF),
  specularTop = Color(0xD9FFFFFF),
  hairline = Color(0x14111114),
  hairlineStrong = Color(0x24111114),
  textPrimary = Color(0xFF111114),
  textSecondary = Color(0xFF62626A),
  textTertiary = Color(0xFF9A9AA2),
  ctaFill = Color(0xFF111114),
  ctaText = Color(0xFFFFFFFF),
  accentBlue = Color(0xFF0A84FF),
  accentMint = Color(0xFF2ED47A),
  accentSky = Color(0xFF5AC8FA),
  accentLavender = Color(0xFFA78BFA),
  accentPeach = Color(0xFFFFB27A),
  accentRose = Color(0xFFFF6B8A),
  warningAmber = Color(0xFFFFB020),
  dangerRed = Color(0xFFFF453A),
  isDark = false
)

private val DarkGlassTokens = GlassTokens(
  canvasBase = Color(0xFF0C0D10),
  canvasWarm = Color(0xFF121318),
  auroraTopLeft = Color(0x280A84FF),
  auroraTopRight = Color(0x24A78BFA),
  surfaceWhite = Color(0xFF16181D),
  surfaceSoft = Color(0xFF1E2128),
  glassNav = Color(0xB816181D),
  glassCard = Color(0x9E16181D),
  glassSheet = Color(0xE016181D),
  specularTop = Color(0x38FFFFFF),
  hairline = Color(0x1AFFFFFF),
  hairlineStrong = Color(0x2EFFFFFF),
  textPrimary = Color(0xFFF5F5F7),
  textSecondary = Color(0xFFA1A1AA),
  textTertiary = Color(0xFF71717A),
  ctaFill = Color(0xFFF5F5F7),
  ctaText = Color(0xFF111114),
  accentBlue = Color(0xFF3898FF),
  accentMint = Color(0xFF34E086),
  accentSky = Color(0xFF64D2FF),
  accentLavender = Color(0xFFB79EFF),
  accentPeach = Color(0xFFFFBC8B),
  accentRose = Color(0xFFFF7D98),
  warningAmber = Color(0xFFFFBE40),
  dangerRed = Color(0xFFFF594F),
  isDark = true
)

val LocalGlassTokens = staticCompositionLocalOf { LightGlassTokens }
val LocalSpacing = staticCompositionLocalOf { SpacingTokens() }

private val LightColors = lightColorScheme(
  primary = Color(0xFF0A84FF),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE6F4FF),
  onPrimaryContainer = Color(0xFF003B73),
  secondary = Color(0xFFA78BFA),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFF0E9FF),
  onSecondaryContainer = Color(0xFF38246E),
  tertiary = Color(0xFF2ED47A),
  onTertiary = Color(0xFF063B1F),
  background = Color(0xFFF4F6F9),
  onBackground = Color(0xFF111114),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF111114),
  surfaceVariant = Color(0xFFF0F3F7),
  onSurfaceVariant = Color(0xFF62626A),
  outline = Color(0x24111114),
  outlineVariant = Color(0x14111114),
  error = Color(0xFFFF453A),
  onError = Color.White
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF3898FF),
  onPrimary = Color(0xFF001E3C),
  primaryContainer = Color(0xFF0E2A47),
  onPrimaryContainer = Color(0xFFD6EBFF),
  secondary = Color(0xFFB79EFF),
  onSecondary = Color(0xFF25164D),
  secondaryContainer = Color(0xFF2B204A),
  onSecondaryContainer = Color(0xFFEDE7FF),
  tertiary = Color(0xFF34E086),
  onTertiary = Color(0xFF042914),
  background = Color(0xFF0C0D10),
  onBackground = Color(0xFFF5F5F7),
  surface = Color(0xFF16181D),
  onSurface = Color(0xFFF5F5F7),
  surfaceVariant = Color(0xFF1E2128),
  onSurfaceVariant = Color(0xFFA1A1AA),
  outline = Color(0x2EFFFFFF),
  outlineVariant = Color(0x1AFFFFFF),
  error = Color(0xFFFF594F),
  onError = Color(0xFF3B0906)
)

val CleanerTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 44.sp,
    lineHeight = 48.sp,
    letterSpacing = (-1.2).sp,
    fontFeatureSettings = "tnum"
  ),
  displaySmall = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 36.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.8).sp,
    fontFeatureSettings = "tnum"
  ),
  headlineMedium = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 28.sp,
    lineHeight = 34.sp,
    letterSpacing = (-0.4).sp
  ),
  headlineSmall = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.2).sp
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
    fontSize = 16.sp,
    lineHeight = 22.sp
  ),
  bodyLarge = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp
  ),
  bodyMedium = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp
  ),
  bodySmall = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp
  ),
  labelLarge = TextStyle(
    fontFamily = PlusJakartaFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 20.sp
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
  extraSmall = RoundedCornerShape(12.dp),
  small = RoundedCornerShape(16.dp),
  medium = RoundedCornerShape(24.dp),
  large = RoundedCornerShape(32.dp),
  extraLarge = RoundedCornerShape(36.dp)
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
