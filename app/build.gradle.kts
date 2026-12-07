import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    // Reads app/google-services.json (not a secret: it only identifies the Firebase project).
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}

// Release signing: the upload key lives outside the repo; its passwords are in the
// gitignored keystore.properties next to settings.gradle.kts. Without that file the release
// build is simply unsigned (and can't be installed or uploaded).
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// -Pads=true: a build with ads (AdMob). Store builds stay without ads until the owner turns them on.
val adsOn = (project.findProperty("ads") ?: "false").toString().toBoolean()

// The ONE switch for the anti-cheat protections in the store (Google Play) build:
//   -PstoreProtections=power  (default) Prevent power-off only: the first Play release.
//   -PstoreProtections=both   also Prevent app uninstall (device admin): a later update.
//   -PstoreProtections=none   neither: no accessibility service, no device admin at all.
// Each protection's service/receiver, manifest entry and config live in src/powerGuard and
// src/uninstallGuard, so a build without one has no trace of it. The full APK always has both.
val storeProtections = (project.findProperty("storeProtections") ?: "power").toString()
check(storeProtections in setOf("none", "power", "both")) { "storeProtections must be none, power or both" }

android {
    namespace = "com.sulaymoniy.soalarm"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.sulaymoniy.soalarm"
        minSdk = 26
        // The level Google Play requires for new apps and updates (Android 16, since Aug 31 2026).
        targetSdk = 36
        // Raise versionCode by 1 for every build you upload (Galaxy Store and Google Play).
        versionCode = 14
        versionName = "1.0.0"
        // Beta: every tester has SoAlarm Pro. Turned off for store builds once Play Billing is
        // connected. -PbetaAllPro=false builds a free-plan APK to try the locks.
        buildConfigField("boolean", "BETA_ALL_PRO", (project.findProperty("betaAllPro") ?: "true").toString())
        // Ads (AdMob): OFF unless built with -Pads=true. Off, the ads SDK isn't even in the app.
        // Google's TEST IDs by default; the real ones are passed as properties (store/ADMOB_SETUP.md).
        buildConfigField("boolean", "ADS", adsOn.toString())
        // Google Play's in-app review card (only ever shown in installs from Google Play).
        buildConfigField("boolean", "IN_APP_REVIEW", (project.findProperty("inAppReview") ?: "true").toString())
        buildConfigField("String", "AD_UNIT_BANNER", "\"${project.findProperty("adUnitBanner") ?: "ca-app-pub-3940256099942544/9214589741"}\"")
        // Testing the consent form outside the EEA: -PadsEeaDevice=self (this phone) or a hashed device ID.
        buildConfigField("String", "ADS_EEA_TEST_DEVICE", "\"${project.findProperty("adsEeaDevice") ?: ""}\"")
        manifestPlaceholders["adMobAppId"] = (project.findProperty("adMobAppId") ?: "ca-app-pub-3940256099942544~3347511713").toString()
        // Without ads the AdMob ID entry gets a neutral name, so a store build carries no ads ID at all.
        manifestPlaceholders["adMobKey"] = if (adsOn) "com.google.android.gms.ads.APPLICATION_ID" else "soalarm.ads_off"
    }

    signingConfigs {
        if (keystoreProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // R8 + unused-resource removal; keep rules for MediaPipe, ML Kit, Room, Firebase,
            // osmdroid and Glance are in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            // Phones only: the x86 libraries (emulators, a few Chromebooks) would add ~100 MB.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // "store": Galaxy Store and Google Play. "full": the APK shared with friends, which also has
    // Prevent power-off (accessibility service) and Prevent app uninstall (device admin).
    flavorDimensions += "dist"
    productFlavors {
        create("store") {
            dimension = "dist"
            buildConfigField("boolean", "POWER_GUARD", (storeProtections != "none").toString())
            buildConfigField("boolean", "UNINSTALL_GUARD", (storeProtections == "both").toString())
            buildConfigField("boolean", "WATER_CHALLENGE", "false")
            buildConfigField("boolean", "ACCURACY_KIT", "false")
        }
        create("full") {
            dimension = "dist"
            buildConfigField("boolean", "POWER_GUARD", "true")
            buildConfigField("boolean", "UNINSTALL_GUARD", "true")
            buildConfigField("boolean", "WATER_CHALLENGE", "true")
            // The challenge accuracy test kit (Settings → Challenges), for the owner's test phones.
            buildConfigField("boolean", "ACCURACY_KIT", "true")
        }
    }
    // Release APKs: one per ABI (each phone gets only its own native code) plus a universal one.
    // The AAB for Google Play splits by itself. Debug builds stay a single APK.
    splits {
        abi {
            // Not together with a bundle task: AGP can't make split APKs and an AAB in one run.
            isEnable = gradle.startParameter.taskNames.let { t ->
                t.any { it.contains("Release") && it.contains("assemble") } && t.none { it.contains("bundle", ignoreCase = true) }
            }
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }
    // The real ads code, or a stand-in that shows nothing.
    sourceSets.getByName("main").kotlin.srcDir(if (adsOn) "src/ads/java" else "src/noads/java")
    androidResources {
        // MediaPipe reads the model straight from the APK, so keep it uncompressed.
        noCompress += "task"
    }
}

// ---------------------------------------------------------------------------
// Hand-tracking model. MediaPipe needs "hand_landmarker.task" in the assets
// folder. It is downloaded once from Google's official model storage on the
// first build, so you never have to fetch it by hand.
// ---------------------------------------------------------------------------
val handModelUrl =
    "https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/latest/hand_landmarker.task"
val handModelFile = layout.projectDirectory.file("src/main/assets/hand_landmarker.task")

val downloadHandModel = tasks.register("downloadHandModel") {
    description = "Downloads the MediaPipe hand landmarker model into src/main/assets."
    val modelUrl = handModelUrl
    val target = handModelFile
    outputs.file(target)
    onlyIf { !target.asFile.exists() }
    doLast {
        val out = target.asFile
        out.parentFile.mkdirs()
        val tmp = File(out.parentFile, out.name + ".part")
        val input = URI(modelUrl).toURL().openStream()
        try {
            Files.copy(input, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            input.close()
        }
        check(tmp.length() > 1_000_000) { "Hand model download looks incomplete. Try building again." }
        if (!tmp.renameTo(out)) error("Could not save $out")
    }
}
// Pose model for push-ups (MediaPipe, Apache 2.0), downloaded the same way.
val poseModelUrl =
    "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/latest/pose_landmarker_lite.task"
val poseModelFile = layout.projectDirectory.file("src/main/assets/pose_landmarker_lite.task")

val downloadPoseModel = tasks.register("downloadPoseModel") {
    description = "Downloads the MediaPipe pose landmarker model into src/main/assets."
    val modelUrl = poseModelUrl
    val target = poseModelFile
    outputs.file(target)
    onlyIf { !target.asFile.exists() }
    doLast {
        val out = target.asFile
        out.parentFile.mkdirs()
        val tmp = File(out.parentFile, out.name + ".part")
        val input = URI(modelUrl).toURL().openStream()
        try {
            Files.copy(input, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            input.close()
        }
        check(tmp.length() > 1_000_000) { "Pose model download looks incomplete. Try building again." }
        if (!tmp.renameTo(out)) error("Could not save $out")
    }
}
tasks.named("preBuild") { dependsOn(downloadHandModel, downloadPoseModel) }

// -PrenderSounds=<folder>: the sounds test also writes every SoAlarm sound there as WAV.
tasks.withType<Test>().configureEach {
    providers.gradleProperty("renderSounds").orNull?.let { systemProperty("renderSounds", it) }
}

dependencies {
    implementation(libs.play.review)
    if (adsOn) {
        implementation(libs.play.services.ads)
        implementation(libs.ump)
    }
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    // Only the water challenge uses image labeling, and only the full APK has it.
    "fullImplementation"(libs.mlkit.image.labeling)
    implementation(libs.osmdroid.android)
    implementation(libs.play.services.location)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.mediapipe.tasks.vision)

    // Optional account + cloud backup and crash reports. Nothing on the alarm path uses these.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.crashlytics)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.play.services)
    // SoAlarm Pro purchases on Google Play (behind pro/Billing.kt; not called yet).
    implementation(libs.billing.ktx)

    testImplementation(libs.junit)
}

// Adds src/powerGuard and src/uninstallGuard (code, res, manifest) to the builds that have them.
androidComponents {
    onVariants { variant ->
        val full = variant.flavorName == "full"
        val dirs = buildList {
            if (full || storeProtections != "none") add("src/powerGuard")
            if (full || storeProtections == "both") add("src/uninstallGuard")
        }
        dirs.forEach { d ->
            variant.sources.kotlin?.addStaticSourceDirectory("$d/java")
            variant.sources.res?.addStaticSourceDirectory("$d/res")
            variant.sources.manifests.addStaticManifestFile("$d/AndroidManifest.xml")
        }
    }
}
