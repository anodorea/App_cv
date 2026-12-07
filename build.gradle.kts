plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}

val localBuildRoot = providers.gradleProperty("cvLocalBuildDir").orNull?.takeIf { it.isNotBlank() }
if (localBuildRoot != null) {
    val rootBuildDir = file(localBuildRoot)
    layout.buildDirectory.set(rootBuildDir.resolve("root"))
    subprojects {
        layout.buildDirectory.set(rootBuildDir.resolve(name))
    }
}
