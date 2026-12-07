import java.io.File
import java.security.KeyStore
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("com.google.gms.google-services")
}

fun normalizeKey(key: String): String =
    key.lowercase().replace(Regex("[^a-z0-9]"), "")

val allSigningEntries: Map<String, String> = buildMap {
    // Lowest precedence -> highest precedence
    System.getenv().forEach { (k, v) ->
        val trimmed = v?.trim()
        if (!trimmed.isNullOrEmpty()) put(normalizeKey(k), trimmed)
    }
    System.getProperties().forEach { (k, v) ->
        val keyStr = k?.toString()
        val valStr = v?.toString()?.trim()
        if (!keyStr.isNullOrEmpty() && !valStr.isNullOrEmpty()) {
            put(normalizeKey(keyStr), valStr)
        }
    }
    listOf(
        file("${rootDir}/local.properties"),
        file("${rootDir}/release.properties"),
        file("${rootDir}/signing.properties"),
        file("${rootDir}/key.properties"),
        file("${projectDir}/key.properties"),
        file("${rootDir}/keystore.properties"),
        file("${projectDir}/keystore.properties")
    )
        .filter { it.isFile }
        .forEach { propFile ->
            val props = Properties()
            propFile.inputStream().use { props.load(it) }
            props.forEach { (k, v) ->
                val keyStr = k?.toString()
                val valStr = v?.toString()?.trim()
                if (!keyStr.isNullOrEmpty() && !valStr.isNullOrEmpty()) {
                    put(normalizeKey(keyStr), valStr)
                }
            }
        }
    project.properties.forEach { (k, v) ->
        val valStr = (v as? String)?.trim()
        if (!valStr.isNullOrEmpty()) {
            put(normalizeKey(k), valStr)
        }
    }
}

fun resolveSigningValue(vararg candidateKeys: String): String? {
    for (candidate in candidateKeys) {
        val value = allSigningEntries[normalizeKey(candidate)]
        if (!value.isNullOrEmpty()) return value
    }
    return null
}

