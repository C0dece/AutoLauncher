import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use(::load)
    }
}

android {
    namespace = "com.autolauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.autolauncher"
        minSdk = 29 // Android 10 (Teyes CC3)
        targetSdk = 34
        versionCode = 3
        versionName = "0.1.2"
        val gistToken = (keystoreProps.getProperty("gistToken") ?: System.getenv("AUTOLAUNCHER_GIST_TOKEN") ?: "")
            .trim()
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        buildConfigField("String", "GIST_TOKEN", "\"$gistToken\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseStorePath = (keystoreProps.getProperty("storeFile") ?: System.getenv("AUTOLAUNCHER_KEYSTORE_PATH"))?.trim()
    val releaseStoreFile = releaseStorePath?.takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
    val hasReleaseKeystore = releaseStoreFile?.exists() == true

    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                storeFile = releaseStoreFile
                storePassword = (keystoreProps.getProperty("storePassword") ?: System.getenv("AUTOLAUNCHER_KEYSTORE_PASSWORD"))?.trim()
                keyAlias = (keystoreProps.getProperty("keyAlias") ?: System.getenv("AUTOLAUNCHER_KEYSTORE_ALIAS"))?.trim()
                keyPassword = (keystoreProps.getProperty("keyPassword") ?: System.getenv("AUTOLAUNCHER_KEYSTORE_PASSWORD_KEY")
                    ?: System.getenv("AUTOLAUNCHER_KEY_PASSWORD"))?.trim()
            }
        }
    }

    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            dimension = "edition"
            buildConfigField("boolean", "OBD_ENABLED", "true")
            buildConfigField("String", "EDITION_NAME", "\"full\"")
            resValue("string", "app_name", "AutoLauncher")
        }
        create("lite") {
            dimension = "edition"
            buildConfigField("boolean", "OBD_ENABLED", "false")
            buildConfigField("String", "EDITION_NAME", "\"lite\"")
            resValue("string", "app_name", "AutoLauncher Lite")
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
}

dependencies {
    implementation(project(":core"))
    implementation(project(":launcher"))
    implementation(project(":map-host"))
    implementation(project(":media"))
    implementation(project(":shade"))
    implementation(project(":telemetry"))
    implementation(project(":updater"))
    implementation(project(":diagnostics"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    compileOnly("de.robv.android.xposed:api:82")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)

    implementation(libs.kotlinx.coroutines.android)
}
