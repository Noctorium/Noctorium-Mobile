/**
 * Noctorium on a phone.
 *
 * The whole of this module is the bottom of the stack plus a touch interface. Everything above it — the
 * domain model, the Spotify library and matcher, playlists, the queue, settings, scrobbling, lyrics — is
 * `core`, shared byte for byte with the desktop.
 *
 * What it replaces, and why each has to be replaced rather than ported:
 *
 * - yt-dlp is a Python program. There is no yt-dlp on Android, and Android 10 onward refuses to execute a
 *   binary out of an app's own data directory even if one were shipped. NewPipeExtractor does the same job
 *   — reading what a service's own web player reads — as a JVM library, which is exactly the shape needed.
 * - mpv is a native player driven over a pipe. Media3 is Android's own, comes with the audio focus,
 *   notification and lock-screen behaviour a phone is expected to have, and is what a background service
 *   can hand off to.
 * - JCEF cannot be embedded. The system WebView already is one.
 * - DPAPI does not exist; the Keystore does, and is hardware-backed on any recent device.
 */
/*
 * The versions are declared here because this is the root project now, and `core` -- included from
 * Noctorium-Base as a subproject -- applies kotlin("jvm") and the serialization plugin without one.
 * kotlin("jvm") is therefore declared and not applied: this module is an Android application and uses
 * kotlin("android"), but the number has to be stated once for the subproject to pick it up. Keeping
 * every version in one place is what stops the two drifting apart. Noctorium-Desktop declares the same
 * numbers.
 */
plugins {
    id("com.android.application") version "8.7.3"
    // Noctorium-Android-Auto's and Noctorium-Android-TV's modules, included as :auto and :tv, are libraries; their
    // version is stated here with the app's.
    id("com.android.library") version "8.7.3" apply false
    kotlin("android") version "2.1.21"
    kotlin("plugin.serialization") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
    kotlin("jvm") version "2.1.21" apply false
}

/**
 * The newest release tag this checkout has, such as `v0.5.9`, for a build nobody handed a version to.
 *
 * A local build used to call itself 0.4.0 whatever it was built from, so the debug copy on a phone asked on
 * every launch to "update" to the release it was built from. The tag is the version the code was released
 * as, which is what a build should say it is. Null where there is no git or no tag to read.
 */
