import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// =============================================================================
//  App identity
// =============================================================================
//  50% milestone build. Its own application ID lets it sit next to the full
//  SafeStitch app on the same phone without sharing data with it.
val safeStitchApplicationId = "com.safestitch.inspection.milestone"

//  versionCode / versionName live in ../version.properties (one place only).
val versionProps = Properties().apply {
    rootProject.file("version.properties").reader().use { load(it) }
}
val appVersionCode: Int = versionProps.getProperty("versionCode")?.trim()?.toIntOrNull()
    ?.takeIf { it in 1..2_100_000_000 }
    ?: throw GradleException("version.properties: versionCode must be a whole number from 1 to 2100000000.")
val appVersionName: String = versionProps.getProperty("versionName")?.trim()
    ?.takeIf { Regex("""\d+\.\d+\.\d+([-.+][0-9A-Za-z.]+)?""").matches(it) }
    ?: throw GradleException("version.properties: versionName must look like 1.0.0.")

// =============================================================================
//  Demo accounts for testing on a phone (debug builds only)
// =============================================================================
//  scripts/make-demo-accounts.sh writes ../demo-accounts.local.properties (ignored by
//  Git) with four random passwords. Only the debug build type reads them, into its own
//  BuildConfig; the code that uses them lives in src/debug. Release builds get neither.
//  Without the file the debug build still works and simply has no demo accounts.
val demoAccountRoles = listOf("admin", "inspector", "security", "employee")
val demoAccountsFile: File = rootProject.file("demo-accounts.local.properties")
val demoPasswords: Map<String, String> = run {
    val props = Properties()
    if (demoAccountsFile.isFile) demoAccountsFile.reader().use { props.load(it) }
    demoAccountRoles.associateWith { role ->
        val value = props.getProperty("demo.$role.password")?.trim().orEmpty()
        if (value.isNotEmpty() && !Regex("[A-Za-z0-9._-]{8,64}").matches(value)) {
            throw GradleException("$demoAccountsFile: demo.$role.password must be 8-64 letters, digits, dots, dashes or underscores.")
        }
        value
    }
}

// =============================================================================
//  Signing
// =============================================================================
//  The milestone is tested with debug APKs only, signed with the standard Android
//  debug key. No release (Google Play) signing is configured and no key or password
//  is stored in this project.
val debugKeystoreFile: File = run {
    val rootKs = File(rootDir, "debug.keystore")
    if (rootKs.isFile) return@run rootKs

    val userKs = File(System.getProperty("user.home"), ".android/debug.keystore")
    if (userKs.isFile) return@run userKs

    runCatching {
        val keytoolBin = File(System.getProperty("java.home"), "bin/keytool").takeIf { it.canExecute() }?.absolutePath
            ?: "keytool"
        ProcessBuilder(
            keytoolBin, "-genkeypair",
            "-keystore", rootKs.absolutePath,
            "-storetype", "PKCS12",
            "-alias", "androiddebugkey",
            "-keyalg", "RSA",
            "-keysize", "2048",
            "-validity", "10000",
            "-dname", "CN=Android Debug, O=Android, C=US",
            "-storepass", "android",
            "-keypass", "android",
        ).redirectErrorStream(true).start().waitFor()
    }
    if (rootKs.isFile) rootKs else userKs
}

android {
    namespace = "com.safestitch.app"
    compileSdk = 36

    defaultConfig {
        applicationId = safeStitchApplicationId
        minSdk = 28
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = debugKeystoreFile
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            signingConfig = signingConfigs.getByName("debugConfig")
            // Debug-only demo account passwords (empty when the local file is missing). Never in release.
            demoPasswords.forEach { (role, password) ->
                buildConfigField("String", "DEMO_PASSWORD_${role.uppercase()}", "\"$password\"")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    "https://maven-central.storage-download.googleapis.com/maven2",
                )
            }
        }
    }

    sourceSets {
        getByName("debug") {
            assets.directories.add("$projectDir/schemas")
        }
        getByName("release") {
            assets.directories.add("$projectDir/schemas")
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        // Dependency-update checks need the internet; versions are pinned on purpose in
        // gradle/libs.versions.toml. targetSdk 36 is a deliberate, documented choice.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { variantBuilder ->
        variantBuilder.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.exifinterface)

    // Pure-Java QR code and barcode decoder, 100% offline.
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.test.runner)
    testImplementation(libs.androidx.room.testing)
    testImplementation("org.robolectric:robolectric:4.16.1")
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
}
