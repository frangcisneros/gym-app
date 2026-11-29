import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.gymapp"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        targetSdk = 35
        // versionName manda: 0.2.0 -> 200, 0.2.1 -> 201. Obtainium sólo ve un número que sube.
        val versionNameValue = rootProject.file("version.txt").readText().trim()
        val versionParts = versionNameValue.split(".").map { it.toIntOrNull() ?: 0 }
        versionCode = (versionParts.getOrElse(0) { 0 } * 10_000) +
            (versionParts.getOrElse(1) { 0 } * 100) + versionParts.getOrElse(2) { 0 }
        versionName = versionNameValue
        val feedbackEmail = providers.gradleProperty("feedbackEmail").orNull ?: ""
        val feedbackKey = providers.gradleProperty("feedbackKey").orNull ?: ""
        buildConfigField("String", "FEEDBACK_EMAIL", "\"$feedbackEmail\"")
        buildConfigField("String", "FEEDBACK_KEY", "\"$feedbackKey\"")
    }

    val keystoreProps = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }

    flavorDimensions += "build"
    productFlavors {
        create("prod") {
            dimension = "build"
            applicationId = "com.gymapp"
        }
        create("dev") {
            dimension = "build"
            applicationId = "com.gymapp.dev"
            versionNameSuffix = "-dev"
            resValue("string", "app_name", "GymApp Dev")
        }

    }
    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (keystoreProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
