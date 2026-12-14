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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.nishant.cleanerpro.AppContainer
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.data.remote.isFirebaseConfigured
import com.nishant.cleanerpro.data.remote.signOutFirebase
import com.nishant.cleanerpro.ui.components.CleanupReviewBottomSheet
import com.nishant.cleanerpro.ui.components.CleanupVerificationDialog
import com.nishant.cleanerpro.ui.components.LiquidGlassBackground
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.OriginalPreviewBottomSheet
import com.nishant.cleanerpro.ui.components.SmartScanOrbModal
import com.nishant.cleanerpro.ui.components.rememberSensoryFeedbackController
import com.nishant.cleanerpro.ui.screens.AppLockScreen
import com.nishant.cleanerpro.ui.screens.AuthScreen
import com.nishant.cleanerpro.ui.screens.CleanCategoryFilter
import com.nishant.cleanerpro.ui.screens.CleanScreen
import com.nishant.cleanerpro.ui.screens.DashboardScreen
import com.nishant.cleanerpro.ui.screens.FilesScreen
import com.nishant.cleanerpro.ui.screens.FullHeroOpeningExperience
import com.nishant.cleanerpro.ui.screens.OnboardingFlow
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
  val localSettings by container.preferences.settingsFlow.collectAsStateWithLifecycle(
    initialValue = CleanerSettings()
  )
  val firebaseReady = remember(context) { isFirebaseConfigured(context) }
  val auth = remember(firebaseReady) { if (firebaseReady) Firebase.auth else null }
  var currentUser by remember(auth) { mutableStateOf(auth?.currentUser) }
  DisposableEffect(auth) {
    if (auth == null) {
      onDispose { }
    } else {
      val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        currentUser = firebaseAuth.currentUser
      }
      auth.addAuthStateListener(listener)
      onDispose { auth.removeAuthStateListener(listener) }
    }
  }

  var showSplash by rememberSaveable { mutableStateOf(!skipLaunchSplash) }
  var pendingScanOnSignIn by rememberSaveable { mutableStateOf(false) }

  val preAuthSensory = rememberSensoryFeedbackController(
    hapticsEnabled = localSettings.hapticsEnabled,
    hapticStrength = localSettings.hapticStrength,
    soundEffectsEnabled = localSettings.soundEffectsEnabled,
    soundTheme = localSettings.soundTheme
  )

  CleanerProTheme(themeMode = localSettings.themeMode) {
    val user = currentUser
    if (user == null) {
      val primaryVol = remember { container.volumeInspector.inspectVolumes().firstOrNull() }
      CompositionLocalProvider(LocalSensoryFeedback provides preAuthSensory) {
        LiquidGlassBackground(reduceMotion = localSettings.reduceMotion) {
          if (showSplash) {
            FullHeroOpeningExperience(
              profileName = localSettings.profileName,
              freeStorageBytes = primaryVol?.freeBytes ?: 0L,
              totalStorageBytes = primaryVol?.totalBytes ?: 0L,
              reduceMotion = localSettings.reduceMotion,
              skipIntroSlides = !localSettings.openingAnimationEnabled,
              greetingStyle = localSettings.greetingStyle,
              goalFreeGb = localSettings.storageGoalFreeGb,
              safeJunkBytes = 0L,
              variantSeed = localSettings.launchCount,
              onStartCleaning = { showSplash = false },
              onScanMyPhone = {
                pendingScanOnSignIn = true
                showSplash = false
              }
            )
          } else {
            AuthScreen(
              reduceMotion = localSettings.reduceMotion,
              onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
          }
        }
      }
    } else {
      val uid = user.uid
      key(uid) {
        val viewModel: CleanerViewModel = viewModel(
          key = uid,
          factory = CleanerViewModel.factory(context, container, uid)
        )
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val credentialManager = remember(context) { CredentialManager.create(context) }
        val signOutScope = rememberCoroutineScope()

        LaunchedEffect(uid, pendingScanOnSignIn, state.settings.hasCompletedOnboarding) {
          if (pendingScanOnSignIn && state.settings.hasCompletedOnboarding) {
            pendingScanOnSignIn = false
            viewModel.startDeepScan(quickCleanAfter = false)
          }
        }

        CleanerProShell(
          container = container,
          viewModel = viewModel,
          state = state,
          initialShowSplash = showSplash,
          onSplashDismissed = { showSplash = false },
          onSignOut = {
            signOutFirebase(
              credentialManager = credentialManager,
              scope = signOutScope,
              onSignOutComplete = { currentUser = Firebase.auth.currentUser }
            )
          }
        )
      }
    }
  }
}

