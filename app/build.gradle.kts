plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example.pawpoint"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.pawpoint"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    // A3: RecyclerView adapter and ViewPager2 tabs
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // Stage 2: Firebase (free Spark plan). The BoM keeps all Firebase versions compatible.
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-analytics")
    // Google Sign-In (approved by owner): produces the ID token that Firebase Auth accepts.
    implementation(libs.play.services.auth)

    // Stage 3: Overpass web service client (Retrofit + Gson converter).
    implementation(libs.retrofit)
    implementation(libs.converter.gson)

    // Stage 4: free OpenStreetMap map tiles and markers (listed in docs/ARCHITECTURE.md).
    implementation(libs.osmdroid.android)

    // Stage 6: free WorkManager reminders and bundled offline ML Kit text recognition.
    implementation(libs.work.runtime)
    implementation(libs.mlkit.text.recognition)

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
