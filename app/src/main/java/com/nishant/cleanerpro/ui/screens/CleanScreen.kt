package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.RiskBadge
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

private enum class CleanFilter(val label: String) {
  SAFE("Safe Candidates"),
  REVIEW("Review Required"),
  EMPTY_FOLDERS("Empty Folders"),
  ALL("All Indexed")
}

@Composable
fun CleanScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onToggleSelect: (String) -> Unit,
  onSelectAllSafe: () -> Unit,
  onClearSelection: () -> Unit,
  onReviewCleanup: (List<IndexedFileItem>) -> Unit,
  onStartDeepScan: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  var activeFilter by remember { mutableStateOf(CleanFilter.SAFE) }
  var expandedKey by remember { mutableStateOf<String?>(null) }

  val filteredItems = remember(state.indexedFiles, activeFilter) {
    when (activeFilter) {
      CleanFilter.SAFE -> state.indexedFiles.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
      CleanFilter.REVIEW -> state.indexedFiles.filter { it.riskClassification == RiskClassification.REVIEW_REQUIRED }
      CleanFilter.EMPTY_FOLDERS -> state.indexedFiles.filter { it.category == FileCategory.EMPTY_DIRS }
      CleanFilter.ALL -> state.indexedFiles
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 640.dp)
        .fillMaxSize()
    ) {
      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Safe Cleanup",
                style = MaterialTheme.typography.headlineMedium
              )
              Text(
                text = "Transparent risk labels — nothing is deleted without review",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CleanFilter.entries) { filter ->
              FilterChip(
                selected = activeFilter == filter,
                onClick = { activeFilter = filter },
                label = { Text(filter.label) },
                modifier = Modifier.testTag("clean_filter_${filter.name.lowercase()}")
              )
            }
          }
        }

        if (state.safeCandidates.isNotEmpty() && activeFilter == CleanFilter.SAFE) {
          item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${state.safeCandidates.size} Safe Candidate(s)",
                    style = MaterialTheme.typography.titleMedium
                  )
                  Text(
                    text = "${FormatUtils.formatBytes(state.safeCandidates.sumOf { it.sizeBytes })} identifiable temp/redundant items",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.safeTeal
                  )
                }
                GlassActionButton(
                  text = "Select Safe",
                  icon = Icons.Outlined.CheckCircle,
                  isPrimary = false,
                  onClick = onSelectAllSafe,
                  modifier = Modifier.testTag("select_safe_button")
                )
              }
            }
          }
        }

        if (filteredItems.isEmpty()) {
          item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Icon(
                  imageVector = Icons.Outlined.CleaningServices,
                  contentDescription = null,
                  tint = glass.accentBlue
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = if (state.latestSession == null) {
                    "Run a Deep Scan to discover items"
                  } else {
                    "No items in ${activeFilter.label}"
                  },
                  style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Age or extension alone never marks personal files as safe junk.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.latestSession == null) {
                  Spacer(modifier = Modifier.height(12.dp))
                  GlassActionButton(
                    text = "Run Deep Scan",
                    onClick = onStartDeepScan
                  )
                }
              }
            }
          }
        } else {
          items(filteredItems, key = { it.uniqueKey }) { item ->
            SelectableFileRow(
              item = item,
              isSelected = item.uniqueKey in state.selectedKeys,
              isExpanded = expandedKey == item.uniqueKey,
              onToggleSelect = { onToggleSelect(item.uniqueKey) },
              onToggleExpand = {
                expandedKey = if (expandedKey == item.uniqueKey) null else item.uniqueKey
              }
            )
          }
        }

        item { Spacer(modifier = Modifier.height(92.dp)) }
      }

      AnimatedVisibility(visible = state.selectedItems.isNotEmpty()) {
        SelectionActionBar(
          selectedCount = state.selectedItems.size,
          selectedBytes = state.selectedTotalBytes,
          onClear = onClearSelection,
          onReview = { onReviewCleanup(state.selectedItems) },
          modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 88.dp)
        )
      }
    }
  }
}

@Composable
fun SelectableFileRow(
  item: IndexedFileItem,
  isSelected: Boolean,
  isExpanded: Boolean,
  onToggleSelect: () -> Unit,
  onToggleExpand: () -> Unit,
  modifier: Modifier = Modifier
) {
  GlassCard(
    selected = isSelected,
    onClick = onToggleSelect,
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Checkbox(
        checked = isSelected,
        onCheckedChange = { onToggleSelect() }
      )
      Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          RiskBadge(risk = item.riskClassification)
          Text(
            text = if (item.isDirectory) "Empty Folder" else FormatUtils.formatBytes(item.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
      }
      IconButton(onClick = onToggleExpand) {
        Icon(
          imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
          contentDescription = "Expand file details"
        )
      }
    }

    AnimatedVisibility(visible = isExpanded) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 14.dp, end = 10.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.height(14.dp))
          Text(
            text = item.riskReason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        Text(
          text = "Path: ${item.fullPathOrUri}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
          text = "Source: ${item.accessSource.label} • Modified: ${FormatUtils.formatDateTime(item.modifiedAtMillis)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
fun SelectionActionBar(
  selectedCount: Int,
  selectedBytes: Long,
  onClear: () -> Unit,
  onReview: () -> Unit,
  modifier: Modifier = Modifier
) {
  GlassCard(
    elevated = true,
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "$selectedCount selected",
          style = MaterialTheme.typography.titleMedium
        )
        Text(
          text = FormatUtils.formatBytes(selectedBytes),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassActionButton(
          text = "Clear",
          isPrimary = false,
          onClick = onClear
        )
        GlassActionButton(
          text = "Clean",
          icon = Icons.Outlined.DeleteOutline,
          isDestructive = true,
          onClick = onReview,
          modifier = Modifier.testTag("review_clean_button")
        )
      }
    }
  }
}