@Composable
private fun CleanerProShell(
  container: AppContainer,
  viewModel: CleanerViewModel,
  state: CleanerUiState,
  initialShowSplash: Boolean,
  onSplashDismissed: () -> Unit,
  onSignOut: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: "home"
  val snackbarHostState = remember { SnackbarHostState() }

  var showSplash by rememberSaveable { mutableStateOf(initialShowSplash) }
  var replaySplashRequested by rememberSaveable { mutableStateOf(false) }
  var forceShowOnboarding by rememberSaveable { mutableStateOf(false) }
  var pendingScanAfterOnboarding by rememberSaveable { mutableStateOf(false) }
  var cleanCategoryKey by rememberSaveable { mutableStateOf(CleanCategoryFilter.TOP_PICKS.key) }
  var suiteSectionKey by rememberSaveable { mutableStateOf(SuiteSection.APPS.key) }

  val sensory = rememberSensoryFeedbackController(
    hapticsEnabled = state.settings.hapticsEnabled,
    hapticStrength = state.settings.hapticStrength,
    soundEffectsEnabled = state.settings.soundEffectsEnabled,
    soundTheme = state.settings.soundTheme
  )

  var wasScanning by remember { mutableStateOf(false) }
  LaunchedEffect(state.scanProgress.isScanning, state.scanProgress.phase) {
    val scanningNow = state.scanProgress.isScanning
    if (wasScanning && !scanningNow && state.scanProgress.phase == "Done") {
      sensory.scanComplete()
    }
    wasScanning = scanningNow
  }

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

  CompositionLocalProvider(LocalSensoryFeedback provides sensory) {
    LiquidGlassBackground(reduceMotion = state.settings.reduceMotion) {
      // Hero app opening animation is permanent on every launch (and on Replay from Settings)
      val shouldShowSplash = showSplash || replaySplashRequested
      if (shouldShowSplash) {
        FullHeroOpeningExperience(
          profileName = state.settings.profileName,
          freeStorageBytes = state.freeStorageBytes,
          totalStorageBytes = state.totalStorageBytes,
          reduceMotion = state.settings.reduceMotion,
          skipIntroSlides = !state.settings.openingAnimationEnabled,
          greetingStyle = state.settings.greetingStyle,
          goalFreeGb = state.settings.storageGoalFreeGb,
          safeJunkBytes = state.safeCandidates.sumOf { it.sizeBytes },
          variantSeed = state.settings.launchCount,
          onStartCleaning = {
            showSplash = false
            replaySplashRequested = false
            onSplashDismissed()
          },
          onScanMyPhone = {
            showSplash = false
            replaySplashRequested = false
            onSplashDismissed()
            if (state.settings.hasCompletedOnboarding && !forceShowOnboarding) {
              viewModel.startDeepScan(quickCleanAfter = false)
            } else {
              pendingScanAfterOnboarding = true
            }
          }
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
          if (pendingScanAfterOnboarding) {
            pendingScanAfterOnboarding = false
            viewModel.startDeepScan(quickCleanAfter = false)
          }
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
          contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
          snackbarHost = {
            SnackbarHost(
              hostState = snackbarHostState,
              modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = if (isExpandedWidth) 12.dp else 86.dp)
            )
          }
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
                    onSetHapticStrength = viewModel::setHapticStrength,
                    onSetSoundEffectsEnabled = viewModel::setSoundEffectsEnabled,
                    onSetSoundTheme = viewModel::setSoundTheme,
                    onSetOpeningAnimationEnabled = viewModel::setOpeningAnimationEnabled,
                    onSetGreetingStyle = viewModel::setGreetingStyle,
                    onSetReduceMotion = viewModel::setReduceMotion,
                    onToggleReminders = viewModel::setRemindersEnabled,
                    onSetReminderIntervalDays = viewModel::setReminderIntervalDays,
                    onSetReminderTime = viewModel::setReminderTime,
                    onSendTestNotification = viewModel::sendTestReminderNotification,
                    onSetLargeFileThresholdMb = viewModel::setLargeFileThresholdMb,
                    onSetOldDownloadDays = viewModel::setOldDownloadDays,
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
                    onReopenOnboarding = { forceShowOnboarding = true },
                    onReplayOpeningAnimation = { replaySplashRequested = true },
                    onSyncCloudNow = viewModel::syncCloudProfileNow,
                    onSignOut = onSignOut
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
                    .padding(horizontal = 16.dp, vertical = 10.dp)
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
        soundTheme = state.settings.soundTheme,
        reduceMotion = state.settings.reduceMotion,
        onDismiss = viewModel::dismissCleanupResult
      )
    }
  }
}