fun findReleaseKeystoreFile(storePath: String?): File? {
    if (!storePath.isNullOrEmpty()) {
        val explicit = listOf(file(storePath), rootProject.file(storePath)).firstOrNull { it.isFile }
        if (explicit != null) return explicit
    }
    val namedCandidates = listOf(
        file("${rootDir}/release.keystore"),
        file("${projectDir}/release.keystore"),
        file("${rootDir}/release.jks"),
        file("${projectDir}/release.jks"),
        file("${rootDir}/upload.keystore"),
        file("${rootDir}/upload-keystore.jks"),
        file("${rootDir}/keystore.jks"),
        file("${projectDir}/keystore.jks")
    ).firstOrNull { it.isFile }
    if (namedCandidates != null) return namedCandidates

    return listOf(rootDir, projectDir)
        .flatMap { dir -> dir.listFiles()?.toList().orEmpty() }
        .firstOrNull { f ->
            f.isFile &&
                !f.name.equals("debug.keystore", ignoreCase = true) &&
                (f.name.endsWith(".keystore", ignoreCase = true) ||
                    f.name.endsWith(".jks", ignoreCase = true) ||
                    f.name.endsWith(".p12", ignoreCase = true))
        }
}

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.foldcredit.xkrvqm"
        minSdk = 24
        targetSdk = 36
        versionCode = 6
        versionName = "6.0"
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    signingConfigs {
        create("release") {
            val storePath = resolveSigningValue(
                "android.injected.signing.store.file",
                "RELEASE_STORE_FILE",
                "RELEASE_KEYSTORE_FILE",
                "RELEASE_KEYSTORE_PATH",
                "RELEASE_KEYSTORE",
                "KEYSTORE_FILE",
                "KEYSTORE_PATH",
                "KEYSTORE",
                "ANDROID_KEYSTORE_FILE",
                "ANDROID_KEYSTORE_PATH",
                "ANDROID_SIGNING_KEYSTORE_PATH",
                "ANDROID_SIGNING_STORE_FILE",
                "UPLOAD_STORE_FILE",
                "UPLOAD_KEYSTORE_FILE",
                "UPLOAD_KEYSTORE_PATH",
                "SIGNING_STORE_FILE",
                "SIGNING_KEYSTORE_FILE",
                "SIGNING_KEYSTORE_PATH",
                "MYAPP_UPLOAD_STORE_FILE",
                "MYAPP_RELEASE_STORE_FILE",
                "STORE_FILE"
            )
            val resolvedFile = findReleaseKeystoreFile(storePath)
            val resolvedStorePassword = resolveSigningValue(
                "android.injected.signing.store.password",
                "RELEASE_STORE_PASSWORD",
                "RELEASE_STORE_PASS",
                "RELEASE_KEYSTORE_PASSWORD",
                "RELEASE_KEYSTORE_PASS",
                "RELEASE_PASSWORD",
                "KEYSTORE_PASSWORD",
                "KEYSTORE_PASS",
                "ANDROID_KEYSTORE_PASSWORD",
                "ANDROID_STORE_PASSWORD",
                "ANDROID_SIGNING_STORE_PASSWORD",
                "ANDROID_SIGNING_KEYSTORE_PASSWORD",
                "UPLOAD_STORE_PASSWORD",
                "UPLOAD_KEYSTORE_PASSWORD",
                "SIGNING_STORE_PASSWORD",
                "SIGNING_KEYSTORE_PASSWORD",
                "MYAPP_UPLOAD_STORE_PASSWORD",
                "MYAPP_RELEASE_STORE_PASSWORD",
                "STORE_PASSWORD",
                "STORE_PASS"
            )
            var resolvedKeyAlias = resolveSigningValue(
                "android.injected.signing.key.alias",
                "RELEASE_KEY_ALIAS",
                "RELEASE_KEYSTORE_ALIAS",
                "RELEASE_ALIAS",
                "KEY_ALIAS",
                "KEYSTORE_ALIAS",
                "ANDROID_KEY_ALIAS",
                "ANDROID_KEYSTORE_ALIAS",
                "ANDROID_SIGNING_KEY_ALIAS",
                "UPLOAD_KEY_ALIAS",
                "UPLOAD_KEYSTORE_ALIAS",
                "SIGNING_KEY_ALIAS",
                "SIGNING_KEYSTORE_ALIAS",
                "MYAPP_UPLOAD_KEY_ALIAS",
                "MYAPP_RELEASE_KEY_ALIAS",
                "ALIAS"
            )
            if (resolvedKeyAlias.isNullOrEmpty() &&
                resolvedFile != null &&
                resolvedFile.isFile &&
                !resolvedStorePassword.isNullOrEmpty()
            ) {
                resolvedKeyAlias = runCatching {
                    val ks = KeyStore.getInstance(KeyStore.getDefaultType())
                    resolvedFile.inputStream().use { ks.load(it, resolvedStorePassword.toCharArray()) }
                    ks.aliases().asSequence().firstOrNull()
                }.getOrNull()
            }
            val resolvedKeyPassword = resolveSigningValue(
                "android.injected.signing.key.password",
                "RELEASE_KEY_PASSWORD",
                "RELEASE_KEY_PASS",
                "KEY_PASSWORD",
                "KEY_PASS",
                "ANDROID_KEY_PASSWORD",
                "ANDROID_SIGNING_KEY_PASSWORD",
                "UPLOAD_KEY_PASSWORD",
                "SIGNING_KEY_PASSWORD",
                "MYAPP_UPLOAD_KEY_PASSWORD",
                "MYAPP_RELEASE_KEY_PASSWORD"
            ) ?: resolvedStorePassword

            if (resolvedFile != null &&
                resolvedFile.isFile &&
                !resolvedStorePassword.isNullOrEmpty() &&
                !resolvedKeyAlias.isNullOrEmpty() &&
                !resolvedKeyPassword.isNullOrEmpty()
            ) {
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
            signingConfig = signingConfigs.getByName("release")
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
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui:1.7.8")
    implementation("androidx.compose.foundation:foundation:1.7.8")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.navigation:navigation-compose:2.8.9")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Room local persistence (KSP)
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")

    // Kotlinx Serialization for type-safe Navigation Compose routes
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")

    // Firebase AI Logic & App Check (BoM-managed)
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-ai")
    implementation("com.google.firebase:firebase-appcheck-recaptcha")
    implementation("com.google.firebase:firebase-appcheck-debug")
}
