plugins {
    id("com.android.application")
    kotlin("android")
}
android {
    namespace = "dev.steadytouch"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.steadytouch"
        minSdk = 26
        targetSdk = 35
        versionCode = (project.findProperty("steadyVersion")?.toString()?.toInt() ?: 41)
        versionName = if (versionCode == 41) "40.1" else "$versionCode.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":engine"))
    testImplementation(kotlin("test-junit"))
}
