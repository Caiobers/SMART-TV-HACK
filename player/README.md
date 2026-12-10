# Lumen Play — player IPTV estilo Apple TV

Cliente IPTV para a Android TV (Xtream Codes e M3U/M3U8), com o visual do app Apple TV ("Liquid Glass" escuro)
e a estrutura do IPTV Plus. Mesmo repositório e mesmas ferramentas do launcher Lumen.

**Estado atual (2ª entrega):** lista real (Xtream Codes ou M3U) baixada para o cache SQLite, capas e logos
baixadas sozinhas, abas Início, TV ao Vivo, Filmes, Séries e Ajustes funcionando, e o player Media3.
Ainda faltam: Busca, guia XMLTV completo (hoje: "agora/a seguir" pelo Xtream), vários perfis e PiP.
Sem lista cadastrada, o Início mostra dados de exemplo (fictícios).

## Stack escolhida e por quê

| Opção do pedido | Decisão |
|---|---|
| React + HLS.js (web) | Não: na TV seria um WebView, pesado em RAM e sem decodificação por hardware confiável. |
| SwiftUI (tvOS) | Não: a TV é Android. |
| Kotlin + Jetpack Compose | Não por enquanto: Compose for TV + Kotlin somam vários MB, exigem Gradle e pesam numa TV com pouca RAM (`low_ram=true`). |
| **Java + Views nativas do Android** | **Sim.** Mesmo pipeline do Lumen (aapt2 + javac + d8, sem Gradle), APK de poucas centenas de KB, abre na hora. |
| Player | **Media3/ExoPlayer 1.5.1** (escolhido por você): HLS e MPEG-TS, decodificação por hardware (H.264/H.265, AAC/AC3). O build baixa o Media3 uma vez e o R8 corta o que não é usado. |

Limite conhecido: a TV é Android 11, que não tem desfoque em tempo real (`RenderEffect` é do Android 12).
O "vidro" é feito com preenchimento translúcido + borda especular de 1px + iluminação ambiente por gradientes,
que é o que dá o efeito sem custo de GPU.

## Design system (`design/Theme.java`)

| Token | Valor | Uso |
|---|---|---|
| `BG` / `BG_RAISED` | `#0A0A0C` / `#121216` | Fundo base preto-carvão |
| `TEXT` / `TEXT2` / `TEXT3` | branco 100% / 72% / 48% | Hierarquia de texto |
| `GLASS` | `rgba(30,30,36,.18)` | Barras, pílulas e painéis de vidro |
| `RIM` / `RIM_FOCUS` | `rgba(255,255,255,.12)` / `.65` | Borda especular de 1px (repouso / foco) |
| `CARD` / `CARD_FOCUS` | `#1C1C21` / `#2A2A31` | Cards de logotipo (canais) |
| `LIVE` | `#FF453A` | Ponto "ao vivo" |
| Tipografia | Hero 46 · Large 30 · Title 21 · Headline 17 · Body 15 · Caption 12.5 · Micro 11 (sp) | Inter se estiver em `player/assets/fonts`, senão sans-serif do sistema; títulos com tracking negativo |
| Raios | Card 16 · Pôster 14 · Painel 24 · Pílula total (dp) | |
| Margem / espaço | Borda 64 · entre cards 22 (dp) | |
| Mola (foco) | `PathInterpolator(.25,.9,.3,1.06)`, 240 ms | Ganhar foco: leve overshoot |
| Ease-out | `PathInterpolator(.16,1,.3,1)`, 140 / 240 / 420 ms | Perder foco, rolagem, troca de tela |
| Escala de foco | Pôster 1.06 · Card 1.05 · pressionado 0.97 | |

Componentes (`design/`):

