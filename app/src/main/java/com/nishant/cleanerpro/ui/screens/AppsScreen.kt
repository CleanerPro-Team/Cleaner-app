package com.nishant.cleanerpro.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.SkeletonGlassRow
import com.nishant.cleanerpro.ui.components.TallyFilterChip
import com.nishant.cleanerpro.ui.components.TallySpringIconButton
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppSortMode(val label: String) {
  TOTAL_SIZE("Largest"),
  CACHE_SIZE("Most Cache"),
  NAME("Name A–Z")
}

@Composable
fun AppsScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onLoadApps: () -> Unit,
  onToggleSystemApps: (Boolean) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onUninstallApp: (String) -> Unit,
  onRequestUsageAccess: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  var searchQuery by rememberSaveable { mutableStateOf("") }
  var sortMode by rememberSaveable { mutableStateOf(AppSortMode.TOTAL_SIZE) }

  val filteredApps = remember(state.installedApps, searchQuery, sortMode) {
    val q = searchQuery.trim().lowercase()
    val filtered = if (q.isEmpty()) state.installedApps else {
      state.installedApps.filter {
        it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
      }
    }
    when (sortMode) {
      AppSortMode.TOTAL_SIZE -> filtered.sortedByDescending { it.totalMeasuredBytes ?: 0L }
      AppSortMode.CACHE_SIZE -> filtered.sortedByDescending { it.cacheBytes ?: 0L }
      AppSortMode.NAME -> filtered.sortedBy { it.appName.lowercase() }
    }
  }

  LaunchedEffect(Unit) {
    onLoadApps()
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp)
        .fillMaxSize(),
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
              text = "App Storage",
              style = MaterialTheme.typography.headlineMedium,
              color = glass.textPrimary
            )
            Text(
              text = "See which apps use the most storage & cache",
              style = MaterialTheme.typography.bodyMedium,
              color = glass.textSecondary
            )
          }
          TallySpringIconButton(
            onClick = onLoadApps,
            icon = Icons.Outlined.Refresh,
            contentDescription = "Refresh apps",
            tint = glass.textPrimary,
            reduceMotion = reduceMotion,
            modifier = Modifier.testTag("refresh_apps_button")
          )
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search installed apps…") },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = glass.textSecondary) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              TallySpringIconButton(
                onClick = { searchQuery = "" },
                icon = Icons.Outlined.Close,
                contentDescription = "Clear search",
                tint = glass.textSecondary,
                reduceMotion = reduceMotion
              )
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = glass.glassCard,
            unfocusedContainerColor = glass.glassCard,
            focusedBorderColor = glass.accentBlue,
            unfocusedBorderColor = glass.hairlineStrong
          ),
          modifier = Modifier.fillMaxWidth()
        )
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(AppSortMode.entries) { mode ->
            TallyFilterChip(
              selected = sortMode == mode,
              label = mode.label,
              reduceMotion = reduceMotion,
              onClick = { sortMode = mode }
            )
          }
        }
      }

      if (!state.permissions.isUsageAccessGranted) {
        item {
          GlassCard(
            elevated = true,
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Icon(Icons.Outlined.Info, contentDescription = null, tint = glass.warningAmber)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Allow App Size Access",
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary
                )
                Text(
                  text = "Needed by Android to show real App, Data, and Cache sizes.",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
              }
              GlassActionButton(
                text = "Allow",
                isPrimary = false,
                compact = true,
                hapticsEnabled = haptics,
                reduceMotion = reduceMotion,
                onClick = onRequestUsageAccess
              )
            }
          }
        }
      }

      item {
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Show built-in system apps",
              style = MaterialTheme.typography.bodyMedium,
              color = glass.textPrimary
            )
            Switch(
              checked = state.settings.showSystemApps,
              onCheckedChange = onToggleSystemApps
            )
          }
        }
      }

      if (state.appsLoading) {
        items(5) { SkeletonGlassRow() }
      } else if (filteredApps.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Icon(Icons.Outlined.Apps, contentDescription = null, tint = glass.accentBlue)
              Text(
                text = if (searchQuery.isNotBlank()) "No apps matching \"$searchQuery\"." else "No apps visible under current filter.",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
              )
            }
          }
        }
      } else {
        items(filteredApps, key = { it.packageName }) { app ->
          AppRowCard(
            app = app,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onOpenDetails = { onOpenAppInfo(app.packageName) },
            onUninstall = { onUninstallApp(app.packageName) }
          )
        }
      }

      item { Spacer(modifier = Modifier.height(92.dp)) }
    }
  }
}

