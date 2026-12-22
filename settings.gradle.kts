pluginManagement {
    repositories {
        google {
            content { includeGroupByRegex("com\\.android.*|androidx.*|com\\.google\\.testing.*") }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
            filter { includeGroup("com.tencent.kuikly-open") }
        }
        google {
            content { includeGroupByRegex("com\\.android.*|androidx.*|com\\.google\\.android.*") }
        }
        mavenCentral()
    }
}

rootProject.name = "DrivingLicenseCN"
include(":shared", ":androidApp")
