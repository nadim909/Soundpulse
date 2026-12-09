package com.example.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.firebase.isFirebaseInitialized
import java.security.MessageDigest

data class CreatorCertificateInfo(
    val creatorName: String,
    val creatorEmail: String,
    val publisherBrand: String,
    val copyrightNotice: String,
    val appName: String,
    val applicationId: String,
    val versionName: String,
    val versionCode: Long,
    val signingSha256: String,
    val signingSha1: String,
    val installId: String,
    val isOwnerVerified: Boolean,
    val isFirebaseConfigured: Boolean = false,
    val signedInEmail: String? = null,
    val isOwnerGoogleSignedIn: Boolean = false
) {
    fun toCopyableProofText(totalInstalls: Long, signedInUsers: Long): String = buildString {
        appendLine("SoundPulse Official Creator Proof")
        appendLine("Developer: $creatorName")
        appendLine("Publisher: $publisherBrand")
        appendLine("Contact: $creatorEmail")
        appendLine("App Package: $applicationId")
        appendLine("Version: $versionName ($versionCode)")
        appendLine("Signing Cert SHA-256: $signingSha256")
        appendLine("Signing Cert SHA-1: $signingSha1")
        if (installId.isNotBlank()) {
            appendLine("Device Install ID: $installId")
        }
        appendLine("Firebase Connected: $isFirebaseConfigured")
        appendLine("Owner Google Verified: $isOwnerGoogleSignedIn")
        appendLine("Live Total Installs: $totalInstalls")
        appendLine("Cloud Synced Users: $signedInUsers")
        appendLine(copyrightNotice)
    }.trim()
}

object CreatorIdentity {
    const val CREATOR_NAME = "Nadim Hawladar"
    const val CREATOR_EMAIL = "nadimhowladar909@gmail.com"
    const val PUBLISHER_BRAND = "Nadim Hawladar's Apps"
    const val COPYRIGHT_NOTICE = "© 2026 Nadim Hawladar · All Rights Reserved"
    private const val DEVELOPER_PASSCODE_SHA256 =
        "649e2ef81926e122886113b687b25ac6f790516f99f27f125d1f1fe70dee9abc"

    fun verifyDeveloperPasscode(input: String): Boolean {
        val normalized = input.trim()
        if (normalized.isEmpty()) return false
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return hex.equals(DEVELOPER_PASSCODE_SHA256, ignoreCase = true)
    }

    fun isCreatorEmail(email: String?, isEmailVerified: Boolean): Boolean =
        email?.trim().equals(CREATOR_EMAIL, ignoreCase = true) && isEmailVerified

    fun loadCertificateInfo(
        context: Context,
        installId: String,
        signedInEmail: String?,
        isEmailVerified: Boolean,
        ownerUnlockedByPasscode: Boolean = false
    ): CreatorCertificateInfo {
        val (sha256, sha1, versionCode) = extractPackageVerification(context)
        val appName = runCatching { context.getString(R.string.app_name) }.getOrDefault("SoundPulse")
        val ownerGoogleSignedIn = isCreatorEmail(signedInEmail, isEmailVerified)
        return CreatorCertificateInfo(
            creatorName = CREATOR_NAME,
            creatorEmail = CREATOR_EMAIL,
            publisherBrand = PUBLISHER_BRAND,
            copyrightNotice = COPYRIGHT_NOTICE,
            appName = appName,
            applicationId = BuildConfig.APPLICATION_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = versionCode,
            signingSha256 = sha256,
            signingSha1 = sha1,
            installId = installId,
            isOwnerVerified = ownerUnlockedByPasscode || ownerGoogleSignedIn,
            isFirebaseConfigured = isFirebaseInitialized(context),
            signedInEmail = signedInEmail,
            isOwnerGoogleSignedIn = ownerGoogleSignedIn
        )
    }

    @Suppress("DEPRECATION")
    private fun extractPackageVerification(context: Context): Triple<String, String, Long> {
        return try {
            val pm = context.packageManager
            val pkgName = context.packageName
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val pkgInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(pkgName, flags)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                pkgInfo.versionCode.toLong()
            }
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = pkgInfo.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            val sha256 = certBytes?.let { digestHex(it, "SHA-256") } ?: "Unavailable"
            val sha1 = certBytes?.let { digestHex(it, "SHA-1") } ?: "Unavailable"
            Triple(sha256, sha1, versionCode)
        } catch (_: Exception) {
            Triple("Unavailable", "Unavailable", BuildConfig.VERSION_CODE.toLong())
        }
    }

    private fun digestHex(bytes: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
