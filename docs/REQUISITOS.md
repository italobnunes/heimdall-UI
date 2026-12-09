# Heimdall UI: Launcher para Android TV, Requisitos e Roadmap

> Projeto: **Heimdall UI**. Repositório: `italobnunes/heimdall-UI` (privado).
> Versão do documento: 0.1, 09/12/2026

---

## 1. Objetivo

Criar um launcher **próprio e gratuito** para Android TV e Google TV. Ele deve ter paridade funcional com os recursos mais usados do Projectivy Launcher, inclusive os que lá são Premium. As três prioridades são:

1. **Wallpapers personalizados**: imagens, GIFs animados, vídeos e pastas em slideshow.
2. **Personalização dos cards**: imagem própria para cada app e pacotes de ícones.
3. **Fontes avançadas**: arquivos TTF/OTF, Google Fonts e estilo separado para cada elemento.

### 1.1 Como a referência foi analisada

- A análise foi do tipo **caixa-preta**. As fontes foram apenas públicas: o site e o FAQ do desenvolvedor, os changelogs públicos no GitHub, matérias de imprensa e o uso do app como usuário.
- **Não** fizemos e não faremos descompilação do APK. Não copiamos código, nome, ícones, textos nem identidade visual. A reprodução é das **funcionalidades e do comportamento**; o visual e o código são originais.
- Itens que não conseguimos confirmar nas fontes estão marcados com **(a validar)**.

### 1.2 Dispositivos-alvo

| Dispositivo | Sistema | Pontos de atenção |
|---|---|---|
| Xiaomi Mi TV Stick | Android TV 9 (API 28), 1 GB de RAM, SoC Amlogic fraco | Desempenho: vídeo de fundo limitado a 1080p H.264, cache de imagens pequeno, poucas animações simultâneas |
| TV TCL | Android TV 9 (API 28) | Mesma base do Mi Stick: validar desempenho e permissões no Android 9 primeiro |

> Teste principal: emulador **Android TV 9 (API 28)**, o mais próximo dos dois aparelhos. O emulador Google TV 14 serve só como teste secundário.

- **minSdk 26** (Android 8), **targetSdk 36** e **compileSdk 37.2** (exigido pelas bibliotecas AndroidX atuais).
- Ferramentas de build: AGP 9.5.3 (com Kotlin embutido), Gradle 9.9.3, Kotlin 2.5.0 e JDK 17.
- O app é **só para TV**: categoria `LEANBACK_LAUNCHER`, toque desativado e navegação 100% por D-pad.

---

## 2. Stack técnica

| Camada | Escolha | Motivo |
|---|---|---|
| Linguagem | Kotlin | Padrão atual do Android |
| Interface | Jetpack Compose + `androidx.tv:tv-material` | Componentes de TV com foco por D-pad |
| Imagens e GIFs | Coil 3 com decoders de GIF, WebP animado e APNG | Leve e com cache configurável |
| Vídeo | AndroidX Media3 (ExoPlayer) | Loop, cache, streams HLS/DASH/RTSP e túnel de hardware |
| Persistência | DataStore com um único arquivo JSON (kotlinx.serialization) | Configuração tipada, fácil de exportar/importar no backup (RF-72); Room só se o volume de dados crescer |
| Cores dinâmicas | `androidx.palette` | Extrai cores do wallpaper |
| Build | Gradle Kotlin DSL + version catalog | |
| Injeção de dependência | Manual (AppContainer) na fase 1; Hilt se o projeto crescer | Mantém a base simples |

### 2.1 Módulos

```
app/                    Activity HOME, navegação, AppContainer
core/model              Entidades: App, Category, Card, WallpaperSource, FontSpec...
core/data               Room, DataStore, repositórios, scanner de apps (PackageManager)
core/ui                 Tema, tipografia dinâmica, componentes de foco
feature/home            Tela inicial: barra superior, categorias e fileiras de cards
feature/settings        Menu de configurações com pré-visualização
feature/wallpaper       Motor de wallpaper: imagem, GIF, vídeo, slideshow, filtros
feature/cards           Editor de cards e pacotes de ícones
feature/fonts           Gerenciador de fontes
service/homekey         AccessibilityService que intercepta o botão Home
```

