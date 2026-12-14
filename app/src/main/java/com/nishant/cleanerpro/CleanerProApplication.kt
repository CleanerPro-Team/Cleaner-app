package com.nishant.cleanerpro

import android.app.Application
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.nishant.cleanerpro.data.local.CleanerDatabase
import com.nishant.cleanerpro.data.local.CleanerPreferences
import com.nishant.cleanerpro.data.local.CleanerRepository
import com.nishant.cleanerpro.data.remote.FirebaseCloudRepository
import com.nishant.cleanerpro.engine.ApkInspector
import com.nishant.cleanerpro.engine.AppAnalyzerEngine
import com.nishant.cleanerpro.engine.CleanupExecutor
import com.nishant.cleanerpro.engine.DeviceIntelligenceEngine
import com.nishant.cleanerpro.engine.DuplicateAnalyzer
import com.nishant.cleanerpro.engine.FileManagerEngine
import com.nishant.cleanerpro.engine.PermissionChecker
import com.nishant.cleanerpro.engine.PrivacyVaultEngine
import com.nishant.cleanerpro.engine.StorageIntelligenceEngine
import com.nishant.cleanerpro.engine.StorageScannerEngine
import com.nishant.cleanerpro.engine.StorageVolumeInspector

class AppContainer(application: Application) {
  private val database = CleanerDatabase.getInstance(application)
  val preferences = CleanerPreferences(application)
  val firestore: FirebaseFirestore by lazy {
    FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
  }
  val cloudRepository: FirebaseCloudRepository by lazy {
    FirebaseCloudRepository(firestore)
  }

  val repository = CleanerRepository(
    scanDao = database.scanDao(),
    cleanupHistoryDao = database.cleanupHistoryDao(),
    safTreeDao = database.safTreeDao(),
    preferences = preferences,
    storageSnapshotDao = database.storageSnapshotDao(),
    recycleBinDao = database.recycleBinDao(),
    vaultDao = database.vaultDao(),
    favoriteFolderDao = database.favoriteFolderDao(),
    batteryTelemetryDao = database.batteryTelemetryDao(),
    automationAlertDao = database.automationAlertDao(),
    ramTelemetryDao = database.ramTelemetryDao()
  )

  val volumeInspector = StorageVolumeInspector(application)
  val permissionChecker = PermissionChecker(application)
  val scannerEngine = StorageScannerEngine(application)
  val duplicateAnalyzer = DuplicateAnalyzer(application)
  val storageIntelligence = StorageIntelligenceEngine(application)
  val deviceIntelligence = DeviceIntelligenceEngine(application, permissionChecker)
  val fileManager = FileManagerEngine(application, repository)
  val privacyVault = PrivacyVaultEngine(application, repository)
  val apkInspector = ApkInspector(application)
  val appAnalyzerEngine = AppAnalyzerEngine(application, permissionChecker)
  val cleanupExecutor = CleanupExecutor(application, volumeInspector, repository)
}

class CleanerProApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
  }
}
