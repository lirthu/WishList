// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    id("com.google.devtools.ksp") version "2.3.5" apply false
    id("com.google.gms.google-services") version "4.6.0" apply false

}