plugins {
    kotlin("multiplatform")
    kotlin("native.cocoapods")
    id("com.android.library")
    id("com.google.devtools.ksp")
}

val kuiklyVersion: String by project
val kuikly = "$kuiklyVersion-2.1.21"

android {
    namespace = "com.jimmyyuyao.drivinglicensecn.shared"
    compileSdk = 34
    defaultConfig { minSdk = 23 }
    sourceSets["main"].assets.srcDir("src/commonMain/assets")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
    androidTarget()
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    cocoapods {
        version = "1.0.0"
        summary = "科目一备考共享页面"
        homepage = "https://github.com/JimmyYuyao/drivinglicenseCN"
        ios.deploymentTarget = "14.1"
        podfile = project.file("../iosApp/Podfile")
        extraSpecAttributes["resources"] = "['src/commonMain/assets/home', 'src/commonMain/assets/bank']"
        framework {
            baseName = "shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("com.tencent.kuikly-open:core:$kuikly")
            implementation("com.tencent.kuikly-open:core-annotations:$kuikly")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        androidMain.dependencies { api("com.tencent.kuikly-open:core-render-android:$kuikly") }
    }
}

dependencies {
    listOf("Android", "IosArm64", "IosSimulatorArm64", "IosX64").forEach { target ->
        add("ksp$target", "com.tencent.kuikly-open:core-ksp:$kuikly")
    }
}
