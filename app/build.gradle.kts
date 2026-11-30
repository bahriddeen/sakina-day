import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "uz.sakina"
    compileSdk = 37

    defaultConfig {
        applicationId = "uz.sakina.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 9
        versionName = "1.1.1"
    }

    // Release key lives outside the repo; credentials come from ~/.gradle/gradle.properties.
    val storeFilePath = providers.gradleProperty("MINDFUL_STORE_FILE").orNull
    signingConfigs {
        if (storeFilePath != null) {
            create("release") {
                storeFile = file(storeFilePath)
                storePassword = providers.gradleProperty("MINDFUL_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("MINDFUL_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("MINDFUL_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            if (storeFilePath != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    // The adhan notification channels hold their sound as a resource id, and a channel's sound can never change, so
    // the ids installed phones have are pinned (adhan-resource-ids.txt; AdhanSoundIdsTest checks them).
    androidResources { additionalParameters += listOf("--stable-ids", file("adhan-resource-ids.txt").path) }
    testOptions { unitTests { isIncludeAndroidResources = true } }
    // Room schemas for MigrationTest (Robolectric reads them from the debug build's assets; not in release).
    sourceSets.getByName("debug").assets.srcDir("$projectDir/schemas")
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

room { schemaDirectory("$projectDir/schemas") }

ksp { arg("room.generateKotlin", "true") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.reorderable)
    implementation(libs.glance.appwidget)
    debugImplementation(libs.compose.ui.test.manifest)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.adhan)
    // Alarm: reading barcodes on the phone, offline (no Google ML Kit).
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.room.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}
