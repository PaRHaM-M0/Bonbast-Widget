plugins {
    id("com.android.application")
}

// ---- Versioning -------------------------------------------------------------------------------
// VERSION_NAME in gradle.properties is the single source of truth (Semantic Versioning).
// versionCode = MAJOR * 10000 + MINOR * 100 + PATCH, so it always grows with the version
// (2.0.0 -> 20000, 2.1.3 -> 20103) and Android accepts every new release as an update.
// CI may append a pre-release suffix for test builds (e.g. "-dev.42"); the code stays the same.
val semver: String = providers.gradleProperty("VERSION_NAME").get().trim()
val semverMatch = Regex("""^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$""").matchEntire(semver)
    ?: throw GradleException("VERSION_NAME must be MAJOR.MINOR.PATCH, got '$semver'")
val (vMajor, vMinor, vPatch) = semverMatch.destructured.toList().map { it.toInt() }
require(vMinor < 100 && vPatch < 100) { "MINOR and PATCH must be below 100 for versionCode" }
val appVersionCode = vMajor * 10000 + vMinor * 100 + vPatch
val appVersionName = semver + System.getenv("VERSION_SUFFIX").orEmpty()

// Release signing. Every build must use the SAME key, otherwise Android refuses to install an
// update over the previous version. The repo carries a dedicated key for this personal app
// (signing/release.p12); GitHub secrets / env variables override it if they are set.
val signingStoreFile: String = System.getenv("SIGNING_STORE_FILE")
    ?: rootProject.file("signing/release.p12").path
val hasSigningKey = file(signingStoreFile).exists()

android {
    namespace = "com.parham.bonbastwidget"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.parham.bonbastwidget"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (hasSigningKey) {
            create("release") {
                storeFile = file(signingStoreFile)
                storeType = "pkcs12"
                storePassword = System.getenv("SIGNING_STORE_PASSWORD").orEmpty().ifEmpty { "i8bfCz_bGxpOVbBjo3bQV6owYw1GmCCI" }
                keyAlias = System.getenv("SIGNING_KEY_ALIAS").orEmpty().ifEmpty { "bonbast" }
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD").orEmpty().ifEmpty { "i8bfCz_bGxpOVbBjo3bQV6owYw1GmCCI" }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasSigningKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    // The app itself has zero dependencies: only the Android framework.
    testImplementation("junit:junit:4.13.2")
    // android.jar only ships stubs of org.json, so unit tests need the real implementation.
    testImplementation("org.json:json:20240303")
}
