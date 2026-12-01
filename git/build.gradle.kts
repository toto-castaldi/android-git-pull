plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.totocastaldi.android.gitpull.git"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
}

// :git never depends on :app nor on the UI framework (docs/design/modules.md).
dependencies {
    testImplementation(libs.junit)
}
