import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(project(":apps:lirih_app:composeApp"))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.kotlinx.serialization.json)
}

compose.desktop {
    application {
        mainClass = "id.biz.litexly.lirih.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Lirih"
            packageVersion = "1.0.0"
            description = "End-to-end encrypted notes to yourself"
            vendor = "Kousozo"
            modules("java.instrument", "java.logging", "java.naming", "java.net.http", "java.sql", "jdk.unsupported")

            macOS {
                bundleID = "tech.kousozo.lirih"
            }
        }
    }
}
