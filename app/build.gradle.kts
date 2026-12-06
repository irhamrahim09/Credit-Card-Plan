import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystoreProps = Properties().apply {
    listOf(
        file("${rootDir}/keystore.properties"),
        file("${projectDir}/keystore.properties"),
        file("${rootDir}/signing.properties"),
        file("${rootDir}/local.properties")
    )
        .filter { it.isFile }
        .forEach { propFile ->
            propFile.inputStream().use { load(it) }
        }
}

fun resolveSigningValue(vararg keys: String): String? {
    for (key in keys) {
        val fromProps = keystoreProps.getProperty(key)?.trim()
        if (!fromProps.isNullOrEmpty()) return fromProps
        val fromGradle = (project.findProperty(key) as? String)?.trim()
        if (!fromGradle.isNullOrEmpty()) return fromGradle
        val fromSysProp = System.getProperty(key)?.trim()
        if (!fromSysProp.isNullOrEmpty()) return fromSysProp
        val fromEnv = System.getenv(key)?.trim()
        if (!fromEnv.isNullOrEmpty()) return fromEnv
    }
    return null
}

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.foldcredit.xkrvqm"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        create("release") {
            val storePath = resolveSigningValue(
                "android.injected.signing.store.file",
                "RELEASE_STORE_FILE",
                "RELEASE_KEYSTORE_FILE",
                "RELEASE_KEYSTORE_PATH",
                "KEYSTORE_FILE",
                "KEYSTORE_PATH",
                "ANDROID_KEYSTORE_FILE",
                "ANDROID_KEYSTORE_PATH",
                "UPLOAD_STORE_FILE",
                "UPLOAD_KEYSTORE_FILE",
                "UPLOAD_KEYSTORE_PATH",
                "SIGNING_STORE_FILE",
                "SIGNING_KEYSTORE_FILE",
                "SIGNING_KEYSTORE_PATH",
                "MYAPP_UPLOAD_STORE_FILE",
                "STORE_FILE",
                "releaseStoreFile",
                "keystoreFile",
                "keystorePath",
                "storeFile"
            )
            val resolvedFile = if (storePath != null) {
                listOf(file(storePath), rootProject.file(storePath)).firstOrNull { it.isFile }
                    ?: file(storePath)
            } else {
                listOf(
                    file("${rootDir}/release.keystore"),
                    file("${projectDir}/release.keystore"),
                    file("${rootDir}/release.jks"),
                    file("${rootDir}/upload.keystore"),
                    file("${rootDir}/upload-keystore.jks"),
                    file("${rootDir}/keystore.jks")
                ).firstOrNull { it.isFile }
            }
            val resolvedStorePassword = resolveSigningValue(
                "android.injected.signing.store.password",
                "RELEASE_STORE_PASSWORD",
                "RELEASE_KEYSTORE_PASSWORD",
                "KEYSTORE_PASSWORD",
                "ANDROID_KEYSTORE_PASSWORD",
                "UPLOAD_STORE_PASSWORD",
                "UPLOAD_KEYSTORE_PASSWORD",
                "SIGNING_STORE_PASSWORD",
                "SIGNING_KEYSTORE_PASSWORD",
                "MYAPP_UPLOAD_STORE_PASSWORD",
                "STORE_PASSWORD",
                "releaseStorePassword",
                "keystorePassword",
                "storePassword"
            )
            val resolvedKeyAlias = resolveSigningValue(
                "android.injected.signing.key.alias",
                "RELEASE_KEY_ALIAS",
                "RELEASE_KEYSTORE_ALIAS",
                "KEY_ALIAS",
                "ANDROID_KEY_ALIAS",
                "UPLOAD_KEY_ALIAS",
                "SIGNING_KEY_ALIAS",
                "MYAPP_UPLOAD_KEY_ALIAS",
                "releaseKeyAlias",
                "keyAlias"
            )
            val resolvedKeyPassword = resolveSigningValue(
                "android.injected.signing.key.password",
                "RELEASE_KEY_PASSWORD",
                "KEY_PASSWORD",
                "ANDROID_KEY_PASSWORD",
                "UPLOAD_KEY_PASSWORD",
                "SIGNING_KEY_PASSWORD",
                "MYAPP_UPLOAD_KEY_PASSWORD",
                "releaseKeyPassword",
                "keyPassword"
            ) ?: resolvedStorePassword

            if (resolvedFile != null && resolvedFile.isFile) {
                storeFile = resolvedFile
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            } else {
                storeFile = file("${rootDir}/debug.keystore")
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            } else {
                signingConfig = signingConfigs.getByName("debugConfig")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    // Minimal dependency footprint for smallest APK size & lowest RAM usage
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui:1.7.8")
    implementation("androidx.compose.foundation:foundation:1.7.8")
}
