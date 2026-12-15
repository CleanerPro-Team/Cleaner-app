package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.data.remote.FirebaseAccountState
import com.nishant.cleanerpro.domain.model.GreetingStyle
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.engine.PersonalizationMessageEngine
import com.nishant.cleanerpro.ui.components.FirebaseAuthCard
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.TallyFilterChip
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

data class TimeGreetingInfo(
  val greeting: String,
  val subtitle: String,
  val icon: ImageVector,
  val gradientColors: List<Color>
)

fun currentTimeGreeting(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): TimeGreetingInfo {
  return when (hour) {
    in 5..11 -> TimeGreetingInfo(
      greeting = "Good morning",
      subtitle = "Fresh start for your storage",
      icon = Icons.Outlined.WbSunny,
      gradientColors = listOf(Color(0xFF2ED47A), Color(0xFF5AC8FA), Color(0xFF0A84FF))
    )
    in 12..16 -> TimeGreetingInfo(
      greeting = "Good afternoon",
      subtitle = "Quick checkup keeps your phone fast",
      icon = Icons.Outlined.WbSunny,
      gradientColors = listOf(Color(0xFF0A84FF), Color(0xFF5AC8FA), Color(0xFF2ED47A))
    )
    in 17..20 -> TimeGreetingInfo(
      greeting = "Good evening",
      subtitle = "Wind down with a clutter-free device",
      icon = Icons.Outlined.WbTwilight,
      gradientColors = listOf(Color(0xFFA78BFA), Color(0xFFFFB27A), Color(0xFF5AC8FA))
    )
    else -> TimeGreetingInfo(
      greeting = "Good night",
      subtitle = "Quiet, calm checkup before rest",
      icon = Icons.Outlined.Bedtime,
      gradientColors = listOf(Color(0xFF5E5CE6), Color(0xFFA78BFA), Color(0xFF3898FF))
    )
  }
}

val AvatarPalette: List<Pair<Color, Color>> = listOf(
  Color(0xFF0A84FF) to Color(0xFF5AC8FA),
  Color(0xFF2ED47A) to Color(0xFF5AC8FA),
  Color(0xFFA78BFA) to Color(0xFF0A84FF),
  Color(0xFFFFB27A) to Color(0xFFFF6B8A),
  Color(0xFF5E5CE6) to Color(0xFFA78BFA),
  Color(0xFF34C759) to Color(0xFF2ED47A)
)

@Composable
fun LocalAccountAvatar(
  name: String,
  avatarId: Int,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier
) {
  val pair = AvatarPalette[avatarId.coerceIn(0, AvatarPalette.lastIndex)]
  val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString()
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(Brush.linearGradient(listOf(pair.first, pair.second))),
    contentAlignment = Alignment.Center
  ) {
    if (initial != null) {
      Text(
        text = initial,
        style = if (size >= 52.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        color = Color.White,
        fontWeight = FontWeight.Bold
      )
    } else {
      Icon(
        imageVector = Icons.Outlined.PersonOutline,
        contentDescription = "Account",
        tint = Color.White,
        modifier = Modifier.size(size * 0.5f)
      )
    }
  }
}

/**
 * Permanent full Hero App Opening Experience (`CleanerPro Splash Onboarding Hero`):
 * Stage 0 (0-2.2s): Cyan canvas + animated Phone Mascot + "Welcome!" (non-skippable while app initializes).
 * Stage 1 (2.2-4.8s): "A Cleaner Phone" + live storage status.
 * Stage 2 (4.8s+): Rounded top-corner Hero Landing Card sliding up with spring physics,
 * bobbing phone mascot, 4 independently floating cleaning badges, bold CleanerPro title,
 * and dual 3D tactile action buttons ("START CLEANING" and "SCAN MY PHONE").
 */
