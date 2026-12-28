// What the app needs from a price scanner: the TextScanner interface and its result types, plus
// the amount parser shared with the calculator. Public; implemented by :scanner (closed source)
// and :scanner-basic.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vaporsquid.currencycamera.scanner.api"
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
    // TextScanner reads CameraX frames.
    api(libs.androidx.camera.core)

    testImplementation(libs.junit)
}
