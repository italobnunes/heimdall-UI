# Changelog

## 1.1.2
- Bateria do controle na barra superior: agora aparece também com controles Bluetooth LE no Android 11 e anteriores
  (como o do Mi TV Stick). O Heimdall lê a carga direto do controle, poucas vezes por dia para poupar as pilhas.

## 1.1.1
- Menu do card (segurar OK): ao soltar o botão, o menu continua aberto e espera a escolha. Antes, a primeira opção
  ("Mover") era acionada sozinha. A mesma correção vale para o teclado do PIN.

## 1.1.0
- Nova organização da tela inicial: Favoritos, Aplicativos de TV e "Ver a seguir" no topo. As outras
  categorias continuam depois e podem ser removidas em Ajustes › Categorias.
- "Ver a seguir": o que os apps publicam no sistema para continuar assistindo, com miniatura, barra de
  progresso e o ícone e o nome do app. Precisa da permissão de ler a programação da TV, pedida na própria
  fileira (ou por adb: `adb shell pm grant io.github.italobnunes.heimdall android.permission.READ_TV_LISTINGS`).
- Fileira "Configuração" com quatro atalhos: Todos os aplicativos (grade com todos os apps instalados),
  Editar categorias, Configurar Heimdall e Configurações Android (os dois últimos de ajustes pedem o PIN
  quando o controle parental protege os ajustes).
- Fileira "Aplicativos" com o card "Instalar aplicativos de terceiros": escolhe um APK na memória da TV
  ou num pendrive e instala pelo instalador do Android (sempre com a confirmação do sistema). A tela mostra
  se a TV já permite instalar apps de terceiros e, no Android 11+, o acesso a todos os arquivos, com atalho
  para liberar cada um. Pede o PIN quando o controle parental protege os ajustes.
- Fileira "Sistema" com o card "Serviço de Acessibilidade" (abre a tela de acessibilidade do Android).
- Fileira "Sobre": "Heimdall" (versão, data, compilação, repositório, instalação e situação das permissões)
  e "Este dispositivo" (modelo, processador, RAM, armazenamento, versão e patch do Android, tela e HDR,
  rede com o IP da TV e se a depuração ADB está ligada).
- Barra superior, à esquerda do relógio: botão de Wi-Fi (mostra a força do sinal, ou riscado sem conexão, e abre
  as configurações de rede), engrenagem dos ajustes do Heimdall (antes era o botão "Ajustes" à esquerda) e a bateria do controle
  remoto com a porcentagem, quando o controle informa.
- Sobre › Heimdall mostra um QR code do repositório, para abrir no celular.
- "Novidades desta versão" (card no Sobre e item em Sobre › Heimdall): este CHANGELOG dentro do app, com a
  versão instalada primeiro.
- Menu lateral com um ícone por categoria: ▲ ▼ percorrem as fileiras (a tela rola junto), ▶ ou OK entram na
  fileira. Com o foco, o menu abre e mostra os nomes.
- Categorias podem ser ocultadas da tela inicial sem perder os ajustes ("Mostrar na tela inicial").
  "Todos os apps" passa a vir oculta, já que virou atalho.
- Menu do card: "Adicionar aos favoritos" / "Remover dos favoritos" em qualquer fileira.
- "Mover": o card passa a andar com ◀ ▶ do controle, OK ou Voltar concluem. Vale nos Favoritos, nas
  categorias personalizadas e também em Aplicativos de TV, Todos os apps e Entradas (ordenação Padrão).

## 1.0.1
- Controle parental: depois de criar ou remover o PIN, o primeiro item da lista volta a ficar destacado.
- Instala por cima da 1.0.0 (mesma chave), sem perder a configuração.

## 1.0.0
- Idiomas português e inglês, seguindo o idioma da TV, com opção em Ajustes › Idioma.
- Os nomes padrão das categorias acompanham o idioma. Categorias renomeadas mantêm o nome escolhido.
- APK de release assinado com a chave própria do projeto. **Não instala por cima das versões anteriores:**
  faça backup, desinstale e restaure (veja o README).
- Pequenos ajustes de foco e acabamento.

## 0.6.0
- Entradas HDMI/AV como cards, na categoria "Entradas" (só em TVs com entradas).
- Controle parental: PIN para apps e entradas escolhidos, horário opcional e proteção dos ajustes.

## 0.5.0
- Por categoria: ordenação, fileira ou grade, limite de apps e de linhas, e categoria inicial.
- Abrir o Heimdall ao ligar a TV e ao sair do standby.
- Backup e restauração em `.zip`, backup automático diário e temas.
- Proteção de tela contra burn-in.

## 0.4.0
- Fontes: fonte da interface, tamanho dos textos, arquivos TTF/OTF e estilo próprio para relógio, data, títulos e nomes.

## 0.3.0
- Cards personalizados: imagem própria, ícone de pacote, formato por card.
- Pacotes de ícones no formato `appfilter.xml`.

## 0.2.0
- Wallpaper de fotos: foto fixa ou slideshow de uma pasta, com filtros e transição.

## 0.1.0
- Primeira versão: categorias, cards configuráveis, ajustes e botão Home pelo serviço de acessibilidade.