@Composable
fun FullHeroOpeningExperience(
  profileName: String,
  freeStorageBytes: Long,
  totalStorageBytes: Long,
  reduceMotion: Boolean,
  greetingStyle: GreetingStyle = GreetingStyle.ADAPTIVE,
  goalFreeGb: Int = 10,
  safeJunkBytes: Long = 0L,
  variantSeed: Int = 0,
  onStartCleaning: () -> Unit,
  onScanMyPhone: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val greetingInfo = remember { currentTimeGreeting() }

  val greetingBundle = remember(
    profileName,
    greetingStyle,
    freeStorageBytes,
    totalStorageBytes,
    goalFreeGb,
    safeJunkBytes,
    variantSeed
  ) {
    PersonalizationMessageEngine.buildGreetingBundle(
      profileName = profileName,
      greetingStyle = greetingStyle,
      freeBytes = freeStorageBytes,
      totalBytes = totalStorageBytes,
      goalFreeGb = goalFreeGb,
      safeJunkBytes = safeJunkBytes,
      variantSeed = variantSeed
    )
  }

  var step by rememberSaveable {
    mutableIntStateOf(0)
  }

  // Strictly finite intro progression so the opening animation always plays smoothly while app loads
  LaunchedEffect(reduceMotion) {
    if (step == 0) {
      delay(if (reduceMotion) 550L else 2000L)
      if (step < 1) step = 1
    }
    if (step == 1) {
      delay(if (reduceMotion) 550L else 2200L)
      if (step < 2) step = 2
    }
  }

  val backdropTop = if (glass.isDark) Color(0xFF073B4C) else Color(0xFF06B6D4)
  val backdropBottom = if (glass.isDark) Color(0xFF0E7490) else Color(0xFF0891B2)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(backdropTop, backdropBottom)))
      .statusBarsPadding()
  ) {
    AnimatedContent(
      targetState = step < 2,
      transitionSpec = {
        (slideInVertically(
          animationSpec = spring(dampingRatio = 0.84f, stiffness = 320f)
        ) { it / 6 } + fadeIn(tween(if (reduceMotion) 0 else 360))) togetherWith
          (slideOutVertically(
            animationSpec = tween(if (reduceMotion) 0 else 240)
          ) { -it / 10 } + fadeOut(tween(if (reduceMotion) 0 else 220)))
      },
      label = "hero_splash_stage_transition",
      modifier = Modifier.fillMaxSize()
    ) { inIntroStory ->
      if (inIntroStory) {
        // Stage 0 & 1: Introductory Phone Mascot Story
        val entryScale = remember { Animatable(if (reduceMotion) 1f else 0.88f) }
        val entryTilt = remember { Animatable(0f) }

        LaunchedEffect(reduceMotion) {
          if (!reduceMotion) {
            launch {
              entryScale.animateTo(1.05f, spring(dampingRatio = 0.72f, stiffness = 320f))
              entryScale.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 350f))
            }
            launch {
              entryTilt.animateTo(-3.5f, tween(280, easing = FastOutSlowInEasing))
              entryTilt.animateTo(3f, tween(340, easing = FastOutSlowInEasing))
              entryTilt.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 320f))
            }
          }
        }

        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          PhoneMascotCharacter(
            width = 144.dp,
            height = 240.dp,
            cornerRadius = 34.dp,
            screenRadius = 24.dp,
            reduceMotion = reduceMotion,
            modifier = Modifier.graphicsLayer {
              scaleX = entryScale.value
              scaleY = entryScale.value
              rotationZ = entryTilt.value
            }
          )

          Spacer(modifier = Modifier.height(30.dp))

          AnimatedContent(
            targetState = step,
            transitionSpec = {
              fadeIn(tween(if (reduceMotion) 0 else 300)) togetherWith
                fadeOut(tween(if (reduceMotion) 0 else 200))
            },
            label = "intro_headline_swap"
          ) { currentStep ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = if (currentStep == 0) "Welcome!" else "A Cleaner Phone",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = if (currentStep == 0) {
                  if (profileName.isNotBlank()) greetingBundle.headlineMessage else greetingInfo.greeting
                } else {
                  greetingBundle.statusInsight
                },
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFE0F7FA),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = if (step == 0) "Loading storage engine…" else "Preparing your workspace…",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCFFAFE),
            fontWeight = FontWeight.SemiBold
          )
        }
      } else {
        // Stage 2: CleanerPro Landing Hero Card
        val landingCardColor = if (glass.isDark) Color(0xFF161618) else Color.White
        val landingHeadlineColor = if (glass.isDark) Color(0xFF22D3EE) else Color(0xFF0891B2)

        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(top = 36.dp)
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
              .background(landingCardColor)
              .navigationBarsPadding()
              .padding(horizontal = 24.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center
          ) {
            Column(
              modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxSize(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              // Top Mascot + 4 Floating Orbital Cleaning Badges inside fixed box
              HeroMascotOrbitalCluster(reduceMotion = reduceMotion)

              // Bold Tally Hero Typography
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 310.dp)
              ) {
                Text(
                  text = "CleanerPro",
                  style = MaterialTheme.typography.displayLarge,
                  fontWeight = FontWeight.Black,
                  color = landingHeadlineColor,
                  textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "Deep clean your phone.\nFast. Safe. Effortless.",
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textSecondary,
                  fontWeight = FontWeight.SemiBold,
                  textAlign = TextAlign.Center
                )
                if (profileName.isNotBlank() || safeJunkBytes > 0L) {
                  Spacer(modifier = Modifier.height(10.dp))
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(50))
                      .background(landingHeadlineColor.copy(alpha = if (glass.isDark) 0.16f else 0.10f))
                      .padding(horizontal = 12.dp, vertical = 5.dp)
                  ) {
                    Text(
                      text = greetingBundle.headlineMessage,
                      style = MaterialTheme.typography.labelMedium,
                      color = landingHeadlineColor,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }

              // Dual 3D Tactile Action Buttons
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                TactileHero3DButton(
                  label = "START CLEANING",
                  isPrimary = true,
                  isDark = glass.isDark,
                  reduceMotion = reduceMotion,
                  onClick = {
                    sensory?.tap(accent = true)
                    onStartCleaning()
                  },
                  modifier = Modifier.fillMaxWidth().testTag("start_cleaning_button")
                )
                TactileHero3DButton(
                  label = "SCAN MY PHONE",
                  isPrimary = false,
                  isDark = glass.isDark,
                  reduceMotion = reduceMotion,
                  onClick = {
                    sensory?.scanStart()
                    onScanMyPhone()
                  },
                  modifier = Modifier.fillMaxWidth().testTag("scan_my_phone_button")
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroMascotOrbitalCluster(reduceMotion: Boolean) {
  val mascotOffsetY: Float
  val b1Y: Float
  val b1Rot: Float
  val b2Y: Float
  val b2Rot: Float
  val b3Y: Float
  val b3Rot: Float
  val b4Y: Float
  val b4Rot: Float

  if (reduceMotion) {
    mascotOffsetY = 0f
    b1Y = 0f; b1Rot = 0f
    b2Y = 0f; b2Rot = 0f
    b3Y = 0f; b3Rot = 0f
    b4Y = 0f; b4Rot = 0f
  } else {
    val infinite = rememberInfiniteTransition(label = "hero_orbital")
    val mY by infinite.animateFloat(
      initialValue = -3f,
      targetValue = 3f,
      animationSpec = infiniteRepeatable(
        animation = tween(2500, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "mascot_bob"
    )
    mascotOffsetY = mY

    val anim1Y by infinite.animateFloat(
      initialValue = -5f,
      targetValue = 5f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(0)
      ),
      label = "b1y"
    )
    val anim1R by infinite.animateFloat(
      initialValue = -4f,
      targetValue = 4f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(0)
      ),
      label = "b1r"
    )
    b1Y = anim1Y; b1Rot = anim1R

    val anim2Y by infinite.animateFloat(
      initialValue = -5f,
      targetValue = 5f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(400)
      ),
      label = "b2y"
    )
    val anim2R by infinite.animateFloat(
      initialValue = 4f,
      targetValue = -4f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(400)
      ),
      label = "b2r"
    )
    b2Y = anim2Y; b2Rot = anim2R

    val anim3Y by infinite.animateFloat(
      initialValue = -5f,
      targetValue = 5f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(800)
      ),
      label = "b3y"
    )
    val anim3R by infinite.animateFloat(
      initialValue = -4f,
      targetValue = 4f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(800)
      ),
      label = "b3r"
    )
    b3Y = anim3Y; b3Rot = anim3R

    val anim4Y by infinite.animateFloat(
      initialValue = -5f,
      targetValue = 5f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(1200)
      ),
      label = "b4y"
    )
    val anim4R by infinite.animateFloat(
      initialValue = 4f,
      targetValue = -4f,
      animationSpec = infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(1200)
      ),
      label = "b4r"
    )
    b4Y = anim4Y; b4Rot = anim4R
  }

  Box(
    modifier = Modifier
      .size(width = 256.dp, height = 224.dp)
      .padding(top = 8.dp),
    contentAlignment = Alignment.Center
  ) {
    // Badge 1: Sparkles (Top Left)
    OrbitalCleaningBadge(
      icon = Icons.Rounded.AutoAwesome,
      bgColor = Color(0xFF22D3EE),
      contentDescription = "Sparkling clean",
      modifier = Modifier
        .align(Alignment.TopStart)
        .padding(start = 16.dp, top = 0.dp)
        .graphicsLayer {
          translationY = b1Y.dp.toPx()
          rotationZ = b1Rot
        }
    )

    // Badge 2: Droplets (Top Right)
    OrbitalCleaningBadge(
      icon = Icons.Outlined.WaterDrop,
      bgColor = Color(0xFF34D399),
      contentDescription = "Deep wash",
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(end = 16.dp, top = 8.dp)
        .graphicsLayer {
          translationY = b2Y.dp.toPx()
          rotationZ = b2Rot
        }
    )

    // Badge 3: Shield (Bottom Left)
    OrbitalCleaningBadge(
      icon = Icons.Outlined.Shield,
      bgColor = Color(0xFF818CF8),
      contentDescription = "Protected files",
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(start = 4.dp, bottom = 16.dp)
        .graphicsLayer {
          translationY = b3Y.dp.toPx()
          rotationZ = b3Rot
        }
    )

    // Badge 4: Zap (Bottom Right)
    OrbitalCleaningBadge(
      icon = Icons.Outlined.Bolt,
      bgColor = Color(0xFF38BDF8),
      contentDescription = "Fast scan",
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(end = 8.dp, bottom = 8.dp)
        .graphicsLayer {
          translationY = b4Y.dp.toPx()
          rotationZ = b4Rot
        }
    )

    // Central Phone Mascot
    PhoneMascotCharacter(
      width = 112.dp,
      height = 176.dp,
      cornerRadius = 24.dp,
      screenRadius = 16.dp,
      reduceMotion = reduceMotion,
      modifier = Modifier.graphicsLayer {
        translationY = mascotOffsetY.dp.toPx()
      }
    )
  }
}

