import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "com.worklog.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.worklog.app"
        minSdk = 26
        targetSdk = 36
        ndk { abiFilters.add("arm64-v8a") }
        versionCode = 16
        versionName = "1.0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    val signingPath = providers.environmentVariable("WORKLOG_KEYSTORE").orNull
    signingConfigs {
        if (signingPath != null) create("stable") {
            storeFile = file(signingPath)
            storePassword = providers.environmentVariable("WORKLOG_STORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("WORKLOG_KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("WORKLOG_KEY_PASSWORD").get()
        }
    }
    buildTypes {
        debug { if (signingPath != null) signingConfig = signingConfigs.getByName("stable") }
        release {
            if (signingPath != null) signingConfig = signingConfigs.getByName("stable")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}
room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(project(":shared"))
    implementation("androidx.core:core-ktx:1.18.0")
    implementation(platform(libs.compose.bom))
    androidTestImplementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.compose.preview)
    debugImplementation(libs.compose.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.savedstate)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.coroutines.android)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation("androidx.sqlite:sqlite-bundled:2.7.1")
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.compose.test)
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
    debugImplementation(libs.compose.test.manifest)
}

