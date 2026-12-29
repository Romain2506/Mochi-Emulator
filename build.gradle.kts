// Top-level build file where you can add configuration options common to all sub-projects/modules.

plugins {
    id("com.android.application") version "8.8.2" apply false
    id("com.android.library") version "8.8.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.27" apply false
    id("com.google.dagger.hilt.android") version "2.50" apply false
    id("org.owasp.dependencycheck") version "12.2.2" apply false
}

allprojects {
    group = "com.mochi.emulator"
    version = "1.0.0-SNAPSHOT"

    // Keep tool and test classpaths on maintained patch lines as well.
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            val version = requested.version.orEmpty()
            when {
                requested.group == "io.netty" && version.startsWith("4.1.") ->
                    useVersion("4.1.142.Final")
                requested.group == "io.grpc" && version.startsWith("1.57.") ->
                    useVersion("1.76.0")
                requested.group == "com.google.protobuf" && version.startsWith("3.") ->
                    useVersion("3.25.8")
                requested.group == "commons-io" && requested.name == "commons-io" ->
                    useVersion("2.22.0")
                requested.group == "com.google.guava" && requested.name == "guava" &&
                    version.substringBefore(".").toIntOrNull()?.let { it < 33 } == true ->
                    useVersion(if (version.endsWith("-android")) "33.5.0-android" else "33.5.0-jre")
            }
        }
    }

    // Apply dependency check to all projects
    apply(plugin = "org.owasp.dependencycheck")

    // Dependency Check configuration - configure the extension (not the task)
    configure<org.owasp.dependencycheck.gradle.extension.DependencyCheckExtension> {
        formats = listOf("HTML")
        failBuildOnCVSS = 7.0f
        skipTestGroups = false
        failOnError = true
        autoUpdate = true
        nvd.datafeedUrl.set("https://nvd.nist.gov/feeds/json/cve/2.0/nvdcve-2.0-{0}.json.gz")
        nvd.validForHours = 24
        nvd.maxRetryCount = 3
    }
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory.get().asFile)
}