@Composable
private fun AppRowCard(
  app: InstalledAppInfo,
  haptics: Boolean,
  reduceMotion: Boolean,
  onOpenDetails: () -> Unit,
  onUninstall: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val context = LocalContext.current
  val appIcon by produceState<ImageBitmap?>(initialValue = null, app.packageName) {
    value = withContext(Dispatchers.IO) {
      runCatching {
        val drawable = context.packageManager.getApplicationIcon(app.packageName)
        drawableToBitmap(drawable).asImageBitmap()
      }.getOrNull()
    }
  }

  var showPermissions by remember { mutableStateOf(false) }

  GlassCard(
    onClick = onOpenDetails,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if (appIcon != null) {
        Image(
          bitmap = appIcon!!,
          contentDescription = app.appName,
          modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
        )
      } else {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(glass.accentBlue.copy(alpha = 0.12f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Outlined.Apps, contentDescription = null, tint = glass.accentBlue)
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = app.appName,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        val lastUsedLabel = app.lastTimeUsedMillis?.takeIf { it > 0L }?.let {
          " • Used ${FormatUtils.formatShortDate(it)}"
        }.orEmpty()
        Text(
          text = "v${app.versionName ?: app.versionCode}$lastUsedLabel",
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        if (app.statsAvailable) {
          Text(
            text = "App ${FormatUtils.formatBytes(app.appBytes ?: 0L)} • Data ${FormatUtils.formatBytes(app.dataBytes ?: 0L)} • Cache ${FormatUtils.formatBytes(app.cacheBytes ?: 0L)}",
            style = MaterialTheme.typography.bodySmall,
            color = glass.accentBlue,
            fontWeight = FontWeight.Medium
          )
        } else {
          Text(
            text = "Size unavailable — allow App Size Access above",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textTertiary
          )
        }
        if (app.sensitivePermissions.isNotEmpty()) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "${app.sensitivePermissions.size} sensitive permissions (${app.requestedPermissions.size} total) • Tap info",
            style = MaterialTheme.typography.labelSmall,
            color = glass.warningAmber
          )
        }
      }

      Row {
        if (app.sensitivePermissions.isNotEmpty()) {
          TallySpringIconButton(
            onClick = { showPermissions = !showPermissions },
            icon = Icons.Outlined.Info,
            contentDescription = "Inspect permissions",
            tint = if (showPermissions) glass.accentBlue else glass.textSecondary,
            reduceMotion = reduceMotion
          )
        }
        TallySpringIconButton(
          onClick = onOpenDetails,
          icon = Icons.Outlined.Settings,
          contentDescription = "Manage app storage and cache",
          tint = glass.textSecondary,
          reduceMotion = reduceMotion
        )
        if (!app.isSystemApp) {
          TallySpringIconButton(
            onClick = onUninstall,
            icon = Icons.Outlined.DeleteOutline,
            contentDescription = "Uninstall app",
            tint = glass.dangerRed,
            reduceMotion = reduceMotion
          )
        }
      }
    }

    if (showPermissions && app.sensitivePermissions.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Sensitive permissions: ${app.sensitivePermissions.joinToString(", ")}",
        style = MaterialTheme.typography.bodySmall,
        color = glass.textSecondary
      )
    }
  }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
  if (drawable is BitmapDrawable && drawable.bitmap != null) {
    return drawable.bitmap
  }
  val width = drawable.intrinsicWidth.coerceAtLeast(64)
  val height = drawable.intrinsicHeight.coerceAtLeast(64)
  val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  drawable.setBounds(0, 0, canvas.width, canvas.height)
  drawable.draw(canvas)
  return bitmap
}
