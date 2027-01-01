plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.dagger.hilt.android") version "2.61"
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.mochi.emulator.emulatormanager"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    packaging {
        resources.excludes.add("META-INF/*.kotlin_module")
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(project(":core:preferences"))
    implementation(project(":core:emulator-api"))
    implementation(project(":core:input"))
    implementation(project(":core:saves"))
    implementation(project(":emulation:mgba"))
    implementation(project(":emulation:melonds"))

    // Hilt
    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")

    // Coroutines & Flow
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}

kotlin.compilerOptions {
    optIn.add("kotlin.RequiresOptIn")
    optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
}
