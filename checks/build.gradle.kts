// Standalone Gradle build. No Android plugin, native targets, or SDK are needed.
plugins {
    kotlin("jvm") version "2.1.21"
}

repositories { mavenCentral() }

kotlin {
    jvmToolchain(17)
    sourceSets.main {
        kotlin.srcDir("../shared/src/commonMain/kotlin")
        kotlin.include("**/domain/**/*.kt")
    }
    sourceSets.test {
        kotlin.srcDir("../shared/src/commonTest/kotlin")
    }
}

dependencies { testImplementation(kotlin("test-junit")) }

tasks.test {
    useJUnit()
    testLogging { events("passed", "failed", "skipped") }
}
