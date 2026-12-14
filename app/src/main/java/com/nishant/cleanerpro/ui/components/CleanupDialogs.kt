package com.nishant.cleanerpro.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nishant.cleanerpro.domain.model.CleanupExecutionResult
import com.nishant.cleanerpro.domain.model.ExifMetadataInfo
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.SoundTheme
import com.nishant.cleanerpro.engine.FileThumbnailResolver
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.engine.HapticFeedbackEngine
import com.nishant.cleanerpro.engine.SoundFeedbackEngine
import com.nishant.cleanerpro.engine.StorageIntelligenceEngine
import com.nishant.cleanerpro.engine.ThumbnailKind
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanupReviewBottomSheet(
  items: List<IndexedFileItem>,
  onDismiss: () -> Unit,
  onConfirm: (allowProtectedOverride: Boolean) -> Unit
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val nonSafeCount = remember(items) {
    items.count { it.riskClassification != RiskClassification.SAFE_CANDIDATE }
  }
  var allowProtectedOverride by remember { mutableStateOf(false) }
  val eligibleCount = remember(items, allowProtectedOverride) {
    items.count { allowProtectedOverride || it.riskClassification == RiskClassification.SAFE_CANDIDATE }
  }
  val totalBytes = remember(items, allowProtectedOverride) {
    items.filter { allowProtectedOverride || it.riskClassification == RiskClassification.SAFE_CANDIDATE }
      .sumOf { it.sizeBytes }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = glass.surfaceWhite,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
      Text(
        text = "Review Files • Clean ${FormatUtils.formatBytes(totalBytes)}?",
        style = MaterialTheme.typography.headlineSmall,
        color = glass.textPrimary
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "$eligibleCount verified item(s) ready to clean. Every file is re-checked on storage right before deletion.",
        style = MaterialTheme.typography.bodyMedium,
        color = glass.textSecondary
      )

      if (nonSafeCount > 0) {
        Spacer(modifier = Modifier.height(12.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(
              imageVector = Icons.Outlined.WarningAmber,
              contentDescription = null,
              tint = glass.warningAmber
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "$nonSafeCount protected or unverified file(s)",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
              Text(
                text = "Personal photos, documents, APKs, archives, and unknown files are skipped unless you turn this override on.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
            Switch(
              checked = allowProtectedOverride,
              onCheckedChange = { checked ->
                sensory?.toggle(checked)
                allowProtectedOverride = checked
              }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 300.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(items.take(80), key = { it.uniqueKey }) { item ->
          val typeLabel = if (item.isDirectory) {
            "Empty Folder"
          } else if (item.extension.isNotBlank()) {
            "${item.category.label} (.${item.extension.uppercase()})"
          } else {
            item.category.label
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            FileThumbnailTile(item = item, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = item.fullPathOrUri,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "$typeLabel • ${if (item.isDirectory) "Empty folder" else FormatUtils.formatBytes(item.sizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
              Text(
                text = item.riskReason,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
            RiskBadge(risk = item.riskClassification)
          }
          Spacer(modifier = Modifier.height(6.dp))
          HorizontalDivider(color = glass.hairline)
        }
        if (items.size > 80) {
          item {
            Text(
              text = "+ ${items.size - 80} more selected files",
              style = MaterialTheme.typography.bodySmall,
              color = glass.textSecondary,
              modifier = Modifier.padding(vertical = 4.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassActionButton(
          text = "Review Again",
          isPrimary = false,
          onClick = onDismiss,
          modifier = Modifier.weight(1f)
        )
        GlassActionButton(
          text = "Clean Now",
          isDestructive = true,
          enabled = eligibleCount > 0,
          onClick = { onConfirm(allowProtectedOverride) },
          modifier = Modifier.weight(1f).testTag("confirm_delete_button")
        )
      }
      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}

/**
 * Deliberately paced, Google Pay / PhonePe / Paytm inspired verification confirmation:
 * 1) Outward glowing sonar ripples + calm spring scale-in of emerald shield circle
 * 2) Smooth vector stroke-drawn checkmark tick (~820ms) + radiating particle confetti
 * 3) Satisfying payment-style harmonic verification chime + haptic pulse
 * 4) Rolling reclaimed storage byte counter & verified badge reveal
 */
@Composable
fun CleanupVerificationDialog(
  result: CleanupExecutionResult,
  hapticsEnabled: Boolean = true,
  soundEffectsEnabled: Boolean = true,
  soundTheme: SoundTheme = SoundTheme.CRISP_GLASS,
  reduceMotion: Boolean = false,
  onDismiss: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val sensory = LocalSensoryFeedback.current

  val badgeScale = remember { Animatable(if (reduceMotion) 1f else 0.25f) }
  val rippleProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val checkDrawProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val particleBurst = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val byteCountProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
  var showDetails by remember { mutableStateOf(reduceMotion) }

  LaunchedEffect(result) {
    if (reduceMotion) {
      if (result.deletedCount > 0) {
        if (sensory != null) sensory.cleanupSuccess()
        else SoundFeedbackEngine.playPaymentStyleSuccessChime(context, soundEffectsEnabled, soundTheme)
      }
      showDetails = true
      return@LaunchedEffect
    }

    // Play the crisp payment verification sound & haptic just as the circle lands & tick starts
    launch {
      delay(220L)
      if (result.deletedCount > 0) {
        if (sensory != null) {
          sensory.cleanupSuccess()
        } else {
          SoundFeedbackEngine.playPaymentStyleSuccessChime(context, soundEffectsEnabled, soundTheme)
          if (hapticsEnabled) {
            HapticFeedbackEngine.pulseSuccessDouble(context, true)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          }
        }
      } else if (hapticsEnabled) {
        sensory?.tap(accent = false) ?: haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
    }

    // Stage 1: Badge & outward sonar wave (slowed, lush pacing)
    launch {
      badgeScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessLow)
      )
    }
    launch {
      rippleProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing)
      )
    }

    // Stage 2: Smooth stroke-drawn checkmark after badge opens
    delay(320L)
    launch {
      checkDrawProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
      )
    }

    // Stage 3: Gentle confetti burst + byte counter roll-up
    delay(300L)
    showDetails = true
    launch {
      particleBurst.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
      )
    }
    byteCountProgress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
    )
  }

  val haloSpin by rememberInfiniteTransition(label = "halo_spin").animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing), RepeatMode.Restart),
    label = "spin_deg"
  )

  val displayedBytes = (result.verifiedDeletedBytes * byteCountProgress.value).toLong()

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = glass.surfaceWhite,
    shape = RoundedCornerShape(24.dp),
    title = null,
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        // Payment-Style Checkmark Canvas Stage
        Box(
          modifier = Modifier.size(144.dp),
          contentAlignment = Alignment.Center
        ) {
          Canvas(modifier = Modifier.size(144.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.27f

            // Concentric sonar verification waves
            val r1 = baseRadius + (size.minDimension * 0.22f) * rippleProgress.value
            val a1 = ((1f - rippleProgress.value) * 0.42f).coerceIn(0f, 1f)
            drawCircle(
              color = glass.accentMint.copy(alpha = a1),
              radius = r1,
              center = center,
              style = Stroke(width = 4.dp.toPx())
            )

            val wave2 = ((rippleProgress.value - 0.18f) / 0.82f).coerceIn(0f, 1f)
            if (wave2 > 0f) {
              drawCircle(
                color = glass.accentSky.copy(alpha = (1f - wave2) * 0.30f),
                radius = baseRadius + (size.minDimension * 0.26f) * wave2,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
              )
            }

            // Celebratory radial micro dots (like UPI verify burst)
            if (result.deletedCount > 0 && particleBurst.value > 0f) {
              val pAlpha = (1f - particleBurst.value * 0.85f).coerceIn(0f, 1f)
              val dotColors = listOf(glass.accentMint, glass.accentSky, glass.accentBlue, glass.accentLavender, glass.warningAmber)
              for (idx in 0 until 10) {
                val angleRad = ((idx * 36.0) + haloSpin * 0.25) * PI / 180.0
                val dist = baseRadius * (1.28f + 0.55f * particleBurst.value)
                val dotPos = Offset(
                  x = center.x + (cos(angleRad) * dist).toFloat(),
                  y = center.y + (sin(angleRad) * dist).toFloat()
                )
                drawCircle(
                  color = dotColors[idx % dotColors.size].copy(alpha = pAlpha),
                  radius = (3.5f - particleBurst.value * 1.5f).dp.toPx().coerceAtLeast(1.5f),
                  center = dotPos
                )
              }
            }

            // Main Emerald Gradient Verification Circle
            val circleRadius = baseRadius * badgeScale.value
            drawCircle(
              brush = Brush.linearGradient(
                listOf(
                  glass.accentMint,
                  Color(0xFF1DB954)
                )
              ),
              radius = circleRadius,
              center = center
            )

            // Subtle white inner sheen ring
            drawCircle(
              color = Color.White.copy(alpha = 0.26f),
              radius = circleRadius * 0.88f,
              center = center,
              style = Stroke(width = 1.5.dp.toPx())
            )

            // Smoothly Animated Checkmark Path
            if (checkDrawProgress.value > 0f && badgeScale.value > 0.5f) {
              val fullCheckPath = Path().apply {
                moveTo(center.x - circleRadius * 0.36f, center.y + circleRadius * 0.02f)
                lineTo(center.x - circleRadius * 0.09f, center.y + circleRadius * 0.30f)
                lineTo(center.x + circleRadius * 0.40f, center.y - circleRadius * 0.24f)
              }
              val partialPath = Path()
              val pm = PathMeasure()
              pm.setPath(fullCheckPath, false)
              pm.getSegment(0f, pm.length * checkDrawProgress.value, partialPath, true)
              drawPath(
                path = partialPath,
                color = Color.White,
                style = Stroke(
                  width = 5.dp.toPx(),
                  cap = StrokeCap.Round,
                  join = StrokeJoin.Round
                )
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        AnimatedVisibility(
          visible = showDetails,
          enter = fadeIn(tween(450)) + slideInVertically(tween(500)) { it / 3 }
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(glass.accentMint.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.Verified,
                contentDescription = null,
                tint = glass.accentMint,
                modifier = Modifier.size(15.dp)
              )
              Text(
                text = if (result.deletedCount > 0) "CLEANUP VERIFIED" else "NO FILES DELETED",
                style = MaterialTheme.typography.labelSmall,
                color = glass.accentMint,
                fontWeight = FontWeight.Bold
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = if (result.deletedCount > 0) {
                "${FormatUtils.formatBinaryBytes(displayedBytes)} verified deleted"
              } else {
                "Nothing removed"
              },
              style = MaterialTheme.typography.headlineSmall,
              color = glass.textPrimary,
              textAlign = TextAlign.Center,
              fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = if (result.deletedCount > 0) {
                buildString {
                  append("${result.deletedCount} of ${result.requestedCount} selected confirmed removed.")
                  if (result.measuredStorageDeltaBytes > 0L) {
                    append(" OS free delta: +${FormatUtils.formatBinaryBytes(result.measuredStorageDeltaBytes)}.")
                  }
                }
              } else {
                "Selected items were protected, skipped, or kept in place."
              },
              style = MaterialTheme.typography.bodySmall,
              color = glass.textSecondary,
              textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(glass.surfaceSoft)
                .border(1.25.dp, glass.hairlineStrong, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceEvenly
            ) {
              MiniResultStat("Deleted", "${result.deletedCount}")
              MiniResultStat("Selected", FormatUtils.formatBinaryBytes(result.reclaimedSelectedBytes))
              MiniResultStat("Free Now", FormatUtils.formatBinaryBytes(result.storageFreeAfterBytes))
              if (result.skippedCount > 0 || result.failedCount > 0) {
                MiniResultStat("Kept", "${result.skippedCount + result.failedCount}")
              }
            }
          }
        }
      }
    },
    confirmButton = {
      GlassActionButton(
        text = "Done",
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth()
      )
    }
  )
}

@Composable
private fun MiniResultStat(label: String, value: String) {
  val glass = LocalGlassTokens.current
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = glass.textPrimary,
      fontWeight = FontWeight.Bold
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = glass.textSecondary
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OriginalPreviewBottomSheet(
  item: IndexedFileItem,
  onDismiss: () -> Unit,
  onDelete: (IndexedFileItem) -> Unit
) {
  val glass = LocalGlassTokens.current
  val context = LocalContext.current
  val thumbKind = remember(item.uniqueKey) {
    FileThumbnailResolver.detectKind(item)
  }
  val previewModel = remember(item.uniqueKey) {
    val f = File(item.fullPathOrUri)
    if (f.exists() && f.canRead()) f else item.contentUri
  }
  val specialBitmap by produceState<Bitmap?>(
    initialValue = null,
    key1 = item.uniqueKey,
    key2 = thumbKind
  ) {
    value = if (
      thumbKind == ThumbnailKind.VIDEO ||
      thumbKind == ThumbnailKind.PDF ||
      thumbKind == ThumbnailKind.APK
    ) {
      FileThumbnailResolver.loadSpecialThumbnail(context, item, 512)
    } else {
      null
    }
  }
  val textSnippet by produceState<String?>(
    initialValue = null,
    key1 = item.uniqueKey
  ) {
    value = FileThumbnailResolver.readTextPreviewSnippet(context, item)
  }
  val exifInfo by produceState<ExifMetadataInfo?>(
    initialValue = null,
    key1 = item.uniqueKey,
    key2 = thumbKind
  ) {
    value = if (thumbKind == ThumbnailKind.IMAGE) {
      StorageIntelligenceEngine(context).readExifMetadata(item)
    } else {
      null
    }
  }
  var imageFailed by remember(item.uniqueKey) { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = glass.surfaceWhite,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
      when {
        thumbKind == ThumbnailKind.IMAGE && previewModel != null && !imageFailed -> {
          AsyncImage(
            model = ImageRequest.Builder(context)
              .data(previewModel)
              .crossfade(true)
              .build(),
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            onError = { imageFailed = true },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 180.dp, max = 280.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(glass.surfaceSoft)
          )
          Spacer(modifier = Modifier.height(14.dp))
        }
        (thumbKind == ThumbnailKind.VIDEO || thumbKind == ThumbnailKind.PDF) &&
          specialBitmap != null && !specialBitmap!!.isRecycled -> {
          val previewBmp = remember(specialBitmap) { specialBitmap!!.asImageBitmap() }
          Image(
            bitmap = previewBmp,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 180.dp, max = 260.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(glass.surfaceSoft)
          )
          Spacer(modifier = Modifier.height(14.dp))
        }
        else -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            FileThumbnailTile(item = item, size = 60.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${item.category.label} • ${FormatUtils.formatBytes(item.sizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
        }
      }

      if (!textSnippet.isNullOrBlank()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 140.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(glass.surfaceSoft)
            .border(1.dp, glass.hairline, RoundedCornerShape(14.dp))
            .padding(12.dp)
        ) {
          Text(
            text = textSnippet!!,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            maxLines = 7,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
      }

      if (thumbKind == ThumbnailKind.IMAGE ||
        (specialBitmap != null && thumbKind != ThumbnailKind.APK)
      ) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        RiskBadge(risk = item.riskClassification)
        Text(
          text = "${FormatUtils.formatBytes(item.sizeBytes)} • ${FormatUtils.formatShortDate(item.modifiedAtMillis)}",
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = item.riskReason,
        style = MaterialTheme.typography.bodyMedium,
        color = glass.textPrimary
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Folder: ${item.parentPath}",
        style = MaterialTheme.typography.bodySmall,
        color = glass.textTertiary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )

      // EXIF Metadata Viewer for Photos
      exifInfo?.let { exif ->
        Spacer(modifier = Modifier.height(12.dp))
        GlassCard(
          contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = glass.accentBlue, modifier = Modifier.size(16.dp))
            Text(text = "EXIF Photo Details", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(6.dp))
          val metaParts = listOfNotNull(
            if (exif.widthPx != null && exif.heightPx != null) "${exif.widthPx} × ${exif.heightPx}px" else null,
            exif.cameraMakeModel,
            exif.aperture,
            exif.exposureTime,
            exif.iso,
            exif.focalLength,
            exif.dateTaken?.let { "Taken: $it" },
            if (exif.hasGpsTag) "GPS Location Tag Present" else null
          )
          Text(
            text = metaParts.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassActionButton(
          text = "Open Original",
          icon = Icons.Outlined.OpenInNew,
          isPrimary = false,
          onClick = { openItemInSystemViewer(context, item) },
          modifier = Modifier.weight(1f)
        )
        GlassActionButton(
          text = "Delete",
          icon = Icons.Outlined.DeleteOutline,
          isDestructive = true,
          onClick = {
            onDismiss()
            onDelete(item)
          },
          modifier = Modifier.weight(1f)
        )
      }
      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}
