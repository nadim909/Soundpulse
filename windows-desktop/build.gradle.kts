import java.util.Properties
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.1.21"
    kotlin("plugin.compose") version "2.1.21"
    id("org.jetbrains.compose") version "1.8.2"
}

group = "com.soundpulse.desktop"
version = "2.6.0"

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.json:json:20240303")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
}

val generatedConfigDir = layout.buildDirectory.dir("generated/resources/soundpulse")

val generateDesktopConfig = tasks.register("generateDesktopConfig") {
    val youtubeApiKey = providers.environmentVariable("YOUTUBE_API_KEY").orElse("")
    inputs.property("youtubeApiKey", youtubeApiKey)
    outputs.dir(generatedConfigDir)

    doLast {
        val outputDir = generatedConfigDir.get().asFile
        outputDir.mkdirs()
        val props = Properties().apply {
            setProperty("youtube.api.key", youtubeApiKey.get().trim())
            setProperty("app.version", project.version.toString())
        }
        outputDir.resolve("soundpulse.properties").outputStream().use { stream ->
            props.store(stream, "Generated SoundPulse Desktop configuration")
        }
    }
}

sourceSets {
    named("main") {
        resources.srcDir(generateDesktopConfig)
    }
}

compose.desktop {
    application {
        mainClass = "com.soundpulse.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "SoundPulse"
            packageVersion = "2.6.0"
            description = "SoundPulse Desktop Music and Lyrics Companion"
            vendor = "Nadim Hawladar"
            copyright = "Copyright 2026 Nadim Hawladar"

            // Ensure TLS/HTTPS (OkHttp) and Swing file dialogs work in packaged installers.
            modules(
                "java.desktop",
                "java.logging",
                "java.naming",
                "jdk.crypto.ec",
            )

            windows {
                menuGroup = "SoundPulse"
                upgradeUuid = "9B7E4F12-6A38-4D91-B5C2-84F0E17A3D60"
                perUserInstall = true
                dirChooser = true
                shortcut = true
            }
        }
    }
}
