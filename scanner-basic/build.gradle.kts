plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vaporsquid.currencycamera.scanner.basic"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    api(project(":scanner-api"))

    implementation(libs.play.services.mlkit.text.recognition)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.koin.core)
}
