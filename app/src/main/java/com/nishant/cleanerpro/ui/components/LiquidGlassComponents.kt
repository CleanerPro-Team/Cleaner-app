package com.nishant.cleanerpro.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.ScanProgress
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun LiquidGlassBackground(
  reduceMotion: Boolean = false,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit
) {
  val glass = LocalGlassTokens.current
  val driftFraction = if (reduceMotion) {
    0f
  } else {
    val infinite = rememberInfiniteTransition(label = "aurora_drift")
    val v by infinite.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(12000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "aurora_val"
    )
    v
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .drawBehind {
        drawRect(color = glass.canvasBase)
        val driftPx = 14.dp.toPx() * driftFraction
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(glass.auroraTopLeft, Color.Transparent),
            center = Offset(size.width * 0.16f + driftPx, size.height * 0.04f - driftPx),
            radius = size.maxDimension * 0.62f
          ),
          radius = size.maxDimension * 0.62f,
          center = Offset(size.width * 0.16f + driftPx, size.height * 0.04f - driftPx)
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(glass.auroraTopRight, Color.Transparent),
            center = Offset(size.width * 0.88f - driftPx, size.height * 0.14f + driftPx),
            radius = size.maxDimension * 0.52f
          ),
          radius = size.maxDimension * 0.52f,
          center = Offset(size.width * 0.88f - driftPx, size.height * 0.14f + driftPx)
        )
      },
    content = content
  )
}

@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 24.dp,
  elevated: Boolean = false,
  selected: Boolean = false,
  hapticsEnabled: Boolean = true,
  reduceMotion: Boolean = false,
  onClick: (() -> Unit)? = null,
  contentPadding: PaddingValues = PaddingValues(20.dp),
  content: @Composable ColumnScope.() -> Unit
) {
  val glass = LocalGlassTokens.current
  val haptics = LocalHapticFeedback.current
  val sensory = LocalSensoryFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by animateFloatAsState(
    targetValue = if (isPressed && onClick != null && !reduceMotion) 0.97f else 1f,
    animationSpec = spring(dampingRatio = 0.76f, stiffness = 400f),
    label = "glass_card_scale"
  )

  val pressOffsetY by animateFloatAsState(
    targetValue = if (isPressed && onClick != null && !reduceMotion) 2f else 0f,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
    label = "glass_card_offset"
  )

  val surfaceColor by animateColorAsState(
    targetValue = when {
      selected -> glass.accentBlue.copy(alpha = if (glass.isDark) 0.22f else 0.10f)
      elevated -> glass.surfaceWhite
      else -> glass.glassCard
    },
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f),
    label = "glass_card_bg"
  )

  val borderColor by animateColorAsState(
    targetValue = when {
      selected -> glass.accentBlue
      elevated -> glass.hairlineStrong
      else -> glass.hairline
    },
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f),
    label = "glass_card_border"
  )

  val borderWidth = when {
    selected -> 2.dp
    elevated -> glass.borderWidth
    else -> 1.25.dp
  }

  val shape = RoundedCornerShape(cornerRadius)

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationY = pressOffsetY.dp.toPx()
      }
      .then(
        if (elevated) {
          Modifier.drawBehind {
            val lipOffset = 3.dp.toPx()
            val radiusPx = cornerRadius.toPx()
            drawRoundRect(
              color = glass.brutalLip,
              topLeft = Offset(0f, lipOffset),
              size = Size(size.width, size.height),
              cornerRadius = CornerRadius(radiusPx, radiusPx)
            )
          }
        } else {
          Modifier
        }
      )
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .shadow(
          elevation = if (elevated) 10.dp else 3.dp,
          shape = shape,
          ambientColor = Color(0x14000000),
          spotColor = Color(0x18000000)
        )
        .clip(shape)
        .then(
          if (onClick != null) {
            Modifier.clickable(
              interactionSource = interactionSource,
              indication = androidx.compose.material3.ripple(),
              onClick = {
                if (sensory != null) {
                  sensory.tap(accent = elevated)
                } else if (hapticsEnabled) {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
              }
            )
          } else {
            Modifier
          }
        ),
      shape = shape,
      color = surfaceColor,
      border = BorderStroke(borderWidth, borderColor)
    ) {
      Column(
        modifier = Modifier
          .drawBehind {
            drawLine(
              brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, glass.specularTop, Color.Transparent)
              ),
              start = Offset(24.dp.toPx(), 1.dp.toPx()),
              end = Offset((size.width - 24.dp.toPx()).coerceAtLeast(24.dp.toPx()), 1.dp.toPx()),
              strokeWidth = 1.dp.toPx()
            )
          }
          .padding(contentPadding),
        content = content
      )
    }
  }
}

