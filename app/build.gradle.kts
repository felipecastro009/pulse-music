plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.resonance.music"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "com.resonance.music"
        minSdk = 26
        targetSdk = 36
        versionCode = 15
        versionName = "1.0.0-beta.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "MB_PILOT", "false")
        buildConfigField("String", "MB_USER_AGENT", "\"\"")
        buildConfigField("boolean", "REAL_PLAYBACK", "true")
        buildConfigField("boolean", "YTM_PILOT", "true")
    }
    buildFeatures { buildConfig = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Use local debug keystore for unsigned alpha builds when no release keystore env is provided
            signingConfig = signingConfigs.getByName("debug")
        }
        // MusicBrainz pilot (DEC-RAES-007) only in debug; the value is embedded in the debug APK and never printed.
        debug {
            val agent = providers.environmentVariable("RESONANCE_MB_USER_AGENT").orElse("").get()
            buildConfigField("boolean", "MB_PILOT", "true")
            buildConfigField("String", "MB_USER_AGENT", "\"" + agent.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
            // Real Media3 engine (DEC-RAES-015), debug only and opt-in; the simulated engine stays the default.
            val realPlayback = providers.environmentVariable("RESONANCE_REAL_PLAYBACK").orElse("").get() == "1"
            buildConfigField("boolean", "REAL_PLAYBACK", realPlayback.toString())
            // YouTube Music provider, anonymous path only (DEC-RAES-016/017): debug only and opt-in, false in release.
            val ytmPilot = providers.environmentVariable("RESONANCE_YTM_PILOT").orElse("").get() == "1"
            buildConfigField("boolean", "YTM_PILOT", ytmPilot.toString())
        }
    }
}

dependencies {
    implementation(platform(libs.bom))
    implementation(libs.activity)
    implementation(libs.material)
    implementation(libs.icons)
    implementation(libs.navigation)
    implementation(libs.lifecycle)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.okhttp)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.serialization.json)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
