import com.android.build.gradle.tasks.MergeSourceSetFolders
import groovy.json.JsonOutput
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    // AGP 9 đã tích hợp hỗ trợ Kotlin, không áp plugin kotlin-android nữa.
    alias(libs.plugins.kotlin.compose)
    // Ellen Phase 1 (Zalith wiring): copied engine code uses
    // kotlinx.serialization, @Parcelize and Room (KSP).
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.ellenjoe.launcher"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.ellenjoe.launcher"
        minSdk = 26
        targetSdk = 34
        versionCode = 7
        versionName = "0.4.0"
        vectorDrawables.useSupportLibrary = true
        // Ellen Phase 1 (Zalith wiring): engine is arm64-v8a only.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    // Ellen Phase 2 (Zalith wiring): native engine (libpojavexec & friends)
    // built from the C tree copied to src/main/jni/ (see
    // docs/ZALITH_INTEGRATION.md). Same NDK pin as upstream Zalith; CI
    // (.github/workflows/build-apk.yml) installs ndk;25.2.9519653.
    ndkVersion = "25.2.9519653"

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/jni/Android.mk")
        }
    }

    buildTypes {
        release {
            // Debug-signed cho test nội bộ: APK release build trên CI cài
            // được như bản debug. KHÔNG dùng để nộp Play Store; khi có
            // keystore thật sẽ thay bằng signing config đọc từ env.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        // Ellen Phase 1 (Zalith wiring): prefab publishing for bytehook
        // (consumed by the native build in Phase 2).
        prefab = true
        // Copied Zalith code reads BuildConfig.VERSION_NAME etc.
        buildConfig = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += "**/libbytehook.so"
        }
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    // Ellen Phase 1 (Zalith wiring): engine dependencies actually referenced
    // by the copied Zalith code (see docs/ZALITH_INTEGRATION.md).
    implementation(project(":InputMap"))
    implementation(libs.bytehook)
    implementation(libs.commons.io)
    implementation(libs.commons.compress)
    implementation(libs.commons.codec)
    implementation(libs.xz)
    implementation(libs.gson)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.okhttp)
    implementation(libs.material)
    implementation(libs.androidx.appcompat)
    implementation(libs.process.phoenix)
    implementation(libs.proxy.client.android)
    implementation(libs.mmkv)
    implementation(libs.coil)
    implementation(libs.coil.gif)
    implementation(libs.lunarcalendar)
    implementation(libs.toml4j)
    implementation(libs.maven.artifact)
    implementation(libs.jetbrains.annotations)
    // OpenNBT jar actually imported by the copied utils/NBT code; Zalith
    // ships it as a local jar, copied to app/libs/ in Phase 1.
    // Ellen Phase 2: also pull in the 7 renderer/natives AARs copied from
    // zalith-engine/ZalithLauncher/libs/ (NG-GL4ES, MobileGlues, Kopper-Zink,
    // SDL, OpenAL-Soft, LWJGL 3.3.3/3.4.1 natives) using the same atomic
    // fileTree mechanism upstream Zalith uses. abiFilters (arm64-v8a only)
    // trims the other ABIs inside the AARs at packaging time; the LWJGL
    // natives under assets/ are pruned to arm64-v8a after mergeAssets below.
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
    testImplementation("junit:junit:4.13.2")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation("org.robolectric:robolectric:4.15.1")
}

// ---------------------------------------------------------------------------
// Ellen Phase 2 (Zalith wiring): SHA-1 asset manifests for engine components.
//
// Ported from zalith-engine/ZalithLauncher/build.gradle.kts
// (writeAssetManifest / writeComponentAssetManifests, GPL-3.0 Zalith
// Launcher 2). The copied UnpackComponentsTask expects, for every component
// in com.movtery.zalithlauncher.components.Components, a manifest.json in
// the merged assets at <assetsDir>/manifest.json with fields
// {formatVersion=1, component=<assetsDir>, algorithm="SHA-1",
//  files=[{path,size,sha1}]}. These files do not exist in the upstream
// source tree; upstream generates them after merge<Variant>Assets (after
// pruning non-target ABI natives). We do the same here, pruned to
// arm64-v8a (Ellen ships arm64 only). Regenerate by running any build that
// executes mergeDebugAssets/mergeReleaseAssets, e.g.
//   ./gradlew :app:mergeDebugAssets
// The generated manifests land in the merged-assets output dir and are NOT
// committed back into src/main/assets.
// ---------------------------------------------------------------------------

