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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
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
  contentPadding: PaddingValues = PaddingValues(18.dp),
  content: @Composable ColumnScope.() -> Unit
) {
  val glass = LocalGlassTokens.current
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by animateFloatAsState(
    targetValue = if (isPressed && onClick != null && !reduceMotion) 0.985f else 1f,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
    label = "glass_card_scale"
  )

  val surfaceColor by animateColorAsState(
    targetValue = when {
      selected -> glass.accentBlue.copy(alpha = if (glass.isDark) 0.24f else 0.12f)
      elevated -> glass.surfaceWhite.copy(alpha = if (glass.isDark) 0.86f else 0.84f)
      else -> glass.glassCard
    },
    animationSpec = tween(180),
    label = "glass_card_bg"
  )

  val borderColor by animateColorAsState(
    targetValue = if (selected) glass.accentBlue.copy(alpha = 0.52f) else glass.hairline,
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
        elevation = if (elevated) 10.dp else 5.dp,
        shape = shape,
        ambientColor = Color(0x12111114),
        spotColor = Color(0x14111114)
      )
      .clip(shape)
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            onClick = {
              if (hapticsEnabled) {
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
    border = BorderStroke(1.dp, borderColor)
  ) {
    Column(
      modifier = Modifier
        .drawBehind {
          // DESIGN.md 4.3 Specular top edge highlight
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

@Composable
fun GlassActionButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  isPrimary: Boolean = true,
  isDestructive: Boolean = false,
  hapticsEnabled: Boolean = true,
  reduceMotion: Boolean = false
) {
  val glass = LocalGlassTokens.current
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled && !reduceMotion) 0.97f else 1f,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
    label = "btn_scale"
  )

  val containerColor = when {
    isDestructive -> glass.dangerRed
    isPrimary -> glass.ctaFill
    else -> glass.surfaceWhite.copy(alpha = if (glass.isDark) 0.85f else 0.90f)
  }
  val contentColor = when {
    isDestructive -> Color.White
    isPrimary -> glass.ctaText
    else -> glass.textPrimary
  }

  Button(
    onClick = {
      if (hapticsEnabled) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
      onClick()
    },
    enabled = enabled,
    interactionSource = interactionSource,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(52.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      },
    shape = RoundedCornerShape(18.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = containerColor,
      contentColor = contentColor,
      disabledContainerColor = containerColor.copy(alpha = 0.38f),
      disabledContentColor = contentColor.copy(alpha = 0.65f)
    ),
    border = if (!isPrimary && !isDestructive) BorderStroke(1.dp, glass.hairline) else null,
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
    RiskClassification.SAFE_CANDIDATE -> glass.accentMint.copy(alpha = 0.16f) to glass.accentMint
    RiskClassification.REVIEW_REQUIRED -> glass.warningAmber.copy(alpha = 0.18f) to glass.warningAmber
    RiskClassification.PROTECTED -> glass.accentBlue.copy(alpha = 0.12f) to glass.accentBlue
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
  freeBytes: Long,
  reduceMotion: Boolean = false,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val usedFraction = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

  val animatedSweep by animateFloatAsState(
    targetValue = usedFraction * 360f,
    animationSpec = tween(
      durationMillis = if (reduceMotion) 0 else 900,
      easing = FastOutSlowInEasing
    ),
    label = "luma_ring_sweep"
  )

  val trackColor = glass.hairline
  val mint = glass.accentMint
  val sky = glass.accentSky
  val lavender = glass.accentLavender

  Box(
    modifier = modifier.size(188.dp),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
      val strokeWidth = 14.dp.toPx()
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

      if (animatedSweep > 0f) {
        drawArc(
          brush = Brush.sweepGradient(
            colors = listOf(mint, sky, lavender, mint)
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

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = FormatUtils.formatStorageBytes(freeBytes),
        style = MaterialTheme.typography.headlineMedium,
        color = glass.textPrimary,
        fontWeight = FontWeight.Bold
      )
      Text(
        text = "free space",
        style = MaterialTheme.typography.bodySmall,
        color = glass.textSecondary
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

  val shape = RoundedCornerShape(16.dp)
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
      .border(0.5.dp, glass.hairline, shape)
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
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
          .clip(RoundedCornerShape(16.dp))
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
