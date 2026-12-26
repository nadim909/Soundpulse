package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import com.example.model.AppLanguage
import java.util.Locale

data class AppStrings(
    val isBangla: Boolean,
    val navHome: String,
    val navExplore: String,
    val navSearch: String,
    val navLibrary: String,
    val settingsTitle: String,
    val searchSettingsHint: String,
    val topicAccount: String,
    val topicLanguage: String,
    val topicInterface: String,
    val topicAudio: String,
    val topicQuality: String,
    val topicLibrary: String,
    val topicHeadset: String,
    val topicWidgets: String,
    val topicDeveloper: String,
    val topicPrivacyPolicy: String,
    val topicAbout: String,
    val musicLibraryTitle: String,
    val exploreTitle: String,
    val yourLibraryTitle: String,
    val searchMusicTitle: String,
    val sleepTimerTitle: String,
    val queueTitle: String,
    val upNextTitle: String,
    val nowPlayingTitle: String,
    val playNextAction: String,
    val addToQueueAction: String,
    val clearUpNextAction: String,
    val allSongsTab: String,
    val artistsTab: String,
    val foldersTab: String,
    val sortLabel: String,
    val speedLabel: String,
    val crossfadeLabel: String,
    val pinWidgetButton: String,
    val playerGlowTitle: String,
    val playerGlowDesc: String,
    val autoSongThemeTitle: String,
    val autoSongThemeDesc: String
)

val EnglishAppStrings = AppStrings(
    isBangla = false,
    navHome = "Home",
    navExplore = "Explore",
    navSearch = "Search",
    navLibrary = "Library",
    settingsTitle = "Settings",
    searchSettingsHint = "Search settings topics...",
    topicAccount = "Account & Cloud Sync",
    topicLanguage = "Language",
    topicInterface = "Interface & Theme",
    topicAudio = "Audio, Equalizer & Sleep Timer",
    topicQuality = "Streaming Quality",
    topicLibrary = "Song Library & Phone Scan",
    topicHeadset = "Headset, Bluetooth & Speakers",
    topicWidgets = "HomeScreen Widgets",
    topicDeveloper = "Developer Mode",
    topicPrivacyPolicy = "Privacy Policy",
    topicAbout = "About & App Version",
    musicLibraryTitle = "Music Library",
    exploreTitle = "Explore Library",
    yourLibraryTitle = "Your Library",
    searchMusicTitle = "Search Music",
    sleepTimerTitle = "Sleep Timer",
    queueTitle = "Play Queue",
    upNextTitle = "Up Next",
    nowPlayingTitle = "Now Playing",
    playNextAction = "Play Next",
    addToQueueAction = "Add to Queue",
    clearUpNextAction = "Clear Up Next",
    allSongsTab = "All Songs",
    artistsTab = "Artists",
    foldersTab = "Folders",
    sortLabel = "Sort",
    speedLabel = "Speed",
    crossfadeLabel = "Crossfade",
    pinWidgetButton = "Add Widget to Home Screen",
    playerGlowTitle = "Player Ambient Glow",
    playerGlowDesc = "Soft aura glow behind player & album artwork",
    autoSongThemeTitle = "Auto Song-Art Theme",
    autoSongThemeDesc = "Automatically adapts app colors when song changes"
)

val BanglaAppStrings = AppStrings(
    isBangla = true,
    navHome = "হোম",
    navExplore = "এক্সপ্লোর",
    navSearch = "সার্চ",
    navLibrary = "লাইব্রেরি",
    settingsTitle = "সেটিংস",
    searchSettingsHint = "সেটিংস টপিক খুঁজুন...",
    topicAccount = "অ্যাকাউন্ট ও ক্লাউড সিঙ্ক",
    topicLanguage = "ভাষা (Language)",
    topicInterface = "ইন্টারফেস ও থিম",
    topicAudio = "অডিও, ইকুয়ালাইজার ও স্লিপ টাইমার",
    topicQuality = "স্ট্রিমিং কোয়ালিটি",
    topicLibrary = "গানের লাইব্রেরি ও ফোন স্ক্যান",
    topicHeadset = "হেডসেট, ব্লুটুথ ও স্পিকার",
    topicWidgets = "হোম স্ক্রিন উইজেট",
    topicDeveloper = "ডেভেলপার মোড",
    topicPrivacyPolicy = "প্রাইভেসি পলিসি",
    topicAbout = "অ্যাপ সম্পর্কে ও ভার্সন",
    musicLibraryTitle = "মিউজিক লাইব্রেরি",
    exploreTitle = "লাইব্রেরি এক্সপ্লোর",
    yourLibraryTitle = "আপনার লাইব্রেরি",
    searchMusicTitle = "গান খুঁজুন",
    sleepTimerTitle = "স্লিপ টাইমার",
    queueTitle = "প্লে-কিউ",
    upNextTitle = "পরবর্তী গান",
    nowPlayingTitle = "এখন চলছে",
    playNextAction = "এরপর চালাও",
    addToQueueAction = "কিউ-তে যোগ করো",
    clearUpNextAction = "তালিকা পরিষ্কার করো",
    allSongsTab = "সব গান",
    artistsTab = "শিল্পী",
    foldersTab = "ফোল্ডার",
    sortLabel = "সর্ট",
    speedLabel = "স্পিড",
    crossfadeLabel = "ক্রসফেড",
    pinWidgetButton = "হোম স্ক্রিনে উইজেট যোগ করুন",
    playerGlowTitle = "প্লেয়ার অ্যাম্বিয়েন্ট গ্লো",
    playerGlowDesc = "অ্যালবাম আর্ট ও প্লেয়ারের পেছনে সফট গ্লো ইফেক্ট",
    autoSongThemeTitle = "অটো সং-আর্ট থিম",
    autoSongThemeDesc = "প্রতিটি গান পরিবর্তনে কভার ছবি থেকে অটো থিম সেট হবে"
)

fun resolveAppStrings(language: AppLanguage): AppStrings {
    return when (language) {
        AppLanguage.BANGLA -> BanglaAppStrings
        AppLanguage.ENGLISH -> EnglishAppStrings
        AppLanguage.SYSTEM -> {
            if (Locale.getDefault().language.equals("bn", ignoreCase = true)) {
                BanglaAppStrings
            } else {
                EnglishAppStrings
            }
        }
    }
}

val LocalAppStrings = compositionLocalOf { EnglishAppStrings }
