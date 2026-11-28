import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Общий модуль на чистом Kotlin: правила игры и DTO для обмена сервер <-> приложение.
// Kotlin Multiplatform: JVM — для сервера и Android, iOS — для приложения на iPhone.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // В Docker-образе сервера (SERVER_ONLY) iOS не нужен
    if (System.getenv("SERVER_ONLY") == null) {
        iosArm64()
        iosSimulatorArm64()
    }

    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        }
        jvmTest.dependencies {
            implementation("junit:junit:4.13.2")
        }
    }
}
