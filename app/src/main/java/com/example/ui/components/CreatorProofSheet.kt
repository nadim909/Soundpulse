package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppUpdateHelper
import com.example.data.CreatorCertificateInfo
import com.example.model.AppInstallRecord
import com.example.model.AppMetricsSummary
import com.example.model.AppReleaseInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorProofSheet(
    certificateInfo: CreatorCertificateInfo,
    appMetrics: AppMetricsSummary,
    installRecords: List<AppInstallRecord>,
    latestRelease: AppReleaseInfo?,
    isPublishingRelease: Boolean,
    isOwnerSigningIn: Boolean = false,
    ownerSignInError: String? = null,
    onConnectOwnerGoogleClick: () -> Unit = {},
    onOwnerSignOutClick: () -> Unit = {},
    onPublishRelease: (
        versionCode: Long,
        versionName: String,
        changelog: String,
        downloadUrl: String,
        fileSizeMb: Double,
        apkSha256: String?,
        forceUpdate: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) -> Unit,
    onCopyProof: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!certificateInfo.isOwnerVerified) {
        onDismiss()
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val dateFormatter = remember {
        SimpleDateFormat("MMM d, yyyy · hh:mm a", Locale.getDefault())
    }

    val defaultNextCode = maxOf(
        certificateInfo.versionCode + 1L,
        (latestRelease?.versionCode ?: certificateInfo.versionCode) + 1L
    )
    var releaseVersionCodeText by remember(latestRelease?.versionCode) {
        mutableStateOf(defaultNextCode.toString())
    }
    var releaseVersionNameText by remember(latestRelease?.versionName, certificateInfo.versionName) {
        mutableStateOf(
            suggestNextVersionName(
                installedVersionName = certificateInfo.versionName,
                latestVersionName = latestRelease?.versionName
            )
        )
    }
    var releaseDownloadUrl by remember(latestRelease?.downloadUrl) {
        mutableStateOf(latestRelease?.downloadUrl.orEmpty())
    }
    var releaseChangelog by remember {
        mutableStateOf("New features, performance improvements, and audio stability fixes.")
    }
    var pickedApkName by remember { mutableStateOf<String?>(null) }
    var pickedFileSizeMb by remember { mutableStateOf(latestRelease?.fileSizeMb ?: 0.0) }
    var pickedApkSha256 by remember { mutableStateOf<String?>(null) }
    var forceUpdate by remember { mutableStateOf(false) }
    var inspectError by remember { mutableStateOf<String?>(null) }
    var isInspectingApk by remember { mutableStateOf(false) }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isInspectingApk = true
            inspectError = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AppUpdateHelper.inspectPickedApk(context, uri)
                }
                res.onSuccess { info ->
                    pickedApkName = info.fileName
                    releaseVersionCodeText = info.versionCode.toString()
                    releaseVersionNameText = info.versionName
                    pickedFileSizeMb = info.fileSizeMb
                    pickedApkSha256 = info.sha256Hex
                }.onFailure { err ->
                    inspectError = err.localizedMessage ?: "Failed to read APK"
                }
                isInspectingApk = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // 1. Verified Creator Certificate Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                                )
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "NH",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = certificateInfo.creatorName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Verified Creator",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = certificateInfo.publisherBrand,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = certificateInfo.creatorEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Owner Developer Console · Exclusive Access",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            // 2. Live Total Installs & Cloud Accounts
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricHighlightBox(
                        icon = Icons.Rounded.DownloadDone,
                        label = "Total Installs",
                        value = appMetrics.totalInstalls.toString(),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricHighlightBox(
                        icon = Icons.Rounded.Group,
                        label = "Cloud Accounts",
                        value = appMetrics.signedInUsers.toString(),
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Owner-Only Publish / Upload App Update Panel
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Publish App Update (Owner Only)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (!certificateInfo.isFirebaseConfigured || !certificateInfo.isOwnerGoogleSignedIn) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Text(
                                        text = if (!certificateInfo.isFirebaseConfigured) {
                                            "Firebase is not configured in this APK build. Add app/google-services.json & debug.keystore.base64 (or GitHub Secrets) so user counts and updates sync with Firebase."
                                        } else if (!certificateInfo.signedInEmail.isNullOrBlank()) {
                                            "Signed in as ${certificateInfo.signedInEmail}. Sign in with ${certificateInfo.creatorEmail} to publish updates and view live device logs."
                                        } else {
                                            "Connect your Owner Google account (${certificateInfo.creatorEmail}) so Firebase allows reading device logs and publishing updates."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    if (!ownerSignInError.isNullOrBlank()) {
                                        Text(
                                            text = ownerSignInError,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    if (certificateInfo.isFirebaseConfigured) {
                                        Button(
                                            onClick = onConnectOwnerGoogleClick,
                                            enabled = !isOwnerSigningIn,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("creator_sheet_connect_google_button")
                                        ) {
                                            if (isOwnerSigningIn) {
                                                CircularProgressIndicator(
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Connecting...")
                                            } else {
                                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Connect Owner Google")
                                            }
                                        }
                                        if (!certificateInfo.signedInEmail.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = onOwnerSignOutClick,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Switch Google Account")
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (latestRelease != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Live Update: v${latestRelease.versionName} (Build ${latestRelease.versionCode})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                apkPickerLauncher.launch(
                                    arrayOf(
                                        "application/vnd.android.package-archive",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            enabled = !isInspectingApk && !isPublishingRelease,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pick_apk_release_button")
                        ) {
                            if (isInspectingApk) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Reading APK metadata...")
                            } else {
                                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Select APK File (Auto-read Version)")
                            }
                        }

                        if (pickedApkName != null) {
                            Text(
                                text = "Selected: $pickedApkName (${"%.1f".format(pickedFileSizeMb)} MB)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (inspectError != null) {
                            Text(
                                text = inspectError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = releaseVersionCodeText,
                                onValueChange = { releaseVersionCodeText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Version Code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("release_version_code_input")
                            )
                            OutlinedTextField(
                                value = releaseVersionNameText,
                                onValueChange = { releaseVersionNameText = it },
                                label = { Text("Version Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("release_version_name_input")
                            )
                        }

                        OutlinedTextField(
                            value = releaseDownloadUrl,
                            onValueChange = { releaseDownloadUrl = it },
                            label = { Text("APK Download URL (https://...)") },
                            placeholder = { Text("Google Drive, GitHub Release, or direct .apk link") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("release_download_url_input")
                        )

                        OutlinedTextField(
                            value = releaseChangelog,
                            onValueChange = { releaseChangelog = it },
                            label = { Text("What's New / Update Notes") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("release_changelog_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Required Update", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Keep update prompt visible until user downloads",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = forceUpdate,
                                onCheckedChange = { forceUpdate = it }
                            )
                        }

                        Button(
                            onClick = {
                                val parsedCode = releaseVersionCodeText.toLongOrNull() ?: 0L
                                onPublishRelease(
                                    parsedCode,
                                    releaseVersionNameText,
                                    releaseChangelog,
                                    releaseDownloadUrl,
                                    pickedFileSizeMb,
                                    pickedApkSha256,
                                    forceUpdate
                                ) { success, _ ->
                                    if (success) {
                                        pickedApkName = null
                                    }
                                }
                            },
                            enabled = !isPublishingRelease &&
                                certificateInfo.isFirebaseConfigured &&
                                certificateInfo.isOwnerGoogleSignedIn &&
                                releaseVersionCodeText.isNotBlank() &&
                                releaseVersionNameText.isNotBlank() &&
                                releaseDownloadUrl.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("publish_release_button")
                        ) {
                            if (isPublishingRelease) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Publishing...")
                            } else {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Publish Update to All Users")
                            }
                        }
                    }
                }
            }

            // 4. Digital Ownership & Signing Proof
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Digital Ownership & Signature Proof",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        ProofKeyValueRow("Application ID", certificateInfo.applicationId)
                        ProofKeyValueRow("Installed Version", "v${certificateInfo.versionName} (${certificateInfo.versionCode})")
                        ProofKeyValueRow("APK Cert SHA-256", certificateInfo.signingSha256, monospace = true)
                        ProofKeyValueRow("APK Cert SHA-1", certificateInfo.signingSha1, monospace = true)
                        if (certificateInfo.installId.isNotBlank()) {
                            ProofKeyValueRow("This Device ID", certificateInfo.installId, monospace = true)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                val proof = certificateInfo.toCopyableProofText(
                                    totalInstalls = appMetrics.totalInstalls,
                                    signedInUsers = appMetrics.signedInUsers
                                )
                                clipboard.setText(AnnotatedString(proof))
                                onCopyProof("Creator ownership & SHA-256 proof copied")
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("copy_creator_proof_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copy Creator Proof")
                        }
                    }
                }
            }

            // 5. Recent Device Installs Feed (Owner-Only)
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Devices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Recent Device Installs (${installRecords.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (installRecords.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when {
                                !certificateInfo.isFirebaseConfigured ->
                                    "Firebase is not configured in this build. Add app/google-services.json & SHA certificates to view live device installs."
                                !certificateInfo.isOwnerGoogleSignedIn ->
                                    "Connect Owner Google Account (${certificateInfo.creatorEmail}) above to load per-device install logs."
                                else ->
                                    "Install logs will appear here as devices open SoundPulse."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(installRecords, key = { it.id.ifBlank { it.installId } }) { rec ->
                    val activeLabel = rec.lastActiveAt?.toDate()?.let { dateFormatter.format(Date(it.time)) }
                        ?: "Just now"
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.deviceModel.ifBlank { "Android Device" },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "v${rec.appVersion} · Android API ${rec.androidSdk} · $activeLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = if (rec.signedIn) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (rec.signedIn) "Cloud" else "Guest",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (rec.signedIn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricHighlightBox(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ProofKeyValueRow(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun suggestNextVersionName(
    installedVersionName: String,
    latestVersionName: String?
): String {
    val base = latestVersionName?.trim()?.takeIf { it.isNotEmpty() }
        ?: installedVersionName.trim().ifEmpty { "2.0" }
    val parts = base.split(".").toMutableList()
    val lastIdx = parts.lastIndex
    val lastNum = parts.getOrNull(lastIdx)?.toIntOrNull()
    return if (lastNum != null) {
        parts[lastIdx] = (lastNum + 1).toString()
        parts.joinToString(".")
    } else {
        "$base.1"
    }
}
