package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.data.AppUpdateHelper
import com.example.data.CreatorIdentity
import com.example.data.local.AudioPreferencesDataStore
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.firebase.isFirebaseInitialized
import com.example.firebase.safeFirebaseAuth
import com.example.model.AppInstallRecord
import com.example.model.AppMetricsSummary
import com.example.model.AppReleaseInfo
import com.google.firebase.auth.FirebaseAuth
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AppTelemetryRepository(
    private val db: FirebaseFirestore?,
    private val prefsDataStore: AudioPreferencesDataStore,
    private val auth: FirebaseAuth? = null
) {
    constructor(context: Context, prefsDataStore: AudioPreferencesDataStore) : this(
        db = if (isFirebaseInitialized(context)) {
            runCatching {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            }.getOrNull()
        } else {
            null
        },
        prefsDataStore = prefsDataStore,
        auth = safeFirebaseAuth(context)
    )

    fun observeGlobalMetrics(): Flow<AppMetricsSummary> {
        val firestore = db ?: return flowOf(AppMetricsSummary())
        return firestore
            .collection(COLLECTION_METRICS)
            .document(DOC_SOUNDPULSE)
            .snapshots()
        .map { snapshot ->
            if (!snapshot.exists()) {
                AppMetricsSummary()
            } else {
                AppMetricsSummary(
                    totalInstalls = (snapshot.get("totalInstalls") as? Number)?.toLong() ?: 0L,
                    signedInUsers = (snapshot.get("signedInUsers") as? Number)?.toLong() ?: 0L,
                    updatedAt = snapshot.getTimestamp(
                        "updatedAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            handleFirestoreError(firestoreError ?: error, OperationType.GET, PATH_METRICS)
            emit(AppMetricsSummary())
        }
    }

    fun observeCreatorInstallRecords(): Flow<List<AppInstallRecord>> = flow {
        val firestore = db
        val currentUser = auth?.currentUser
        if (firestore == null || !CreatorIdentity.isCreatorEmail(currentUser?.email, currentUser?.isEmailVerified == true)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            firestore.collection(COLLECTION_INSTALLS)
                .orderBy("lastActiveAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppInstallRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, COLLECTION_INSTALLS)
                    emit(emptyList())
                }
        )
    }

    suspend fun registerOrHeartbeatInstall(isSignedIn: Boolean): Result<String> {
        val installId = prefsDataStore.getOrCreateInstallId()
        val firestore = db ?: return Result.success(installId)
        val installPath = "$COLLECTION_INSTALLS/$installId"
        val appVersion = BuildConfig.VERSION_NAME.trim().take(32).ifBlank { "1.0" }
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val deviceLabel = listOf(manufacturer, model)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .take(80)
            .ifBlank { "Android Device" }
        val androidSdk = Build.VERSION.SDK_INT.coerceIn(21, 60)

        return try {
            val installRef = firestore.collection(COLLECTION_INSTALLS).document(installId)
            val metricsRef = firestore.collection(COLLECTION_METRICS).document(DOC_SOUNDPULSE)

            val installPayload = mapOf(
                "installId" to installId,
                "appVersion" to appVersion,
                "deviceModel" to deviceLabel,
                "androidSdk" to androidSdk,
                "signedIn" to isSignedIn,
                "createdAt" to FieldValue.serverTimestamp(),
                "lastActiveAt" to FieldValue.serverTimestamp()
            )

            suspend fun registerNewInstall() {
                val metricsSnap = metricsRef.get().await()
                val batch = firestore.batch()
                batch.set(installRef, installPayload)
                if (metricsSnap.exists()) {
                    batch.update(
                        metricsRef,
                        mapOf(
                            "totalInstalls" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        metricsRef,
                        mapOf(
                            "totalInstalls" to 1L,
                            "signedInUsers" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                try {
                    batch.commit().await()
                    prefsDataStore.markInstallRegistered()
                } catch (commitError: Exception) {
                    if (commitError is CancellationException) throw commitError
                    // Retry once in case another first-ever device created app_metrics/soundpulse concurrently
                    val retrySnap = metricsRef.get().await()
                    if (retrySnap.exists()) {
                        val retryBatch = firestore.batch()
                        retryBatch.set(installRef, installPayload)
                        retryBatch.update(
                            metricsRef,
                            mapOf(
                                "totalInstalls" to FieldValue.increment(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        retryBatch.commit().await()
                        prefsDataStore.markInstallRegistered()
                    } else {
                        throw commitError
                    }
                }
            }

            if (!prefsDataStore.isInstallRegistered()) {
                registerNewInstall()
            } else {
                try {
                    installRef.update(
                        mapOf(
                            "appVersion" to appVersion,
                            "signedIn" to isSignedIn,
                            "lastActiveAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (updateErr: FirebaseFirestoreException) {
                    if (updateErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        registerNewInstall()
                    } else {
                        throw updateErr
                    }
                }
            }
            Result.success(installId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, installPath)
            Result.failure(e)
        }
    }

    suspend fun incrementSignedInUsersCounter(): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        return try {
            val metricsRef = firestore.collection(COLLECTION_METRICS).document(DOC_SOUNDPULSE)
            val snap = metricsRef.get().await()
            if (snap.exists()) {
                metricsRef.update(
                    mapOf(
                        "signedInUsers" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                metricsRef.set(
                    mapOf(
                        "totalInstalls" to 1L,
                        "signedInUsers" to 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                prefsDataStore.markInstallRegistered()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, PATH_METRICS)
            Result.failure(e)
        }
    }

    fun observeLatestRelease(): Flow<AppReleaseInfo?> {
        val firestore = db ?: return flowOf(null)
        return firestore
            .collection(COLLECTION_RELEASES)
            .document(DOC_LATEST_RELEASE)
            .snapshots()
        .map { snapshot ->
            if (!snapshot.exists()) {
                null
            } else {
                snapshot.toObject(
                    AppReleaseInfo::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            handleFirestoreError(firestoreError ?: error, OperationType.GET, PATH_LATEST_RELEASE)
            emit(null)
        }
    }

    suspend fun publishAppRelease(
        versionCode: Long,
        versionName: String,
        changelog: String,
        downloadUrl: String,
        fileSizeMb: Double,
        apkSha256: String?,
        forceUpdate: Boolean
    ): Result<Unit> {
        val firestore = db
            ?: return Result.failure(IllegalStateException("Cloud sync is unavailable in this build."))
        val user = auth?.currentUser
        if (!CreatorIdentity.isCreatorEmail(user?.email, user?.isEmailVerified == true)) {
            return Result.failure(IllegalStateException("Only the verified app owner can publish updates."))
        }

        val cleanVersionCode = versionCode
        if (cleanVersionCode < 1L || cleanVersionCode > 1_000_000L) {
            return Result.failure(IllegalArgumentException("Version code must be between 1 and 1,000,000."))
        }
        val cleanVersionName = versionName.trim().take(32)
        if (cleanVersionName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Version name cannot be empty."))
        }
        val cleanChangelog = changelog.trim().take(1000).ifBlank {
            "Performance improvements and new updates."
        }
        val normalizedUrl = AppUpdateHelper.normalizeDownloadUrl(downloadUrl).take(500)
        if (!normalizedUrl.startsWith("https://") || normalizedUrl.length < 10) {
            return Result.failure(IllegalArgumentException("Provide a valid https:// APK download link."))
        }
        val cleanSizeMb = fileSizeMb.coerceIn(0.0, 2000.0)
        val cleanSha = apkSha256?.trim()?.take(128)?.takeIf { it.isNotEmpty() }

        return try {
            val docRef = firestore.collection(COLLECTION_RELEASES).document(DOC_LATEST_RELEASE)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val existingCode = (existing.get("versionCode") as? Number)?.toLong() ?: 0L
                if (cleanVersionCode < existingCode) {
                    return Result.failure(
                        IllegalArgumentException("Version code ($cleanVersionCode) cannot be lower than live release ($existingCode).")
                    )
                }
                val updates = mutableMapOf<String, Any>(
                    "versionCode" to cleanVersionCode,
                    "versionName" to cleanVersionName,
                    "changelog" to cleanChangelog,
                    "downloadUrl" to normalizedUrl,
                    "fileSizeMb" to cleanSizeMb,
                    "forceUpdate" to forceUpdate,
                    "publishedBy" to CreatorIdentity.CREATOR_EMAIL,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).apply {
                    cleanSha?.let { put("apkSha256", it) }
                }
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "versionCode" to cleanVersionCode,
                    "versionName" to cleanVersionName,
                    "changelog" to cleanChangelog,
                    "downloadUrl" to normalizedUrl,
                    "fileSizeMb" to cleanSizeMb,
                    "forceUpdate" to forceUpdate,
                    "publishedBy" to CreatorIdentity.CREATOR_EMAIL,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).apply {
                    cleanSha?.let { put("apkSha256", it) }
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, PATH_LATEST_RELEASE)
            Result.failure(e)
        }
    }

    private companion object {
        const val COLLECTION_INSTALLS = "app_installs"
        const val COLLECTION_METRICS = "app_metrics"
        const val COLLECTION_RELEASES = "app_releases"
        const val DOC_SOUNDPULSE = "soundpulse"
        const val DOC_LATEST_RELEASE = "latest"
        const val PATH_METRICS = "$COLLECTION_METRICS/$DOC_SOUNDPULSE"
        const val PATH_LATEST_RELEASE = "$COLLECTION_RELEASES/$DOC_LATEST_RELEASE"
    }
}
