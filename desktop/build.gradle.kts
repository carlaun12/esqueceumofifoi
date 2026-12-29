plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    jvmToolchain(17)
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    sourceSets.main {
        kotlin.srcDir("../shared/src/main/kotlin")
        resources.srcDir("../shared/src/main/resources")
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0")
    implementation("org.json:json:20250517")
    implementation("org.jmdns:jmdns:3.6.5")
    testImplementation("junit:junit:4.13.2")
    testImplementation(compose.desktop.uiTestJUnit4)
}

compose {
    desktop {
        application {
            mainClass = "com.esqueceu.app.MainKt"
            nativeDistributions {
                packageName = "EsqueceuMoFiFoi"
                packageVersion = "0.2.0"
                includeAllModules = true
            }
        }
    }
}
