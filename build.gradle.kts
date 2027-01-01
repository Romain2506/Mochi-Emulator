// Top-level build file where you can add configuration options common to all sub-projects/modules.

plugins {
    id("com.android.application") version "9.2.1" apply false
    id("com.android.library") version "9.2.1" apply false
    id("org.jetbrains.kotlin.jvm") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    id("com.google.dagger.hilt.android") version "2.61" apply false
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
                requested.group == "com.google.testing.platform" && version.startsWith("0.0.9-alpha0") &&
                    version.takeLast(2).toIntOrNull() in 1..3 ->
                    useVersion("0.0.9-alpha04")
                requested.group == "org.jetbrains.kotlin" && requested.name in setOf(
                    "kotlin-stdlib", "kotlin-stdlib-common", "kotlin-stdlib-jdk7", "kotlin-stdlib-jdk8",
                    "kotlin-reflect", "kotlin-script-runtime", "kotlin-metadata-jvm", "kotlin-parcelize-runtime",
                    "kotlin-build-tools-api", "kotlin-build-tools-impl", "kotlin-build-tools-cri-impl",
                    "kotlin-compiler-embeddable", "kotlin-compiler-runner", "kotlin-daemon-client",
                    "kotlin-daemon-embeddable"
                ) -> useVersion("2.4.21")
                requested.group == "com.google.crypto.tink" && requested.name == "tink" ->
                    useVersion("1.24.0")
                requested.group == "org.apache.commons" && requested.name == "commons-lang3" ->
                    useVersion("3.20.0")
                requested.group == "org.apache.httpcomponents" && requested.name == "httpclient" ->
                    useVersion("4.5.14")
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
        suppressionFiles = listOf(rootProject.file(".github/dependency-check-suppressions.xml").absolutePath)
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