@Composable
fun GlassActionButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  isPrimary: Boolean = true,
  isDestructive: Boolean = false,
  compact: Boolean = false,
  hapticsEnabled: Boolean = true,
  reduceMotion: Boolean = false
) {
  val glass = LocalGlassTokens.current
  val haptics = LocalHapticFeedback.current
  val sensory = LocalSensoryFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled && !reduceMotion) 0.95f else 1f,
    animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f),
    label = "btn_scale"
  )
  val pressShift by animateFloatAsState(
    targetValue = if (isPressed && enabled && !reduceMotion) 1.5f else 0f,
    animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f),
    label = "btn_shift"
  )

  val containerColor = when {
    isDestructive -> glass.dangerRed
    isPrimary -> glass.ctaFill
    else -> glass.surfaceWhite
  }
  val contentColor = when {
    isDestructive -> Color.White
    isPrimary -> glass.ctaText
    else -> glass.textPrimary
  }
  val borderStroke = when {
    isDestructive -> BorderStroke(1.5.dp, Color(0x33FFFFFF))
    isPrimary -> BorderStroke(1.5.dp, if (glass.isDark) Color(0x33FFFFFF) else Color(0xFF0C0C0F))
    else -> BorderStroke(glass.borderWidth, glass.hairlineStrong)
  }

  val targetHeight = if (compact) 48.dp else 52.dp
  val cornerRadius = glass.controlRadius
  val horizontalPad = if (compact) 14.dp else 18.dp

  Button(
    onClick = {
      if (sensory != null) {
        if (isDestructive) sensory.warning() else sensory.tap(accent = isPrimary)
      } else if (hapticsEnabled) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
      onClick()
    },
    enabled = enabled,
    interactionSource = interactionSource,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(targetHeight)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationY = pressShift.dp.toPx()
      },
    shape = RoundedCornerShape(cornerRadius),
    colors = ButtonDefaults.buttonColors(
      containerColor = containerColor,
      contentColor = contentColor,
      disabledContainerColor = containerColor.copy(alpha = 0.38f),
      disabledContentColor = contentColor.copy(alpha = 0.65f)
    ),
    border = borderStroke,
    contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 0.dp)
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(if (compact) 16.dp else 18.dp)
      )
      Spacer(modifier = Modifier.width(if (compact) 6.dp else 8.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
fun TallyFilterChip(
  selected: Boolean,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  accentColor: Color = LocalGlassTokens.current.accentBlue,
  reduceMotion: Boolean = false
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by animateFloatAsState(
    targetValue = if (isPressed && !reduceMotion) 0.94f else 1f,
    animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f),
    label = "chip_scale"
  )
  val bg by animateColorAsState(
    targetValue = if (selected) {
      accentColor.copy(alpha = if (glass.isDark) 0.24f else 0.13f)
    } else {
      glass.surfaceWhite
    },
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f),
    label = "chip_bg"
  )
  val borderColor by animateColorAsState(
    targetValue = if (selected) accentColor else glass.hairlineStrong,
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f),
    label = "chip_border"
  )
  val fgColor by animateColorAsState(
    targetValue = if (selected) accentColor else glass.textPrimary,
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f),
    label = "chip_fg"
  )

  val shape = RoundedCornerShape(glass.controlRadius)

  Surface(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .defaultMinSize(minHeight = 40.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(shape)
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        role = Role.Checkbox,
        onClick = {
          sensory?.chip()
          onClick()
        }
      )
      .semantics {
        this.selected = selected
      },
    shape = shape,
    color = bg,
    border = BorderStroke(if (selected) 1.75.dp else 1.25.dp, borderColor)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint = fgColor,
          modifier = Modifier.size(16.dp)
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = fgColor,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun TallySpringIconButton(
  onClick: () -> Unit,
  contentDescription: String?,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  tint: Color = LocalGlassTokens.current.textPrimary,
  enabled: Boolean = true,
  reduceMotion: Boolean = false
) {
  val sensory = LocalSensoryFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled && !reduceMotion) 0.86f else 1f,
    animationSpec = spring(dampingRatio = 0.70f, stiffness = 450f),
    label = "icon_btn_scale"
  )

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .size(48.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(RoundedCornerShape(14.dp))
      .clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(bounded = true),
        role = Role.Button,
        onClick = {
          sensory?.tap()
          onClick()
        }
      ),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (enabled) tint else tint.copy(alpha = 0.4f),
      modifier = Modifier.size(22.dp)
    )
  }
}

