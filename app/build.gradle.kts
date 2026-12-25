import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}
val configuredBuildPython: String? = localProperties.getProperty("chaquopy.buildPython")

android {
    namespace = "com.sunny.supernotepocket"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sunny.supernotepocket"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        ndk {
            abiFilters += listOf("arm64-v8a")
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
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

chaquopy {
    defaultConfig {
        version = "3.13"
        if (!configuredBuildPython.isNullOrBlank()) {
            buildPython(configuredBuildPython)
        }
        pip {
            options("--no-deps")
            // Chaquopy native runtime shared libraries for pillow, numpy, lxml (arm64-v8a)
            install("chaquopy-freetype>=2.9.1")
            install("chaquopy-libjpeg>=1.5.3")
            install("chaquopy-libgfortran>=4.9")
            install("chaquopy-openblas>=0.2.20")
            install("chaquopy-libcxx>=11000")
            install("chaquopy-libxml2>=2.9.8")
            install("chaquopy-libxslt>=1.1.32")

            // Core binary wheels for cp313 android_24_arm64_v8a
            install("pillow==11.0.0")
            install("numpy==1.26.2")
            install("lxml==5.3.0")
            install("charset-normalizer==3.5.3")

            // Pure-Python wheels required by supernotelib 0.7.3 (omitting unused desktop-only fusepy)
            install("reportlab==4.5.1")
            install("webencodings==0.6.1")
            install("tinycss2==1.5.1")
            install("cssselect2==0.10.1")
            install("svglib==2.6.0")
            install("colour==0.1.5")
            install("potracer==0.0.4")
            install("pypng==0.20220715.0")
            install("svgwrite==1.4.3")
            install("supernotelib==0.7.3")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.security:security-crypto:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
