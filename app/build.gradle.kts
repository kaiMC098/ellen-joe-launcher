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
        versionCode = 6
        versionName = "0.3.3"
        vectorDrawables.useSupportLibrary = true
        // Ellen Phase 1 (Zalith wiring): engine is arm64-v8a only.
        // NOTE: no externalNativeBuild/ndkBuild yet — that is Phase 2.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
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
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))
    testImplementation("junit:junit:4.13.2")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation("org.robolectric:robolectric:4.15.1")
}
