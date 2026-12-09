package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CreatorCertificateInfo
import com.example.ui.theme.LocalAppStrings

private data class PrivacySectionData(
    val icon: ImageVector,
    val title: String,
    val points: List<String>
)

@Composable
internal fun PrivacyPolicyTopicPage(
    certificateInfo: CreatorCertificateInfo
) {
    val context = LocalContext.current
    val isBangla = LocalAppStrings.current.isBangla

    val headerTitle = if (isBangla) {
        "${certificateInfo.appName} প্রাইভেসি পলিসি"
    } else {
        "${certificateInfo.appName} Privacy Policy"
    }

    val effectiveBadge = if (isBangla) {
        "সর্বশেষ আপডেট: ডিসেম্বর ২০২৬ · সংস্করণ ${certificateInfo.versionName} (বিল্ড ${certificateInfo.versionCode})"
    } else {
        "Last Updated: December 2026 · v${certificateInfo.versionName} (Build ${certificateInfo.versionCode})"
    }

    val introSummary = if (isBangla) {
        "আপনার গোপনীয়তা আমাদের কাছে অত্যন্ত গুরুত্বপূর্ণ। ${certificateInfo.appName} কীভাবে আপনার ডিভাইসের অডিও ফাইল, অ্যাকাউন্ট তথ্য এবং পারমিশন ব্যবহার করে তা নিচে স্পষ্টভাবে তুলে ধরা হলো।"
    } else {
        "Your privacy matters to us. This policy clearly explains what permissions and data ${certificateInfo.appName} uses to play your local music, stream tracks, and sync your library."
    }

    val sections = if (isBangla) {
        listOf(
            PrivacySectionData(
                icon = Icons.Rounded.AudioFile,
                title = "১. ফোনের অডিও ফাইল ও স্টোরেজ",
                points = listOf(
                    "আপনার ডিভাইসে থাকা MP3/অডিও গান খুঁজে বের করে প্লে করার জন্য READ_MEDIA_AUDIO (অথবা Android 12 ও তার নিচে READ_EXTERNAL_STORAGE) এবং ফাইল পিকার পারমিশন ব্যবহার করা হয়।",
                    "আপনার ফোনের কোনো অডিও ফাইল কখনোই বাইরের সার্ভারে আপলোড করা হয় না; সব অফলাইন গান ও সেটিংস কেবল আপনার ডিভাইসেই (Room ও DataStore) সংরক্ষিত থাকে।"
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.CloudSync,
                title = "২. গুগল অ্যাকাউন্ট ও ক্লাউড সিঙ্ক (ঐচ্ছিক)",
                points = listOf(
                    "আপনি কোনো অ্যাকাউন্ট ছাড়াই গেস্ট মোডে সম্পূর্ণ অ্যাপ ব্যবহার করতে পারবেন।",
                    "আপনি যদি Google দিয়ে সাইন-ইন করেন, তবে কেবল আপনার নাম, ইমেইল, প্রোফাইল ছবি, প্লেলিস্ট, পছন্দের গান, শোনার ইতিহাস ও অডিও সেটিংস Firebase Firestore-এ নিরাপদে সংরক্ষণ করা হয় যাতে অন্য ডিভাইসেও সিঙ্ক থাকে।"
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.MusicNote,
                title = "৩. অনলাইন সার্চ, YouTube প্লেয়ার ও লিরিক্স",
                points = listOf(
                    "অনলাইনে গান সার্চ ও সিঙ্কড লিরিক্সের জন্য HTTPS-এর মাধ্যমে সার্চ কোয়েরি পাঠানো হয়।",
                    "বিল্ট-ইন YouTube প্লেয়ারে ভিডিও প্লে বা সাইন-ইন করলে সেশন কুকিজ কেবল আপনার ফোনের স্থানীয় WebView স্টোরেজে থাকে, যা আপনি চাইলে যেকোনো সময় পরিষ্কার করতে পারবেন।"
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.BluetoothConnected,
                title = "৪. ব্লুটুথ, নোটিফিকেশন ও ব্যাকগ্রাউন্ড প্লে",
                points = listOf(
                    "BLUETOOTH_CONNECT পারমিশন কেবল কানেক্টেড হেডসেট/স্পিকার শনাক্ত করা ও ব্যাটারি শতাংশ দেখানোর জন্য ব্যবহৃত হয়।",
                    "FOREGROUND_SERVICE_MEDIA_PLAYBACK, WAKE_LOCK এবং POST_NOTIFICATIONS পারমিশন স্ক্রিন বন্ধ থাকলেও গান চালিয়ে রাখা, লক-স্ক্রিন কন্ট্রোল ও হোম স্ক্রিন উইজেট আপডেট করার কাজে ব্যবহৃত হয়।"
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.Security,
                title = "৫. নিরাপত্তা, কোনো বিজ্ঞাপন নয় ও আপনার নিয়ন্ত্রণ",
                points = listOf(
                    "অ্যাপের আপডেট চেক ও সাধারণ পরিসংখ্যানের জন্য একটি র্যান্ডম ইনস্টল আইডি (UUID) ব্যবহৃত হয়।",
                    "SoundPulse কোনো তৃতীয় পক্ষের কাছে আপনার ব্যক্তিগত তথ্য বিক্রি বা ভাড়া দেয় না এবং অ্যাপে কোনো বিরক্তিকর বিজ্ঞাপন ট্র্যাকার নেই।",
                    "আপনি যেকোনো সময় অ্যাকাউন্ট থেকে সাইন-আউট করতে, অফলাইন ক্যাশ মুছে ফেলতে অথবা ফোনের সেটিংস থেকে পারমিশন বন্ধ করতে পারবেন।"
                )
            )
        )
    } else {
        listOf(
            PrivacySectionData(
                icon = Icons.Rounded.AudioFile,
                title = "1. Local Audio Files & Device Storage",
                points = listOf(
                    "We request READ_MEDIA_AUDIO (or READ_EXTERNAL_STORAGE on Android 12 and below) and document picker access strictly to scan, organize, and play music files stored on your phone.",
                    "Your personal audio files are never uploaded to external servers. Offline downloads and app preferences are stored locally on your device using Room and DataStore."
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.CloudSync,
                title = "2. Google Account & Cloud Sync (Optional)",
                points = listOf(
                    "You can use SoundPulse in Guest/Local Mode without signing in.",
                    "If you choose to sign in with Google, only your display name, email address, profile photo URL, playlists, liked tracks, playback history, and audio settings are stored in Firebase Firestore to keep your library synced."
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.MusicNote,
                title = "3. Online Search, YouTube Embed & Synced Lyrics",
                points = listOf(
                    "Music search queries and synced lyrics lookups (LRCLIB) are sent directly over encrypted HTTPS connections.",
                    "If you sign in inside the embedded YouTube WebView player, session cookies remain stored locally in Android WebView CookieManager on your device and can be cleared anytime."
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.BluetoothConnected,
                title = "4. Bluetooth, Notifications & Background Playback",
                points = listOf(
                    "BLUETOOTH_CONNECT is used only to detect connected headphones or speakers and display device battery status.",
                    "FOREGROUND_SERVICE_MEDIA_PLAYBACK, WAKE_LOCK, and POST_NOTIFICATIONS keep audio playing smoothly in the background and power lock-screen controls and the Home Screen widget."
                )
            ),
            PrivacySectionData(
                icon = Icons.Rounded.Security,
                title = "5. Data Safety, No Ads & Your Choices",
                points = listOf(
                    "An anonymous random install identifier (UUID) and basic app version checks are used in Firestore for reliability and in-app update notices.",
                    "SoundPulse does not sell, rent, or trade your personal information to third-party advertisers.",
                    "You stay in full control: you can sign out, clear downloaded tracks/cache, or revoke permissions in Android Settings at any time."
                )
            )
        )
    }

    val contactTitle = if (isBangla) "৬. ডেভেলপারের সাথে যোগাযোগ ও ডেটা মুছে ফেলার অনুরোধ" else "6. Contact & Data Deletion Requests"
    val contactBody = if (isBangla) {
        "প্রাইভেসি পলিসি বা আপনার অ্যাকাউন্ট ডেটা মুছে ফেলার বিষয়ে কোনো প্রশ্ন থাকলে নিচের ইমেইলে ডেভেলপারের সাথে যোগাযোগ করুন:"
    } else {
        "If you have questions about this Privacy Policy or wish to request deletion of your synced account data, contact the developer:"
    }
    val contactButtonLabel = if (isBangla) "ডেভেলপারকে ইমেইল করুন" else "Email Developer"

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("privacy_policy_page")
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = headerTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(11.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = effectiveBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = introSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        sections.forEach { section ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = section.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        section.points.forEach { point ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = point,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Policy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = contactTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = contactBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${certificateInfo.creatorName} · ${certificateInfo.creatorEmail}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:${certificateInfo.creatorEmail}")
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "${certificateInfo.appName} Privacy Policy Inquiry"
                            )
                        }
                        runCatching {
                            context.startActivity(mailIntent)
                        }.onFailure {
                            val message = if (isBangla) {
                                "ইমেইল: ${certificateInfo.creatorEmail}"
                            } else {
                                "Email: ${certificateInfo.creatorEmail}"
                            }
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("privacy_contact_developer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(contactButtonLabel)
                }
            }
        }
    }
}
