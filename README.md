# Heimdall UI

Launcher gratuito, leve e personalizável para Android TV.

## Privacidade
- Sem anúncios, sem analytics e sem telemetria.
- O app **não pede permissão de internet**: nada sai da TV.
- Só lê as fotos que você escolher. Elas não são copiadas para o app.

## Destaques
- Wallpapers de fotos: foto fixa ou slideshow de uma pasta, com filtros
- Cards personalizados: imagem própria para cada app e pacotes de ícones (Fase 3)
- Fontes avançadas: TTF/OTF locais e estilo separado para cada elemento da interface (Fase 4)
- Navegação 100% pelo controle remoto e substituição do botão Home

## Status
**Fase 2 (wallpapers de fotos) concluída e testada no emulador Android TV 9.** Ainda falta testar no Mi TV Stick e na TCL.
Requisitos e roadmap completos em [docs/REQUISITOS.md](docs/REQUISITOS.md).

O que já funciona:
- Tela inicial com categorias (Favoritos, Recentes, Apps de TV, Todos os apps e categorias personalizadas)
- Cards em banner 16:9 ou ícone, com tamanho, cantos e nomes configuráveis
- Menu do card (segure OK): mover, adicionar a uma categoria, renomear, ocultar, informações e desinstalar
- Wallpaper:
  - foto fixa ou slideshow de uma pasta (inclui subpastas), do armazenamento interno ou de um pendrive
  - intervalo de 30 s a 1 h, ordem aleatória ou por nome, transição suave
  - botão Play/Pause (ou Avançar) do controle passa para a próxima foto
  - encaixe (preencher, ajustar ou esticar), desfoque, saturação e escurecimento
  - degradê ou cor sólida
- Relógio configurável (12h/24h, data)
- Assumir o botão Home pelo serviço de acessibilidade, com instruções de ADB na tela

Desempenho medido no emulador Android TV 9: APK release com 1,4 MB e cerca de 34 MB de RAM com o slideshow ativo.
As fotos são decodificadas no tamanho da tela e o slideshow pausa quando o launcher não está visível.

## Instalar numa TV pelo ADB
Use o APK **release** (`app-release.apk`), que é bem mais leve e rápido que o de debug.
Por enquanto ele é assinado com a chave de teste.
```
adb connect <IP-da-TV>
adb install -r app-release.apk
adb shell settings put secure enabled_accessibility_services io.github.italobnunes.heimdall/io.github.italobnunes.heimdall.homekey.HomeKeyService
adb shell settings put secure accessibility_enabled 1
```
No APK de debug o pacote é `io.github.italobnunes.heimdall.debug`.

## Dispositivos de teste
- Xiaomi Mi TV Stick (Android TV 9)
- TV TCL (Android TV 9)

## Desenvolvimento
- JDK 17, Android SDK 37
- Kotlin + Jetpack Compose for TV
- `gradlew assembleRelease` gera `app/build/outputs/apk/release/app-release.apk`
