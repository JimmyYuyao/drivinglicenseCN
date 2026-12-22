plugins {
    kotlin("multiplatform")
    id("com.google.devtools.ksp")
}

// Do not share generated KSP sources with the standard Kotlin build.
layout.buildDirectory.set(projectDir.resolve("build/ohos"))
val kuiklyVersion: String by project
val kuiklyOhos = "$kuiklyVersion-2.0.21-ohos"

kotlin {
    ohosArm64 {
        binaries.sharedLib {
            baseName = "shared"
        }
    }
    sourceSets.commonMain.dependencies {
        implementation("com.tencent.kuikly-open:core:$kuiklyOhos")
        implementation("com.tencent.kuikly-open:core-annotations:$kuiklyOhos")
    }
}

dependencies {
    add("kspOhosArm64", "com.tencent.kuikly-open:core-ksp:$kuiklyOhos")
}

// DevEco Studio packages libs/<ABI> and CMake includes the generated C API.
val entry = rootProject.layout.projectDirectory.dir("ohosApp/entry")
// Only this task owns the ignored resfile directory. Remove retired images on updates.
val stageOhosAssets by tasks.registering(Sync::class) {
    val assets = layout.projectDirectory.dir("src/commonMain/assets")
    inputs.file(assets.file("home/jiangsu.png"))
    inputs.file(assets.file("home/jiangsu-night.png"))
    from(assets)
    into(entry.dir("src/main/resources/resfile"))
}

val nativeOutput = layout.buildDirectory.dir("bin/ohosArm64/debugShared")
tasks.register("stageOhosDebug") {
    dependsOn("linkDebugSharedOhosArm64", stageOhosAssets)
    val library = nativeOutput.map { it.file("libshared.so") }
    val header = nativeOutput.map { it.file("libshared_api.h") }
    val targetLib = entry.file("libs/arm64-v8a/libshared.so").asFile
    val targetHeader = entry.file("generated/kuikly/libshared_api.h").asFile
    inputs.file(library)
    inputs.file(header)
    outputs.files(targetLib, targetHeader)
    doLast {
        library.get().asFile.copyTo(targetLib, overwrite = true)
        header.get().asFile.copyTo(targetHeader, overwrite = true)
    }
}
