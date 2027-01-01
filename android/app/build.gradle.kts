import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Tidal's app keys aren't kept in the repository: tools/tidal-keys.sh writes them to
// tidal.properties from the tidalapi Python package (the one the desktop app uses).
val tidal = Properties().apply {
    rootProject.file("tidal.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

// The release key isn't in the repository either: keystore.properties (storeFile, storePassword,
// keyAlias, keyPassword) sits next to it, outside, in ~/.local/share/omarchy-music/. Without
// it, release builds are signed with the debug key.
val keystore = Properties().apply {
    File(System.getProperty("user.home"), ".local/share/omarchy-music/keystore.properties")
        .takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

// sherpa-onnx (Apache-2.0): runs the DJ's natural voice, Kokoro, on the phone as on the PC. Its Android library is
// fetched once from its own release and kept beside the build.
val sherpaAar: File = rootProject.file("build/sherpa/sherpa-onnx-static-link-onnxruntime-2.0.1.aar").also { f ->
    if (!f.isFile) {
        f.parentFile.mkdirs()
        val part = File(f.path + ".part")
        uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.1/sherpa-onnx-static-link-onnxruntime-2.0.1.aar")
            .toURL().openStream().use { input -> part.outputStream().use { out -> input.copyTo(out) } }
        part.renameTo(f)
    }
}

android {
    namespace = "org.omarchy.music"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.omarchy.music"
        minSdk = 29
        targetSdk = 35
        versionCode = 90211   // major·10000 + minor·100 + patch
        versionName = "9.2.11"
        // sherpa-onnx's library (the DJ's natural voice, auto-sync's listening): only the phones' own processors, to keep the app small
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        buildConfigField("String", "TIDAL_CLIENT_ID", "\"${tidal.getProperty("client_id", "")}\"")
        buildConfigField("String", "TIDAL_CLIENT_SECRET", "\"${tidal.getProperty("client_secret", "")}\"")
    }

    signingConfigs {
        if (keystore.getProperty("storeFile") != null) create("release") {
            storeFile = File(keystore.getProperty("storeFile"))
            storePassword = keystore.getProperty("storePassword")
            keyAlias = keystore.getProperty("keyAlias")
            keyPassword = keystore.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true   // NewPipe's extractor uses newer Java library parts
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=androidx.media3.common.util.UnstableApi")
    }
    // The shared core (common to the phone and the PC) and the phone's side of it
    sourceSets["main"].java.srcDirs("../core/common", "../core/android")
    // The fonts for themes you make (BundledFonts): the same files the PC takes as resources
    sourceSets["main"].assets.srcDirs("../core/fonts-assets")
    // Bit-perfect straight to a USB DAC: the streaming to the DAC's endpoint (src/main/cpp/usbaudio.c)
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
    ndkVersion = "27.2.12479018"
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true   // the Discord app's Rich Presence service (src/main/aidl)
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":ui-common"))
    val compose = "1.7.0-rc01"
    val media3 = "1.4.1"
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.profileinstaller:profileinstaller:1.3.1")   // hands Android baseline-prof.txt: what to compile ahead
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.compose.ui:ui:$compose")
    implementation("androidx.compose.foundation:foundation:$compose")
    implementation("androidx.compose.animation:animation:$compose")
    implementation("androidx.compose.material3:material3:1.3.0-rc01")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-datasource:$media3")    // (8.4.57) StreamCache: what's streamed kept as it plays
    implementation("androidx.media3:media3-database:$media3")
    implementation("androidx.media3:media3-exoplayer-dash:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")     // SoundCloud streams (HLS)
    implementation("androidx.media3:media3-session:$media3")
    implementation("androidx.media3:media3-cast:$media3")          // Cast: a Chromecast, Google speaker or TV
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation(files(sherpaAar))                                      // the DJ's natural voice (Kokoro)
    implementation("org.apache.commons:commons-compress:1.26.2")
    implementation("net.jthink:jaudiotagger:3.0.1")   // your own files' tags on the phone (All files access), any format         // unpacking the voice (.tar.bz2)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("com.github.teamnewpipe:NewPipeExtractor:v0.27.1")
    testImplementation("junit:junit:4.13.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
}