val latestReleaseTag: String? = runCatching {
    providers.exec {
        commandLine("git", "describe", "--tags", "--abbrev=0", "--match", "v[0-9]*")
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().takeIf { it.startsWith("v") }
}.getOrNull()

/**
 * Screenshots of the phone's screens, rendered on the JVM, when asked for with -Pscreenshots.
 *
 * Robolectric draws the real Compose screens with Android's own graphics code, and Roborazzi saves each as a
 * PNG, so a change to how something looks can be seen on a machine with no phone and no emulator. Opt-in,
 * because the first run downloads Android itself for Robolectric -- a few hundred megabytes -- and every
 * run takes a minute: the ordinary unit tests stay as quick as they were and need none of it. Without the
 * property the screenshot sources, their libraries and Robolectric's settings are not even seen.
 *
 *     ./gradlew testPhoneDebugUnitTest -Pscreenshots --tests "app.noctorium.android.screenshots.*"
 *
 * The PNGs land in build/outputs/screenshots, or wherever -PscreenshotDir=<folder> says.
 */
val screenshots: Boolean = providers.gradleProperty("screenshots").isPresent
val screenshotDir: String = providers.gradleProperty("screenshotDir").orNull?.takeIf { it.isNotBlank() }
    ?: layout.buildDirectory.dir("outputs/screenshots").get().asFile.absolutePath

/** From -PappVersion when the release workflow passes one, and otherwise from the newest tag. */
val appVersion: String = (findProperty("appVersion") as String?)?.trim()?.removePrefix("v")
    ?.takeIf { it.isNotBlank() }
    ?: latestReleaseTag?.removePrefix("v")
    ?: "0.5.9"

android {
    namespace = "app.noctorium.android"
    compileSdk = 35

    /**
     * Signing, when there is a key to sign with.
     *
     * A release APK that is not signed cannot be installed by anybody -- Android refuses it outright --
     * so a release build with no key configured produces an artifact that looks finished and is useless.
     * The release workflow provides a keystore through secrets; a checkout without them still builds,
     * and falls back below to the debug key so what comes out can at least be sideloaded and tested.
     *
     * The debug key is not a substitute for a real one: it is well known, it is not yours, and an APK
     * signed with it cannot be updated by one signed properly later. It is here so that a fork, or a
     * run before the secrets are set up, produces something installable rather than something broken.
     */
    val keystorePath: String? = System.getenv("NOCTORIUM_KEYSTORE")?.takeIf { it.isNotBlank() }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("NOCTORIUM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NOCTORIUM_KEY_ALIAS")
                keyPassword = System.getenv("NOCTORIUM_KEY_PASSWORD")
            }
        }
    }

    defaultConfig {
        applicationId = "app.noctorium"
        /**
         * Android 8.0, which is where `java.nio.file` arrives.
         *
         * `core` uses it throughout — every settings file, download index and cookie jar is a `Path` — and
         * the alternative was rewriting all of that against `java.io.File` to reach a few percent more
         * devices running an eight-year-old release.
         */
        minSdk = 26
        targetSdk = 35
        /*
         * From the tag when the release workflow passes one.
         *
         * versionCode has to increase for Android to treat a build as an upgrade, and it is an integer,
         * so the three parts of the version are packed into one: 1.2.3 becomes 10203. That leaves room
         * for ninety-nine minors and patches, which is more than this will ever need, and keeps the
         * ordering the same as the version people actually read.
         */
        val parts = appVersion.substringBefore('-').split('.').mapNotNull(String::toIntOrNull)
        versionCode = ((parts.getOrNull(0) ?: 0) * 10_000) +
            ((parts.getOrNull(1) ?: 0) * 100) +
            (parts.getOrNull(2) ?: 0)
        versionName = appVersion
    }

    /*
     * Three APKs from one app: the phone (with Android Auto, which always runs from the phone), the TV, and the car --
     * Android Automotive, a car with Google built in. One application id and one key for all three, so a device can
     * move from one build to another as an update and keep everything; see AndroidUpdateInstaller for how a device
     * that has the wrong one is moved to its own.
     */
    flavorDimensions += "device"
    productFlavors {
        create("phone") { dimension = "device" }
        create("tv") { dimension = "device" }
        create("car") { dimension = "device" }
    }

    buildTypes {
        debug {
            // Its own identity, so a build being worked on installs beside the real one instead of
            // replacing it. Android decides what is an update by the application id, and a debug build
            // is signed with a different key, so without this the only way to try a change on a phone
            // is to uninstall whatever is on it -- taking the sessions and downloads with it.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // And its own name on the launcher, which is not a nicety. Two identical icons both called
            // Noctorium sat on a home screen and somebody signed into the wrong one, then reported that
            // the fix had not worked -- which it had, in the other app.
            manifestPlaceholders["appLabel"] = "Noctorium (debug)"
        }
        release {
            manifestPlaceholders["appLabel"] = "Noctorium"
            // Left off for now. NewPipeExtractor leans on reflection through its parser stack, and a
            // release build that silently returns no results is a poor first thing to debug on a phone.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        // NewPipe is written with records since 0.27, which are only made ready for Android at 17.
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // NewPipeExtractor and core both reach for java.time and java.nio.file, which on API 26 need the
        // library that comes with them backported into the APK.
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        // So the application can read its own versionName, which the updater compares against the
        // latest release. Without it nothing in the running app knows what it is.
        buildConfig = true
    }

    if (screenshots) {
        // Robolectric needs the app's merged resources to inflate anything, and the screenshot tests live
        // in a folder of their own so the ordinary test run never compiles them; see `screenshots` above.
        testOptions.unitTests.isIncludeAndroidResources = true
        sourceSets.getByName("test").kotlin.srcDir("src/screenshots/kotlin")
    }

    packaging {
        resources.excludes += setOf(
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/*.kotlin_module",
        )
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        // Matched to compileOptions above. The toolchain is what compiles; this is what it targets, and
        // AGP refuses the build outright when Java and Kotlin disagree rather than letting the mismatch
        // surface later as a class-version error on a device.
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // For NewPipe's few classes in Kotlin; see the compile classpath below.
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

apply(from = File(project(":core").projectDir, "../engine.gradle.kts"))
apply(from = File(project(":core").projectDir, "../player.gradle.kts"))

dependencies {
    implementation(project(":core"))
    // Android Auto: the menu the car shows, over this app's session. See Noctorium-Android-Auto.
    implementation(project(":auto"))
    // Android TV: the screens a television opens, over this app's state, in the TV build only. See Noctorium-Android-TV.
    "tvImplementation"(project(":tv"))
    // Player mode: the phone as a music player, with Noctorium as its home screen. See Noctorium-Mp3-Like-Player-Android-Launcher-.
    "phoneImplementation"(project(":launcher"))

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    // FileProvider, for handing a saved track to the share sheet without exposing the folder it sits in.
    implementation("androidx.core:core-ktx:1.15.0")
    // Noctorium playlists in a folder the system's file picker chose: SafPlaylistCloud.
    implementation("androidx.documentfile:documentfile:1.0.1")
    // The splash screen, stated rather than hoped for. Android 12 draws one from the launcher icon by
    // itself in theory; this phone's launcher sometimes did and sometimes did not. Naming it makes it
    // the same on every launch, and on every version back to 5.0.
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    debugImplementation("androidx.compose.ui:ui-tooling")

    /**
     * What yt-dlp does, as a library.
     *
     * NewPipe's extractor reads the same page data a service's own web player reads, which is why it can
     * hand back a playable stream address without an API key. It is the only dependency here taken from
     * JitPack rather than Maven Central.
     */
    /*
     * The coordinate changed shape between releases, and the old one is a trap.
     *
     * Up to v0.24.x this was a multi-module build, so JitPack published it under a group made of the user
     * and the repository: com.github.TeamNewPipe.NewPipeExtractor:extractor. From v0.25 it is one artifact
     * under com.github.TeamNewPipe:NewPipeExtractor. The old group still resolves, and still serves a
     * two-year-old extractor — which is worse than failing, because it builds and then cannot play a single
     * YouTube track: v0.24.6 answers every stream request with "The page needs to be reloaded", YouTube not
     * accepting that version of its HTML5 client any more.
     */
    implementation("com.github.TeamNewPipe:NewPipeExtractor:${property("newPipe")}")
    // The Noctorium engine, the listener's other choice. Built against the same NewPipe.
    implementation(files(tasks.named("fetchEngineAar")))
    // Noctorium's own player, the listener's other choice beside Media3.
    implementation(files(tasks.named("playerAar")))

    // Media3, for playing what the extractor found and for behaving like a music app while doing it.
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    /**
     * The streaming formats, which are separate artifacts and are NOT optional.
     *
     * SoundCloud serves HLS. Media3 loads the matching source factory reflectively, by class name, so a
     * missing one is not a compile error and not a warning — it is a ClassNotFoundException thrown from
     * inside setMediaItem at the moment somebody presses play. DASH is here for the same reason before it
     * is the one that bites.
     */
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")

    // Where a token goes on Android. Hardware-backed where the device has it.
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Scans the QR code the computer shows to take this phone's YouTube Music sign-in. Its own camera
    // screen and its own permission request, so nothing here has to drive a camera.
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // Artwork. Everything Noctorium shows comes from a service's own CDN over https.
    implementation("io.coil-kt:coil-compose:2.7.0")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.3")

    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")

    if (screenshots) {
        // Android 15's graphics on the JVM, and the PNGs taken of them. Roborazzi is built against an older
        // Kotlin than this project, which is the direction that works.
        testImplementation("org.robolectric:robolectric:4.14.1")
        testImplementation("io.github.takahirom.roborazzi:roborazzi:1.46.1")
        testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.46.1")
        testImplementation("androidx.compose.ui:ui-test-junit4")
        testImplementation("androidx.test.ext:junit:1.2.1")
    }
}

// NewPipeLiveTest, against the services themselves: -Plive.
if (providers.gradleProperty("live").isPresent) {
    // The backend writes to Android's log, which is not there off a phone.
    android.testOptions.unitTests.isReturnDefaultValues = true
    tasks.withType<Test>().configureEach {
        systemProperty("noctorium.live", "true")
        outputs.upToDateWhen { false }
    }
}

// NewPipe is built with a newer Kotlin than this app from 0.27.2. The app runs with that Kotlin's library, which
// still has everything an older one had, and is compiled against its own, the newest its compiler can read.
configurations.configureEach {
    if (name.endsWith("CompileClasspath")) resolutionStrategy.force("org.jetbrains.kotlin:kotlin-stdlib:2.1.21")
}

if (screenshots) {
    tasks.withType<Test>().configureEach {
        // Roborazzi only writes a picture when told it is recording; without this every capture is drawn
        // and thrown away.
        systemProperty("roborazzi.test.record", "true")
        systemProperty("noctorium.screenshots.dir", screenshotDir)
        maxHeapSize = "3g"
        // Robolectric takes its fonts from the first "fonts" folder it meets, and core has one too.
        notCompatibleWithConfigurationCache("the classpath is put in order as it starts")
        doFirst {
            val all = classpath.files
            classpath = files(all.filter { it.name.startsWith("nativeruntime") }, all.filterNot { it.name.startsWith("nativeruntime") })
        }
    }
}
