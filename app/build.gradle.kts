import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.italobnunes.heimdall"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.italobnunes.heimdall"
        minSdk = 26
        targetSdk = 36
        versionCode = 9
        versionName = "1.0.1"
    }

    // Chave de release fora do repositório. Procura keystore.properties na raiz do projeto
    // e, se não houver, em ~/.heimdall/keystore.properties. Campos: storeFile, storePassword, keyAlias, keyPassword.
    val keystoreProps = listOf(
        rootProject.file("keystore.properties"),
        File(System.getProperty("user.home"), ".heimdall/keystore.properties"),
    ).firstOrNull { it.isFile }?.let { file ->
        Properties().apply { file.inputStream().use { load(it) } }
    }
    if (keystoreProps != null) {
        signingConfigs {
            create("release") {
                storeFile = File(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    } else {
        logger.warn("keystore.properties não encontrado: o APK de release será assinado com a chave de debug.")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Chave própria se existir keystore.properties; senão, a de debug (só para testes locais).
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:ui"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.coil.compose)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