@Composable
private fun OrbitalCleaningBadge(
  icon: ImageVector,
  bgColor: Color,
  contentDescription: String,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .size(44.dp)
      .shadow(6.dp, RoundedCornerShape(14.dp))
      .clip(RoundedCornerShape(14.dp))
      .background(bgColor)
      .border(1.5.dp, Color.White.copy(alpha = 0.78f), RoundedCornerShape(14.dp)),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = Color.White,
      modifier = Modifier.size(21.dp)
    )
  }
}

@Composable
private fun PhoneMascotCharacter(
  width: Dp,
  height: Dp,
  cornerRadius: Dp,
  screenRadius: Dp,
  reduceMotion: Boolean,
  modifier: Modifier = Modifier
) {
  val eyeBlinkScaleY: Float = if (reduceMotion) {
    1f
  } else {
    val blinkInf = rememberInfiniteTransition(label = "mascot_blink")
    val b by blinkInf.animateFloat(
      initialValue = 1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = keyframes {
          durationMillis = 3600
          1f at 0
          1f at 3200
          0.12f at 3320
          1f at 3460
        },
        repeatMode = RepeatMode.Restart
      ),
      label = "blink_scale"
    )
    b
  }

  val eyeW = width * 0.22f
  val eyeH = width * 0.28f
  val pupilW = eyeW * 0.56f
  val pupilH = eyeH * 0.54f

  Box(
    modifier = modifier
      .size(width = width, height = height)
      .shadow(16.dp, RoundedCornerShape(cornerRadius))
      .clip(RoundedCornerShape(cornerRadius))
      .background(Color(0xFF0F172A))
      .border(4.dp, Color(0xFF334155), RoundedCornerShape(cornerRadius)),
    contentAlignment = Alignment.Center
  ) {
    // Glowing Mascot Screen
    Box(
      modifier = Modifier
        .fillMaxWidth(0.83f)
        .fillMaxSize(0.88f)
        .clip(RoundedCornerShape(screenRadius))
        .background(Color(0xFFECFEFF)),
      contentAlignment = Alignment.Center
    ) {
      // Top speaker notch pill
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 8.dp)
          .size(width = width * 0.24f, height = 4.dp)
          .clip(CircleShape)
          .background(Color(0xFFA5F3FC))
      )

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(width * 0.10f)) {
          repeat(2) {
            Box(
              modifier = Modifier
                .size(width = eyeW, height = eyeH)
                .graphicsLayer { scaleY = eyeBlinkScaleY }
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, Color(0xFFCFFAFE), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Box(
                modifier = Modifier
                  .size(width = pupilW, height = pupilH)
                  .clip(CircleShape)
                  .background(Color(0xFF083344))
              ) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 2.dp, top = 2.dp)
                    .size(pupilW * 0.34f)
                    .clip(CircleShape)
                    .background(Color.White)
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(width * 0.08f))
        // Mascot Smile Arc + Cheeks
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(width * 0.05f)
        ) {
          Box(
            modifier = Modifier
              .size(width * 0.07f)
              .clip(CircleShape)
              .background(Color(0x66FB7185))
          )
          Canvas(modifier = Modifier.size(width = width * 0.23f, height = width * 0.11f)) {
            drawArc(
              color = Color(0xFF06B6D4),
              startAngle = 15f,
              sweepAngle = 150f,
              useCenter = false,
              style = Stroke(
                width = 3.5.dp.toPx(),
                cap = StrokeCap.Round
              )
            )
          }
          Box(
            modifier = Modifier
              .size(width * 0.07f)
              .clip(CircleShape)
              .background(Color(0x66FB7185))
          )
        }
      }
    }
  }
}

