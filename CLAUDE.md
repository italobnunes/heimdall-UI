# Heimdall UI

Launcher para Android TV (Kotlin + Jetpack Compose for TV). Módulos: `app`, `core:model`, `core:data`, `core:ui`
e `sample-iconpack`. O código e os comentários são em português; os textos da interface ficam em
`res/values` (inglês) e `res/values-pt` (português).

## Como compilar (app do Claude no Windows)

- **Rode o Gradle pelo terminal do app** (aba de terminal / `run_in_terminal`), não pelas ferramentas Bash ou
  PowerShell do Claude. Nelas o daemon do Gradle falha com `Unable to establish loopback connection`, mesmo com
  o sandbox desligado.
- **Android SDK:** use `E:\Android\Sdk`. O `local.properties` (ignorado pelo git) precisa ter:
  ```
  sdk.dir=E\:\\Android\\Sdk
  ```
  Se o arquivo não existir, crie-o com essa linha antes de compilar.
- **Não use** o `ANDROID_HOME` da máquina (`C:\Users\italonunes\AppData\Local\Android\Sdk`). Essa pasta só
  existe na cópia privada do AppData que o app do Claude mantém, e o terminal real não a enxerga.
- **Comando:** redirecione a saída para um arquivo e leia-o depois.
  ```powershell
  .\gradlew.bat :app:assembleDebug --console=plain *> build-check.log
  ```
  O log sai em UTF-16. No Bash, leia com `iconv -f UTF-16 -t UTF-8 build-check.log`. Apague o
  `build-check.log` ao terminar.
- **APKs:** `app/build/outputs/apk/debug/app-debug.apk` e `app/build/outputs/apk/release/app-release.apk`
  (`:app:assembleRelease`, com R8).
- **Lint:** o `:app:lintDebug` já tem 6 erros antigos (RestrictedApi em `dispatchKeyEvent`, `LocalContext` em
  SettingsScreens/BackupScreens). Eles não fazem parte do build normal; só trate como regressão um erro novo.

## Convenções

- Configuração em `LauncherConfig` (JSON via DataStore). Campos novos precisam de valor padrão. Mudanças de
  estrutura sobem `CURRENT_VERSION` e ganham um passo em `ConfigRepository.migrate`.
- Toda versão nova sobe `versionCode`/`versionName` em `app/build.gradle.kts` e ganha uma entrada no
  `CHANGELOG.md`.
- Todo texto novo precisa das duas traduções (inglês e português).
