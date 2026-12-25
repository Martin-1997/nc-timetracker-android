import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.play.publisher)
    alias(libs.plugins.roborazzi)
}

// Release signing is optional at configuration time: keystore.properties is
// gitignored (see keystore.properties.example), so debug builds and CI
// checks that never touch assembleRelease must keep working without it.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
    Properties().apply {
        if (keystorePropertiesFile.exists()) {
            keystorePropertiesFile.inputStream().use { load(it) }
        }
    }

// If keystore.properties exists at all, every field it needs must actually
// be there — otherwise a blank/missing value (e.g. storeFile) would surface
// as an opaque NPE deep in Gradle's file resolver instead of saying what's
// actually wrong.
fun requiredSigningProperty(key: String): String =
    keystoreProperties.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: throw GradleException(
            "keystore.properties exists but has no value for '$key'. " +
                "See keystore.properties.example for the required fields.",
        )

android {
    namespace = "com.zeitler_it.nc_timetracker_android"
    // Compose 1.13 (BOM 2026.11.01) requires compiling against API 37.1
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.zeitler_it.nc_timetracker_android"
        minSdk = 26
        targetSdk = 36
        versionCode = 10500
        versionName = "1.5.0"

        testInstrumentationRunner = "com.zeitler_it.nc_timetracker_android.HiltTestRunner"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(requiredSigningProperty("storeFile"))
                storePassword = requiredSigningProperty("storePassword")
                keyAlias = requiredSigningProperty("keyAlias")
                keyPassword = requiredSigningProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Required by com.github.nextcloud:Android-SingleSignOn (Files-app
        // SSO, PLAN.md §3/§9).
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // AGP otherwise embeds an encrypted list of dependencies (readable only by
    // Google) in the APK signing block and the bundle. F-Droid's and
    // IzzyOnDroid's scanners flag it as an unknown blob, so leave it out.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // Robolectric renders the store screenshots (StoreScreenshotsTest) on
    // the JVM and needs the merged resources for that.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.maxHeapSize = "2g" }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Default output name is app-<buildType>.apk — renamed so a GitHub Release
// attachment (or a sideloaded debug build) is identifiable on its own,
// without needing to check which repo/commit it came from. outputFileName
// only exists on the internal VariantOutputImpl, not the public VariantOutput
// interface — AGP hasn't stabilized a public API for this yet.
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                output.outputFileName.set("NC-TimeTracker-${android.defaultConfig.versionName}-${variant.buildType}.apk")
            }
        }
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
}

// Play publishing is opt-in and inert without real Play Console
// credentials — play-service-account.json is gitignored, written only by
// release.yml's publish-play-store job (itself gated on a repo variable so
// it doesn't even run until that secret exists). Every other build/check
// task is unaffected either way. release.yml uploads the signed App Bundle
// it already built (publishReleaseBundle --artifact-dir), so nothing is
// rebuilt here without the release keystore.
val playServiceAccountFile = rootProject.file("play-service-account.json")
if (playServiceAccountFile.exists()) {
    play {
        serviceAccountCredentials.set(playServiceAccountFile)
        track.set("internal")
        defaultToAppBundles.set(true)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.security.crypto)
    implementation(libs.nextcloud.sso)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    // Hilt 2.61 bundles kotlin-metadata-jvm 2.4, which cannot read Kotlin 2.5 metadata
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization.converter)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.android.compiler)
}
