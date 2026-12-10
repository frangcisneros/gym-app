plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// APK propio de las pruebas E2E. La instrumentacion corre en el proceso de com.gymapp.e2e,
// NO en el de com.gymapp: asi `pm clear` y `am force-stop com.gymapp` (que usan los casos
// de persistencia) no matan al test.
android {
    namespace = "com.gymapp.e2e"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gymapp.e2e"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}