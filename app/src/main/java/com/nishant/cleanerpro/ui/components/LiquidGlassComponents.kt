package com.nishant.cleanerpro.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun LiquidGlassBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit
) {
  val glass = LocalGlassTokens.current
  Box(
    modifier = modifier
      .fillMaxSize()
      .drawBehind {
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(glass.canvasTop, glass.canvasBottom)
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(glass.radialBlue, Color.Transparent),
            center = Offset(size.width * 0.15f, size.height * 0.12f),
            radius = size.maxDimension * 0.55f
          ),
          radius = size.maxDimension * 0.55f,
          center = Offset(size.width * 0.15f, size.height * 0.12f)
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(glass.radialViolet, Color.Transparent),
            center = Offset(size.width * 0.88f, size.height * 0.35f),
            radius = size.maxDimension * 0.48f
          ),
          radius = size.maxDimension * 0.48f,
          center = Offset(size.width * 0.88f, size.height * 0.35f)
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
  onClick: (() -> Unit)? = null,
  contentPadding: PaddingValues = PaddingValues(18.dp),
  content: @Composable ColumnScope.() -> Unit
) {
  val glass = LocalGlassTokens.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by animateFloatAsState(
    targetValue = if (isPressed && onClick != null) 0.985f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "glass_card_scale"
  )

  val surfaceColor by animateColorAsState(
    targetValue = when {
      selected -> MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.22f else 0.10f)
      elevated -> glass.glassSurfaceElevated
      else -> glass.glassSurface
    },
    animationSpec = tween(180),
    label = "glass_card_bg"
  )

  val borderColor by animateColorAsState(
    targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else glass.glassBorderOuter,
    animationSpec = tween(180),
    label = "glass_card_border"
  )

  val shape = RoundedCornerShape(cornerRadius)

  Surface(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .shadow(
        elevation = if (elevated) 10.dp else 4.dp,
        shape = shape,
        ambientColor = Color(0x140F172A),
        spotColor = Color(0x1A2563EB)
      )
      .clip(shape)
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            onClick = onClick
          )
        } else {
          Modifier
        }
      ),
    shape = shape,
    color = surfaceColor,
    border = BorderStroke(1.dp, borderColor)
  ) {
    Column(
      modifier = Modifier
        .border(0.5.dp, glass.glassBorderHairline, shape)
        .padding(contentPadding),
      content = content
    )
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
  isDestructive: Boolean = false
) {
  val glass = LocalGlassTokens.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled) 0.97f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "btn_scale"
  )

  val containerColor = when {
    isDestructive -> glass.dangerRose
    isPrimary -> MaterialTheme.colorScheme.primary
    else -> glass.glassSurfaceElevated
  }
  val contentColor = when {
    isDestructive -> Color.White
    isPrimary -> Color.White
    else -> MaterialTheme.colorScheme.onSurface
  }

  Button(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(48.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      },
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = containerColor,
      contentColor = contentColor,
      disabledContainerColor = containerColor.copy(alpha = 0.42f),
      disabledContentColor = contentColor.copy(alpha = 0.7f)
    ),
    border = if (!isPrimary && !isDestructive) BorderStroke(1.dp, glass.glassBorderHairline) else null,
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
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
    RiskClassification.SAFE_CANDIDATE -> glass.safeTealContainer to glass.safeTeal
    RiskClassification.REVIEW_REQUIRED -> glass.reviewAmberContainer to glass.reviewAmber
    RiskClassification.PROTECTED -> glass.protectedContainer to glass.protectedSlate
  }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(bg)
      .padding(horizontal = 10.dp, vertical = 4.dp)
  ) {
    Text(
      text = risk.label,
      style = MaterialTheme.typography.labelMedium,
      color = fg,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1
    )
  }
}

@Composable
fun AnimatedStorageRing(
  totalBytes: Long,
  usedBytes: Long,
  reclaimableBytes: Long,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val usedFraction = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
  val reclaimFraction = if (totalBytes > 0L) (reclaimableBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, usedFraction) else 0f

  val animatedUsedSweep by animateFloatAsState(
    targetValue = usedFraction * 270f,
    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
    label = "ring_used"
  )
  val animatedReclaimSweep by animateFloatAsState(
    targetValue = reclaimFraction * 270f,
    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
    label = "ring_reclaim"
  )

  val trackColor = glass.glassBorderHairline.copy(alpha = 0.14f)
  val primaryAccent = glass.accentBlue
  val secondaryAccent = glass.accentIndigo
  val safeAccent = glass.safeTeal
  val freeBytes = (totalBytes - usedBytes).coerceAtLeast(0L)
  val usedPct = (usedFraction * 100f).toInt()

  Box(
    modifier = modifier.size(188.dp),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
      val strokeWidth = 16.dp.toPx()
      val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
      val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

      // Track
      drawArc(
        color = trackColor,
        startAngle = 135f,
        sweepAngle = 270f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
      )

      // Used sweep
      if (animatedUsedSweep > 0f) {
        drawArc(
          brush = Brush.sweepGradient(
            colors = listOf(primaryAccent, secondaryAccent, primaryAccent)
          ),
          startAngle = 135f,
          sweepAngle = animatedUsedSweep,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
      }

      // Safe reclaimable overlay segment at the tail of used arc
      if (animatedReclaimSweep > 1f) {
        drawArc(
          color = safeAccent,
          startAngle = 135f + (animatedUsedSweep - animatedReclaimSweep).coerceAtLeast(0f),
          sweepAngle = animatedReclaimSweep,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
      }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = "$usedPct%",
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = "${FormatUtils.formatBytes(freeBytes)} free",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
fun FluidScanPulse(
  phase: String,
  location: String,
  scannedCount: Int,
  indexedBytes: Long,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val infiniteTransition = rememberInfiniteTransition(label = "scan_pulse")
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 0.85f,
    targetValue = 1.25f,
    animationSpec = infiniteRepeatable(
      animation = tween(1200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulse_scale"
  )

  GlassCard(
    modifier = modifier.fillMaxWidth(),
    elevated = true
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Box(
        modifier = Modifier.size(52.dp),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
              scaleX = pulseScale
              scaleY = pulseScale
            }
            .clip(CircleShape)
            .background(glass.accentBlue.copy(alpha = 0.16f))
        )
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(glass.accentBlue)
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = phase,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "$scannedCount items • ${FormatUtils.formatBytes(indexedBytes)}",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.accentBlue,
          fontWeight = FontWeight.Medium
        )
        if (location.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = location,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      GlassActionButton(
        text = "Stop",
        onClick = onCancel,
        isPrimary = false
      )
    }
  }
}

@Composable
fun SkeletonGlassRow(modifier: Modifier = Modifier) {
  val glass = LocalGlassTokens.current
  val infinite = rememberInfiniteTransition(label = "skeleton")
  val alpha by infinite.animateFloat(
    initialValue = 0.35f,
    targetValue = 0.75f,
    animationSpec = infiniteRepeatable(
      animation = tween(850),
      repeatMode = RepeatMode.Reverse
    ),
    label = "skeleton_alpha"
  )

  GlassCard(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(glass.glassBorderHairline.copy(alpha = alpha))
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .fillMaxWidth(0.6f)
            .height(14.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(glass.glassBorderHairline.copy(alpha = alpha))
        )
        Box(
          modifier = Modifier
            .fillMaxWidth(0.38f)
            .height(11.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(glass.glassBorderHairline.copy(alpha = alpha * 0.7f))
        )
      }
    }
  }
}