---

## 3. Requisitos funcionais

Prioridades: **P1** = MVP, **P2** = paridade com a referência, **P3** = extras.

### 3.1 Núcleo do launcher

| ID | Requisito | Prior. |
|---|---|---|
| RF-01 | Listar os apps instalados, de TV (Leanback) e de celular, com banner 16:9 ou ícone | P1 |
| RF-02 | Abrir apps; segurar OK abre um menu de contexto (mover, ocultar, renomear, informações do app, desinstalar) | P1 |
| RF-03 | Categorias (fileiras) que o usuário cria, renomeia, reordena e exclui; um app pode estar em várias categorias | P1 |
| RF-04 | Categorias dinâmicas: "Todos os apps", "Recentes" e "Mais usados" | P1 |
| RF-05 | Ordenação por categoria: manual, A–Z, último uso, mais usado e aleatória | P2 |
| RF-06 | Layout da categoria em fileira ou em grade, com limite de itens e de linhas | P2 |
| RF-07 | Cada fileira lembra o último card focado | P1 |
| RF-08 | Barra superior com relógio (formato configurável, opção de 2 linhas com data), ícones de Wi-Fi/rede e atalho para configurações | P1 |
| RF-09 | Categoria padrão ao abrir e ao apertar Home | P2 |
| RF-10 | Atualizar a lista quando um app é instalado ou removido, ou quando um USB é montado | P1 |
| RF-11 | Ocultar apps | P1 |

### 3.2 Assumir o botão Home

| ID | Requisito | Prior. |
|---|---|---|
| RF-20 | Declarar a intent `HOME`/`DEFAULT`, para o launcher poder ser escolhido como padrão quando o sistema permite | P1 |
| RF-21 | Modo "Substituir launcher atual": um AccessibilityService intercepta a tecla Home e abre o nosso launcher | P1 |
| RF-22 | Tela de ajuda com o passo a passo para ativar a acessibilidade e o comando ADB opcional para desativar o launcher de fábrica | P1 |
| RF-23 | Abrir automaticamente ao ligar (`BOOT_COMPLETED`) e ao sair do standby | P2 |
| RF-24 | Opção para desligar a interceptação de teclas, para quando o serviço for encerrado pelo sistema | P2 |

### 3.3 Wallpapers (prioridade 1 do usuário)

| ID | Requisito | Prior. |
|---|---|---|
| RF-30 | Cor sólida, degradê e **imagem local** (PNG, JPG, WebP) | P1 |
| RF-31 | ~~GIF animado, WebP animado e APNG~~ — **fora do escopo** (decisão de 09/12/2026: só fotos) | — |
| RF-32 | ~~Vídeo local~~ — **fora do escopo** (mais leve e rápido sem vídeo) | — |
| RF-33 | **Slideshow de fotos de uma pasta** (inclui subpastas), em ordem aleatória sem repetir as exibidas há pouco, ou em ordem alfabética | P2 |
| RF-34 | Intervalo do slideshow configurável (30 s a 1 h) e transição (suave ou nenhuma) | P2 |
| RF-35 | Modos de exibição: preencher (crop), ajustar (com fundo desfocado) e esticar | P2 |
| RF-36 | Filtros leves: escurecimento, saturação e desfoque. O desfoque é feito decodificando a foto em miniatura, sem processamento em tempo real | P2 |
| RF-37 | Cores dinâmicas da interface extraídas do wallpaper | P3 |
| RF-38 | Botão Play/Pause (ou Avançar) do controle passa para a próxima foto do slideshow | P2 |
| RF-39 | ~~Streams por URL~~ — **fora do escopo** | — |
| RF-40 | Seletor de arquivos que funciona na TV: navega pelo armazenamento interno e por USB, sem depender do Photo Picker | P1 |
| RF-41 | **Extra, não existe na referência:** servidor web local para enviar wallpapers, ícones e fontes do celular para a TV pelo navegador | P3 |
| RF-42 | Wallpaper diferente por categoria (a validar na referência; aqui seria um extra) | P3 |