@Composable
fun RiskBadge(
  risk: RiskClassification,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val (bg, fg) = when (risk) {
    RiskClassification.SAFE_CANDIDATE -> glass.accentMint.copy(alpha = 0.16f) to glass.accentMint
    RiskClassification.REVIEW_REQUIRED -> glass.warningAmber.copy(alpha = 0.18f) to glass.warningAmber
    RiskClassification.PROTECTED -> glass.accentBlue.copy(alpha = 0.14f) to glass.accentBlue
  }
  val shape = RoundedCornerShape(10.dp)
  Box(
    modifier = modifier
      .clip(shape)
      .background(bg)
      .border(1.dp, fg.copy(alpha = 0.36f), shape)
      .padding(horizontal = 9.dp, vertical = 4.dp)
  ) {
    Text(
      text = risk.label,
      style = MaterialTheme.typography.labelMedium,
      color = fg,
      fontWeight = FontWeight.Bold,
      maxLines = 1
    )
  }
}

@Composable
fun AnimatedStorageRing(
  totalBytes: Long,
  usedBytes: Long,
  freeBytes: Long,
  reduceMotion: Boolean = false,
  isOptimizing: Boolean = false,
  optimizeProgress: Float = 0f,
  optimizeStage: String = "",
  onOptimizeClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val usedFraction = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

  val animatedSweep by animateFloatAsState(
    targetValue = if (isOptimizing) (optimizeProgress.coerceIn(0.05f, 1f) * 360f) else (usedFraction * 360f),
    animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.84f, stiffness = 220f),
    label = "luma_ring_sweep"
  )

  val infinite = rememberInfiniteTransition(label = "optimize_ring_spin")
  val spinAngle by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "optimize_spin_angle"
  )

  val trackColor = glass.hairline
  val blue = glass.accentBlue
  val mint = glass.accentMint
  val sky = glass.accentSky
  val coral = glass.accentCoral

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
  ) {
    Box(
      modifier = Modifier.size(192.dp),
      contentAlignment = Alignment.Center
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        val strokeWidth = 15.dp.toPx()
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

        drawArc(
          color = trackColor,
          startAngle = 0f,
          sweepAngle = 360f,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        if (isOptimizing) {
          drawArc(
            brush = Brush.sweepGradient(listOf(mint, sky, blue, mint)),
            startAngle = -90f + (if (reduceMotion) 0f else spinAngle),
            sweepAngle = animatedSweep.coerceAtLeast(45f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
          )
        } else if (animatedSweep > 0f) {
          drawArc(
            brush = Brush.sweepGradient(
              colors = if (usedFraction >= 0.80f) {
                listOf(coral, glass.warningAmber, blue, coral)
              } else {
                listOf(blue, sky, mint, blue)
              }
            ),
            startAngle = -90f,
            sweepAngle = animatedSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
          )
        }
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 20.dp)
      ) {
        if (isOptimizing) {
          Text(
            text = "${(optimizeProgress * 100).toInt()}%",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.accentMint,
            fontWeight = FontWeight.ExtraBold
          )
          Text(
            text = optimizeStage.ifBlank { "Optimizing…" },
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            maxLines = 1
          )
        } else {
          Text(
            text = FormatUtils.formatStorageBytes(freeBytes),
            style = MaterialTheme.typography.headlineMedium,
            color = glass.textPrimary,
            fontWeight = FontWeight.ExtraBold
          )
          Text(
            text = "free space",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
      }
    }

    if (onOptimizeClick != null) {
      Spacer(modifier = Modifier.height(6.dp))
      GlassActionButton(
        text = if (isOptimizing) "Optimizing…" else "Optimize",
        icon = Icons.Rounded.AutoAwesome,
        compact = true,
        enabled = !isOptimizing,
        reduceMotion = reduceMotion,
        onClick = onOptimizeClick,
        modifier = Modifier.testTag("ring_optimize_button")
      )
    }
  }
}

@Composable
fun SmartScanOrbModal(
  progress: ScanProgress,
  reduceMotion: Boolean = false,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val outerRotation: Float
  val innerRotation: Float

  if (reduceMotion) {
    outerRotation = 0f
    innerRotation = 0f
  } else {
    val infinite = rememberInfiniteTransition(label = "scan_orb")
    val r1 by infinite.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)),
      label = "orb_r1"
    )
    val r2 by infinite.animateFloat(
      initialValue = 360f,
      targetValue = 0f,
      animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
      label = "orb_r2"
    )
    outerRotation = r1
    innerRotation = r2
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(glass.canvasBase.copy(alpha = 0.92f)),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(
        modifier = Modifier.size(220.dp),
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val stroke = 10.dp.toPx()
          drawArc(
            brush = Brush.sweepGradient(
              listOf(glass.accentMint, glass.accentSky, Color.Transparent, glass.accentMint)
            ),
            startAngle = outerRotation,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = Offset(stroke, stroke),
            size = Size(size.width - stroke * 2, size.height - stroke * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
          )
          val inset = 28.dp.toPx()
          drawArc(
            brush = Brush.sweepGradient(
              listOf(glass.accentLavender, glass.accentBlue, Color.Transparent, glass.accentLavender)
            ),
            startAngle = innerRotation,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "${progress.progressPercent.coerceIn(0, 100)}%",
            style = MaterialTheme.typography.displaySmall,
            color = glass.textPrimary
          )
          Text(
            text = "${progress.scannedCount} files",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
      }

      Spacer(modifier = Modifier.height(28.dp))
      Text(
        text = progress.phase,
        style = MaterialTheme.typography.headlineSmall,
        color = glass.textPrimary
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = if (progress.clutterBytesFound > 0L) {
          "${FormatUtils.formatBytes(progress.clutterBytesFound)} found to review"
        } else {
          progress.currentLocation.ifBlank { "Scanning accessible folders" }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = glass.accentBlue,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      Spacer(modifier = Modifier.height(36.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          imageVector = Icons.Outlined.Lock,
          contentDescription = null,
          tint = glass.textTertiary,
          modifier = Modifier.size(15.dp)
        )
        Text(
          text = "Scanned on your device. Nothing is uploaded.",
          style = MaterialTheme.typography.bodySmall,
          color = glass.textTertiary
        )
      }
      Spacer(modifier = Modifier.height(16.dp))
      GlassActionButton(
        text = "Stop Scan",
        isPrimary = false,
        onClick = onCancel,
        modifier = Modifier.fillMaxWidth()
      )
    }
  }
}

@Composable
fun FileThumbnailTile(
  item: IndexedFileItem,
  size: Dp = 48.dp,
  onClick: (() -> Unit)? = null
) {
  val glass = LocalGlassTokens.current
  val context = LocalContext.current
  val sensory = LocalSensoryFeedback.current
  val kind = remember(item.uniqueKey) {
    com.nishant.cleanerpro.engine.FileThumbnailResolver.detectKind(item)
  }

  val imageModel = remember(item.uniqueKey, kind) {
    if (kind == com.nishant.cleanerpro.engine.ThumbnailKind.IMAGE) {
      val f = File(item.fullPathOrUri)
      if (f.exists() && f.canRead()) f else item.contentUri
    } else {
      null
    }
  }

  val specialThumb by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(
    initialValue = null,
    key1 = item.uniqueKey,
    key2 = kind
  ) {
    value = if (
      kind == com.nishant.cleanerpro.engine.ThumbnailKind.VIDEO ||
      kind == com.nishant.cleanerpro.engine.ThumbnailKind.APK ||
      kind == com.nishant.cleanerpro.engine.ThumbnailKind.PDF
    ) {
      com.nishant.cleanerpro.engine.FileThumbnailResolver.loadSpecialThumbnail(context, item, 256)
    } else {
      null
    }
  }

  val imageFailed = remember(item.uniqueKey) { androidx.compose.runtime.mutableStateOf(false) }

  val shape = RoundedCornerShape(14.dp)
  val (bgTint, iconTint, iconVector) = categoryTileAppearance(item.category, glass)
  val extBadge = remember(item.uniqueKey) {
    when {
      item.isDirectory -> "DIR"
      item.sizeBytes == 0L -> "0 B"
      item.extension.isNotBlank() -> item.extension.uppercase().take(4)
      else -> null
    }
  }

  Box(
    modifier = Modifier
      .size(size)
      .clip(shape)
      .background(bgTint)
      .border(1.dp, glass.hairlineStrong, shape)
      .then(
        if (onClick != null) {
          Modifier.clickable {
            sensory?.tap()
            onClick()
          }
        } else {
          Modifier
        }
      ),
    contentAlignment = Alignment.Center
  ) {
    when {
      imageModel != null && !imageFailed.value -> {
        AsyncImage(
          model = ImageRequest.Builder(context)
            .data(imageModel)
            .size(256)
            .crossfade(true)
            .build(),
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          onError = { imageFailed.value = true },
          modifier = Modifier.fillMaxSize()
        )
      }
      specialThumb != null && !specialThumb!!.isRecycled -> {
        val thumbImageBitmap = remember(specialThumb) { specialThumb!!.asImageBitmap() }
        androidx.compose.foundation.Image(
          bitmap = thumbImageBitmap,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        if (kind == com.nishant.cleanerpro.engine.ThumbnailKind.VIDEO) {
          Box(
            modifier = Modifier
              .size(20.dp)
              .clip(CircleShape)
              .background(Color(0xAA111114)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Outlined.VideoFile,
              contentDescription = "Video",
              tint = Color.White,
              modifier = Modifier.size(12.dp)
            )
          }
        }
      }
      else -> {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = iconVector,
            contentDescription = item.category.label,
            tint = iconTint,
            modifier = Modifier.size(size * 0.44f)
          )
          if (extBadge != null && size >= 44.dp) {
            Text(
              text = extBadge,
              style = MaterialTheme.typography.labelSmall,
              color = iconTint,
              fontWeight = FontWeight.Bold,
              maxLines = 1
            )
          }
        }
      }
    }
  }
}