@Composable
private fun TactileHero3DButton(
  label: String,
  isPrimary: Boolean,
  isDark: Boolean,
  reduceMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val lipDepth = if (isPrimary) 4.dp else 3.dp
  val pressShift by animateFloatAsState(
    targetValue = if (isPressed && !reduceMotion) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
    label = "hero_btn_press"
  )

  val faceColor = when {
    isPrimary && isDark -> Color(0xFF06B6D4)
    isPrimary -> Color(0xFF0891B2)
    isDark -> Color(0xFF1F1F24)
    else -> Color.White
  }
  val lipColor = when {
    isPrimary && isDark -> Color(0xFF0E7490)
    isPrimary -> Color(0xFF0E7490)
    isDark -> Color(0xFF0A0A0C)
    else -> Color(0xFFE5E7EB)
  }
  val textColor = when {
    isPrimary -> Color.White
    isDark -> Color(0xFF22D3EE)
    else -> Color(0xFF0891B2)
  }
  val borderColor = if (isPrimary) Color(0xFF0E7490) else if (isDark) Color(0xFF32323A) else Color(0xFFD1D5DB)
  val shape = RoundedCornerShape(14.dp)

  Box(
    modifier = modifier
      .height(56.dp + lipDepth)
      .clip(shape)
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        onClick = onClick
      )
  ) {
    // 3D Bottom Lip
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(56.dp)
        .clip(shape)
        .background(lipColor)
    )
    // Tactile Top Button Face
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(56.dp)
        .graphicsLayer {
          translationY = pressShift * (lipDepth.toPx() * 0.72f)
        }
        .clip(shape)
        .background(faceColor)
        .border(1.5.dp, borderColor, shape),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 1.1.sp
        ),
        color = textColor,
        maxLines = 1
      )
    }
  }
}

