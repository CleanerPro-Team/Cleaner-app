package com.nishant.cleanerpro.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.CleanupExecutionResult
import com.nishant.cleanerpro.domain.model.DeletionStatus
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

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
  val totalBytes = remember(items, allowProtectedOverride) {
    items.filter { allowProtectedOverride || it.riskClassification != RiskClassification.PROTECTED }
      .sumOf { it.sizeBytes }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
      Text(
        text = "Confirm Cleanup",
        style = MaterialTheme.typography.headlineSmall
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Deletions permanently remove selected files from storage. MediaStore files may show an additional Android system dialog.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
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
              tint = glass.reviewAmber
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "$protectedCount Protected item(s) selected",
                style = MaterialTheme.typography.titleMedium
              )
              Text(
                text = "Protected items (personal media/documents) are skipped unless you explicitly confirm.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
          .heightIn(max = 260.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(items, key = { it.uniqueKey }) { item ->
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
              RiskBadge(risk = item.riskClassification)
            }
            Text(
              text = "${FormatUtils.formatBytes(item.sizeBytes)} • ${item.fullPathOrUri}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "Total to delete",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Text(
            text = FormatUtils.formatBytes(totalBytes),
            style = MaterialTheme.typography.titleLarge,
            color = glass.dangerRose,
            fontWeight = FontWeight.Bold
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          GlassActionButton(
            text = "Cancel",
            isPrimary = false,
            onClick = onDismiss
          )
          GlassActionButton(
            text = "Delete",
            isDestructive = true,
            enabled = totalBytes > 0L || items.any { it.isDirectory },
            onClick = { onConfirm(allowProtectedOverride) },
            modifier = Modifier.testTag("confirm_delete_button")
          )
        }
      }
      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}

@Composable
fun CleanupVerificationDialog(
  result: CleanupExecutionResult,
  onDismiss: () -> Unit
) {
  val glass = LocalGlassTokens.current
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.CheckCircle,
        contentDescription = null,
        tint = glass.safeTeal
      )
    },
    title = {
      Text(text = "Cleanup Verification")
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Deleted: ${result.deletedCount} • Skipped: ${result.skippedCount} • Failed: ${result.failedCount}",
          style = MaterialTheme.typography.titleMedium
        )
        Text(
          text = "Selected file total removed: ${FormatUtils.formatBytes(result.reclaimedSelectedBytes)}",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.safeTeal,
          fontWeight = FontWeight.SemiBold
        )
        Text(
          text = "Measured free space before: ${FormatUtils.formatBytes(result.storageFreeBeforeBytes)}\nMeasured free space after: ${FormatUtils.formatBytes(result.storageFreeAfterBytes)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val nonDeleted = result.outcomes.filter { it.status != DeletionStatus.DELETED }.take(4)
        if (nonDeleted.isNotEmpty()) {
          HorizontalDivider()
          nonDeleted.forEach { outcome ->
            Text(
              text = "${outcome.item.name}: ${outcome.message}",
              style = MaterialTheme.typography.bodySmall,
              color = if (outcome.status == DeletionStatus.FAILED) glass.dangerRose else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Done")
      }
    }
  )
}
