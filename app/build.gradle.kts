plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val publicBuild = providers.gradleProperty("publicBuild").map(String::toBooleanStrict).orElse(false).get()
val updateToken = if (publicBuild) "" else providers.environmentVariable("ANDROID_RELEASE_READ_TOKEN").orElse("").get().trim()
val releaseRepository = if (publicBuild) "" else providers.environmentVariable("ANDROID_RELEASE_REPOSITORY").orElse("").get().trim()
require(releaseRepository.isEmpty() || releaseRepository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) { "Invalid ANDROID_RELEASE_REPOSITORY" }
val escapedUpdateToken = updateToken.replace("\\", "\\\\").replace("\"", "\\\"")

val appVersion = providers.gradleProperty("appVersion").orElse("1.0.0").get()
val appVersionParts = appVersion.split(".").map(String::toInt)
require(appVersionParts.size == 3 && appVersionParts.all { it in 0..999 }) {
    "appVersion must use MAJOR.MINOR.PATCH with each part between 0 and 999"
}
val computedVersionCode = appVersionParts[0] * 1_000_000 + appVersionParts[1] * 1_000 + appVersionParts[2]

android {
    sourceSets.getByName("main").kotlin.directories.add(if (publicBuild) "src/public/java" else "src/private/java")
    if (publicBuild) sourceSets.getByName("main").assets.directories.add("src/public/assets")
    namespace = "kr.stonecold.zuitweak"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig {
        applicationId = "kr.stonecold.zuitweak"
        minSdk = 34
        targetSdk = 37
        versionCode = computedVersionCode
        versionName = appVersion
        buildConfigField("String", "GITHUB_TOKEN", "\"$escapedUpdateToken\"")
        buildConfigField("String", "RELEASE_REPOSITORY", "\"$releaseRepository\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }
    signingConfigs {
        create("release") {
            val releaseStore = providers.gradleProperty("keystoreFile").map(::File)
                .orElse(File(projectDir, "release-keystore.jks")).get()
            storeFile = releaseStore
            storePassword = System.getenv("KEY_STORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }
    bundle {
        language {
            enableSplit = false
        }
    }
    buildTypes {
        release {
            optimization {
                enable = true
                // Keep Kotlin runtime classes out of R8 package-scoped optimization.
                // Optimizing kotlin.** caused IllegalAccessError on app startup on Android 16.
                packageScope = setOf("androidx.**", "kotlinx.**")
            }
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)
}
