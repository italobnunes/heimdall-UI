# Heimdall UI

Launcher gratuito e personalizável para Android TV e Google TV.

## Destaques planejados
- Wallpapers personalizados: imagem, GIF animado, vídeo e slideshow de pasta, com filtros
- Cards personalizados: imagem própria para cada app e pacotes de ícones
- Fontes avançadas: TTF/OTF locais e estilo separado para cada elemento da interface
- Navegação 100% pelo controle remoto e substituição do botão Home

## Status
**Fase 1 (MVP) concluída e testada no emulador Google TV (Android 14).** Ainda falta testar no Mi TV Stick e na TCL.
Requisitos e roadmap completos em [docs/REQUISITOS.md](docs/REQUISITOS.md).

O que já funciona:
- Tela inicial com categorias (Favoritos, Recentes, Apps de TV, Todos os apps e categorias personalizadas)
- Cards em banner 16:9 ou ícone, com tamanho, cantos e nomes configuráveis
- Menu do card (segure OK): mover, adicionar a uma categoria, renomear, ocultar, informações e desinstalar
- Wallpaper: imagem do armazenamento interno ou pendrive, cor sólida ou degradê, com escurecimento
- Relógio configurável (12h/24h, data)
- Assumir o botão Home pelo serviço de acessibilidade, com instruções de ADB na tela

## Instalar numa TV pelo ADB
```
adb connect <IP-da-TV>
adb install -r app-debug.apk
adb shell settings put secure enabled_accessibility_services io.github.italobnunes.heimdall.debug/io.github.italobnunes.heimdall.homekey.HomeKeyService
adb shell settings put secure accessibility_enabled 1
```

## Dispositivos de teste
- Xiaomi Mi TV Stick (Android TV 9)
- TV TCL (Google TV)

## Desenvolvimento
- JDK 17, Android Studio, Android SDK 35/36
- Kotlin + Jetpack Compose for TV
