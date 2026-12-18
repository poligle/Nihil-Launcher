import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseKeystore = System.getenv("NIHIL_KEYSTORE")?.let { file(it) }?.takeIf { it.isFile }

// The version is the last tag's, vMAJOR.MINOR.PATCH or vMAJOR.MINOR.PATCH-rc.N: at the tag it is
// that, and after it the same with how many commits and which one (0.5.0-3-gabc1234), so a build
// says where it comes from. -PnihilVersion=… says it where there is no git.
val nihilVersion: String = providers.gradleProperty("nihilVersion").orNull
    ?: runCatching {
        providers.exec {
            commandLine("git", "describe", "--tags", "--match", "v[0-9]*", "--dirty")
            isIgnoreExitValue = true
        }.standardOutput.asText.get().trim().removePrefix("v")
    }.getOrDefault("").ifEmpty { "0.0.0" }

fun versionCodeOf(name: String): Int {
    val match = Regex("""(\d+)\.(\d+)\.(\d+)(?:-rc\.(\d+))?""").matchEntire(name)
        ?: error("the version must be MAJOR.MINOR.PATCH or MAJOR.MINOR.PATCH-rc.N, not $name")
    val (major, minor, patch, rc) = match.destructured
    check(minor.toInt() < 100 && patch.toInt() < 100 && (rc.toIntOrNull() ?: 0) < 99) {
        "the version needs minor and patch below 100 and rc below 99, not $name"
    }
    return major.toInt() * 1_000_000 + minor.toInt() * 10_000 + patch.toInt() * 100 + (rc.toIntOrNull() ?: 99)
}

// The versionCode is the tag's: a build after it installs over it, and the next tag over both.
val nihilRelease: String = Regex("""^\d+\.\d+\.\d+(?:-rc\.\d+)?""").find(nihilVersion)?.value
    ?: error("the version must start MAJOR.MINOR.PATCH or MAJOR.MINOR.PATCH-rc.N, not $nihilVersion")
val nihilVersionCode = versionCodeOf(nihilRelease)

android {
    namespace = "com.nihilshell.launcher"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.nihilshell.launcher"
        minSdk = 31
        targetSdk = 36
        versionCode = nihilVersionCode
        versionName = nihilVersion
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("NIHIL_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NIHIL_KEY_ALIAS")
                keyPassword = System.getenv("NIHIL_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
