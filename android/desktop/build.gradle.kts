import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.time.Duration
import java.util.Properties

// Radon Player on the PC, in Compose like the phone's app, on the shared code. It grows screen by screen
// until it does everything the Python app (omarchy-music) does; until then that one stays the PC app.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    // The shared core (common to the phone and the PC) and the PC's side of it
    sourceSets["main"].kotlin.srcDirs("../core/common", "../core/desktop")
}

// What the installed app needs to know about its build: its version (the update check compares it with GitHub's
// releases) and Tidal's app keys (tools/tidal-keys.sh writes them to ../tidal.properties, as for the phone's build).
val appVersion = "9.2.13"
val buildInfo = layout.buildDirectory.dir("generated/build-info")
val writeBuildInfo by tasks.registering {
    val keys = rootProject.file("tidal.properties")
    inputs.property("version", appVersion)
    if (keys.exists()) inputs.file(keys)
    outputs.dir(buildInfo)
    doLast {
        val p = Properties()
        if (keys.exists()) keys.inputStream().use { p.load(it) }
        val f = buildInfo.get().file("radon-build.properties").asFile
        f.parentFile.mkdirs()
        f.writeText("version=$appVersion\nclient_id=${p.getProperty("client_id", "")}\nclient_secret=${p.getProperty("client_secret", "")}\n")
    }
}
sourceSets["main"].resources.srcDir(buildInfo)
sourceSets["main"].resources.srcDir("../core/fonts-assets")   // the fonts for themes you make (BundledFonts)
tasks.named("processResources") { dependsOn(writeBuildInfo) }

// sherpa-onnx (Apache-2.0): runs the DJ's natural voice (Pocket TTS) inside the PC app, as its Android library does on
// the phone. Its Java library and the native libraries for Windows and Linux, fetched once from its own release and
// kept beside the build (the same release as the phone's: app/build.gradle.kts).
fun sherpa(name: String): File = rootProject.file("build/sherpa/$name").also { f ->
    if (!f.isFile) {
        f.parentFile.mkdirs()
        val part = File(f.path + ".part")
        uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.1/$name")
            .toURL().openStream().use { input -> part.outputStream().use { out -> input.copyTo(out) } }
        part.renameTo(f)
    }
}

dependencies {
    implementation(files(sherpa("sherpa-onnx-jvm-2.0.1.jar"), sherpa("sherpa-onnx-native-lib-win-x64-2.0.1.jar"),
        sherpa("sherpa-onnx-native-lib-linux-x64-2.0.1.jar")))
    implementation(project(":shared"))
    implementation(project(":ui-common"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("net.jthink:jaudiotagger:3.0.1")   // reading songs' tags, as mutagen does on the Python app
    implementation("net.sf.kxml:kxml2:2.3.0")
    implementation("org.jmdns:jmdns:3.5.9")   
    implementation("net.java.dev.jna:jna-platform:5.14.0")   // Windows: the media keys (RegisterHotKey), as the Python app   // the phone finds the PC on the network (the phone remote)
    implementation("com.github.teamnewpipe:NewPipeExtractor:v0.27.1")   // YouTube's audio, for songs Tidal doesn't have   // XML (the history imports), as Android has it
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
    // Linux: the media keys and the desktop's "now playing" (MPRIS) are spoken over D-Bus. dbus-java (MIT), with the
    // transport that uses Java's own Unix sockets (nothing native to bring); slf4j-nop keeps its logging quiet.
    implementation("com.github.hypfvieh:dbus-java-core:5.1.1")
    implementation("com.github.hypfvieh:dbus-java-transport-native-unixsocket:5.1.1")
    implementation("org.slf4j:slf4j-nop:2.0.13")
    testImplementation("junit:junit:4.13.2")
    // The screens tried as you use them (OneArtistTest: typing, tapping, what shows)
    @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
    testImplementation(compose.uiTest)
}

// The tests start the app's logic without a window (DjBehaviourTest's Harness): no screen needed, and a home folder
// of their own, so nothing of yours (your Music folder, the app's own files) is read or touched.
tasks.withType<Test> {
    systemProperty("java.awt.headless", "true")
    // PocketVoiceTest: the DJ's voice made for real, where the checks have fetched it (RADON_VOICE_DIR); skipped elsewhere
    System.getenv("RADON_VOICE_DIR")?.let { environment("RADON_VOICE_DIR", it) }
    systemProperty("user.home", layout.buildDirectory.dir("test-home").get().asFile.apply { mkdirs() }.path)
    // A test that never ends: the run is stopped, and the log's last "STARTED" line says which one it was
    timeout.set(Duration.ofMinutes(40))
    testLogging { events("started", "failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    // Each test class in a fresh Java of its own: on Linux the DJ's voice (sherpa-onnx) crashed the whole test run when
    // an earlier class had loaded other native code in the same Java (made on its own, it works: ci/voice-check)
    forkEvery = 1
}

compose.desktop {
    application {
        mainClass = "org.omarchy.music.desktop.MainKt"
        // Memory (6.2.3): Java by itself takes memory from Windows as it goes and rarely hands any back, so the app
        // showed about 2 GB in Task Manager however little it was using. These make it give back what it isn't using:
        // a tidy-up once a minute while the app is idle (it costs nothing while music plays: only when nothing else
        // has tidied), the spare room kept small, and the same text kept once. No ceiling is set, so a big import or
        // an all-time Wrapped still has all the memory it needs while it runs.
        jvmArgs += listOf("-Xms48m", "-XX:+UseG1GC", "-XX:G1PeriodicGCInterval=60000", "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=25",
            "-XX:+UseStringDeduplication", "-XX:SoftRefLRUPolicyMSPerMB=100",
            "-XX:-DontCompileHugeMethods")   // (9.2.2: Java leaves very long functions, some screens' own, uncompiled for good)
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "Radon Player"
            packageVersion = appVersion
            // Java parts the app uses beyond the defaults: the phone remote's server (jdk.httpserver), finding it on the network
            // …and, for Linux' media keys (D-Bus signs in with the user's id): jdk.security.auth
            modules("jdk.httpserver", "java.naming", "jdk.unsupported", "jdk.security.auth")
            description = "Radon Player, rebuilt on one codebase with the phone"
            // mpv and ffmpeg, which the Windows build puts in resources/windows (see Bins): the installer brings its own
            project.layout.projectDirectory.dir("resources").takeIf { it.asFile.isDirectory }?.let { appResourcesRootDir.set(it) }
            // (9.1.8) the phone app's icon, on the desktop, in the Start menu and on the taskbar (icons/make-icon.js makes it)
            linux { iconFile.set(project.file("icons/radon-player.png")) }
            windows {
                iconFile.set(project.file("icons/radon-player.ico"))
                menuGroup = "Radon Player"
                upgradeUuid = "8f3b3a52-6a8e-4b8f-9a55-2f1d0d6c3a71"
                shortcut = true; menu = true
            }
        }
    }
}