@Composable
fun OnboardingFlow(
  settings: CleanerSettings,
  permissions: PermissionSnapshot,
  firebaseAccount: FirebaseAccountState = FirebaseAccountState(),
  reduceMotion: Boolean,
  onSaveLocalAccount: (name: String, deviceLabel: String, avatarId: Int, goalFreeGb: Int) -> Unit,
  onContinueWithGoogle: () -> Unit = {},
  onSendPhoneOtp: (phone: String, isResend: Boolean, onCodeSent: (String) -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _ -> },
  onVerifyPhoneOtp: (verificationId: String, code: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _ -> },
  onSignOutFirebase: () -> Unit = {},
  onRequestStorageAccess: () -> Unit,
  onRequestMediaAccess: () -> Unit,
  onRequestNotifications: () -> Unit,
  onRequestUsageAccess: () -> Unit,
  onFinish: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  var page by rememberSaveable { mutableIntStateOf(0) }

  var draftName by rememberSaveable { mutableStateOf(settings.profileName) }
  var draftDevice by rememberSaveable { mutableStateOf(settings.deviceLabel) }
  var draftAvatarId by rememberSaveable { mutableIntStateOf(settings.avatarId) }
  var draftGoalGb by rememberSaveable { mutableIntStateOf(settings.storageGoalFreeGb) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 20.dp, vertical = 20.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize(),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          repeat(4) { idx ->
            Box(
              modifier = Modifier
                .height(6.dp)
                .size(width = if (page == idx) 24.dp else 8.dp, height = 6.dp)
                .clip(CircleShape)
                .background(if (page == idx) glass.accentBlue else glass.hairlineStrong)
            )
          }
        }
        TextButton(
          onClick = {
            sensory?.tap()
            if (draftName.isNotBlank()) {
              onSaveLocalAccount(draftName, draftDevice, draftAvatarId, draftGoalGb)
            }
            onFinish()
          },
          modifier = Modifier.testTag("skip_onboarding_button")
        ) {
          Text("Skip")
        }
      }

      AnimatedContent(
        targetState = page,
        transitionSpec = {
          fadeIn(tween(if (reduceMotion) 0 else 280)) togetherWith
            fadeOut(tween(if (reduceMotion) 0 else 180))
        },
        label = "onboarding_pages",
        modifier = Modifier.weight(1f)
      ) { step ->
        when (step) {
          0 -> OnboardingWelcomePanel()
          1 -> OnboardingPrivacyPanel()
          2 -> OnboardingLocalAccountPanel(
            name = draftName,
            onNameChange = { if (it.length <= 28) draftName = it },
            deviceLabel = draftDevice,
            onDeviceChange = { if (it.length <= 28) draftDevice = it },
            avatarId = draftAvatarId,
            onAvatarChange = { draftAvatarId = it },
            goalGb = draftGoalGb,
            onGoalChange = { draftGoalGb = it },
            firebaseAccount = firebaseAccount,
            hapticsEnabled = settings.hapticsEnabled,
            reduceMotion = reduceMotion,
            onContinueWithGoogle = onContinueWithGoogle,
            onSendPhoneOtp = onSendPhoneOtp,
            onVerifyPhoneOtp = onVerifyPhoneOtp,
            onSignOutFirebase = onSignOutFirebase
          )
          else -> OnboardingPermissionsPanel(
            permissions = permissions,
            onRequestStorageAccess = onRequestStorageAccess,
            onRequestMediaAccess = onRequestMediaAccess,
            onRequestNotifications = onRequestNotifications,
            onRequestUsageAccess = onRequestUsageAccess
          )
        }
      }

      Column(modifier = Modifier.fillMaxWidth()) {
        if (page < 3) {
          GlassActionButton(
            text = if (page == 2) "Save & Continue" else "Continue",
            onClick = {
              if (page == 2) {
                onSaveLocalAccount(draftName, draftDevice, draftAvatarId, draftGoalGb)
              }
              page++
            },
            modifier = Modifier.fillMaxWidth().testTag("onboarding_continue_button")
          )
        } else {
          GlassActionButton(
            text = "Start Cleaning",
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_finish_button")
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
      }
    }
  }
}

