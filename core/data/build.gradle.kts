plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.italobnunes.heimdall.core.data"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:model"))
    api(libs.androidx.datastore)
    implementation(libs.androidx.core.ktx)
}
