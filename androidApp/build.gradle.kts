plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    namespace = "com.jimmyyuyao.drivinglicensecn"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.jimmyyuyao.drivinglicensecn"
        minSdk = 23
        testInstrumentationRunner = "com.jimmyyuyao.drivinglicensecn.PracticeStorageChecks"
        targetSdk = 34
        versionCode = 13
        versionName = "0.12.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared"))
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")
}
