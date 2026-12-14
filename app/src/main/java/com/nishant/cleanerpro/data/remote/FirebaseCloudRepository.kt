package com.nishant.cleanerpro.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseCloudRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must sign in before accessing cloud sync.")
  }

  fun observeUserProfile(userId: String): Flow<UserCloudProfile?> = flow {
    if (userId.isBlank()) {
      emit(null)
      return@flow
    }
    val path = "users/$userId"
    emitAll(
      db.collection("users").document(userId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              UserCloudProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeCleanupLogs(userId: String): Flow<List<CloudCleanupLog>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "users/$userId/cleanupLogs"
    emitAll(
      db.collection("users").document(userId)
        .collection("cleanupLogs")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(25)
        .snapshots()
        .map { querySnapshot ->
          querySnapshot.toObjects(
            CloudCleanupLog::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun syncUserProfile(
    displayName: String,
    email: String?,
    phoneNumber: String?,
    authProvider: String,
    deviceLabel: String,
    avatarId: Int,
    storageGoalFreeGb: Int,
    themeMode: String,
    greetingStyle: String,
    largeFileThresholdMb: Long
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path

      val normalizedName = displayName.trim().take(60)
      val normalizedEmail = email?.trim()?.takeIf { it.length in 3..160 }
      val normalizedPhone = phoneNumber?.trim()?.takeIf { it.length in 6..32 }
      val normalizedProvider = if (authProvider == "phone") "phone" else "google"
      val normalizedDevice = deviceLabel.trim().ifBlank { "My Phone" }.take(40)
      val normalizedAvatar = avatarId.coerceIn(0, 5).toLong()
      val normalizedGoal = storageGoalFreeGb.coerceIn(2, 64).toLong()
      val normalizedTheme = if (themeMode in listOf("LIGHT", "DARK", "SYSTEM")) themeMode else "LIGHT"
      val normalizedGreeting = greetingStyle.trim().ifBlank { "ADAPTIVE" }.take(32)
      val normalizedThreshold = largeFileThresholdMb.coerceIn(5L, 2048L)

      val existingSnap = docRef.get().await()
      if (!existingSnap.exists()) {
        val createPayload = buildMap<String, Any> {
          put("userId", uid)
          put("displayName", normalizedName)
          normalizedEmail?.let { put("email", it) }
          normalizedPhone?.let { put("phoneNumber", it) }
          put("authProvider", normalizedProvider)
          put("deviceLabel", normalizedDevice)
          put("avatarId", normalizedAvatar)
          put("storageGoalFreeGb", normalizedGoal)
          put("themeMode", normalizedTheme)
          put("greetingStyle", normalizedGreeting)
          put("largeFileThresholdMb", normalizedThreshold)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(createPayload).await()
      } else {
        val updatePayload = buildMap<String, Any> {
          put("displayName", normalizedName)
          normalizedEmail?.let { put("email", it) }
          normalizedPhone?.let { put("phoneNumber", it) }
          put("authProvider", normalizedProvider)
          put("deviceLabel", normalizedDevice)
          put("avatarId", normalizedAvatar)
          put("storageGoalFreeGb", normalizedGoal)
          put("themeMode", normalizedTheme)
          put("greetingStyle", normalizedGreeting)
          put("largeFileThresholdMb", normalizedThreshold)
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.update(updatePayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordCleanupLog(
    deviceLabel: String,
    categorySummary: String,
    deletedCount: Int,
    reclaimedBytes: Long
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cleanupLogs"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
        .collection("cleanupLogs")
        .document()
      docPath = docRef.path

      val safeDevice = deviceLabel.trim().ifBlank { "My Phone" }.take(40)
      val safeSummary = categorySummary.trim().ifBlank { "Verified cleanup" }.take(120)
      val safeCount = deletedCount.coerceIn(0, 500_000).toLong()
      val safeBytes = reclaimedBytes.coerceAtLeast(0L)

      val payload = mapOf(
        "userId" to uid,
        "deviceLabel" to safeDevice,
        "categorySummary" to safeSummary,
        "deletedCount" to safeCount,
        "reclaimedBytes" to safeBytes,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteCleanupLog(logId: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cleanupLogs/$logId"
    return try {
      val uid = requireUserId()
      require(logId.isNotBlank()) { "Cleanup log ID must not be blank" }
      val docRef = db.collection("users").document(uid)
        .collection("cleanupLogs")
        .document(logId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
