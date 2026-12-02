import com.totocastaldi.android.gitpull.gradle.LegalAssets

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The Apache-2.0 license of the app and of its Apache-2.0 dependencies, packaged as assets/LICENSE, and the
// license and notice texts of the other dependencies, taken from their JARs into legal/ (REQ-NFR-005).
val legalAssets = tasks.register<LegalAssets>("legalAssets") {
    files.from(rootProject.layout.projectDirectory.file("LICENSE"))
    files.from(rootProject.layout.projectDirectory.dir("legal").asFileTree)
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(legalAssets, LegalAssets::assets)
    }
}

android {
    namespace = "com.totocastaldi.android.gitpull"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.totocastaldi.android.gitpull"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // English only until a translation is added (REQ-NFR-002): resources of other languages, also those of the
    // libraries, are left out of the APK.
    androidResources {
        localeFilters += listOf("en")
    }

    // Gate check of the string resources (REQ-NFR-002), also on :git: texts written in layouts or set from
    // code, translations missing or extra, format arguments that do not match. Kotlin literals passed to
    // Compose are found by the detekt rule HardcodedComposeText (:detekt-rules).
    // The phonetic rules of commons-codec, a dependency of JGit, are not used by JGit (docs/design/integrations.md).
    packaging {
        resources.excludes += "org/apache/commons/codec/language/**"
    }

    lint {
        error += listOf(
            "HardcodedText",
            "SetTextI18n",
            "MissingTranslation",
            "ExtraTranslation",
            "StringFormatInvalid",
            "StringFormatMatches",
            "StringFormatCount"
        )
        checkDependencies = true
    }
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
}

dependencies {
    implementation(project(":git"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // The sync flow test creates a local remote repository on the device.
    androidTestImplementation(libs.jgit)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
