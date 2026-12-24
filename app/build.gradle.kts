import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "io.github.backooo.lightsync"
    compileSdk = 34
    defaultConfig {
        applicationId = "io.github.backooo.lightsync"
        minSdk = 29
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }
    // The private key is not in the repo. Without keystore.properties the release build stays unsigned.
    val keyFile = rootProject.file("keystore.properties")
    if (keyFile.exists()) {
        val key = Properties().apply { keyFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = rootProject.file(key.getProperty("storeFile"))
            storePassword = key.getProperty("storePassword")
            keyAlias = key.getProperty("keyAlias")
            keyPassword = key.getProperty("keyPassword")
        }
        buildTypes.getByName("release") { signingConfig = signingConfigs.getByName("release") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging.resources.excludes += setOf("META-INF/versions/**", "META-INF/*.md", "META-INF/LICENSE*")
}
dependencies {
    implementation("org.bouncycastle:bctls-jdk18on:1.80") // DTLS-PSK, not available in Android itself
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
