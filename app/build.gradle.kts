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
        versionCode = 10
        versionName = "1.1.0"
        // Mostrados em Sobre › Heimdall. Atualize a data junto com a versão.
        buildConfigField("String", "RELEASE_DATE", "\"2026-12-10\"")
        buildConfigField("String", "REPOSITORY_URL", "\"https://github.com/italobnunes/heimdall-UI\"")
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

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

/** Copia o CHANGELOG.md da raiz para os assets do APK (tela "Novidades desta versão"). */
abstract class CopyChangelog : DefaultTask() {
    @get:InputFile
    abstract val source: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile.apply { mkdirs() }
        source.get().asFile.copyTo(File(out, "CHANGELOG.md"), overwrite = true)
    }
}

val copyChangelog = tasks.register<CopyChangelog>("copyChangelog") {
    source.set(rootProject.layout.projectDirectory.file("CHANGELOG.md"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyChangelog, CopyChangelog::outputDir)
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:ui"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.zxing.core)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
