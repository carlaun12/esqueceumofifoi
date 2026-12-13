import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val signingDirectory = file("${System.getProperty("user.home")}/.config/esqueceu-mo-fi-foi")
val signingPropertiesFile = signingDirectory.resolve("signing.properties")
val releaseSigning = signingPropertiesFile.takeIf { it.isFile }?.inputStream()?.use { input ->
    Properties().apply { load(input) }
}

android {
    namespace = "com.esqueceu.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.esqueceu.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0-beta.1"
    }
    if (releaseSigning != null) {
        signingConfigs {
            create("release") {
                storeFile = signingDirectory.resolve("release.p12")
                storeType = "PKCS12"
                keyAlias = "esqueceu-release"
                val password = checkNotNull(releaseSigning.getProperty("storePassword")) {
                    "storePassword ausente em ${signingPropertiesFile.path}"
                }
                storePassword = password
                keyPassword = password
            }
        }
        buildTypes.named("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets {
        getByName("main").java.srcDir("../shared/src/main/kotlin")
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
