package com.nishant.cleanerpro.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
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
import com.nishant.cleanerpro.domain.model.IndexedFileItem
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

private enum class AppCategoryFilter(val label: String) {
  ALL("All Apps"),
  USER("User Apps"),
  SYSTEM("System Apps"),
  HIGH_CACHE("Has Cache"),
  BROKEN_OR_UNUSED("Broken / Unused"),
  TEMP_APKS("Temp & APKs")
}

@Composable
fun AppsScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onLoadApps: () -> Unit,
  onToggleSystemApps: (Boolean) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onUninstallApp: (String) -> Unit,
  onUninstallApps: (List<String>) -> Unit,
  onClearSelectedCaches: (List<InstalledAppInfo>) -> Unit,
  onDeleteTempApks: (List<IndexedFileItem>) -> Unit,
  onRequestUsageAccess: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  var searchQuery by rememberSaveable { mutableStateOf("") }
  var sortMode by rememberSaveable { mutableStateOf(AppSortMode.TOTAL_SIZE) }
  var categoryFilter by rememberSaveable { mutableStateOf(AppCategoryFilter.ALL) }
  var selectedPackages by rememberSaveable { mutableStateOf(setOf<String>()) }
  var selectedApkKeys by rememberSaveable { mutableStateOf(setOf<String>()) }

  val nowMillis = remember { System.currentTimeMillis() }
  val staleThresholdMs = 30L * 24L * 60L * 60L * 1000L

  val filteredApps = remember(state.installedApps, searchQuery, sortMode, categoryFilter) {
    val q = searchQuery.trim().lowercase()
    val byCat = when (categoryFilter) {
      AppCategoryFilter.ALL -> state.installedApps
      AppCategoryFilter.USER -> state.installedApps.filter { !it.isSystemApp }
      AppCategoryFilter.SYSTEM -> state.installedApps.filter { it.isSystemApp }
      AppCategoryFilter.HIGH_CACHE -> state.installedApps.filter { it.totalReclaimableCacheBytes > 0L }
      AppCategoryFilter.BROKEN_OR_UNUSED -> state.installedApps.filter { app ->
        app.isBrokenOrStub || (app.lastTimeUsedMillis != null && (nowMillis - app.lastTimeUsedMillis) > staleThresholdMs)
      }
      AppCategoryFilter.TEMP_APKS -> emptyList()
    }
    val filtered = if (q.isEmpty()) byCat else {
      byCat.filter {
        it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
      }
    }
    when (sortMode) {
      AppSortMode.TOTAL_SIZE -> filtered.sortedByDescending { it.totalMeasuredBytes ?: 0L }
      AppSortMode.CACHE_SIZE -> filtered.sortedByDescending { it.totalReclaimableCacheBytes }
      AppSortMode.NAME -> filtered.sortedBy { it.appName.lowercase() }
    }
  }

  val filteredApks = remember(state.apkMetadata, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) state.apkMetadata else {
      state.apkMetadata.filter {
        (it.appLabel?.lowercase()?.contains(q) == true) ||
          it.fileItem.name.lowercase().contains(q) ||
          (it.packageName?.lowercase()?.contains(q) == true)
      }
    }
  }

  LaunchedEffect(Unit) {
    if (state.installedApps.isEmpty() && !state.appsLoading) {
      onLoadApps()
    }
  }

  LaunchedEffect(categoryFilter) {
    if (categoryFilter == AppCategoryFilter.SYSTEM || categoryFilter == AppCategoryFilter.ALL) {
      if (!state.settings.showSystemApps && categoryFilter == AppCategoryFilter.SYSTEM) {
        onToggleSystemApps(true)
      }
    }
  }

  val totalCacheBytes = remember(state.installedApps) {
    state.installedApps.sumOf { it.totalReclaimableCacheBytes }
  }
  val brokenOrUnusedCount = remember(state.installedApps) {
    state.installedApps.count { app ->
      app.isBrokenOrStub || (app.lastTimeUsedMillis != null && (nowMillis - app.lastTimeUsedMillis) > staleThresholdMs)
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp)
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
                text = "Apps & Cache",
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
              )
              Text(
                text = "Deep scan user, system, broken apps & temp caches",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
              )
            }
            TallySpringIconButton(
              onClick = onLoadApps,
              icon = Icons.Outlined.Refresh,
              contentDescription = "Rescan apps and cache",
              tint = glass.textPrimary,
              reduceMotion = reduceMotion,
              modifier = Modifier.testTag("refresh_apps_button")
            )
          }
        }

        // Summary Hero Card
        item {
          GlassCard(
            elevated = true,
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Text(
                  text = "${state.installedApps.size} Apps",
                  style = MaterialTheme.typography.titleLarge,
                  color = glass.textPrimary,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "Cache: ${FormatUtils.formatBytes(totalCacheBytes)} • $brokenOrUnusedCount broken/unused",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.accentBlue,
                  fontWeight = FontWeight.Medium
                )
              }
              GlassActionButton(
                text = if (state.appsLoading) "Scanning…" else "Deep Scan",
                icon = Icons.Outlined.CleaningServices,
                compact = true,
                enabled = !state.appsLoading,
                hapticsEnabled = haptics,
                reduceMotion = reduceMotion,
                onClick = onLoadApps
              )
            }
          }
        }

        item {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search apps, packages, or APKs…") },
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

        // App Category Filter Chips
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AppCategoryFilter.entries) { cat ->
              TallyFilterChip(
                selected = categoryFilter == cat,
                label = when (cat) {
                  AppCategoryFilter.TEMP_APKS -> "${cat.label} (${state.apkMetadata.size})"
                  AppCategoryFilter.BROKEN_OR_UNUSED -> "${cat.label} ($brokenOrUnusedCount)"
                  else -> cat.label
                },
                reduceMotion = reduceMotion,
                onClick = { categoryFilter = cat }
              )
            }
          }
        }

        if (categoryFilter != AppCategoryFilter.TEMP_APKS) {
          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(AppSortMode.entries) { mode ->
                TallyFilterChip(
                  selected = sortMode == mode,
                  label = "Sort: ${mode.label}",
                  reduceMotion = reduceMotion,
                  onClick = { sortMode = mode }
                )
              }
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

        if (categoryFilter != AppCategoryFilter.TEMP_APKS) {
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
                  text = "Include built-in system apps",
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
        }

        if (categoryFilter == AppCategoryFilter.TEMP_APKS) {
          if (filteredApks.isNotEmpty()) {
            val allApkKeys = filteredApks.map { it.fileItem.uniqueKey }.toSet()
            val allApksSelected = allApkKeys.isNotEmpty() && allApkKeys.all { it in selectedApkKeys }
            item {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "${filteredApks.size} APK / Temp installer(s)",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary,
                  fontWeight = FontWeight.SemiBold
                )
                GlassActionButton(
                  text = if (allApksSelected) "Deselect All" else "Select All",
                  isPrimary = false,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = {
                    selectedApkKeys = if (allApksSelected) selectedApkKeys - allApkKeys else selectedApkKeys + allApkKeys
                  }
                )
              }
            }
            items(filteredApks, key = { it.fileItem.uniqueKey }) { apk ->
              val isSel = apk.fileItem.uniqueKey in selectedApkKeys
              GlassCard(
                selected = isSel,
                onClick = {
                  selectedApkKeys = if (isSel) selectedApkKeys - apk.fileItem.uniqueKey else selectedApkKeys + apk.fileItem.uniqueKey
                },
                hapticsEnabled = haptics,
                reduceMotion = reduceMotion,
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  Checkbox(
                    checked = isSel,
                    onCheckedChange = {
                      selectedApkKeys = if (isSel) selectedApkKeys - apk.fileItem.uniqueKey else selectedApkKeys + apk.fileItem.uniqueKey
                    }
                  )
                  Icon(Icons.Outlined.Android, contentDescription = null, tint = glass.accentMint, modifier = Modifier.size(34.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(apk.appLabel ?: apk.fileItem.name, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                      text = "${FormatUtils.formatBytes(apk.fileItem.sizeBytes)} • ${apk.statusSummary}",
                      style = MaterialTheme.typography.bodySmall,
                      color = glass.textSecondary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
          } else {
            item {
              GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                  Icon(Icons.Outlined.Android, contentDescription = null, tint = glass.accentBlue)
                  Text(
                    text = "No temporary or leftover APK files found. Run Smart Scan from Home to scan storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                  )
                }
              }
            }
          }
        } else if (state.appsLoading) {
          items(5) { SkeletonGlassRow() }
        } else if (filteredApps.isEmpty()) {
          item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Apps, contentDescription = null, tint = glass.accentBlue)
                Text(
                  text = if (searchQuery.isNotBlank()) "No apps matching \"$searchQuery\"." else "No apps found in ${categoryFilter.label}.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = glass.textSecondary
                )
              }
            }
          }
        } else {
          val visiblePkgs = filteredApps.map { it.packageName }.toSet()
          val allAppsSelected = visiblePkgs.isNotEmpty() && visiblePkgs.all { it in selectedPackages }
          item {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${filteredApps.size} app(s)",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                fontWeight = FontWeight.SemiBold
              )
              GlassActionButton(
                text = if (allAppsSelected) "Deselect All" else "Select All",
                isPrimary = false,
                compact = true,
                hapticsEnabled = haptics,
                reduceMotion = reduceMotion,
                onClick = {
                  selectedPackages = if (allAppsSelected) selectedPackages - visiblePkgs else selectedPackages + visiblePkgs
                },
                modifier = Modifier.testTag("select_all_apps_button")
              )
            }
          }
          items(filteredApps, key = { it.packageName }) { app ->
            val isSel = app.packageName in selectedPackages
            AppRowCard(
              app = app,
              selected = isSel,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onToggleSelect = {
                selectedPackages = if (isSel) selectedPackages - app.packageName else selectedPackages + app.packageName
              },
              onOpenDetails = { onOpenAppInfo(app.packageName) },
              onUninstall = { onUninstallApp(app.packageName) }
            )
          }
        }

        item { Spacer(modifier = Modifier.height(100.dp)) }
      }

      // Multi-select Apps / APKs Action Bar
      val activeSelectedApps = state.installedApps.filter { it.packageName in selectedPackages }
      val activeSelectedApks = state.apkMetadata.filter { it.fileItem.uniqueKey in selectedApkKeys }
      AnimatedVisibility(
        visible = (categoryFilter != AppCategoryFilter.TEMP_APKS && activeSelectedApps.isNotEmpty()) ||
          (categoryFilter == AppCategoryFilter.TEMP_APKS && activeSelectedApks.isNotEmpty())
      ) {
        GlassCard(
          elevated = true,
          cornerRadius = 24.dp,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          contentPadding = PaddingValues(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 88.dp)
        ) {
          if (categoryFilter == AppCategoryFilter.TEMP_APKS) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${activeSelectedApks.size} APK(s) • ${FormatUtils.formatBytes(activeSelectedApks.sumOf { it.fileItem.sizeBytes })}",
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TallySpringIconButton(
                  onClick = { selectedApkKeys = emptySet() },
                  icon = Icons.Outlined.Close,
                  contentDescription = "Clear selection",
                  tint = glass.textSecondary,
                  reduceMotion = reduceMotion
                )
                GlassActionButton(
                  text = "Delete Permanently",
                  icon = Icons.Outlined.DeleteForever,
                  isDestructive = true,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = {
                    onDeleteTempApks(activeSelectedApks.map { it.fileItem })
                    selectedApkKeys = emptySet()
                  }
                )
              }
            }
          } else {
            val uninstallable = activeSelectedApps.filter { !it.isSystemApp }.map { it.packageName }
            val cacheSum = activeSelectedApps.sumOf { it.totalReclaimableCacheBytes }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "${activeSelectedApps.size} app(s) • Cache ${FormatUtils.formatBytes(cacheSum)}",
                  style = MaterialTheme.typography.titleSmall,
                  color = glass.textPrimary
                )
                TallySpringIconButton(
                  onClick = { selectedPackages = emptySet() },
                  icon = Icons.Outlined.Close,
                  contentDescription = "Clear selection",
                  tint = glass.textSecondary,
                  reduceMotion = reduceMotion
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassActionButton(
                  text = "Clear Cache",
                  icon = Icons.Outlined.CleaningServices,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = {
                    onClearSelectedCaches(activeSelectedApps)
                    selectedPackages = emptySet()
                  },
                  modifier = Modifier.weight(1f)
                )
                if (uninstallable.isNotEmpty()) {
                  GlassActionButton(
                    text = "Uninstall (${uninstallable.size})",
                    icon = Icons.Outlined.DeleteOutline,
                    isDestructive = true,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = {
                      onUninstallApps(uninstallable)
                      selectedPackages = emptySet()
                    },
                    modifier = Modifier.weight(1f)
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AppRowCard(
  app: InstalledAppInfo,
  selected: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onToggleSelect: () -> Unit,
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
    selected = selected,
    onClick = onToggleSelect,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Checkbox(
        checked = selected,
        onCheckedChange = { onToggleSelect() }
      )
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
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        val kindTag = buildString {
          if (app.isSystemApp) append("System") else append("User")
          if (app.brokenReason != null) append(" • ${app.brokenReason}")
        }
        val lastUsedLabel = app.lastTimeUsedMillis?.takeIf { it > 0L }?.let {
          " • Used ${FormatUtils.formatShortDate(it)}"
        }.orEmpty()
        Text(
          text = "$kindTag • v${app.versionName ?: app.versionCode}$lastUsedLabel",
          style = MaterialTheme.typography.bodySmall,
          color = if (app.isBrokenOrStub) glass.warningAmber else glass.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        if (app.statsAvailable) {
          Text(
            text = "App ${FormatUtils.formatBytes(app.appBytes ?: 0L)} • Data ${FormatUtils.formatBytes(app.dataBytes ?: 0L)} • Cache ${FormatUtils.formatBytes(app.totalReclaimableCacheBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = glass.accentBlue,
            fontWeight = FontWeight.Medium
          )
        } else if (app.accessibleCacheBytes > 0L) {
          Text(
            text = "Removable Cache: ${FormatUtils.formatBytes(app.accessibleCacheBytes)}",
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
            text = "${app.sensitivePermissions.size} sensitive permissions (${app.requestedPermissions.size} total)",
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