fun categoryTileAppearance(
  category: FileCategory,
  glass: com.nishant.cleanerpro.ui.theme.GlassTokens
): Triple<Color, Color, ImageVector> = when (category) {
  FileCategory.TEMP_CACHE -> Triple(glass.accentMint.copy(alpha = 0.16f), glass.accentMint, Icons.Outlined.CleaningServices)
  FileCategory.BLANK_CORRUPTED -> Triple(glass.accentRose.copy(alpha = 0.16f), glass.accentRose, Icons.Outlined.BrokenImage)
  FileCategory.EMPTY_DIRS -> Triple(glass.accentMint.copy(alpha = 0.14f), glass.accentMint, Icons.Outlined.Folder)
  FileCategory.SCREENSHOTS -> Triple(glass.accentSky.copy(alpha = 0.18f), glass.accentBlue, Icons.Outlined.Screenshot)
  FileCategory.SCREEN_RECORDINGS -> Triple(glass.accentPeach.copy(alpha = 0.20f), glass.accentPeach, Icons.Outlined.VideoFile)
  FileCategory.WHATSAPP_MEDIA -> Triple(glass.accentMint.copy(alpha = 0.18f), glass.accentMint, Icons.Outlined.Image)
  FileCategory.OLD_DOWNLOADS -> Triple(glass.accentPeach.copy(alpha = 0.22f), glass.warningAmber, Icons.Outlined.Folder)
  FileCategory.APK_INSTALLERS -> Triple(glass.warningAmber.copy(alpha = 0.18f), glass.warningAmber, Icons.Outlined.Android)
  FileCategory.IMAGES -> Triple(glass.accentLavender.copy(alpha = 0.18f), glass.accentLavender, Icons.Outlined.Image)
  FileCategory.VIDEOS -> Triple(glass.accentPeach.copy(alpha = 0.20f), glass.accentPeach, Icons.Outlined.VideoFile)
  FileCategory.AUDIO -> Triple(glass.accentSky.copy(alpha = 0.18f), glass.accentSky, Icons.Outlined.MusicNote)
  FileCategory.DOCUMENTS -> Triple(glass.accentBlue.copy(alpha = 0.14f), glass.accentBlue, Icons.Outlined.Description)
  FileCategory.ARCHIVES -> Triple(glass.accentLavender.copy(alpha = 0.16f), glass.accentLavender, Icons.Outlined.Archive)
  FileCategory.OTHER -> Triple(glass.surfaceSoft, glass.textSecondary, Icons.Rounded.AutoAwesome)
}

