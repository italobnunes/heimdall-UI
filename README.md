# Heimdall UI

Launcher gratuito, leve e personalizável para Android TV.

## Privacidade
- Sem anúncios, sem analytics e sem telemetria.
- O app **não pede permissão de internet**: nada sai da TV.
- Backups ficam só onde você escolher (memória da TV ou pendrive).
- Só lê as fotos que você escolher. Elas não são copiadas para o app.

## Destaques
- Wallpapers de fotos: foto fixa ou slideshow de uma pasta, com filtros
- Cards personalizados: imagem própria para cada app e pacotes de ícones
- Fontes avançadas: arquivos TTF/OTF próprios e estilo separado para relógio, data, títulos e nomes dos apps
- Navegação 100% pelo controle remoto e substituição do botão Home

## Status
**Fase 5 (categorias, abertura automática, backup, proteção de tela, entradas HDMI e controle parental) concluída e testada
no emulador Android TV 9.** As entradas HDMI só aparecem em TVs (como a TCL); o emulador e o Mi Stick não têm.
Ainda falta testar no Mi TV Stick e na TCL.
Requisitos e roadmap completos em [docs/REQUISITOS.md](docs/REQUISITOS.md).

O que já funciona:
- Tela inicial com categorias (Favoritos, Recentes, Apps de TV, Todos os apps e categorias personalizadas)
- Por categoria: ordenação (manual, A–Z, último uso, mais usados, aleatória), exibição em fileira ou grade,
  limite de apps e de linhas, e qual categoria recebe o foco ao abrir e ao apertar Home
- Abrir o Heimdall ao ligar a TV e ao sair do standby (opcional)
- Backup e restauração em `.zip` (configuração, imagens e fontes), na memória da TV ou num pendrive,
  com backup automático diário opcional; temas exportam e importam só a aparência
- Proteção de tela: escurece a tela inicial parada após 5 a 60 minutos; a primeira tecla só acorda a tela
- Entradas HDMI/AV como cards (categoria "Entradas"), que podem ir para qualquer categoria e ser personalizadas
- Controle parental: PIN de 4 dígitos (digitado na tela ou pelos números do controle) para abrir apps e entradas
  escolhidos, opcionalmente só num horário, e para abrir os ajustes e o menu dos cards. O PIN é salvo só como hash
  e 5 erros seguidos bloqueiam novas tentativas por 30 s
- Cards em banner 16:9 ou ícone, com tamanho, cantos e nomes configuráveis
- Menu do card (segure OK): mover, adicionar a uma categoria, personalizar, renomear, ocultar, informações e desinstalar
- Personalizar card: imagem própria (copiada para o app, então funciona sem o pendrive), ícone escolhido num pacote,
  formato só deste card (mistura banners e ícones na mesma fileira) e restaurar o original
- Pacotes de ícones de celular (formato `appfilter.xml` dos launchers ADW/Nova/Candybar/Blueprint):
  aplicar a todos os apps ou escolher ícone por ícone, com busca e sugestões; ícones largos viram banner
- Ícone em card 16:9: ícone e nome, centralizado ou cortado para preencher; fundo padrão ou na cor do ícone
- Espaço entre cards, opacidade do fundo e efeitos de foco (zoom, borda e brilho)
- Wallpaper:
  - foto fixa ou slideshow de uma pasta (inclui subpastas), do armazenamento interno ou de um pendrive
  - intervalo de 30 s a 1 h, ordem aleatória ou por nome, transição suave
  - botão Play/Pause (ou Avançar) do controle passa para a próxima foto
  - encaixe (preencher, ajustar ou esticar), desfoque, saturação e escurecimento
  - degradê ou cor sólida
- Relógio configurável (12h/24h, data)
- Fontes:
  - fonte da interface (menus e ajustes) e tamanho de todos os textos (90% a 120%)
  - 7 fontes do sistema (padrão, condensada, serifada, monoespaçada, casual, cursiva e versalete)
  - importar arquivos `.ttf`/`.otf` da TV ou de um pendrive (copiados para o app); arquivos inválidos são recusados
  - estilo próprio para relógio, data, títulos das categorias e nomes dos apps: fonte, tamanho,
    peso, itálico, cor, sombra, espaço entre letras e maiúsculas, com prévia ao vivo
  - excluir uma fonte em uso faz os textos voltarem à fonte padrão
- Assumir o botão Home pelo serviço de acessibilidade, com instruções de ADB na tela

Desempenho medido no emulador Android TV 9: APK release com cerca de 1,5 MB e 31 a 34 MB de RAM com o slideshow ativo.
Pacotes de ícones são lidos só quando usados, e os ícones são carregados no tamanho do card.
As fontes são carregadas uma vez, fora da tela principal, assim que a configuração é lida.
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
- `sample-iconpack/`: pacote de ícones mínimo, feito só para testes (`gradlew :sample-iconpack:assembleDebug`)
