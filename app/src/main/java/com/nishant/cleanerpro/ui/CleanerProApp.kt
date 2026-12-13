package com.nishant.cleanerpro.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nishant.cleanerpro.AppContainer
import com.nishant.cleanerpro.ui.components.CleanupReviewBottomSheet
import com.nishant.cleanerpro.ui.components.CleanupVerificationDialog
import com.nishant.cleanerpro.ui.components.LiquidGlassBackground
import com.nishant.cleanerpro.ui.components.OriginalPreviewBottomSheet
import com.nishant.cleanerpro.ui.components.SmartScanOrbModal
import com.nishant.cleanerpro.ui.screens.AiAssistantScreen
import com.nishant.cleanerpro.ui.screens.AppLockScreen
import com.nishant.cleanerpro.ui.screens.CleanCategoryFilter
import com.nishant.cleanerpro.ui.screens.CleanScreen
import com.nishant.cleanerpro.ui.screens.DashboardScreen
import com.nishant.cleanerpro.ui.screens.FilesScreen
import com.nishant.cleanerpro.ui.screens.OnboardingFlow
import com.nishant.cleanerpro.ui.screens.QuickLaunchSplash
import com.nishant.cleanerpro.ui.screens.SettingsScreen
import com.nishant.cleanerpro.ui.screens.SuiteHubScreen
import com.nishant.cleanerpro.ui.screens.SuiteSection
import com.nishant.cleanerpro.ui.theme.CleanerProTheme
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.launch

private data class NavDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
)