@Composable
fun SkeletonGlassRow(modifier: Modifier = Modifier) {
  val glass = LocalGlassTokens.current
  val infinite = rememberInfiniteTransition(label = "skeleton")
  val alpha by infinite.animateFloat(
    initialValue = 0.35f,
    targetValue = 0.72f,
    animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
    label = "skeleton_alpha"
  )

  GlassCard(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(46.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(glass.hairline.copy(alpha = alpha))
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .fillMaxWidth(0.6f)
            .height(14.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(glass.hairline.copy(alpha = alpha))
        )
        Box(
          modifier = Modifier
            .fillMaxWidth(0.38f)
            .height(11.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(glass.hairline.copy(alpha = alpha * 0.75f))
        )
      }
    }
  }
}

fun openItemInSystemViewer(context: Context, item: IndexedFileItem): Boolean {
  return runCatching {
    val uri: Uri = if (!item.contentUri.isNullOrBlank()) {
      Uri.parse(item.contentUri)
    } else {
      val file = File(item.fullPathOrUri)
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, item.mimeType ?: "*/*")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Preview ${item.name}"))
    true
  }.getOrDefault(false)
}

@Composable
fun TallyRollingBytesText(
  bytes: Long,
  formatter: (Long) -> String = FormatUtils::formatBytes,
  style: TextStyle = MaterialTheme.typography.titleMedium,
  color: Color = LocalGlassTokens.current.textPrimary,
  fontWeight: FontWeight = FontWeight.Bold,
  textAlign: TextAlign? = null,
  reduceMotion: Boolean = false,
  modifier: Modifier = Modifier
) {
  val animatedBytes by animateFloatAsState(
    targetValue = bytes.coerceAtLeast(0L).toFloat(),
    animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.86f, stiffness = 320f),
    label = "tally_rolling_bytes"
  )
  val shown = if (reduceMotion) bytes else animatedBytes.toLong().coerceAtLeast(0L)
  Text(
    text = formatter(shown),
    style = style,
    color = color,
    fontWeight = fontWeight,
    textAlign = textAlign,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier
  )
}

