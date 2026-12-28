package com.example.data

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.model.AppReleaseInfo
import java.io.File
import java.security.MessageDigest
import kotlin.math.roundToInt

data class ApkInspectionResult(
    val fileName: String,
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val fileSizeMb: Double,
    val sha256Hex: String
)

object AppUpdateHelper {
    private const val UPDATE_CHANNEL_ID = "soundpulse_app_updates"
    private const val UPDATE_NOTIFICATION_ID = 4102

    fun normalizeDownloadUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""

        // Convert Google Drive /file/d/<ID>/view... to direct download link
        val driveFileRegex = Regex("https?://drive\\.google\\.com/file/d/([a-zA-Z0-9_\\-]+)")
        driveFileRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://drive.google.com/uc?export=download&id=$id"
        }
        val driveOpenRegex = Regex("https?://drive\\.google\\.com/open\\?id=([a-zA-Z0-9_\\-]+)")
        driveOpenRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://drive.google.com/uc?export=download&id=$id"
        }

        // Convert Dropbox ?dl=0 to ?dl=1
        if (trimmed.contains("dropbox.com") && trimmed.contains("dl=0")) {
            return trimmed.replace("dl=0", "dl=1")
        }
        return trimmed
    }

    @Suppress("DEPRECATION")
    fun inspectPickedApk(context: Context, uri: Uri): Result<ApkInspectionResult> {
        val tempFile = File(context.cacheDir, "inspect_release_${System.currentTimeMillis()}.apk")
        return try {
            var displayName = "SoundPulse-update.apk"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx) ?: displayName
                    }
                }
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var byteCount = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        byteCount += read
                    }
                }
            } ?: return Result.failure(IllegalStateException("Could not read selected APK file"))

            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    tempFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                pm.getPackageArchiveInfo(tempFile.absolutePath, 0)
            } ?: return Result.failure(IllegalArgumentException("Selected file is not a valid Android APK"))

            val pkgName = pkgInfo.packageName.orEmpty()
            if (pkgName != BuildConfig.APPLICATION_ID) {
                return Result.failure(
                    IllegalArgumentException("APK package ($pkgName) does not match SoundPulse (${BuildConfig.APPLICATION_ID})")
                )
            }

            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                pkgInfo.versionCode.toLong()
            }
            val versionName = pkgInfo.versionName?.takeIf { it.isNotBlank() } ?: "$versionCode.0"
            val sizeMb = ((byteCount / (1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
            val sha256Hex = digest.digest().joinToString(":") { "%02X".format(it) }

            Result.success(
                ApkInspectionResult(
                    fileName = displayName,
                    packageName = pkgName,
                    versionCode = versionCode,
                    versionName = versionName,
                    fileSizeMb = sizeMb,
                    sha256Hex = sha256Hex
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    fun startUpdateDownload(context: Context, release: AppReleaseInfo): Result<String> {
        val url = normalizeDownloadUrl(release.downloadUrl)
        if (!url.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Invalid download URL"))
        }

        val isDirectDownload = url.endsWith(".apk", ignoreCase = true) ||
            url.contains("uc?export=download", ignoreCase = true) ||
            url.contains("dl=1", ignoreCase = true) ||
            url.contains("/releases/download/", ignoreCase = true)

        if (isDirectDownload) {
            val dmResult = runCatching {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val safeVersion = release.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val request = DownloadManager.Request(Uri.parse(url))
                    .setTitle("SoundPulse v${release.versionName}")
                    .setDescription("Downloading latest SoundPulse update")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS,
                        "SoundPulse-v$safeVersion.apk"
                    )
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(true)
                dm.enqueue(request)
                "Downloading SoundPulse v${release.versionName} to Downloads"
            }
            if (dmResult.isSuccess) return dmResult
        }

        return openReleaseInBrowser(context, url)
    }

    fun openReleaseInBrowser(context: Context, rawUrl: String): Result<String> = runCatching {
        val url = normalizeDownloadUrl(rawUrl)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opening update download link"
    }

    fun showUpdateNotification(context: Context, release: AppReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when a new version of SoundPulse is released"
            }
            nm.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("SoundPulse v${release.versionName} Available")
            .setContentText(release.changelog.ifBlank { "Tap to download the latest SoundPulse update." })
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(release.changelog.ifBlank { "A new version of SoundPulse is ready to download." })
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
        }
    }
}