@Composable
private fun OnboardingWelcomePanel() {
  val glass = LocalGlassTokens.current
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      modifier = Modifier
        .size(108.dp)
        .clip(CircleShape)
        .background(
          Brush.linearGradient(
            listOf(glass.accentMint.copy(alpha = 0.28f), glass.accentSky.copy(alpha = 0.28f), glass.accentBlue.copy(alpha = 0.22f))
          )
        ),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.AutoAwesome,
        contentDescription = null,
        tint = glass.accentBlue,
        modifier = Modifier.size(48.dp)
      )
    }
    Spacer(modifier = Modifier.height(22.dp))
    Text(
      text = "Make room for\nwhat matters.",
      style = MaterialTheme.typography.headlineMedium,
      color = glass.textPrimary,
      fontWeight = FontWeight.ExtraBold,
      textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = "Fast, safe cleanup built for real Android storage — clear hidden caches without ever risking your personal files.",
      style = MaterialTheme.typography.bodyMedium,
      color = glass.textSecondary,
      textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(20.dp))
    GlassCard(elevated = true, cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = glass.accentMint, modifier = Modifier.size(20.dp))
          Text("1-Tap Optimize safely clears app & temp caches", style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = glass.accentBlue, modifier = Modifier.size(20.dp))
          Text("Deep scan for duplicates, large files & unused APKs", style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = glass.accentMint, modifier = Modifier.size(20.dp))
          Text("Personal photos, videos & documents stay protected", style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
        }
      }
    }
  }
}