@Composable
fun TallyRollingIntText(
  value: Int,
  prefix: String = "",
  suffix: String = "",
  style: TextStyle = MaterialTheme.typography.titleMedium,
  color: Color = LocalGlassTokens.current.textPrimary,
  fontWeight: FontWeight = FontWeight.Bold,
  reduceMotion: Boolean = false,
  modifier: Modifier = Modifier
) {
  val animatedVal by animateFloatAsState(
    targetValue = value.toFloat(),
    animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.86f, stiffness = 320f),
    label = "tally_rolling_int"
  )
  val shown = if (reduceMotion) value else animatedVal.toInt()
  Text(
    text = "$prefix$shown$suffix",
    style = style,
    color = color,
    fontWeight = fontWeight,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier
  )
}

@Composable
fun TallyCapsuleGauge(
  fraction: Float,
  fillColor: Color,
  secondaryColor: Color? = null,
  trackColor: Color = LocalGlassTokens.current.surfaceSoft,
  height: Dp = 12.dp,
  reduceMotion: Boolean = false,
  modifier: Modifier = Modifier
) {
  val clamped = fraction.coerceIn(0f, 1f)
  val animatedFraction by animateFloatAsState(
    targetValue = clamped,
    animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.82f, stiffness = 320f),
    label = "tally_capsule_fill"
  )
  val shape = CircleShape
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .clip(shape)
      .background(trackColor)
  ) {
    if (animatedFraction > 0.005f) {
      val brush = Brush.horizontalGradient(
        listOf(fillColor, secondaryColor ?: fillColor)
      )
      Box(
        modifier = Modifier
          .fillMaxWidth(animatedFraction.coerceIn(0.02f, 1f))
          .height(height)
          .clip(shape)
          .background(brush)
      )
    }
  }
}

@Composable
fun StaggeredTallyReveal(
  index: Int,
  reduceMotion: Boolean = false,
  content: @Composable () -> Unit
) {
  var visible by remember { mutableStateOf(reduceMotion) }
  LaunchedEffect(index, reduceMotion) {
    if (reduceMotion) {
      visible = true
    } else {
      delay((index.coerceIn(0, 10) * 40L))
      visible = true
    }
  }
  val progress by animateFloatAsState(
    targetValue = if (visible) 1f else 0f,
    animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.82f, stiffness = 350f),
    label = "tally_stagger_$index"
  )
  Box(
    modifier = Modifier.graphicsLayer {
      alpha = progress
      translationY = if (reduceMotion) 0f else (1f - progress) * 28f
    }
  ) {
    content()
  }
}
