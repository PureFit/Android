plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.purefit.app"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        val localProps = org.jetbrains.kotlin.konan.properties.loadProperties(
            rootProject.file("local.properties").absolutePath
        )

        applicationId = "com.purefit.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "STRIPE_MONTHLY_PRICE_ID", "\"${localProps["STRIPE_MONTHLY_PRICE_ID"]}\"")
        buildConfigField("String", "STRIPE_ANNUAL_PRICE_ID", "\"${localProps["STRIPE_ANNUAL_PRICE_ID"]}\"")
        buildConfigField("String", "STRIPE_SUCCESS_URL", "\"${localProps["STRIPE_SUCCESS_URL"]}\"")
        buildConfigField("String", "STRIPE_CANCEL_URL", "\"${localProps["STRIPE_CANCEL_URL"]}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    // Retrofit + JSON
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    // Animations
    implementation("androidx.compose.animation:animation:1.6.4")

    // DataStore (для хранения токенов)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Coil (загрузка изображений)
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("io.coil-kt:coil-gif:2.6.0")

    // ExoPlayer (MP4 video playback)
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")

    // Extended Material Icons (bottom nav icons)
    implementation("androidx.compose.material:material-icons-extended")

    // Google Fonts for Compose (Onest, Sofia Sans Extra Condensed)
    implementation("androidx.compose.ui:ui-text-google-fonts")

    // Drag-to-reorder for LazyColumn/LazyRow
    implementation("sh.calvin.reorderable:reorderable:2.4.0")

    // Google Sign-In
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    // SignalR
    implementation("com.microsoft.signalr:signalr:8.0.0")


    // Tests
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}