plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.hairlosscompare.tracker"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.hairlosscompare.tracker"
        minSdk = 26
        targetSdk = 36
        versionCode = (findProperty("versionCode") as String? ?: "1").toInt()
        versionName = "1.0"
        // The emulator walk's build alone can open the example without its note, for the store pictures.
        buildConfigField("boolean", "WALK", hasProperty("walk").toString())
    }
    androidResources { localeFilters += "en" }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // The emulator walk installs the release build itself, signed with the debug key. The bundle for Google Play is signed outside.
            if (hasProperty("walk")) signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    dependenciesInfo { includeInApk = false }
    packaging { resources.excludes += "META-INF/{LICENSE,NOTICE,DEPENDENCIES}*" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-lifecycle:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    // Runs the website's own reading code (assets/engine.js) in plain Java.
    implementation("org.mozilla:rhino:1.9.3")
    testImplementation("junit:junit:4.13.2")
}
