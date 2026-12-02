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
        // JGit ships no R8 rules (docs/design/integrations.md).
        consumerProguardFiles("consumer-rules.pro")
    }
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
}

// :git never depends on :app nor on the UI framework (docs/design/modules.md).
dependencies {
    implementation(libs.jgit)

    testImplementation(libs.junit)
}

// JVM integration tests (*IntegrationTest) create temporary folders, local repositories and local sockets, so
// they are not part of the closing gate: run them with -Pintegration (docs/design/test-strategy.md).
tasks.withType<Test>().configureEach {
    if (!project.hasProperty("integration")) exclude("**/*IntegrationTest*")
}