### 3.4 Cards e ícones (prioridade 2 do usuário)

| ID | Requisito | Prior. |
|---|---|---|
| RF-50 | Formato global do card: banner 16:9 ou ícone 1:1; também é possível misturar formatos na mesma categoria | P1 (global) / P2 (misto) |
| RF-51 | **Imagem própria por card**, a partir de arquivo local: PNG, JPG, WebP ou BMP estáticos (sem animações, para manter o launcher leve) | P2 |
| RF-52 | **Pacotes de ícones**: ler pacotes instalados no formato padrão de launcher de celular (`appfilter.xml`, `drawable.xml`; Candybar e Blueprint) | P2 |
| RF-53 | Aplicar um pacote de ícones ao launcher inteiro, ou usá-lo como biblioteca para escolher ícones um a um | P2 |
| RF-54 | Ícone 1:1 dentro de banner 16:9: "cortar para preencher" ou "centralizar com fundo de cor sólida ou dinâmica" | P2 |
| RF-55 | Bordas arredondadas, tamanho do card, espaçamento e opacidade | P1 (básico) / P2 |
| RF-56 | Efeitos de foco: zoom (escala ajustável), sombra, brilho (glow com cor e tamanho), borda, ou nenhum | P2 |
| RF-57 | Rótulo do card: exibir sempre, só no foco ou nunca; nome personalizado por app | P1 |
| RF-58 | Tingir o ícone e definir a cor de fundo do card, fixa ou dinâmica | P3 |

### 3.5 Fontes avançadas (prioridade 3 do usuário)

A referência oferece uma fonte global com tamanho e download do Google Fonts. Aqui a meta é **ir além**.

| ID | Requisito | Prior. |
|---|---|---|
| RF-60 | Fonte global da interface | P2 |
| RF-61 | Importar arquivos **TTF/OTF locais** por USB, armazenamento ou servidor web local | P2 |
| RF-62 | Baixar do catálogo **Google Fonts** sem depender do Google Play Services, direto do repositório público de fontes de licença aberta | P3 |
| RF-63 | **Estilo por elemento**: relógio, títulos de categoria, rótulos dos cards e menus, cada um com fonte, tamanho, peso, cor, sombra e espaçamento entre letras próprios | P2 |
| RF-64 | Relógio: formato, cor e sombra | P2 |
| RF-65 | Pré-visualização ao vivo enquanto se edita | P2 |

### 3.6 Paridade adicional (fases finais)

| ID | Requisito | Prior. |
|---|---|---|
| RF-70 | Atalhos para entradas HDMI/AV (TvInputManager) | P3 |
| RF-71 | Controle parental: PIN por app ou entrada, proteção das configurações e horários | P3 |
| RF-72 | Backup e restauração: exportar e importar um arquivo `.json`/`.zip` com configuração, imagens e fontes; backup automático | P2 |
| RF-73 | Temas: exportar e importar só a parte visual | P3 |
| RF-74 | Canais e programas de prévia (Watch Next) dos apps de streaming. **A validar:** a leitura pode exigir permissões de sistema em alguns aparelhos | P3 |
| RF-75 | Painel de notificações | P3 |
| RF-76 | Proteção contra burn-in: atenuar a interface após X minutos ocioso | P3 |
| RF-77 | Idiomas português e inglês | P2 |

---

## 4. Requisitos não funcionais

