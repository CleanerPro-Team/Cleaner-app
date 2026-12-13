package com.nishant.cleanerpro.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.nishant.cleanerpro.ui.screens.AccessAnalyticsScreen
import com.nishant.cleanerpro.ui.screens.AppsScreen
import com.nishant.cleanerpro.ui.screens.CleanScreen
import com.nishant.cleanerpro.ui.screens.DashboardScreen
import com.nishant.cleanerpro.ui.screens.InspectScreen
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

private data class NavDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
)

private val TopDestinations = listOf(
  NavDestination("dashboard", "Overview", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
  NavDestination("clean", "Clean", Icons.Filled.CleaningServices, Icons.Outlined.CleaningServices),
  NavDestination("inspect", "Inspect", Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy),
  NavDestination("apps", "Apps", Icons.Filled.Apps, Icons.Outlined.Apps),
  NavDestination("access", "Access", Icons.Filled.Shield, Icons.Outlined.Shield)
)

@Composable
fun CleanerProApp(container: AppContainer) {
  val context = LocalContext.current
  val viewModel: CleanerViewModel = viewModel(
    factory = CleanerViewModel.factory(context, container)
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: "dashboard"
  val snackbarHostState = remember { SnackbarHostState() }

  var inspectTab by rememberSaveable { mutableIntStateOf(0) }
  var pendingProtectedOverride by remember { mutableStateOf(false) }

  // Refresh real permissions & storage volumes whenever user returns from System Settings
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    viewModel.refreshEnvironment()
  }

  LaunchedEffect(state.statusBanner) {
    val msg = state.statusBanner ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.dismissBanner()
  }

  val safLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree()
  ) { uri: Uri? ->
    if (uri != null) {
      val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
      runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
      val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
      val label = docId?.substringAfter(':', docId)?.ifBlank { "Granted Folder" } ?: "Granted Folder"
      viewModel.registerSafTree(uri, label)
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
  ) { uris ->
    if (uris.isNotEmpty()) {
      viewModel.inspectPhotoPickerUris(uris)
    }
  }

  val legacyStorageLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { _ ->
    viewModel.refreshEnvironment()
  }

  val mediaDeleteSenderLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartIntentSenderForResult()
  ) { result ->
    viewModel.onMediaDeleteConfirmationResult(
      approved = result.resultCode == Activity.RESULT_OK,
      allowProtectedOverride = pendingProtectedOverride
    )
  }

  LaunchedEffect(state.pendingMediaConfirmation) {
    val req = state.pendingMediaConfirmation ?: return@LaunchedEffect
    mediaDeleteSenderLauncher.launch(
      IntentSenderRequest.Builder(req.pendingIntent.intentSender).build()
    )
  }

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo("dashboard") { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  LiquidGlassBackground {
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
              startDestination = "dashboard",
              modifier = Modifier.fillMaxSize()
            ) {
              composable("dashboard") {
                DashboardScreen(
                  state = state,
                  isExpandedWidth = isExpandedWidth,
                  onStartDeepScan = viewModel::startDeepScan,
                  onCancelScan = viewModel::cancelScan,
                  onNavigateToClean = { navigateTopLevel("clean") },
                  onNavigateToInspect = { tab ->
                    inspectTab = tab
                    navigateTopLevel("inspect")
                  },
                  onNavigateToApps = { navigateTopLevel("apps") },
                  onNavigateToPermissions = { navigateTopLevel("access") }
                )
              }
              composable("clean") {
                CleanScreen(
                  state = state,
                  isExpandedWidth = isExpandedWidth,
                  onToggleSelect = viewModel::toggleSelection,
                  onSelectAllSafe = viewModel::selectSafeCandidates,
                  onClearSelection = viewModel::clearSelection,
                  onReviewCleanup = viewModel::requestCleanupReview,
                  onStartDeepScan = viewModel::startDeepScan
                )
              }
              composable("inspect") {
                InspectScreen(
                  state = state,
                  selectedTab = inspectTab,
                  onSelectTab = { inspectTab = it },
                  isExpandedWidth = isExpandedWidth,
                  onToggleSelect = viewModel::toggleSelection,
                  onSelectDuplicateExtras = viewModel::selectDuplicateExtrasInGroup,
                  onClearSelection = viewModel::clearSelection,
                  onReviewCleanup = viewModel::requestCleanupReview,
                  onSetLargeThresholdMb = viewModel::setLargeFileThresholdMb,
                  onLaunchPhotoPicker = {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                  }
                )
              }
              composable("apps") {
                AppsScreen(
                  state = state,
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
                  onNavigateToPermissions = { navigateTopLevel("access") }
                )
              }
              composable("access") {
                AccessAnalyticsScreen(
                  state = state,
                  isExpandedWidth = isExpandedWidth,
                  onAddSafFolder = { safLauncher.launch(null) },
                  onRemoveSafFolder = viewModel::removeSafTree,
                  onRequestAllFilesAccess = {
                    runCatching {
                      context.startActivity(container.permissionChecker.buildAllFilesSettingsIntent())
                    }
                  },
                  onRequestLegacyStorage = {
                    legacyStorageLauncher.launch(
                      arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                      )
                    )
                  },
                  onRequestUsageAccess = {
                    runCatching {
                      context.startActivity(container.permissionChecker.buildUsageAccessSettingsIntent())
                    }
                  },
                  onOpenAppSettings = {
                    runCatching {
                      context.startActivity(container.permissionChecker.buildAppSettingsIntent())
                    }
                  },
                  onToggleIncludeEmptyDirs = viewModel::setIncludeEmptyDirs,
                  onClearLocalHistory = viewModel::clearAllLocalHistory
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

  state.pendingDeletionItems?.let { items ->
    CleanupReviewBottomSheet(
      items = items,
      onDismiss = viewModel::dismissCleanupReview,
      onConfirm = { allowProtected ->
        pendingProtectedOverride = allowProtected
        viewModel.confirmAndExecuteCleanup(allowProtected)
      }
    )
  }

  state.lastCleanupResult?.let { result ->
    CleanupVerificationDialog(
      result = result,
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
  val shape = RoundedCornerShape(28.dp)
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .shadow(12.dp, shape, ambientColor = Color(0x1F0F172A)),
    shape = shape,
    color = glass.glassSurfaceElevated,
    border = BorderStroke(1.dp, glass.glassBorderOuter)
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
              contentDescription = dest.label
            )
          },
          label = { Text(dest.label, maxLines = 1) },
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
    shape = RoundedCornerShape(26.dp),
    color = glass.glassSurfaceElevated,
    border = BorderStroke(1.dp, glass.glassBorderOuter)
  ) {
    NavigationRail(
      containerColor = Color.Transparent,
      modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0))
    ) {
      Row(modifier = Modifier.padding(vertical = 8.dp)) {}
      TopDestinations.forEach { dest ->
        val selected = currentRoute == dest.route
        NavigationRailItem(
          selected = selected,
          onClick = { onNavigate(dest.route) },
          icon = {
            Icon(
              imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
              contentDescription = dest.label
            )
          },
          label = { Text(dest.label) },
          modifier = Modifier.testTag("rail_${dest.route}")
        )
      }
    }
  }
}
