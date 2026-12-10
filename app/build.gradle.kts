import com.totocastaldi.android.gitpull.gradle.LegalAssets
import java.util.Properties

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

// Release signing (REQ-NFR-006, docs/design/configuration.md): the Gradle property gitpull.signing names a
// properties file outside the repository with storeFile, storePassword, keyAlias and keyPassword. Without it,
// or with an incomplete file, only the release build fails, with the reason; the other builds are unchanged.
val signingKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val signingPath = providers.gradleProperty("gitpull.signing").orNull?.trim()?.takeIf { it.isNotEmpty() }

// A path may start with ~/; a relative path is resolved against base.
fun resolvePath(path: String, base: File): File {
    val expanded = if (path.startsWith("~/")) System.getProperty("user.home") + path.substring(1) else path
    return File(expanded).let { if (it.isAbsolute) it else base.resolve(expanded) }
}
val signingFile = signingPath?.let { resolvePath(it, rootDir) }
val signing: Properties? = signingFile?.takeIf { it.isFile }?.let { file ->
    Properties().apply { file.inputStream().use(::load) }
}
val signingError: String? = when {
    signingFile == null ->
        "Release signing is not configured: set the Gradle property gitpull.signing (for example in " +
            "~/.gradle/gradle.properties) to the path of a properties file with ${signingKeys.joinToString()}. " +
            "See README.md, \"Build release\"."

    signing == null -> "Release signing file not found: $signingFile (Gradle property gitpull.signing)."

    else -> signingKeys.filter { signing.getProperty(it).isNullOrBlank() }.takeIf { it.isNotEmpty() }?.let {
        "Release signing file $signingFile lacks: ${it.joinToString()}."
    } ?: resolvePath(signing.getProperty("storeFile"), signingFile.parentFile).takeUnless { it.isFile }?.let {
        "Keystore not found: $it (storeFile in $signingFile)."
    }
}

val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    description = "Fails the release build when its signing is not configured (REQ-NFR-006)."
    val error = signingError
    doLast { if (error != null) throw GradleException(error) }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseSigning) }

// versionName is the backlog version in the version catalog; versionCode is derived from it as
// major * 10000 + minor * 100 + patch, so every release installs as an update of the previous one.
// The Gradle property gitpull.versionNameSuffix (e.g. "+main.abc1234") only marks the pre-release of
// main; versionCode is unchanged, so the pre-release still installs over the last release.
val appVersion = libs.versions.app.version.get()
val appVersionNameSuffix = providers.gradleProperty("gitpull.versionNameSuffix").orNull.orEmpty()
val appVersionCode = appVersion.split('.').map(String::toInt).let { (major, minor, patch) ->
    major * 10_000 + minor * 100 + patch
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
        versionCode = appVersionCode
        versionName = appVersion + appVersionNameSuffix
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingError == null && signing != null) {
            create("release") {
                storeFile = resolvePath(signing.getProperty("storeFile"), signingFile!!.parentFile)
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // The debug app installs beside the official one (TEC-004): instrumented tests and manual checks never
        // replace or uninstall the release app, which holds the user's configuration and tokens.
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            // R8 with the consumer rules of :git for JGit (SPIKE-002); the app itself needs no rules.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // English (default) and Italian (REQ-NFR-002): resources of other languages, also those of the libraries, are left
    // out of the APK. The generated locale config (res/resources.properties gives the default language) lists the
    // languages to Android, which offers them as the per-app language in its settings (REQ-SET-001).
    androidResources {
        localeFilters += listOf("en", "it")
        generateLocaleConfig = true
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
