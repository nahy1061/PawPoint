import java.util.Properties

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

    // Stage 9: release signing. The keystore (keystore/pawpoint-release.jks) and
    // local.properties are both gitignored, so no key or password is ever committed.
    // If local.properties has no release.* entries the release build stays unsigned.
    signingConfigs {
        create("release") {
            val props = Properties()
            val propsFile = rootProject.file("local.properties")
            if (propsFile.exists()) {
                propsFile.inputStream().use { props.load(it) }
            }
            props.getProperty("release.storeFile")?.let { storeFile = rootProject.file(it) }
            storePassword = props.getProperty("release.storePassword")
            keyAlias = props.getProperty("release.keyAlias")
            keyPassword = props.getProperty("release.keyPassword")
        }
    }

    buildTypes {
        release {
            // Stage 9: R8 shrinks/optimises the release APK (free and local).
            // Gson reflection needs the keep rules in proguard-rules.pro.
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            }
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
