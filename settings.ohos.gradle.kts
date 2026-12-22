// The HarmonyOS Kotlin/Native plugin has its own compiler and target set.
pluginManagement {
    repositories {
        maven("https://mirrors.tencent.com/nexus/repository/maven-tencent/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        maven("https://mirrors.tencent.com/nexus/repository/maven-tencent/")
        mavenCentral()
    }
}

rootProject.name = "DrivingLicenseCnOhos"
rootProject.buildFileName = "build.ohos.gradle.kts"
include(":shared")
project(":shared").buildFileName = "build.ohos.gradle.kts"
