# Especificação do Projeto: Launcher Minimalista Estilo tvOS para Android TV

## 1. Objetivo Principal e Performance
- *Meta:* Deixar a Android TV visivelmente mais rápida, fluida e livre de anúncios ou recomendações patrocinadas.
- *Pegada de memória:* O APK final deve ser ultraleve (abaixo de 2 MB) e consumir o mínimo de memória RAM em segundo plano.
- *Limpeza segura:* Desativar telemetria, rastreamento e o launcher original apenas via pm disable-user --user 0 (método 100% reversível), preservando intactos Chromecast/Google Cast, Bluetooth, áudio, controle por voz e Google Play Services.
- *Navegação 100% D-Pad:* Toda a interface deve responder instantaneamente às setas direcionais, botão OK/Enter e botão Voltar do controle remoto, sem depender de mouse ou toque.

## 2. Identidade Visual e Animações (Estilo Apple TV / tvOS)
- *Tipografia:* Fonte sem serifa limpa e geométrica (estilo San Francisco / Inter), com títulos em SemiBold/Bold, espaçamento ajustado e alto contraste para leitura à distância.
- *Superfícies e Cores:* Estética Dark Mode refinada com cartões translúcidos (glassmorphism / Liquid Glass escuro, bordas finas sutis de 1px em branco com baixa opacidade e cantos arredondados de 16dp a 20dp).
- *Animações de Foco (Controle Remoto):*
  - Ao navegar com as setas, o card focado amplia suavemente (scale 1.07x), ganha sombra difusa e realce na borda.
  - Transições fluidas com curvas suaves (spring / ease-out entre 200ms e 250ms).

## 3. Barra Superior Estilo Apple (Posição Customizável)
- *Design:* Pílula translúcida minimalista contendo relógio digital limpo e indicador discreto de conexão Wi-Fi.
- *Posicionamento Móvel:* Permitir que o usuário alterne nas configurações do launcher entre *Canto Superior Direito* (padrão), *Canto Superior Esquerdo* ou *Topo Centralizado*.

## 4. Tela Inicial: "Continue Assistindo" + Dock Essencial
- *Widget "Continue Assistindo" (Top Row):*
  - Fileira horizontal estilo tvOS exibindo miniaturas em formato widescreen (16:9) com barra de progresso sutil na base de cada card.
  - Integração nativa com o provedor *Watch Next (TvContractCompat.WatchNextPrograms)* do Android TV para puxar os últimos vídeos assistidos nos apps de streaming instalados e no aplicativo de IPTV (instruir o setup ADB para conceder READ_EPG_DATA ao pacote do launcher).
  - Fallback para IPTV: Caso o app de IPTV instalado não publique entradas na API Watch Next, exibir um card dedicado de acesso rápido/retomada recente do IPTV integrado à fileira.
- *Dock de Apps Favoritos (Bottom Row):*
  - Fileira limpa com os aplicativos principais escolhidos pelo usuário, além de atalhos discretos para a *Gaveta de Apps* e *Configurações*.
- *Card Exclusivo PlayStation (Entrada HDMI):*
  - Card fixável diretamente no Dock de Favoritos exibindo o logotipo minimalista do PlayStation (vetorizado/monocromático sobre superfície escura estilizada).
  - Ao clicar, alterna diretamente para a porta HDMI configurada via TvInputManager (ex.: HDMI 1, HDMI 2 ou HDMI 3), sem precisar abrir o menu de entradas da TV.

## 5. Gaveta de Aplicativos (App Drawer)
- *Abertura:* Acessível por botão dedicado no dock ou pressionando para baixo no controle remoto, com transição suave.
- *Organização:* Grade limpa e espaçada listando todos os aplicativos instalados em ordem alfabética, com opção de ocultar apps indesejados.

## 6. Plano de Fundo (Wallpaper)
- *Visual:* Imagem de fundo em alta resolução com camada sutil de vinheta/escurecimento para preservar a legibilidade dos textos e cards.
- *Customização:*
  - Incluir 3 a 5 wallpapers minimalistas escuros/abstratos estilo Apple embutidos no app.
  - Permitir escolher uma imagem personalizada armazenada na TV via seletor nativo de arquivos do Android.

## 7. Configurações (Visual Apple + Integração Nativa)
- *Painel Intermediário Estilo Apple:* Menu lateral ou modal translúcido com tipografia Apple e animações suaves, dividido em duas áreas:
  1. *Personalização do Launcher:* Selecionar porta HDMI do PlayStation, escolher/trocar Wallpaper, mover posição da barra superior, gerenciar favoritos do Dock, configurar visibilidade do "Continue Assistindo" e ocultar apps da gaveta.
  2. *Sistema da TV (Atalhos Nativos):* Botões estilizados que abrem diretamente as Intents nativas do Android TV para *Rede e Wi-Fi, **Bluetooth e Controles, **Imagem e Som, **Aplicativos* e *Configurações Completas*.

## 8. Fluxo Obrigatório de Segurança
1. Fazer backup completo da lista de pacotes e gerar script de restauração (restore.ps1) antes de qualquer alteração.
2. Compilar e instalar o novo launcher primeiro, concedendo via ADB a permissão com.android.providers.tv.permission.READ_EPG_DATA.
3. Aguardar confirmação manual de que o novo launcher foi definido como padrão no botão Home antes de congelar o launcher de fábrica.
