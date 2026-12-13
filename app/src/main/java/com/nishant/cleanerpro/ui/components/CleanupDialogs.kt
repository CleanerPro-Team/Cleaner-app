package com.nishant.cleanerpro.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanupReviewBottomSheet(
  items: List<IndexedFileItem>,
  onDismiss: () -> Unit,
  onConfirm: (allowProtectedOverride: Boolean) -> Unit
) {
  val glass = LocalGlassTokens.current
  val protectedCount = remember(items) {
    items.count { it.riskClassification == RiskClassification.PROTECTED }
  }
  var allowProtectedOverride by remember { mutableStateOf(false) }
  val eligibleCount = remember(items, allowProtectedOverride) {
    items.count { allowProtectedOverride || it.riskClassification != RiskClassification.PROTECTED }
  }
  val totalBytes = remember(items, allowProtectedOverride) {
    items.filter { allowProtectedOverride || it.riskClassification != RiskClassification.PROTECTED }
      .sumOf { it.sizeBytes }
  }

  // DESIGN.md 4.5 & 6.5: Opaque sheet for destructive clarity
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = glass.surfaceWhite,
    shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
      Text(
        text = "Clean ${FormatUtils.formatBytes(totalBytes)}?",
        style = MaterialTheme.typography.headlineSmall,
        color = glass.textPrimary
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "$eligibleCount item(s) selected. Removed files cannot be recovered unless backed up elsewhere.",
        style = MaterialTheme.typography.bodyMedium,
        color = glass.textSecondary
      )

      if (protectedCount > 0) {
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
                text = "$protectedCount protected personal file(s)",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
              Text(
                text = "Turn this on only if you definitely want to delete your personal photos or documents too.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
            Switch(
              checked = allowProtectedOverride,
              onCheckedChange = { allowProtectedOverride = it }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 220.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(items.take(60), key = { it.uniqueKey }) { item ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            FileThumbnailTile(item = item, size = 38.dp)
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
                text = if (item.isDirectory) "Empty folder" else FormatUtils.formatBytes(item.sizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
            RiskBadge(risk = item.riskClassification)
          }
          Spacer(modifier = Modifier.height(6.dp))
          HorizontalDivider(color = glass.hairline)
        }
        if (items.size > 60) {
          item {
            Text(
              text = "+ ${items.size - 60} more selected files",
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
 * Compact, satisfying Mint Success Bloom from DESIGN.md (6.11 & 8.4)
 * Shows a clean summary without a giant wall of file details.
 */
@Composable
fun CleanupVerificationDialog(
  result: CleanupExecutionResult,
  hapticsEnabled: Boolean = true,
  reduceMotion: Boolean = false,
  onDismiss: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val haptics = LocalHapticFeedback.current
  var trigger by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    trigger = true
    if (hapticsEnabled) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  val bloomScale by animateFloatAsState(
    targetValue = if (trigger || reduceMotion) 1.35f else 0.6f,
    animationSpec = tween(if (reduceMotion) 0 else 650),
    label = "bloom_scale"
  )
  val checkScale by animateFloatAsState(
    targetValue = if (trigger || reduceMotion) 1f else 0.4f,
    animationSpec = spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMediumLow),
    label = "check_scale"
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = glass.surfaceWhite,
    shape = RoundedCornerShape(32.dp),
    title = null,
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier.size(104.dp),
          contentAlignment = Alignment.Center
        ) {
          Box(
            modifier = Modifier
              .size(92.dp)
              .graphicsLayer {
                scaleX = bloomScale
                scaleY = bloomScale
              }
              .clip(CircleShape)
              .background(glass.accentMint.copy(alpha = 0.16f))
          )
          Box(
            modifier = Modifier
              .size(64.dp)
              .graphicsLayer {
                scaleX = checkScale
                scaleY = checkScale
              }
              .clip(CircleShape)
              .background(glass.accentMint),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = "Cleanup complete",
              tint = Color.White,
              modifier = Modifier.size(34.dp)
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = if (result.deletedCount > 0) {
            "${FormatUtils.formatBytes(result.reclaimedSelectedBytes)} freed"
          } else {
            "Nothing removed"
          },
          style = MaterialTheme.typography.headlineMedium,
          color = glass.textPrimary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (result.deletedCount > 0) {
            "Your device can breathe again."
          } else {
            "Selected items were kept safe or skipped."
          },
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(glass.surfaceSoft)
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceEvenly
        ) {
          MiniResultStat("Cleaned", "${result.deletedCount}")
          MiniResultStat("Free Now", FormatUtils.formatStorageBytes(result.storageFreeAfterBytes))
          if (result.skippedCount > 0 || result.failedCount > 0) {
            MiniResultStat("Kept", "${result.skippedCount + result.failedCount}")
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
    com.nishant.cleanerpro.engine.FileThumbnailResolver.detectKind(item)
  }
  val previewModel = remember(item.uniqueKey) {
    val f = File(item.fullPathOrUri)
    if (f.exists() && f.canRead()) f else item.contentUri
  }
  val specialBitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(
    initialValue = null,
    key1 = item.uniqueKey,
    key2 = thumbKind
  ) {
    value = if (
      thumbKind == com.nishant.cleanerpro.engine.ThumbnailKind.VIDEO ||
      thumbKind == com.nishant.cleanerpro.engine.ThumbnailKind.PDF ||
      thumbKind == com.nishant.cleanerpro.engine.ThumbnailKind.APK
    ) {
      com.nishant.cleanerpro.engine.FileThumbnailResolver.loadSpecialThumbnail(context, item, 512)
    } else {
      null
    }
  }
  val textSnippet by androidx.compose.runtime.produceState<String?>(
    initialValue = null,
    key1 = item.uniqueKey
  ) {
    value = com.nishant.cleanerpro.engine.FileThumbnailResolver.readTextPreviewSnippet(context, item)
  }
  var imageFailed by remember(item.uniqueKey) { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = glass.surfaceWhite,
    shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
      when {
        thumbKind == com.nishant.cleanerpro.engine.ThumbnailKind.IMAGE && previewModel != null && !imageFailed -> {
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
              .heightIn(min = 180.dp, max = 300.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(glass.surfaceSoft)
          )
          Spacer(modifier = Modifier.height(14.dp))
        }
        (thumbKind == com.nishant.cleanerpro.engine.ThumbnailKind.VIDEO ||
          thumbKind == com.nishant.cleanerpro.engine.ThumbnailKind.PDF) &&
          specialBitmap != null && !specialBitmap!!.isRecycled -> {
          val previewBmp = remember(specialBitmap) { specialBitmap!!.asImageBitmap() }
          androidx.compose.foundation.Image(
            bitmap = previewBmp,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 180.dp, max = 280.dp)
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
            .clip(RoundedCornerShape(16.dp))
            .background(glass.surfaceSoft)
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

      if (thumbKind == com.nishant.cleanerpro.engine.ThumbnailKind.IMAGE ||
        (specialBitmap != null && thumbKind != com.nishant.cleanerpro.engine.ThumbnailKind.APK)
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