| ID | Requisito |
|---|---|
| RNF-01 | Abrir a tela inicial ao apertar Home em **≤ 1 s** no Mi Stick |
| RNF-02 | Rolagem a 60 fps nas fileiras com wallpaper de imagem; com vídeo, ≥ 30 fps aceitáveis no Mi Stick |
| RNF-03 | Memória: ≤ 150 MB com wallpaper de imagem no Mi Stick; cache de imagens limitado a 50 MB |
| RNF-04 | Tudo operável com o controle remoto: foco sempre visível, sem armadilhas de foco, voltar sempre funciona |
| RNF-05 | Sem anúncios, sem rastreamento e sem conta obrigatória; funciona offline |
| RNF-06 | Configuração versionada, com migrações e sem perda de dados entre atualizações |
| RNF-07 | Nada de código, nome, ícones ou assets de terceiros sem licença compatível |
| RNF-08 | **Privacidade:** o app não declara a permissão `INTERNET` enquanto nenhum recurso precisar dela; nenhum SDK de anúncios, analytics, telemetria ou crash reporting |
| RNF-09 | **Leveza:** decodificar imagens no tamanho da tela, cache de memória pequeno, nenhum trabalho de fundo com o launcher fora da tela (o slideshow pausa) e testes de desempenho no build release |

---

## 5. Roadmap por fases

### Fase 0: Ambiente e esqueleto (atual)
- Instalar JDK 17, Android Studio, Android SDK, Git e GitHub CLI.
- Criar o repositório privado no GitHub.
- Montar o projeto Gradle com os módulos da seção 2.1, o tema base e uma Activity HOME vazia.
- Gerar o APK debug e instalar por ADB no Mi Stick e na TV TCL.
- **Pronto quando:** um APK "olá" aparece como launcher nos dois aparelhos.

### Fase 1: MVP enxuto
Requisitos: RF-01 a RF-04, RF-07, RF-08, RF-10, RF-11, RF-20 a RF-22, RF-30, RF-40, RF-50 (global), RF-55 (básico) e RF-57.
- Tela inicial com barra superior, categorias editáveis e cards com foco.
- Wallpaper de cor ou de imagem local, escolhido pelo seletor de arquivos próprio.
- Botão Home via acessibilidade, com a tela de ajuda.
- Configurações básicas.
- **Pronto quando:** o launcher substitui o de fábrica no uso diário nos dois aparelhos.

### Fase 2: Wallpapers de fotos (fixa ou slideshow)
Requisitos: RF-33 a RF-36 e RF-38. GIF, vídeo e streams ficaram fora (decisão de 09/12/2026).
- Foto fixa ou slideshow de uma pasta, com intervalo, ordem e transição suave configuráveis.
- Modos preencher, ajustar e esticar; escurecimento, saturação e desfoque leve.
- A pasta é lida no lugar (sem copiar). Se o pendrive for removido, o launcher volta ao degradê.
- O slideshow pausa quando o launcher não está visível.
- Testes no emulador Android TV 9 e no build release.

### Fase 3: Cards e pacotes de ícones
Requisitos: RF-50 (misto), RF-51 a RF-56 e RF-58 (cor de fundo dinâmica; tingir o ícone fica para depois).
**Status: concluída** (v0.3.0). Testada no emulador Android TV 9 com um pacote de ícones de exemplo próprio (`sample-iconpack`).
- Leitor de pacotes de ícones (`appfilter.xml` → mapa de componente para drawable).
- Navegador de ícones, editor de card com pré-visualização e efeitos de foco.

### Fase 4: Fontes avançadas
Requisitos: RF-60, RF-61 (por USB ou armazenamento; o servidor web fica com o RF-41), RF-63 a RF-65.
**Status: concluída** (v0.4.0). Testada no emulador Android TV 9.
- Gerenciador de fontes (importar, listar, excluir), com validação do arquivo.
- Tipografia dinâmica no tema do Compose, com estilo por elemento (relógio, data, títulos e nomes dos apps).
- RF-62 (baixar do Google Fonts) **adiado**: exigiria a permissão de internet (RNF-08). Por enquanto, as fontes
  são baixadas no computador e copiadas para a TV.
- Limitação: no Android 13+ o seletor de arquivos só enxerga imagens (permissão de mídia); nas TVs-alvo (Android 9) lê tudo.

### Fase 5: Paridade restante
Requisitos: RF-05, RF-06, RF-09, RF-23, RF-24, RF-70 a RF-77.

