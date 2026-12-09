// Pacote de ícones mínimo, só para testar o leitor de pacotes do Heimdall.
// Segue o formato dos launchers de celular: res/xml/appfilter.xml e res/xml/drawable.xml.
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.italobnunes.heimdall.sampleiconpack"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "io.github.italobnunes.heimdall.sampleiconpack"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}