@Composable
private fun OnboardingPrivacyPanel() {
  val glass = LocalGlassTokens.current
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    GlassCard(elevated = true, cornerRadius = 24.dp) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(glass.accentMint.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = glass.accentMint,
            modifier = Modifier.size(34.dp)
          )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = "Your files stay yours.",
          style = MaterialTheme.typography.headlineSmall,
          color = glass.textPrimary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "File scanning & cleaning run on your device with real storage stats. Sign in with Gmail or verify your phone via OTP if you want cloud profile sync.",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ProofPill("On-device scan")
          ProofPill("Gmail & OTP")
          ProofPill("Real numbers")
        }
      }
    }
  }
}

@Composable
private fun OnboardingLocalAccountPanel(
  name: String,
  onNameChange: (String) -> Unit,
  deviceLabel: String,
  onDeviceChange: (String) -> Unit,
  avatarId: Int,
  onAvatarChange: (Int) -> Unit,
  goalGb: Int,
  onGoalChange: (Int) -> Unit,
  firebaseAccount: FirebaseAccountState,
  hapticsEnabled: Boolean,
  reduceMotion: Boolean,
  onContinueWithGoogle: () -> Unit,
  onSendPhoneOtp: (phone: String, isResend: Boolean, onCodeSent: (String) -> Unit, onError: (String) -> Unit) -> Unit,
  onVerifyPhoneOtp: (verificationId: String, code: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
  onSignOutFirebase: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      LocalAccountAvatar(name = name, avatarId = avatarId, size = 58.dp)
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Set Up Your Account",
          style = MaterialTheme.typography.headlineSmall,
          color = glass.textPrimary
        )
        Text(
          text = "Connect Gmail or verify Phone OTP, or continue locally.",
          style = MaterialTheme.typography.bodySmall,
          color = glass.accentMint,
          fontWeight = FontWeight.SemiBold
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    FirebaseAuthCard(
      account = firebaseAccount,
      hapticsEnabled = hapticsEnabled,
      reduceMotion = reduceMotion,
      onContinueWithGoogle = onContinueWithGoogle,
      onSendPhoneOtp = onSendPhoneOtp,
      onVerifyPhoneOtp = onVerifyPhoneOtp,
      onSignOut = onSignOutFirebase
    )

    Spacer(modifier = Modifier.height(14.dp))

    OutlinedTextField(
      value = name,
      onValueChange = onNameChange,
      label = { Text("Your Name") },
      placeholder = { Text("e.g., Nishant") },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
      value = deviceLabel,
      onValueChange = onDeviceChange,
      label = { Text("Device Label") },
      placeholder = { Text("e.g., My Phone") },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "Choose Badge Color",
      style = MaterialTheme.typography.labelLarge,
      color = glass.textPrimary
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      AvatarPalette.forEachIndexed { idx, pair ->
        val selected = idx == avatarId
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(pair.first, pair.second)))
            .then(
              if (selected) Modifier.border(3.dp, glass.textPrimary, CircleShape)
              else Modifier
            )
            .clickable {
              sensory?.chip()
              onAvatarChange(idx)
            }
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "Free Space Goal (${goalGb} GB)",
      style = MaterialTheme.typography.labelLarge,
      color = glass.textPrimary
    )
    Spacer(modifier = Modifier.height(6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(listOf(5, 10, 15, 20)) { gb ->
        TallyFilterChip(
          selected = goalGb == gb,
          onClick = { onGoalChange(gb) },
          label = "$gb GB free"
        )
      }
    }
  }
}