private val TopDestinations = listOf(
  NavDestination("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
  NavDestination("clean", "Clean", Icons.Filled.CleaningServices, Icons.Outlined.CleaningServices),
  NavDestination("files", "Files", Icons.Filled.Folder, Icons.Outlined.Folder),
  NavDestination("apps", "Suite", Icons.Filled.DashboardCustomize, Icons.Outlined.DashboardCustomize),
  NavDestination("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun CleanerProApp(
  container: AppContainer,
  skipLaunchSplash: Boolean = false
) {
  val context = LocalContext.current
  val viewModel: CleanerViewModel = viewModel(
    factory = CleanerViewModel.factory(context, container)
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  CleanerProTheme(themeMode = state.settings.themeMode) {
    CleanerProShell(
      container = container,
      viewModel = viewModel,
      state = state,
      skipLaunchSplash = skipLaunchSplash
    )
  }
}

@Composable
private fun CleanerProShell(
  container: AppContainer,
  viewModel: CleanerViewModel,
  state: CleanerUiState,
  skipLaunchSplash: Boolean
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: "home"
  val snackbarHostState = remember { SnackbarHostState() }

  var showSplash by rememberSaveable { mutableStateOf(!skipLaunchSplash) }
  var forceShowOnboarding by rememberSaveable { mutableStateOf(false) }
  var cleanCategoryKey by rememberSaveable { mutableStateOf(CleanCategoryFilter.TOP_PICKS.key) }
  var suiteSectionKey by rememberSaveable { mutableStateOf(SuiteSection.APPS.key) }

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    viewModel.refreshEnvironment()
  }

  LaunchedEffect(state.statusBanner) {
    val msg = state.statusBanner ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.dismissBanner()
  }

  fun handleSafTreeUriResult(uri: Uri?) {
    if (uri == null) return
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
    val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
    val label = docId?.substringAfter(':', docId)?.ifBlank { "Selected Folder" } ?: "Selected Folder"
    viewModel.registerSafTree(uri, label)
  }

  val safLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree()
  ) { uri: Uri? ->
    handleSafTreeUriResult(uri)
  }

  val sdCardSafLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      handleSafTreeUriResult(result.data?.data)
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
  ) { uris ->
    if (uris.isNotEmpty()) {
      viewModel.inspectPhotoPickerUris(uris)
    }
  }

  val mediaOrLegacyStorageLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { _ ->
    viewModel.refreshEnvironment()
  }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    viewModel.refreshEnvironment()
    if (granted) {
      viewModel.setRemindersEnabled(true)
    }
  }

  val mediaDeleteSenderLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartIntentSenderForResult()
  ) { result ->
    viewModel.onMediaDeleteConfirmationResult(approved = result.resultCode == Activity.RESULT_OK)
  }

  val vaultPickFileLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      viewModel.lockPickedUriInVault(uri)
    }
  }

  val exportBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri: Uri? ->
    if (uri != null) {
      viewModel.exportBackupJson(uri)
    }
  }

  val importBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      viewModel.importBackupJson(uri)
    }
  }

  LaunchedEffect(state.pendingMediaConfirmation) {
    val req = state.pendingMediaConfirmation ?: return@LaunchedEffect
    runCatching {
      mediaDeleteSenderLauncher.launch(
        IntentSenderRequest.Builder(req.pendingIntent.intentSender).build()
      )
    }.onFailure { t ->
      viewModel.onMediaDeleteLaunchFailed(t.localizedMessage)
    }
  }

  fun requestStoragePermission() {
    if (state.permissions.isAllFilesAccessSupported) {
      val opened = container.permissionChecker.launchAllFilesAccessSettings()
      if (!opened) {
        viewModel.postBannerMessage("Could not open Android All Files settings on this device")
      }
    } else {
      mediaOrLegacyStorageLauncher.launch(container.permissionChecker.requiredRuntimeMediaPermissions())
    }
  }

  fun requestMediaAccess() {
    mediaOrLegacyStorageLauncher.launch(container.permissionChecker.requiredRuntimeMediaPermissions())
  }

  fun openSafeSafPicker() {
    safLauncher.launch(container.permissionChecker.buildSafeSafInitialUri())
  }

  fun openSdCardSafPicker() {
    val sdIntent = container.permissionChecker.buildRemovableVolumeSafIntent()
    if (sdIntent != null) {
      runCatching { sdCardSafLauncher.launch(sdIntent) }
        .onFailure { openSafeSafPicker() }
    } else {
      viewModel.postBannerMessage("No removable SD card detected on this device")
    }
  }

  fun requestNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  fun requestUsageAccess() {
    runCatching {
      context.startActivity(container.permissionChecker.buildUsageAccessSettingsIntent())
    }
  }

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo("home") { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  LiquidGlassBackground(reduceMotion = state.settings.reduceMotion) {
    if (showSplash) {
      QuickLaunchSplash(
        profileName = state.settings.profileName,
        freeStorageBytes = state.freeStorageBytes,
        totalStorageBytes = state.totalStorageBytes,
        reduceMotion = state.settings.reduceMotion,
        onFinished = { showSplash = false }
      )
    } else if (!state.settings.hasCompletedOnboarding || forceShowOnboarding) {
      OnboardingFlow(
        settings = state.settings,
        permissions = state.permissions,
        reduceMotion = state.settings.reduceMotion,
        onSaveLocalAccount = viewModel::saveLocalAccount,
        onRequestStorageAccess = ::requestStoragePermission,
        onRequestMediaAccess = ::requestMediaAccess,
        onAddFolder = ::openSafeSafPicker,
        onAddSdCard = ::openSdCardSafPicker,
        onRequestNotifications = ::requestNotificationPermission,
        onRequestUsageAccess = ::requestUsageAccess,
        onFinish = {
          forceShowOnboarding = false
          viewModel.completeOnboarding()
        }
      )
    } else if (state.settings.appLockEnabled && !state.isAppUnlocked) {
      AppLockScreen(
        profileName = state.settings.profileName,
        onVerifyPin = viewModel::unlockWithPin
      )
    } else {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 600.dp

        Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding)
          ) {
            if (isExpandedWidth) {
              GlassNavRail(
                currentRoute = currentRoute,
                onNavigate = ::navigateTopLevel
              )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
              NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.fillMaxSize()
              ) {
                composable("home") {
                  DashboardScreen(
                    state = state,
                    isExpandedWidth = isExpandedWidth,
                    onStartDeepScan = { viewModel.startDeepScan(quickCleanAfter = false) },
                    onQuickCleanSafe = viewModel::quickCleanSafeNow,
                    onOpenCleanCategory = { categoryKey ->
                      cleanCategoryKey = categoryKey
                      navigateTopLevel("clean")
                    },
                    onOpenFiles = { navigateTopLevel("files") },
                    onOpenSuiteSection = { sectionKey ->
                      suiteSectionKey = sectionKey
                      navigateTopLevel("apps")
                    },
                    onOpenAiAssistant = { navigateTopLevel("assistant") },
                    onOpenSettings = { navigateTopLevel("settings") }
                  )
                }
                composable("clean") {
                  CleanScreen(
                    state = state,
                    activeCategoryKey = cleanCategoryKey,
                    onSelectCategoryKey = { cleanCategoryKey = it },
                    isExpandedWidth = isExpandedWidth,
                    onToggleSelect = viewModel::toggleSelection,
                    onSelectItems = viewModel::selectItems,
                    onSelectAllSafe = viewModel::selectSafeCandidates,
                    onQuickCleanSafe = viewModel::quickCleanSafeNow,
                    onSelectDuplicateExtras = viewModel::selectDuplicateExtrasInGroup,
                    onSelectSimilarExtras = viewModel::selectSimilarExtrasInGroup,
                    onSelectAllDuplicateExtras = viewModel::selectAllDuplicateExtras,
                    onClearSelection = viewModel::clearSelection,
                    onPreviewItem = viewModel::openPreview,
                    onReviewCleanup = viewModel::requestCleanupReview,
                    onMoveToTrash = viewModel::moveIndexedItemsToTrash,
                    onRestoreTrashItem = viewModel::restoreTrashItem,
                    onPurgeTrashItem = viewModel::purgeTrashItem,
                    onEmptyRecycleBin = viewModel::emptyRecycleBin,
                    onSetLargeThresholdMb = viewModel::setLargeFileThresholdMb,
                    onLaunchPhotoPicker = {
                      photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                      )
                    },
                    onStartDeepScan = { viewModel.startDeepScan(quickCleanAfter = false) }
                  )
                }
                composable("files") {
                  FilesScreen(
                    state = state,
                    isExpandedWidth = isExpandedWidth,
                    onBrowsePath = viewModel::loadPanePath,
                    onBrowseSafTree = viewModel::loadPaneSafTree,
                    onNavigateUp = viewModel::navigatePaneUp,
                    onToggleSelect = viewModel::togglePaneEntrySelection,
                    onClearSelection = viewModel::clearPaneSelection,
                    onCreateFolder = viewModel::createFolderInPane,
                    onRenameEntry = viewModel::renameFileEntry,
                    onBatchRenameSelected = viewModel::batchRenamePaneSelected,
                    onCopyOrMoveBetweenPanes = viewModel::copyOrMoveSelectedBetweenPanes,
                    onMoveSelectedToTrash = viewModel::movePaneSelectedToTrash,
                    onCompressSelectedToZip = viewModel::compressPaneSelectedToZip,
                    onInspectArchive = viewModel::inspectArchiveEntry,
                    onExtractArchive = viewModel::extractArchiveEntry,
                    onDismissArchiveInspect = viewModel::dismissArchiveInspect,
                    onToggleFavoriteFolder = viewModel::toggleFavoriteFolder,
                    onLockEntryInVault = viewModel::lockFileEntryInVault,
                    onOpenEntryExternal = { entry ->
                      val intent = container.fileManager.buildOpenIntent(entry)
                      if (intent != null) {
                        runCatching { context.startActivity(Intent.createChooser(intent, entry.name)) }
                      }
                    },
                    onShareEntry = { entry ->
                      val intent = container.fileManager.buildShareIntent(entry)
                      if (intent != null) {
                        runCatching { context.startActivity(Intent.createChooser(intent, "Share ${entry.name}")) }
                      }
                    },
                    onSetDualPane = viewModel::setDualPaneFiles,
                    onSetGridMode = viewModel::setFileGridMode,
                    onAddSafFolder = ::openSafeSafPicker
                  )
                }
                composable("assistant") {
                  AiAssistantScreen(
                    state = state,
                    isExpandedWidth = isExpandedWidth,
                    onSendMessage = viewModel::sendAiMessage,
                    onRetryLast = viewModel::retryLastAiMessage,
                    onClearChat = viewModel::clearAiChat,
                    onQuickCleanSafe = viewModel::quickCleanSafeNow,
                    onStartDeepScan = { viewModel.startDeepScan(quickCleanAfter = false) },
                    onOpenCleanCategory = { categoryKey ->
                      cleanCategoryKey = categoryKey
                      navigateTopLevel("clean")
                    },
                    onPreviewItem = viewModel::openPreview
                  )
                }
                composable("apps") {
                  SuiteHubScreen(
                    state = state,
                    activeSectionKey = suiteSectionKey,
                    onSelectSectionKey = { suiteSectionKey = it },
                    isExpandedWidth = isExpandedWidth,
                    onLoadApps = { viewModel.loadInstalledApps(forceRefresh = true) },
                    onToggleSystemApps = viewModel::toggleShowSystemApps,
                    onOpenAppInfo = { pkg ->
                      runCatching {
                        context.startActivity(container.appAnalyzerEngine.buildAppDetailsIntent(pkg))
                      }
                    },
                    onUninstallApp = { pkg ->
                      runCatching {
                        context.startActivity(container.appAnalyzerEngine.buildUninstallIntent(pkg))
                      }
                    },
                    onRequestUsageAccess = ::requestUsageAccess,
                    onRefreshDeviceIntel = viewModel::refreshDeviceIntelligence,
                    onAddFileToVault = { vaultPickFileLauncher.launch(arrayOf("*/*")) },
                    onPreviewVaultItem = { vaultItem ->
                      scope.launch {
                        container.privacyVault.decryptToPreviewIntent(vaultItem)
                          .onSuccess { intent ->
                            runCatching { context.startActivity(Intent.createChooser(intent, vaultItem.originalName)) }
                          }
                          .onFailure { err ->
                            viewModel.postBannerMessage(err.localizedMessage ?: "Could not preview vault item")
                          }
                      }
                    },
                    onRestoreVaultItem = viewModel::restoreVaultItem,
                    onDeleteVaultItem = viewModel::deleteVaultItem,
                    onSetAppLockPin = viewModel::setAppLockPin,
                    onDisableAppLock = viewModel::disableAppLock,
                    onClearClipboard = viewModel::clearClipboardSafely,
                    onRunAutomationNow = viewModel::runAutomationCheckNow,
                    onMarkAlertsRead = viewModel::markAutomationAlertsRead,
                    onToggleBatteryFriendly = viewModel::setBatteryFriendlyScheduling,
                    onToggleWeeklyReport = viewModel::setWeeklyReportEnabled,
                    onToggleLargeFileAlert = viewModel::setLargeFileAlertEnabled,
                    onToggleDuplicateReminder = viewModel::setDuplicateReminderEnabled,
                    onToggleDownloadsMonitor = viewModel::setDownloadsMonitorEnabled,
                    onExportBackup = { exportBackupLauncher.launch("cleaner_pro_backup.json") },
                    onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
                  )
                }
                composable("settings") {
                  SettingsScreen(
                    state = state,
                    isExpandedWidth = isExpandedWidth,
                    onSaveLocalAccount = viewModel::saveLocalAccount,
                    onClearLocalAccount = viewModel::clearLocalAccount,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetHapticsEnabled = viewModel::setHapticsEnabled,
                    onSetSoundEffectsEnabled = viewModel::setSoundEffectsEnabled,
                    onSetReduceMotion = viewModel::setReduceMotion,
                    onToggleReminders = viewModel::setRemindersEnabled,
                    onSetReminderIntervalDays = viewModel::setReminderIntervalDays,
                    onSendTestNotification = viewModel::sendTestReminderNotification,
                    onSetScreenshotAgeDays = viewModel::setScreenshotAgeDays,
                    onToggleIncludeEmptyDirs = viewModel::setIncludeEmptyDirs,
                    onAddSafFolder = ::openSafeSafPicker,
                    onAddSdCard = ::openSdCardSafPicker,
                    onRemoveSafFolder = viewModel::removeSafTree,
                    onRequestStorageAccess = ::requestStoragePermission,
                    onRequestUsageAccess = ::requestUsageAccess,
                    onRequestNotificationPermission = ::requestNotificationPermission,
                    onExportBackup = { exportBackupLauncher.launch("cleaner_pro_backup.json") },
                    onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    onClearLocalHistory = viewModel::clearAllLocalHistory,
                    onReopenOnboarding = { forceShowOnboarding = true }
                  )
                }
              }

              if (!isExpandedWidth) {
                GlassFloatingBottomBar(
                  currentRoute = currentRoute,
                  onNavigate = ::navigateTopLevel,
                  modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                )
              }
            }
          }
        }
      }
    }

    // Full-screen Smart Scan Orb Modal
    AnimatedVisibility(
      visible = state.scanProgress.isScanning,
      enter = fadeIn() + slideInVertically { it / 8 },
      exit = fadeOut() + slideOutVertically { it / 8 }
    ) {
      SmartScanOrbModal(
        progress = state.scanProgress,
        reduceMotion = state.settings.reduceMotion,
        onCancel = viewModel::cancelScan
      )
    }
  }

  state.previewItem?.let { item ->
    OriginalPreviewBottomSheet(
      item = item,
      onDismiss = viewModel::closePreview,
      onDelete = { toDelete -> viewModel.requestCleanupReview(listOf(toDelete)) }
    )
  }

  state.pendingDeletionItems?.let { items ->
    CleanupReviewBottomSheet(
      items = items,
      onDismiss = viewModel::dismissCleanupReview,
      onConfirm = { allowProtected -> viewModel.confirmAndExecuteCleanup(allowProtected) }
    )
  }

  state.lastCleanupResult?.let { result ->
    CleanupVerificationDialog(
      result = result,
      hapticsEnabled = state.settings.hapticsEnabled,
      soundEffectsEnabled = state.settings.soundEffectsEnabled,
      reduceMotion = state.settings.reduceMotion,
      onDismiss = viewModel::dismissCleanupResult
    )
  }
}

