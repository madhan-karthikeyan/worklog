import org.jetbrains.compose.desktop.application.dsl.TargetFormat
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
}
compose.desktop {
    application {
        mainClass = "com.worklog.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Deb, TargetFormat.Msi)
            packageName = "Worklog"
            packageVersion = "1.0.0"
            modules("java.sql", "jdk.unsupported")
            linux { appCategory = "Office" }
        }
    }
}

val copyNative by tasks.registering(Copy::class) {
    from(rootProject.file("native/build/desktop/libworklog_llama.so"))
    into(layout.buildDirectory.dir("resources/main/native"))
}
tasks.named("processResources") { dependsOn(copyNative) }
