// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // Reads app/google-services.json to connect the app to the owner's Firebase project
    alias(libs.plugins.google.services) apply false
}