import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

// Release signing comes from keystore.properties, which is never committed, or from the environment in CI.
// Without either the release build is unsigned.
val signing = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}
fun secret(key: String): String? = signing.getProperty(key) ?: System.getenv("KAIMAKI_${key.uppercase()}")

android {
    namespace = "io.github.man0s.kaimaki"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.man0s.kaimaki"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0" // x-release-please-version
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            secret("store_file")?.let { storeFile = rootProject.file(it) }
            storePassword = secret("store_password")
            keyAlias = secret("key_alias")
            keyPassword = secret("key_password")
        }
    }

    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (secret("store_file") != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    androidResources { generateLocaleConfig = true }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // You can choose any language in the app, so a phone needs all of them.
    bundle.language.enableSplit = false
    testOptions.unitTests.isReturnDefaultValues = true
    // The machine sound of the web app
    sourceSets["main"].assets.directories += rootDir.resolve("../src/sound").path
    packaging.resources.excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "kotlin/**", "META-INF/*.version")

    // The words are generated from src/i18n and checked there. A language only has the plural forms that it needs.
    lint {
        warningsAsErrors = true
        disable +=
            listOf(
                "MissingQuantity",
                "Typos",
                "ObsoleteSdkInt",
                "UnusedQuantity",
                "TypographyDashes",
                "TypographyEllipsis",
                "GradleDependency",
                "NewerVersionAvailable",
                "AndroidGradlePluginVersion",
                "OldTargetApi"
            )
    }
}

baselineProfile {
    saveInSrc = true
    automaticGenerationDuringBuild = false
    dexLayoutOptimization = true
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":scenes"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.profileinstaller)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.zxing.core)
    baselineProfile(project(":baselineprofile"))

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlinx.serialization.json)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
