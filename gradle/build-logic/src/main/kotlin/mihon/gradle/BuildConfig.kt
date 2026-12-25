package mihon.gradle

import org.gradle.api.Project

interface BuildConfig {
    val includeTelemetry: Boolean
    val enableUpdater: Boolean
    val enableCodeShrink: Boolean
    val includeDependencyInfo: Boolean

    // KMK -->
    /** GitHub repository (owner/name) with the releases of this build, or empty for the official ones. */
    val updateRepository: String
    // KMK <--
}

val Project.Config: BuildConfig get() = object : BuildConfig {
    override val includeTelemetry: Boolean = project.hasProperty("include-telemetry")
    override val enableUpdater: Boolean = project.hasProperty("enable-updater")
    override val enableCodeShrink: Boolean = !project.hasProperty("disable-code-shrink")
    override val includeDependencyInfo: Boolean = project.hasProperty("include-dependency-info")

    // KMK -->
    override val updateRepository: String = project.findProperty("update-repository")?.toString().orEmpty()
    // KMK <--
}