**Parte A: concluída** (v0.5.0). Testada no emulador Android TV 9.
- RF-05 ordenação, RF-06 fileira ou grade com limites, RF-09 categoria inicial.
- RF-23 abrir ao ligar (`BOOT_COMPLETED`) e ao sair do standby (pelo serviço de acessibilidade).
- RF-24 já existia (desligar a interceptação da tecla Home).
- RF-72 backup em `.zip` e backup automático diário; RF-73 temas (só a parte visual).
- RF-76 proteção de tela.
- Gravar na memória da TV pede `WRITE_EXTERNAL_STORAGE` (só até o Android 9). Nos pendrives, o arquivo vai para a
  pasta do app (`Android/data/io.github.italobnunes.heimdall/files`), a única gravável sem permissão especial.

**Parte B: concluída** (v0.6.0). Testada no emulador Android TV 9.
- RF-70: entradas físicas lidas pelo `TvInputManager` (só as de passthrough, sem as ocultas pelo usuário), atualizadas
  quando aparecem ou somem. Abrem pela URI `TvContract.buildChannelUriForPassthroughInput`, que o app de TV do sistema
  trata. Ficam na categoria automática "Entradas", criada também em configurações e backups antigos (migração v2).
  O emulador e o Mi Stick não têm entradas; **falta testar na TCL**.
- RF-71: PIN guardado como SHA-256 com sal; bloqueio por app ou entrada, horário opcional (pode atravessar a meia-noite),
  proteção dos ajustes e do menu dos cards; a tela do controle parental sempre pede o PIN; 5 erros seguidos travam
  por 30 s. Limite conhecido: o bloqueio vale só dentro do Heimdall.
- RF-74 (canais/Watch Next): **inviável sem permissão de sistema.** Ler os programas de outros apps exige
  `ACCESS_ALL_EPG_DATA`, que é `signature|privileged` (só launchers de fábrica). Sem ela, o provedor de TV só devolve
  os dados do próprio app. Fica fora do escopo.
- RF-75 (notificações): **viável, mas adiado.** Pede um `NotificationListenerService` e que o usuário dê "acesso às
  notificações" (pelo menu, se a TV mostrar, ou por ADB com `cmd notification allow_listener`). Por manter um serviço
  ativo e ler o conteúdo das notificações, fica como opcional para depois da Fase 6.

RF-77 (idiomas) foi para a Fase 6, junto com a tradução.

### Fase 6: Polimento e release
- Otimizações para o Mi Stick, tradução e chave de assinatura de release.
- README com instruções de instalação e um changelog.

**Concluída** (v1.0.0). Testada no emulador Android TV 9.
- RF-77: inglês (padrão, em `values/`) e português (`values-pt/`), um `strings_<área>.xml` por área. Segue o idioma da
  TV, com opção em Ajustes › Idioma (guardada em SharedPreferences, aplicada em `attachBaseContext`; trocar reinicia o
  app). Os enums da configuração não têm mais texto; os rótulos ficam em `ui/Labels.kt`.
- Migração v3: nomes padrão das categorias viram "" e são exibidos traduzidos; nomes escolhidos pelo usuário ficam.
- Chave de release própria, fora do repositório (`~/.heimdall/keystore.properties`). Quem tem a v0.x precisa
  desinstalar antes (backup → desinstalar → instalar → restaurar).
- **Falta:** medir desempenho no Mi Stick e na TCL de verdade (RNF-01 a RNF-03) e testar as entradas HDMI na TCL.

---

## 6. Riscos conhecidos

| Risco | Mitigação |
|---|---|
| O sistema bloqueia ou encerra o serviço de acessibilidade (já aconteceu com a referência em 2026, no Google TV) | Oferecer também o modo "launcher padrão" com o comando ADB `pm disable-user` para o launcher de fábrica; documentar como reativar o serviço |
| O Mi Stick tem pouca RAM e GPU, e vídeo + blur pode travar | Desfoque pré-processado (não em tempo real), limite de resolução e perfil "dispositivo fraco" automático |
| Pacotes de ícones de celular precisam ser instalados por sideload | Documentar; o servidor web local (RF-41) facilita |
| Canais e Watch Next podem exigir permissões de sistema | Validar na Fase 5; recurso opcional |