fun File.sha1Hex(): String {
    val digest = MessageDigest.getInstance("SHA-1")
    inputStream().use { stream ->
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

fun writeAssetManifest(assetsDir: File, componentPath: String) {
    val componentDir = File(assetsDir, componentPath)
    require(componentDir.isDirectory) { "Missing component assets: $componentDir" }
    val files = componentDir.walkTopDown()
        .filter { it.isFile }
        .map { it.relativeTo(componentDir) }
        .filter { it.invariantSeparatorsPath != "version" && it.invariantSeparatorsPath != "manifest.json" }
        .sortedBy { it.invariantSeparatorsPath }
        .map { relativePath ->
            val path = relativePath.invariantSeparatorsPath
            val file = File(componentDir, path)
            linkedMapOf(
                "path" to path,
                "size" to file.length(),
                "sha1" to file.sha1Hex()
            )
        }
        .toList()
    require(files.isNotEmpty()) { "Component assets are empty: $componentDir" }

    val manifest = linkedMapOf(
        "formatVersion" to 1,
        "component" to componentPath,
        "algorithm" to "SHA-1",
        "files" to files
    )
    File(componentDir, "manifest.json").writeText(
        JsonOutput.prettyPrint(JsonOutput.toJson(manifest)) + "\n"
    )
}

fun writeComponentAssetManifests(assetsDir: File) {
    val componentPaths = mutableListOf(
        "components/auth_libs",
        "components/caciocavallo",
        "components/caciocavallo17",
        "components/launcher",
        "runtimes/jna"
    )
    val lwjglRoot = File(assetsDir, "app_runtime/lwjgl")
    require(lwjglRoot.isDirectory) { "Missing LWJGL assets: $lwjglRoot" }
    lwjglRoot.listFiles()
        ?.filter { it.isDirectory }
        ?.sortedBy { it.name }
        ?.forEach { componentPaths += "app_runtime/lwjgl/${it.name}" }
    componentPaths.forEach {
        writeAssetManifest(assetsDir, it)
    }
}

androidComponents {
    onVariants { variant ->
        afterEvaluate {
        val variantName = variant.name.replaceFirstChar { it.uppercaseChar() }
        val task = tasks.named("merge${variantName}Assets").get() as MergeSourceSetFolders
        task.inputs.property("ellenAssetArch", "arm64-v8a")
        task.doLast {
            val assetsDir = task.outputDir.get().asFile
            val abi = "arm64-v8a"
            // Prune non-arm64 natives merged in from the LWJGL AARs and the
            // copied JNA assets so the APK (and the manifests below) only
            // carry the arm64-v8a payloads Ellen can actually use.
            File(assetsDir, "app_runtime/lwjgl").listFiles()?.forEach { versionDir ->
                val nativesDir = File(versionDir, "natives")
                if (nativesDir.isDirectory) {
                    nativesDir.listFiles()?.forEach { dir ->
                        if (dir.isDirectory && dir.name != abi) {
                            logger.lifecycle("Removing non-target-arch natives: $dir")
                            dir.deleteRecursively()
                        }
                    }
                }
            }
            File(assetsDir, "runtimes/jna").listFiles()?.forEach { versionDir ->
                val nativesDir = File(versionDir, "natives")
                if (nativesDir.isDirectory) {
                    nativesDir.listFiles()?.forEach { dir ->
                        if (dir.isDirectory && dir.name != abi) {
                            logger.lifecycle("Removing non-target-arch JNA natives: $dir")
                            dir.deleteRecursively()
                        }
                    }
                }
            }
            writeComponentAssetManifests(assetsDir)
        }
        }
    }
}
