plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val buildNumber = providers.gradleProperty("buildNumber").orNull?.toIntOrNull() ?: 1

android {
    namespace = "com.shutdown.timer"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.shutdown.timer"
        minSdk = 23
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
