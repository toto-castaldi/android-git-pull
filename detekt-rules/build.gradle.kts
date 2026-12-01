// Custom detekt rules of the project (REQ-NFR-002), loaded by the detekt task of :app and :git.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
}

dependencies {
    compileOnly(libs.detekt.api)

    testImplementation(libs.detekt.api)
    testImplementation(libs.detekt.test)
    testImplementation(libs.junit)
}

// The rule tests run with the unit tests of the quality gate (AGENTS.md §6).
tasks.register("testDebugUnitTest") {
    dependsOn(tasks.named("test"))
}