@Composable
private fun GlassFloatingBottomBar(
  currentRoute: String,
  onNavigate: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val shape = RoundedCornerShape(32.dp)
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .shadow(14.dp, shape, ambientColor = Color(0x16111114)),
    shape = shape,
    color = glass.glassNav,
    border = BorderStroke(1.dp, glass.hairline)
  ) {
    NavigationBar(
      containerColor = Color.Transparent,
      tonalElevation = 0.dp,
      windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
      TopDestinations.forEach { dest ->
        val selected = currentRoute == dest.route
        NavigationBarItem(
          selected = selected,
          onClick = { onNavigate(dest.route) },
          icon = {
            Icon(
              imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
              contentDescription = dest.label,
              tint = if (selected) glass.accentBlue else glass.textTertiary
            )
          },
          label = {
            Text(
              text = dest.label,
              color = if (selected) glass.accentBlue else glass.textTertiary,
              maxLines = 1
            )
          },
          modifier = Modifier.testTag("nav_${dest.route}")
        )
      }
    }
  }
}

@Composable
private fun GlassNavRail(
  currentRoute: String,
  onNavigate: (String) -> Unit
) {
  val glass = LocalGlassTokens.current
  Surface(
    modifier = Modifier
      .fillMaxHeight()
      .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
    shape = RoundedCornerShape(28.dp),
    color = glass.glassNav,
    border = BorderStroke(1.dp, glass.hairline)
  ) {
    NavigationRail(
      containerColor = Color.Transparent,
      modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0))
    ) {
      TopDestinations.forEach { dest ->
        val selected = currentRoute == dest.route
        NavigationRailItem(
          selected = selected,
          onClick = { onNavigate(dest.route) },
          icon = {
            Icon(
              imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
              contentDescription = dest.label,
              tint = if (selected) glass.accentBlue else glass.textTertiary
            )
          },
          label = {
            Text(
              text = dest.label,
              color = if (selected) glass.accentBlue else glass.textTertiary
            )
          },
          modifier = Modifier.testTag("rail_${dest.route}")
        )
      }
    }
  }
}
