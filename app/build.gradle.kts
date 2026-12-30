import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun prop(name: String): String? =
    keystoreProps.getProperty(name) ?: System.getenv(name)

val releaseKeyFile = prop("LATCH_KEYSTORE")?.takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
val hasReleaseSigning = releaseKeyFile != null && releaseKeyFile.exists()

android {
    namespace = "com.burn140614.latch"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.burn140614.latch"
        minSdk = 26
        targetSdk = 35
        versionCode = 11
        versionName = "2.4"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeyFile
                storePassword = prop("LATCH_KEYSTORE_PASSWORD")
                keyAlias = prop("LATCH_KEY_ALIAS")
                keyPassword = prop("LATCH_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

if (!hasReleaseSigning) {
    val requireReleaseSigning = tasks.register("requireReleaseSigning") {
        doFirst {
            throw GradleException(
                "Release signing is not configured. Put the project release key in keystore.properties " +
                    "(LATCH_KEYSTORE, LATCH_KEYSTORE_PASSWORD, LATCH_KEY_ALIAS, LATCH_KEY_PASSWORD) or set " +
                    "the same environment variables. Release APKs must use the shared release key so they " +
                    "install over older versions and keep app data; the debug key is not allowed."
            )
        }
    }
    tasks.matching { it.name.startsWith("packageRelease") || it.name == "bundleRelease" }.configureEach {
        dependsOn(requireReleaseSigning)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:4.3")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
