plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}

android {
    namespace = "com.resonance.music"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "com.resonance.music"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "MB_PILOT", "false")
        buildConfigField("String", "MB_USER_AGENT", "\"\"")
    }
    buildFeatures { buildConfig = true }
    buildTypes {
        // MusicBrainz pilot (DEC-RAES-007) only in debug; the value is embedded in the debug APK and never printed.
        debug {
            val agent = providers.environmentVariable("RESONANCE_MB_USER_AGENT").orElse("").get()
            buildConfigField("boolean", "MB_PILOT", "true")
            buildConfigField("String", "MB_USER_AGENT", "\"" + agent.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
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
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
