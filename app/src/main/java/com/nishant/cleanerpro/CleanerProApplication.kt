package com.nishant.cleanerpro

import android.app.Application
import com.nishant.cleanerpro.data.local.CleanerDatabase
import com.nishant.cleanerpro.data.local.CleanerPreferences
import com.nishant.cleanerpro.data.local.CleanerRepository
import com.nishant.cleanerpro.engine.ApkInspector
import com.nishant.cleanerpro.engine.AppAnalyzerEngine
import com.nishant.cleanerpro.engine.CleanerAiAssistant
import com.nishant.cleanerpro.engine.CleanupExecutor
import com.nishant.cleanerpro.engine.DuplicateAnalyzer
import com.nishant.cleanerpro.engine.PermissionChecker
import com.nishant.cleanerpro.engine.StorageScannerEngine
import com.nishant.cleanerpro.engine.StorageVolumeInspector

class AppContainer(application: Application) {
  private val database = CleanerDatabase.getInstance(application)
  private val preferences = CleanerPreferences(application)

  val repository = CleanerRepository(
    scanDao = database.scanDao(),
    cleanupHistoryDao = database.cleanupHistoryDao(),
    safTreeDao = database.safTreeDao(),
    preferences = preferences
  )

  val volumeInspector = StorageVolumeInspector(application)
  val permissionChecker = PermissionChecker(application)
  val scannerEngine = StorageScannerEngine(application)
  val duplicateAnalyzer = DuplicateAnalyzer(application)
  val apkInspector = ApkInspector(application)
  val appAnalyzerEngine = AppAnalyzerEngine(application, permissionChecker)
  val cleanupExecutor = CleanupExecutor(application, volumeInspector, repository)
  val aiAssistant = CleanerAiAssistant()
}

class CleanerProApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
  }
}
