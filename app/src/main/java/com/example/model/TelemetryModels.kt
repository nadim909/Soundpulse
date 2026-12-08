package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AppMetricsSummary(
    val totalInstalls: Long = 0L,
    val signedInUsers: Long = 0L,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppInstallRecord(
    @DocumentId val id: String = "",
    val installId: String = "",
    val appVersion: String = "1.0",
    val deviceModel: String = "Android",
    val androidSdk: Long = 0L,
    val signedIn: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val lastActiveAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppReleaseInfo(
    @DocumentId val id: String = "",
    val versionCode: Long = 0L,
    val versionName: String = "",
    val changelog: String = "",
    val downloadUrl: String = "",
    val fileSizeMb: Double = 0.0,
    val apkSha256: String? = null,
    val forceUpdate: Boolean = false,
    val publishedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
