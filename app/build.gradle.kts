import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// ---------------------------------------------------------------------------
// Versioning
// ---------------------------------------------------------------------------
// version.properties is the default source of truth for local builds. CI may
// override it with -PversionName / -PversionCode, but release tags must match
// the committed file so the published APK is always reproducible.
val versionPropertiesFile = rootProject.file("version.properties")
val versionProperties = Properties().apply {
    if (versionPropertiesFile.exists()) {
        versionPropertiesFile.inputStream().use { load(it) }
    }
}

val resolvedVersionName: String =
    providers.gradleProperty("versionName").orNull?.takeIf { it.isNotBlank() }
        ?: versionProperties.getProperty("versionName")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "1.0.0"

val resolvedVersionCode: Int =
    providers.gradleProperty("versionCode").orNull?.toIntOrNull()
        ?: versionProperties.getProperty("versionCode")?.trim()?.toIntOrNull()
        ?: 1

// ---------------------------------------------------------------------------
// Release signing
// ---------------------------------------------------------------------------
// Local developers can keep credentials in the git-ignored
// keystore/keystore-credentials.txt file. CI provides the AIRWAVE_* env vars.
val localSigningCredentials: Map<String, String> = run {
    val credentialsFile = rootProject.file("keystore/keystore-credentials.txt")
    if (!credentialsFile.exists()) {
        emptyMap()
    } else {
        credentialsFile.readLines()
            .mapNotNull { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@mapNotNull null
                val separator = line.indexOf('=')
                if (separator <= 0) return@mapNotNull null
                line.substring(0, separator).trim() to line.substring(separator + 1).trim()
            }
            .toMap()
    }
}

fun signingValue(envName: String, vararg localKeys: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: localKeys.firstNotNullOfOrNull { localSigningCredentials[it]?.takeIf(String::isNotBlank) }

val releaseKeystoreFile = run {
    val path = System.getenv("AIRWAVE_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
        ?: localSigningCredentials["KEYSTORE_PATH"]
    path?.let { file(it) }?.takeIf { it.exists() }
}
val releaseStorePassword = signingValue("AIRWAVE_KEYSTORE_PASSWORD", "KEYSTORE_PASSWORD", "STORE_PASSWORD", "PASSWORD")
val releaseKeyAlias = signingValue("AIRWAVE_KEY_ALIAS", "KEY_ALIAS")
val releaseKeyPassword = signingValue("AIRWAVE_KEY_PASSWORD", "KEY_PASSWORD", "PASSWORD")
val hasReleaseSigning = releaseKeystoreFile != null &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "com.airwave.wifianalyzer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.airwave.wifianalyzer"
        minSdk = 26
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

// Never publish an unsigned (or accidentally ephemeral-key-signed) release.
// Debug builds and unit tests are unaffected.
val verifyReleaseSigning = tasks.register("verifyReleaseSigning") {
    group = "verification"
    description = "Verifies that release signing credentials are available."
    doLast {
        if (!hasReleaseSigning) {
            throw GradleException(
                "Release signing is not configured. Add keystore/keystore-credentials.txt " +
                    "(KEYSTORE_PATH, KEY_ALIAS, PASSWORD) for local builds, or set " +
                    "AIRWAVE_KEYSTORE_PATH / AIRWAVE_KEYSTORE_PASSWORD / AIRWAVE_KEY_ALIAS / " +
                    "AIRWAVE_KEY_PASSWORD in CI. Refusing to build an unsigned release APK."
            )
        }
    }
}

tasks.configureEach {
    if (name == "assembleRelease" || name == "packageRelease" || name == "bundleRelease") {
        dependsOn(verifyReleaseSigning)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}