@Composable
private fun GlassFloatingBottomBar(
  currentRoute: String,
  onNavigate: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val shape = RoundedCornerShape(24.dp)
  Surface(
    modifier = modifier
      .widthIn(max = 520.dp)
      .fillMaxWidth()
      .height(68.dp)
      .shadow(10.dp, shape, ambientColor = Color(0x18000000)),
    shape = shape,
    color = glass.glassNav,
    border = BorderStroke(glass.borderWidth, glass.hairlineStrong)
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      TopDestinations.forEach { dest ->
        val isSelected = currentRoute == dest.route
        val activeAccent = if (dest.route == "clean") glass.accentCoral else glass.accentBlue
        val pillBg by animateColorAsState(
          targetValue = if (isSelected) {
            activeAccent.copy(alpha = if (glass.isDark) 0.22f else 0.13f)
          } else {
            Color.Transparent
          },
          animationSpec = spring(dampingRatio = 0.85f, stiffness = 350f),
          label = "nav_pill_${dest.route}"
        )
        val contentTint by animateColorAsState(
          targetValue = if (isSelected) activeAccent else glass.textTertiary,
          animationSpec = spring(dampingRatio = 0.85f, stiffness = 350f),
          label = "nav_tint_${dest.route}"
        )
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val tabScale by animateFloatAsState(
          targetValue = when {
            isPressed -> 0.93f
            isSelected -> 1.04f
            else -> 1f
          },
          animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
          label = "nav_scale_${dest.route}"
        )

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 6.dp)
            .graphicsLayer {
              scaleX = tabScale
              scaleY = tabScale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(pillBg)
            .then(
              if (isSelected) {
                Modifier.border(1.25.dp, activeAccent.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
              } else {
                Modifier
              }
            )
            .clickable(
              interactionSource = interactionSource,
              indication = ripple(bounded = true),
              role = Role.Tab,
              onClick = {
                sensory?.nav()
                onNavigate(dest.route)
              }
            )
            .semantics {
              selected = isSelected
            }
            .testTag("nav_${dest.route}"),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            modifier = Modifier.padding(horizontal = 4.dp)
          ) {
            Icon(
              imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
              contentDescription = dest.label,
              tint = contentTint,
              modifier = Modifier.size(22.dp)
            )
            Text(
              text = dest.label,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
              ),
              color = contentTint,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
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
  val sensory = LocalSensoryFeedback.current
  Surface(
    modifier = Modifier
      .fillMaxHeight()
      .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
    shape = RoundedCornerShape(24.dp),
    color = glass.glassNav,
    border = BorderStroke(glass.borderWidth, glass.hairlineStrong)
  ) {
    NavigationRail(
      containerColor = Color.Transparent,
      modifier = Modifier
        .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
        .padding(vertical = 8.dp)
    ) {
      Column(
        modifier = Modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        TopDestinations.forEach { dest ->
          val selected = currentRoute == dest.route
          NavigationRailItem(
            selected = selected,
            onClick = {
              sensory?.nav()
              onNavigate(dest.route)
            },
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
                maxLines = 1,
                softWrap = false
              )
            },
            modifier = Modifier.testTag("rail_${dest.route}")
          )
        }
      }
    }
  }
}
