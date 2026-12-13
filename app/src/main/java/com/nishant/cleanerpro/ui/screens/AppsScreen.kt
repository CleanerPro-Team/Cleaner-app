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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppsScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onLoadApps: () -> Unit,
  onToggleSystemApps: (Boolean) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onUninstallApp: (String) -> Unit,
  onNavigateToPermissions: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current

  LaunchedEffect(Unit) {
    onLoadApps()
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 640.dp)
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
              text = "App Analyzer",
              style = MaterialTheme.typography.headlineMedium
            )
            Text(
              text = "Launchable apps via PackageManager & StorageStatsManager",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(onClick = onLoadApps, modifier = Modifier.testTag("refresh_apps_button")) {
            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh app list")
          }
        }
      }

      if (!state.permissions.isUsageAccessGranted) {
        item {
          GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Icon(Icons.Outlined.Info, contentDescription = null, tint = glass.reviewAmber)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Usage Access required for app size breakdown",
                  style = MaterialTheme.typography.titleMedium
                )
                Text(
                  text = "Without Usage Access, Cleaner Pro reports measurements honestly as Unavailable instead of fabricating sizes.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              GlassActionButton(
                text = "Access",
                isPrimary = false,
                onClick = onNavigateToPermissions
              )
            }
          }
        }
      }

      item {
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Include launchable system apps",
              style = MaterialTheme.typography.bodyMedium
            )
            Switch(
              checked = state.settings.showSystemApps,
              onCheckedChange = onToggleSystemApps
            )
          }
        }
      }

      if (state.appsLoading) {
        items(5) {
          SkeletonGlassRow()
        }
      } else if (state.installedApps.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Icon(Icons.Outlined.Apps, contentDescription = null, tint = glass.accentBlue)
              Text(
                text = "No queryable launchable apps found under current package visibility filter.",
                style = MaterialTheme.typography.bodyMedium
              )
            }
          }
        }
      } else {
        items(state.installedApps, key = { it.packageName }) { app ->
          AppRowCard(
            app = app,
            onOpenDetails = { onOpenAppInfo(app.packageName) },
            onUninstall = { onUninstallApp(app.packageName) }
          )
        }
      }

      item { Spacer(modifier = Modifier.height(88.dp)) }
    }
  }
}

@Composable
private fun AppRowCard(
  app: InstalledAppInfo,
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

  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if (appIcon != null) {
        Image(
          bitmap = appIcon!!,
          contentDescription = app.appName,
          modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
        )
      } else {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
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
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${app.packageName} • v${app.versionName ?: app.versionCode.toString()}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (app.statsAvailable) {
          val extPart = app.externalCacheBytes?.let { " • ExtCache ${FormatUtils.formatBytes(it)}" } ?: ""
          Text(
            text = "APK ${FormatUtils.formatBytes(app.appBytes ?: 0L)} • Data ${FormatUtils.formatBytes(app.dataBytes ?: 0L)} • Cache ${FormatUtils.formatBytes(app.cacheBytes ?: 0L)}$extPart",
            style = MaterialTheme.typography.bodySmall,
            color = glass.accentBlue,
            fontWeight = FontWeight.Medium
          )
        } else {
          Text(
            text = "Storage breakdown: ${app.statsUnavailableReason ?: "Unavailable"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Row {
        IconButton(onClick = onOpenDetails) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = "Open Android app storage settings"
          )
        }
        if (!app.isSystemApp) {
          IconButton(onClick = onUninstall) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Launch Android uninstall confirmation",
              tint = glass.dangerRose
            )
          }
        }
      }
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