@Composable
private fun ProofPill(text: String) {
  val glass = LocalGlassTokens.current
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(50))
      .background(glass.surfaceSoft)
      .padding(horizontal = 12.dp, vertical = 6.dp)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = glass.textPrimary,
      fontWeight = FontWeight.SemiBold
    )
  }
}

@Composable
private fun OnboardingPermissionsPanel(
  permissions: PermissionSnapshot,
  onRequestStorageAccess: () -> Unit,
  onRequestMediaAccess: () -> Unit,
  onRequestNotifications: () -> Unit,
  onRequestUsageAccess: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val storageGranted = if (permissions.isAllFilesAccessSupported) {
    permissions.isAllFilesAccessGranted
  } else {
    permissions.isLegacyStorageGranted
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.Center
  ) {
    Text(
      text = "Storage & Safety Setup",
      style = MaterialTheme.typography.headlineMedium,
      color = glass.textPrimary
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Enable Deep Storage Access in Android Settings so Cleaner Pro scans your entire phone automatically with one tap.",
      style = MaterialTheme.typography.bodyMedium,
      color = glass.textSecondary
    )
    Spacer(modifier = Modifier.height(14.dp))

    PermissionQuickRow(
      title = "Deep Storage Access (Recommended)",
      subtitle = if (storageGranted) {
        "Granted — full internal & Downloads scanning enabled"
      } else {
        "Allows scanning Downloads, WhatsApp, APKs & hidden cache directly"
      },
      granted = storageGranted,
      icon = Icons.Outlined.FolderOpen,
      onClick = onRequestStorageAccess
    )
    Spacer(modifier = Modifier.height(10.dp))

    if (!storageGranted) {
      PermissionQuickRow(
        title = "Photos, Videos & Audio Access",
        subtitle = if (permissions.isMediaReadGranted) {
          "Media Library granted"
        } else {
          "Alternative access to Photos, Videos, Screen Recordings & Audio"
        },
        granted = permissions.isMediaReadGranted,
        icon = Icons.Outlined.FolderOpen,
        onClick = onRequestMediaAccess
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    if (permissions.isNotificationPermissionRequired) {
      PermissionQuickRow(
        title = "Cleanup & Battery Alerts",
        subtitle = "Get timely storage checkup alerts when space runs low",
        granted = permissions.isNotificationPermissionGranted,
        icon = Icons.Outlined.NotificationsActive,
        onClick = onRequestNotifications
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    PermissionQuickRow(
      title = "App Size & Screen-On Access",
      subtitle = "See exact APK/Data/Cache sizes and real daily screen-on time",
      granted = permissions.isUsageAccessGranted,
      icon = Icons.Outlined.QueryStats,
      onClick = onRequestUsageAccess
    )

    if (permissions.accessibleLocations.isNotEmpty()) {
      Spacer(modifier = Modifier.height(12.dp))
      GlassCard(
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = "Currently Accessible Storage",
          style = MaterialTheme.typography.labelLarge,
          color = glass.accentMint
        )
        Spacer(modifier = Modifier.height(4.dp))
        permissions.accessibleLocations.forEach { loc ->
          Text(
            text = "• $loc",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
      }
    }
  }
}

@Composable
private fun PermissionQuickRow(
  title: String,
  subtitle: String,
  granted: Boolean,
  icon: ImageVector,
  onClick: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    onClick = onClick,
    contentPadding = PaddingValues(14.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(if (granted) glass.accentMint.copy(alpha = 0.16f) else glass.accentBlue.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (granted) glass.accentMint else glass.accentBlue
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
      }
      if (granted) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = "Allowed",
          tint = glass.accentMint
        )
      } else {
        Text(
          text = "Allow",
          style = MaterialTheme.typography.labelLarge,
          color = glass.accentBlue
        )
      }
    }
  }
}
