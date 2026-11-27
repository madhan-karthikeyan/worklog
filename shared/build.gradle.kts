import org.jetbrains.kotlin.gradle.dsl.JvmTarget
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}
kotlin {
    android {
        namespace = "com.worklog.shared"
        compileSdk = 37
        minSdk = 26
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    jvm("desktop") { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    sourceSets {
        getByName("androidMain").kotlin.srcDir("src/jvmSharedMain/kotlin")
        getByName("desktopMain").kotlin.srcDir("src/jvmSharedMain/kotlin")
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            
            api(libs.room.runtime)
            implementation("androidx.sqlite:sqlite-bundled:2.7.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.coroutines.test)
        }
        getByName("desktopMain").dependencies { implementation(compose.desktop.currentOs) }
        getByName("desktopTest").dependencies { implementation(libs.junit) }
    }
}
dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspDesktop", libs.room.compiler)
}
room { schemaDirectory("$projectDir/schemas") }

tasks.withType<Test>().configureEach {
    systemProperty("worklog.native", rootProject.file("native/build/desktop/libworklog_llama.so").absolutePath)
    systemProperty("worklog.model", rootProject.file("models/qwen2.5-1.5b-instruct-q4_k_m.gguf").absolutePath)
}