- `FocusCard`: card com foco tvOS (escala com mola, sombra difusa, borda acende, arte interna com leve parallax).
- `GlassButton`: botão pílula de vidro; em foco vira branco sólido com texto escuro.
- `NavBar`: barra de abas flutuante (Início, TV ao Vivo, Filmes, Séries, Busca, Ajustes) + relógio; some ao rolar.
- `Shelf`: fileira horizontal com rolagem animada e memória de foco (volta ao último card visitado).
- `Cards`: pôster 2:3, card 16:9 com progresso e "faltam X min", card de canal com logotipo e programa atual.
- `Ambient`: fundo com iluminação ambiente tingida pela cor da arte em destaque.
- `Art`: arte gerada por código para os dados de exemplo (0 KB de imagens).

## Arquitetura de pastas

```
player/
├── AndroidManifest.xml
├── README.md                      ← este arquivo
├── res/                           ← tema, ícone e banner (vetores)
└── java/com/lumen/play/
    ├── MainActivity.java          ← casca: fundo ambiente + barra de abas + tela atual
    ├── design/                    ← design system e componentes reutilizáveis
    ├── screens/                   ← uma tela por aba (Views simples, sem Fragments)
    │   ├── Screen.java            ← contrato tela ↔ casca
    │   ├── HomeScreen.java        ← Top Shelf + fileiras (dados reais ou exemplo)
    │   ├── LiveScreen.java        ← categorias | canais | prévia com agora/a seguir
    │   ├── CatalogScreen.java     ← Filmes e Séries: categorias + grade de pôsteres
    │   ├── SeriesScreen.java      ← temporadas e episódios
    │   ├── SettingsScreen.java    ← cadastro da lista, atualizar, formato
    │   └── PlaceholderScreen.java ← Busca (próxima etapa)
    ├── data/                      ← dados e cache local
    │   ├── Media.java             ← modelo único (filme, série, episódio, canal)
    │   ├── Mock.java              ← catálogo fictício para validar o visual
    │   ├── Store.java             ← perfil/lista configurada (fica só na TV)
    │   ├── Db.java                ← cache SQLite (categorias, itens, favoritos, histórico)
    │   └── Sync.java              ← Xtream (player_api.php) e M3U lidos em fluxo
    ├── util/Bg.java               ← threads de segundo plano
    ├── util/Images.java           ← capas/logos: cache em memória (10 MB) e em disco (60 MB)
    ├── PlayerActivity.java        ← player Media3 em tela cheia
    └── ConfigActivity.java        ← recebe a lista enviada pelo notebook (só via ADB)
```

## Navegação (controle remoto)

- Abre com o foco em **Assistir**. **←** no Assistir volta o destaque, **→** no Minha Lista avança; troca sozinho a cada 8 s.
- **↓** desce pelas fileiras (a arte escurece com parallax e a barra de abas some); **↑** volta.
- **↑** a partir do destaque leva à barra de abas; parar o foco numa aba troca a tela.
- **Voltar**: dentro da Home volta ao topo; em outra aba volta ao Início; na barra de abas fecha o app.
- **TV ao Vivo**: OK assiste; segurar OK ou **Menu** marca o canal como favorito (★).
- **Filmes/Séries**: OK abre; segurar OK ou **Menu** põe na Minha Lista. Em Continuar Assistindo, segurar OK remove.

### No player
- Ao vivo: **↑/↓** ou **CH+/CH−** trocam de canal, **←** abre a lista de canais, **OK** mostra as informações.
- Filmes e episódios: **←/→** voltam/avançam (acelera se segurar), **OK** pausa, retoma de onde parou.
- **Menu** (ou segurar OK): áudio e legendas. As barras somem sozinhas em 3 s.

## Compilar e instalar

No notebook, na pasta do projeto (mesmas ferramentas do launcher):

```powershell
.\atualizar-player.ps1          # git pull + compila + instala e abre na TV
.\build-player.ps1              # só compila: build\lumen-play.apk
```

Na primeira compilação o script baixa o Media3 do Maven do Google para `build\deps` (precisa de internet).

Para cadastrar a sua lista, digite em **Ajustes** na TV ou envie do notebook (mais fácil):

```powershell
.\configurar-player.ps1         # pergunta Xtream (servidor/usuário/senha) ou link M3U
```

Nenhuma lista, usuário ou senha vem no app ou no repositório: os dados vão só para o app na TV.
