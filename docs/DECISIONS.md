# Decisões e conflitos
Consolidado: última exportação (3) é fonte visual; álbum é referência para MusicActionGroup e ContentTopBar. Três DESIGN.md históricos divergem em fontes, margens e paletas; adotamos Outfit e tokens da versão M3 mais recente como base, com prioridade aos PNGs e acessibilidade. Corrigimos alvos visuais de 40/44dp para áreas de toque de 48dp. 50–55% de largura do botão primário é meta condicional, não obrigação que comprometa ícones. Blur/refração discreta apenas se performática, sem Liquid Glass. MinSdk, applicationId, estrutura de packages e durações são propostas de implementação, não decisões explicitamente aprovadas. Sem capturas de letras/mini player, usar HTML e documentar decisões. Não há integração real de YouTube Music no MVP. Registrar mudanças futuras aqui.

## Implementação inicial

- SDK de compilação 37, alvo 36 e mínimo 26. AGP 9.2.0, Gradle 9.4.1, Kotlin integrado ao AGP e JDK 21 encontrado via Homebrew. A combinação usa como referência a [tabela de compatibilidade do AGP](https://developer.android.com/build/releases/agp-9-2-0-release-notes). Build completo pendente.
- O catálogo usa 20 faixas fictícias e 4 coleções. A reprodução é uma simulação silenciosa em primeiro plano, indicada na interface. Favoritos e buscas recentes são persistidos localmente.
- As quatro capas são originais, geradas para o protótipo em uma imagem 2×2 e recortadas individualmente. Direções de arte usadas: floresta submersa editorial em verde jade com feixes de luz, disco solar dourado com folhagem em papel marfim, retrato de músico fictício brasileiro com violão em teatro âmbar e cidade synthwave violeta com reflexos magenta. Nenhuma tela de referência virou uma capa.
- A paleta vem de amostras da capa, com cache, fallback neutro e superfície clara para a playlist.
- Letras e mini player seguem seus HTMLs. Letras têm versos fictícios com intervalos derivados da duração da faixa. A fila é uma rota, como no PNG. Cast, áudio espacial e downloads foram omitidos porque o protótipo simula áudio localmente. A busca é textual.
- As capas têm transições compartilhadas. O mini player acompanha o arrasto em seu próprio deslocamento e navega ao soltar após o limiar. A expansão de todo o player interpolada pelo arrasto e a reordenação da fila enquanto o dedo cruza cada posição continuam pendentes. A fila reordena na soltura e oferece as ações acessíveis para mover.

## Outfit Variable

Outfit Variable é adotada em todos os papéis tipográficos do Material 3, incluindo os metadados antes associados a Plus Jakarta Sans nas referências históricas. O arquivo original, blob Git `466d6245f9582df39bf73da91a8b3c938fd061cd`, e a licença OFL 1.1 foram recuperados do diretório `ofl/outfit` do repositório Google Fonts.

## Refinamento no OPPO

- Material 3 foi fixado em 1.5.0 porque o BOM de setembro resolvia 1.4.0, onde as APIs Expressive usadas pelo tema eram internas. O SDK mínimo continua 26. A configuração de barras usa `enableEdgeToEdge`. A verificação instrumentada usa Espresso 3.7.0 porque a versão transitiva falhava ao localizar `InputManager.getInstance` no SDK 37.
- O refinamento solicitado remove o segundo título da Home e ajusta a navegação para 56dp, com largura máxima de 288dp. A seleção usa azul acinzentado da paleta global. O mini player mantém 60dp de altura mínima e acompanha o alinhamento central. Seu botão e os da Home compartilham a mesma geometria tonal, com 38dp visuais e alvo de 48dp.
- Preservados os papéis tipográficos Outfit Variable, agora com pesos 400–500 predominantes. Os títulos de detalhe e o verso ativo seguem expressivos. As capas editoriais quadradas usam o mesmo raio. A foto imersiva do artista conserva a geometria própria do hero.
- A extração cromática passou a favorecer amostras saturadas, a superfície mostarda continua clara e o contraste ajusta o primeiro plano. O slider une trilho e polegar no componente acessível. O cabeçalho compacto responde continuamente à posição da capa. A fila altera a ordem ao cruzar uma posição e mantém ações acessíveis de movimento.

[Versões Material 3](https://developer.android.com/jetpack/androidx/releases/compose-material3) · [Versões AndroidX Test](https://developer.android.com/jetpack/androidx/releases/test) · [Auditoria do OPPO](UI_UX_AUDIT.md)

## Fidelidade visual V2

- O AppScaffold desenha a superfície contextual por trás das barras e aplica insets do sistema, cutout e IME uma única vez. A aparência dos ícones do sistema acompanha as cores animadas da rota.
- O player utiliza capa com moldura tonal e controles conectados. Player, Mini player, Letras e Fila compartilham o slider interativo. A expansão desenha o painel durante o arrasto. A interpolação dos limites da capa durante todo o gesto permanece pendente.
- O catálogo e a reprodução simulada foram preservados. Transmissão e Downloads comunicam indisponibilidade.
- Letras e Mini player foram comparados com os HTMLs originais renderizados em Chromium. Relatório V2 (registro histórico em `validation/ui-review-v2/REPORT.md`)

## Orientação temporária em retrato

A MainActivity declara a orientação retrato no AndroidManifest.xml. A política vale para toda a navegação, inclusive o player maximizado, e mantém a configuração de rotação do Android sob controle do usuário. O AppScaffold continua responsável por Edge-to-Edge e insets. O bloqueio fica no manifesto para poder ser removido quando os layouts adaptativos forem validados.

## Fidelidade de movimento V3

O player é uma apresentação vinculada à entrada de origem. A origem fica montada enquanto o player expande e recolhe. O progresso de 0 a 1 interpola os limites medidos da capa, do container e dos metadados e controla a opacidade da navegação e as cores do AppScaffold. A mola usa a velocidade da soltura. Cancelar retorna à âncora de origem.

O slider compartilhado ganha onda mais alta e traço mais espesso. Ao pausar, a fase para e a amplitude diminui. O player e a miniatura suspendem a onda decorativa quando seus controles estão ocultos.

As novas artes fictícias foram produzidas para lançamentos, mixes e gêneros. Elas preservam as capas do catálogo e os estados de reprodução. Retrato temporário e targetSdk 36 foram mantidos. Relatório V3 (registro histórico em `validation/ui-review-v3/REPORT.md`) · [Handoff](../HANDOFF.md)

## Direção técnica após o refinamento da V3

- **Aprovado.** Brink orienta a direção artística e a expressividade, Stitch orienta as telas e Material 3 Expressive fundamenta o DesignSystem. Prism e BitChord são referências técnicas de estudo conforme os respectivos escopos documentados. [Referências técnicas](TECHNICAL_REFERENCES.md)
- **Aprovado para fases futuras.** Separar as responsabilidades do domínio e preservar a independência da interface em relação aos provedores musicais. As implementações de repositórios devem permitir a substituição dos dados simulados sem reconstruir as telas. Os mocks permanecem no desenvolvimento e nos testes. Os contratos concretos e limites de módulos seguem em aberto. [Arquitetura](ARCHITECTURE.md) · [Roadmap](ROADMAP.md)
- **Implementado na V3.** O protótipo mantém catálogo e reprodução simulados, persistência local de favoritos e buscas recentes e os refinamentos visuais e de movimento registrados no relatório. Evidências da V3 (registro histórico em `validation/ui-review-v3/REPORT.md`)
- **Escopo atual.** A fase ativa permanece em UI/UX e Motion Design. Integração com YouTube Music, autenticação, dependências de reprodução e refatoração estrutural ficam para depois. A inclusão de código de Prism ou BitChord depende de revisão de licenciamento e de aprovação explícita.

## Acabamento V4

A V4 refina caixa tonal e proporções do player, slider compartilhado, tipografia de Letras, densidade de álbum e playlist e fotografia sob o inset de status no perfil do artista. O gesto mantém o progresso único da V3 e passa a congelar a acomodação ao detectar novo toque na área interativa.

Os recursos locais e as paletas são preparados fora da thread principal. O caminho do slider é reaproveitado. O tamanho de verso muda por faixa de hierarquia, com ênfase cromática ainda animada. A revisão de desempenho foi feita sem gravação de tela no roteiro comparativo. Relatório V4 (registro histórico em `validation/ui-review-v4/REPORT.md`)

## V5 · listas e identidade

- O álbum, a playlist, o artista e a fila usam variantes explícitas. As imagens Stitch das listas são a referência de estrutura e o Brink continua como referência tonal.
- `Track` guarda os artistas, a arte opcional, a duração e a disponibilidade de catálogo. `TrackEntry` distingue a ocorrência da faixa em uma playlist. O modelo mantém as identidades da fila durante reordenação, embaralhamento e remoção.
- Favoritos e marcações de download operam por faixa. A seleção e a reprodução operam por ocorrência. A preferência de download é uma simulação local que não cria arquivos de áudio.
- A playlist fictícia demonstra título longo, faixa indisponível, metadados opcionais e arte ausente. Nenhum provedor, biblioteca de reprodução ou serviço foi adicionado.

## V6 · independência cromática

- O realce da navegação deriva da superfície do destino. A faixa em reprodução governa a cor do Mini player e do player, além dos detalhes da fila.
- A capa do player mantém a geometria externa aprovada da V5. O recuo interno recupera a moldura do Stitch. A referência mostra o favorito no grupo secundário, enquanto o protótipo mantém a ação dedicada junto ao título.
- A comparação de desempenho separa FrameTimeline de gfxinfo. Os APKs debug são alternados no mesmo aparelho, sem gravação de tela durante a medição. Os resultados descrevem as amostras e a repetibilidade observada.

## V7 · referência dos componentes flutuantes

A especificação mais recente tem precedência. A composição ícone acima do rótulo e o destaque musical prevalecem sobre a variante horizontal temática da implementação intermediária. A confirmação de encerramento das execuções precedeu a correção do trecho de navegação. A imagem anexada citada no pedido não estava disponível no workspace para uma comparação direta.

## V8 · controles e prévia de dados

Orbital concentra Play/Pause e próxima faixa. O player maximizado mantém o favorito e usa Sculpted. Antes de carregar mídia ou após seu término natural, a navegação retorna ao grafite e o mini player deixa de ocupar espaço. Uma faixa pausada continua carregada.

A preparação da V9 usa cenários determinísticos no APK debug. Os estados, listas extensas, fontes de apresentação e modo de letras são fixtures locais. O app normal preserva a identidade da Home e o catálogo atual.


## V8 consolidada e continuidade das superfícies

Aprovada a Adaptive Hybrid Edge-to-Edge Continuity, Opção F. A superfície externa da navegação recebe translucidez discreta. O mini player mantém presença cromática e maior opacidade. O desfoque localizado pode recuar para proteção tonal. Na exploração, áudio pausado preserva mini player e paleta. Com o teclado aberto, os flutuantes liberam a área de entrada.

### Cabeçalho adaptativo nas superfícies de detalhe

O título editorial se transforma no título compacto ao se aproximar da linha do botão voltar. O título compartilhado fica em uma camada acima da proteção tonal, com um único elemento acessível. A decisão substitui a troca entre dois títulos e preserva a composição do hero.

## V9 · fronteiras e preparação

Consulte [Contratos](PROVIDER_CONTRACTS.md), [Internacionalização](INTERNATIONALIZATION.md), [Cache](CACHE_STRATEGY.md), [Licenciamento](LICENSE_REVIEW.md), [Prism](PRISM_AUDIT.md), [BitChord](BITCHORD_AUDIT.md) e [Proposta V10](V10_PROPOSAL.md). A aprovação externa da V8 e o primeiro provedor permanecem pendentes.

## RAES · decisões de infraestrutura autônoma

- **DEC-RAES-001 (aprovada por Felipe em 2026-12-02).** O RAES autoriza commits locais em branches `raes/*`. `main` nunca é alterada; humanos integram `raes/integration` quando aprovarem. Sem push, force, reset destrutivo ou exclusão de branches. Isto substitui, para o RAES, a regra "sem commits sem solicitação" de AGENTS.md.
- **DEC-RAES-002 (aprovada por Felipe em 2026-12-02).** O trecho "Escopo ativo da V3" de AGENTS.md era histórico. O escopo ativo passa a ser o roadmap RAES (V9 a V15, ver ROADMAP.md). Continuam valendo: sem login, scraping fora de contrato ou contorno de DRM; avaliação de licença antes de incorporar código; tarefas externas esperam decisão humana, exceto as já aprovadas em DEC-RAES-006 e DEC-RAES-007.
- **DEC-RAES-003.** Evidências completas e relatórios de validação do RAES ficam em `validation/raes/<versão>/`; binários, vídeos, traces e ZIPs não entram no Git. O pacote leve de auditoria é gerado em `validation/raes/<versão>/`.
- **DEC-RAES-004.** Agentes headless usam o modo enxuto (ver FM-004). Implementação padrão com Codex e revisão com Claude, em sessões distintas.
- **DEC-RAES-005.** Tetos padrão: US$ 10 por versão, US$ 2 por chamada, 80 chamadas por versão, 40 por hora, 3 tentativas por tarefa. Ajustáveis em `raes/config.toml`. Confirmado por Felipe em 2026-12-02: US$ 10 por versão. Os demais tetos continuam como proposta.

- **DEC-RAES-006 (aprovada por Felipe em 2026-12-02).** O Resonance pode reaproveitar o melhor do Prism e do BitChord sob a mesma licença: GPLv3. Verificado nos repositórios públicos: ambos são GPL-3.0 (Prism `38b926d082`, BitChord `a085ac6fa7`). Condições que permanecem: (1) inventário por arquivo antes de incorporar (caminho@SHA, cabeçalho de licença, licenças das dependências, o que faz, como será integrado), cumprindo a avaliação prévia exigida por AGENTS.md; (2) preservar avisos de copyright e de licença dos autores; (3) o Resonance, se distribuído com esse código, é distribuído sob GPLv3 com o código-fonte correspondente; adicionar `LICENSE` à raiz só no momento da primeira incorporação; (4) a licença resolve o direito autoral, **não** os termos de uso do YouTube nem restrições de acesso: continuam proibidos scraping fora de contrato, login e contorno de DRM, e qualquer tarefa que dependa disso segue em `WAITING_HUMAN`.

- **DEC-RAES-007 (aprovada por Felipe em 2026-12-02).** O primeiro provedor de catálogo é o MusicBrainz, em piloto de metadados (artistas, lançamentos, gravações), sem streaming e sem login, conforme V10_PROPOSAL.md. Padrões adotados: identificação do cliente via variável de ambiente `RESONANCE_MB_USER_AGENT` no formato `Resonance/<versão> ( <contato> )`, **contato fornecido por Felipe e nunca commitado**; no máximo 1 requisição por segundo; cache conforme CACHE_STRATEGY.md; atribuição exibida na interface e em ATTRIBUTION.md; verificar a licença de cada conjunto de dados antes de usar (a maioria do núcleo é CC0, mas há conjuntos com CC BY-NC-SA, inclusive limites comerciais). Tarefas externas do MusicBrainz podem ser aprovadas pelo operador; qualquer outro provedor continua exigindo nova decisão.
- **DEC-RAES-008 (aprovada por Felipe em 2026-12-02: alternativa B).** Os originais visuais da V8 não serão recuperados. Felipe aprova a referência substituta: capturas do OPPO identificadas pelo SHA-256 do APK, propostas pela Lens na V12-07. A substituta é a nova linha de base de comparação e deve ser rotulada como tal; nenhum parecer pode alegar comparação com os originais da V8. A aprovação vale para a substituta proposta pela Lens e confirmada pelo hash do APK.
- **DEC-RAES-009.** O gate `perf_gfxinfo` mede desempenho no dispositivo (gfxinfo após rolagem scriptada). O limite `max_janky_pct` em `raes/config.toml` é um valor inicial assumido pelo RAES, não uma meta aprovada: Confirmado por Felipe em 2026-12-02: 10%.

- **DEC-RAES-010 (Felipe, 2026-12-02).** Extensão única de até US$ 1,00 no orçamento da V12 para concluir a V12-08 (a versão estava em US$ 10,11 de US$ 10,00). Vale só para a V12 (`budget_extra_usd:V12`); o teto de US$ 10 por versão continua para as seguintes.

- **DEC-RAES-011 (Felipe, 2026-12-02: resolver todas as lacunas).** O RAES ganha o cenário nomeado `fontscale` (gate `fontscale_captures`): lê `font_scale`, altera só essa chave nas escalas 1,0 e 1,5, e sempre restaura e verifica o valor original. É o único uso de `settings`; `adb()` continua negando `settings` a qualquer agente. Hybrid e Off usam o extra de intent de debug `resonance.continuity` (gate `perf_hybrid_off`), sem `settings`.

- **DEC-RAES-012 (Felipe, 2026-12-02).** Piloto MusicBrainz desacoplado do Design Freeze: V15-09 liga a fonte apenas no build de debug (INTERNET só em `app/src/debug`, flag `MB_PILOT`, User-Agent de `RESONANCE_MB_USER_AGENT` em tempo de build, sem contato literal no repositório). É a primeira chamada de rede real do app e ocorre só pelo app no aparelho; testes e gates usam transporte falso. YouTube Music e outros provedores continuam dependendo de decisão própria.

- **DEC-RAES-013 (Felipe, 2026-12-02).** Autorizado reusar o acesso não oficial do Prism e do BitChord (InnerTube e resolução de stream), sob GPLv3 (DEC-RAES-006), no protótipo. Riscos aceitos por Felipe: violação dos termos de uso do YouTube e bloqueio. Limites: só no build de debug, atrás de flag desligada em release; sem login nem credenciais; sem contorno de DRM; cada incorporação exige inventário por arquivo com cabeçalho de licença; o `AGENTS.md` foi emendado nesse ponto. Dependências de reprodução novas (Media3) continuam pendentes de decisão. Objetivo: a V16 entra sem pendências herdadas de V9 a V15 (ver `validation/raes/COBERTURA_V9_V15.md`).

- **DEC-RAES-014 (Felipe, 2026-12-02).** O teto da V15 sobe de US$ 10 para US$ 16 (`budget_extra_usd:V15`) e a V15 é reaberta para fechar V15-12, V15-13 e V15-05 a V15-08 antes da V16. A V16, já planejada, só começa quando a V15 fechar. Autorizado por Felipe de forma explícita, com edição direta do banco do RAES pelo operador.

- **DEC-RAES-015 (Felipe, 2026-12-02; respostas ao item 3 da lista de pendências).**
  1. **Licença:** o Resonance é GPLv3. `LICENSE` (texto oficial, gnu.org) adicionado à raiz; cada arquivo incorporado do Prism ou do BitChord leva `SPDX-License-Identifier`, atribuição, repositório, SHA e caminho (DEC-RAES-006).
  2. **Login:** autorizado, porque o caminho de stream do Prism e do BitChord exige sessão Google. Limites: apenas no build de debug, atrás de flag desligada em release; Felipe faz o login manualmente no aparelho; credenciais e tokens ficam só no armazenamento do app, nunca no repositório, em logs, em evidências, no ai-memory nem em sessões de agentes. Emenda DEC-RAES-002, 006 (item 4) e 013 (limite "sem login").
  3. **Métrica de jank (decisão delegada ao operador):** vale "Janky frames" do `gfxinfo` (prazo por quadro, correto em 60/90/120 Hz) com limite de 10%, que é o que o gate já mede. "Janky frames (legacy)" (limiar fixo de 16,67 ms, penaliza aparelhos de alta taxa) e o percentil 95 do tempo de quadro entram no relatório como informação, sem reprovar. Complementa DEC-RAES-009.
  4. **Media3:** dependência autorizada (versão fixada, a mesma 1.11.1 do Prism e do BitChord).
  5. **DEC-RAES-004 atualizada:** a implementação pode rodar em Codex ou em Claude; a revisão continua em sessão distinta da implementação.
  6. **Plano da V16 descartado:** as tarefas V16-01 a V16-08 duplicavam a V15 e não tratavam de catálogo real nem áudio. Removidas do banco (cópia em backup); o Atlas replaneja a V16 quando a V15 fechar, com estas decisões e o roadmap.

- **DEC-RAES-016 (Felipe, 2026-12-02; resposta ao inventário V16-04).**
  1. **Decifração de `sig` e `n` autorizada** (PlayerJsSolver do Prism, NewPipeExtractor, execução do JS do player), apenas no build de debug, atrás da flag desligada em release. Felipe aceita que é desofuscação de uma medida técnica do YouTube e quer áudio real no protótipo. Continuam excluídos: DRM e conteúdo cifrado (o filtro `isProtected` do Prism é obrigatório), geração de PoToken via BotGuard (BitChord `potoken/*`) e qualquer uso em release ou distribuição pública.
  2. **Caminho de stream:** base Prism, caminho anônimo primeiro e login (DEC-RAES-015) só como fallback. O inventário concluiu por leitura estática que o stream funciona sem sessão; falta confirmar em execução.
  3. **Orçamento:** teto da V16 sobe de US$ 10 para US$ 18 (`budget_extra_usd:V16` = 8,0), autorizado por Felipe.

- **DEC-RAES-017 (Felipe, 2026-12-02; escolha do login em WebView).**
  1. **Login Google por WebView autorizado** no build de debug, no modelo da `LoginScreen.kt` do Prism@38b926d082: WebView em `accounts.google.com` e leitura dos cookies de `music.youtube.com` (SAPISID) como sessão. Felipe faz o login manualmente no aparelho; o agente nunca digita, recebe, lê, grava ou registra credenciais, cookies ou tokens.
  2. **Limites:** só em debug, atrás de flag desligada em release; sessão apenas no armazenamento privado do app, excluída de backup e de data extraction; sem log, evidência, relatório ou memória com cookie ou token; botão de sair que limpa os cookies. O inventário por arquivo da DEC-RAES-006 vale também para `LoginScreen.kt` (SPDX, repositório, SHA e caminho).
  3. **Emenda ao `AGENTS.md`:** a regra "não use WebView" trata de converter o design HTML e não se aplica a esta WebView de login, que é a única permitida.
  4. **Risco aceito por Felipe:** sessão não oficial da conta Google pode violar os termos do YouTube e levar a limitação da conta. Recomendação registrada: usar conta secundária.
  5. **Ordem:** áudio anônimo primeiro (V16-10), login em seguida (V16-11), sobre o mesmo motor. Escopo adicional de V16-10: `settings.gradle.kts` (JitPack com `includeGroup com.github.TeamNewPipe`) e `uriFor` suspenso em `Playback.kt`; fonte do Prism lida em `.raes/upstream/Prism` (somente leitura, fora do Git).

- **DEC-RAES-018 (Felipe, 2026-12-03).** O teto da V16 sobe de US$ 18 para US$ 26 (`budget_extra_usd:V16` = 16,0) para concluir V16-10, V16-11 e os gates finais. Além disso, `raes/config.toml` ganhou `claude_extra_dirs` para o agente ler a cópia do Prism em `.raes/upstream` (somente leitura por convenção).

- **DEC-RAES-019 (Felipe, 2026-12-03; resultado do teste de áudio e pedido de capas oficiais).**
  1. O teste manual no OPPO confirmou áudio real pelo caminho anônimo (`validation/raes/V16/manual-audio-pilot.md`).
  2. **Capas oficiais autorizadas** no build de debug, atrás de `BuildConfig.YTM_PILOT`: miniatura de cada resultado do YouTube Music (URL vinda do NewPipe), com a arte gerada do app como fallback. Complementa DEC-RAES-007, que só excluía capas do MusicBrainz.
  3. **Coil autorizado** (3.6.3, a mesma do Prism e do BitChord, com `coil-network-okhttp` sobre o OkHttp 5.5.0 já fixado). Nenhuma outra dependência de imagem.
  4. Nenhuma capa é gravada em disco fora do cache do Coil, e URL de imagem nunca vai a log.

- **DEC-RAES-020 (Felipe, 2026-12-03; ordem das próximas versões e regra de design com dados reais).**
  1. **V18 (o que Felipe chamou de V17b): estabilização do processo e da evidência, sem funcionalidade nova.** Reverificar com o HEAD os achados altos e críticos `unverified`; fechar os achados confirmados (gate `instrumented`, slider de 48 dp, largura da navegação, UI fora do `CatalogRepository`); reconciliar `KNOWN_ISSUES.md`; gerar um APK identificado por SHA-256 e commit e medi-lo no aparelho (inclusive `wm density`, quadros de animação, slider e contraste em pixels); repetir os pareceres da Lens, do Nexus e do Pulse lendo a evidência pelo caminho absoluto do checkout principal (FM-012).
  2. **V19: dados reais, nesta ordem:** (a) Início real, com seções do provedor e as capas da V17-09; (b) Álbum, Artista e Playlist reais; (c) biblioteca local de verdade (favoritos, histórico, playlists, em Room), independente do YouTube; (d) Fila e "tocando agora" reais, sem a faixa de exemplo; (e) mocks só em testes JVM e de instrumentação. Letras: fonte e licença **pendentes de decisão de Felipe**.
  3. **Regra de design com dados reais (premium, obrigatória na V19):** dados reais não podem quebrar o layout. Títulos longos ficam em no máximo 1 ou 2 linhas com reticências, sem empurrar controles; emoji, CJK, RTL, palavras sem espaço e campos ausentes (álbum, artista, duração 0) têm tratamento; capa ausente, lenta, quebrada ou de proporção errada usa o placeholder tonal do app, corte centralizado e reserva de espaço, sem salto de layout; texto sobre capa arbitrária mantém contraste (véu ou desfoque, conforme o teste de desempenho); a paleta dinâmica a partir de capa real tem fallback seguro; fonte em 1,5x, listas longas e paginação sem jank; estados de carga, erro e offline com acabamento premium; a motion global é preservada. Critério de aceite: um fixture adversarial (`resonance.fixture=adversarial`) com esses casos percorre o tour no OPPO sem corte, sobreposição ou falha, e a Lens e o Pulse avaliam sobre esse tour.
  4. **Vidro do mini player e da navegação:** o Stitch especifica translucidez com desfoque forte (`backdrop-blur-xl`, opacidade de 80 a 90%); o app usa 99% e 98,5% com véu opaco (V17-03). A V18 testa o desfoque e mede o custo em jank antes de decidir.
  5. **Revisão de desempenho do piloto real (V17-10)** continua como a última tarefa da V17.

- **DEC-RAES-021 (Felipe; encaminhamento de arquitetura e fidelidade visual).**
  1. **MusicModel:** aceitar a dependência de `android.app.Application` na V18. Planejar a extração do estado para código Kotlin independente de Android na V19, junto à evolução da biblioteca local e da persistência com Room.
  2. **Home e Player:** tratar na V19 as divergências apontadas pelo Atlas e pela Lens, validando cada uma primeiro contra o PNG da tela correspondente e depois no OPPO. Conferir ícones nos chips, cabeçalho de Início com título, sino e avatar, variedade de capas em Lançamentos, posição da ação de favoritar e cápsula dos controles de transporte. Preservar a composição do Stitch e a regra de dados reais da DEC-RAES-020. A presença visual do sino pode preceder a funcionalidade de notificações.
  3. **Empacotamento do piloto e Letras:** decisões pendentes de Felipe.

- **DEC-RAES-P03 (pendente de Felipe, V17-08-F06).** NewPipe, Media3, OkHttp e Coil são dependências de produção no Gradle. A flag do piloto fica desligada em release. Opções em avaliação: manter a proteção pela flag ou excluir do release o código do piloto e o login, movendo-os para `app/src/debug` e usando `debugImplementation` para NewPipe. Media3, OkHttp e Coil podem atender outros provedores. A autorização da DEC-RAES-013 limita o uso do piloto ao debug.

- **DEC-RAES-022 (Felipe; abertura da V19 em paralelo e autorização para Letras).**
  1. A preparação e a implementação da V19 podem começar em worktree própria enquanto a V18 conclui a validação. Esta decisão substitui a dependência dos pareceres da V18 para **iniciar** a V19. Os resultados da V18 seguem ligados ao commit e ao SHA-256 do APK medido. A integração da V19 incorpora as correções da V18 depois do fechamento e repete os gates no seu próprio APK.
  2. Felipe autorizou seguir com Letras. A primeira opção técnica é o LRCLIB com sincronização por linha. A documentação pública confirma o acesso à API. A permissão de exibição do conteúdo de terceiros segue em verificação antes de habilitar a fonte para o catálogo real. O desenvolvimento pode avançar com letras originais ou licenciadas de teste.
  3. A ordem das cinco entregas da DEC-RAES-020 continua válida. Letras é uma frente paralela e pode fechar depois das cinco entregas principais. Ver [plano inicial da V19](plans/V19-PLAN.md).

- **DEC-RAES-023 (Felipe; correções observadas no OPPO durante a V19).**
  1. **Detalhes de lançamentos:** Início abre a edição real por identificador. O detalhe segue a composição aprovada de Álbum e Playlist, com capa em destaque, título, créditos, faixas e estados de carregamento e erro. A reprodução só aparece com uma fonte de áudio habilitada, e uma associação ambígua fica indisponível.
  2. **Vidro do mini player e da barra flutuante:** restaurar a translucidez com desfoque real do conteúdo abaixo. No modo Hybrid compatível, o mini player usa 89% de opacidade e a barra usa 87%. A proteção tonal de V17-03 é o fallback em aparelhos e modos sem desfoque ou quando o contraste dos rótulos do mini player exigir. Manter o efeito nas versões futuras e verificar texto rolando sob ambas as superfícies. Este item atualiza a DEC-RAES-020 item 4.
  3. **Capas nítidas:** solicitar uma variante da mesma imagem compatível com o tamanho de exibição, com prioridade para o Player e os detalhes. Usar apenas variantes dos CDNs aprovados, conservar a proporção e tentar a URL original quando a variante falhar. Capas ausentes, lentas ou quebradas usam o placeholder tonal sem salto de layout. A autorização de uso de capas continua na DEC-RAES-019.
  4. **Busca de artistas:** o filtro Artistas consulta artistas diretamente. Na busca geral, uma falha na busca de álbuns permite exibir os artistas encontrados. Preservar paginação, retorno à busca e uma tentativa explícita quando houver falha.
  5. **Origem dos dados:** manter a atribuição MusicBrainz nos registros do projeto e retirar o rótulo repetido dos estados normais de Início, Busca e detalhes. As telas continuam comunicando carregamento, erros e indisponibilidade.
  6. **Entrega de uso:** instalar no OPPO o APK de debug com a busca e as capas do YouTube Music, a reprodução real e o login manual por WebView ativos. Guardar o commit, o SHA-256 e a evidência da instalação. Felipe faz o login e testa a sessão no aparelho. Para esta rodada de ajustes, Felipe solicitou build e verificação pontual sem repetir a suíte.

- **DEC-RAES-024 (Felipe; Início regional e personalizado e investigação de bateria).**
  1. **Catálogo regional:** Brasil é o padrão. A região pode ser alterada em Configurações e independe de GPS. A seção de lançamentos recentes usa o país da edição e a janela de 90 dias no MusicBrainz. O título descreve a consulta sem afirmar popularidade.
  2. **Novidades para você:** usar favoritos e histórico locais para consultar novidades dos artistas. Quando há pouco histórico ou a consulta fica vazia, usar os ritmos escolhidos em Configurações para sugerir faixas reproduzíveis. As preferências da conta ficam para uma etapa de sincronização própria. Associar capa de álbum somente com título e artista coincidentes e correspondência única.
  3. **Segundo plano:** cancelar as consultas de novidades ao sair de foco, pausar a WebView de login e seus temporizadores e atualizar a posição em intervalos somente durante reprodução e com o app em primeiro plano. A sessão de áudio em andamento continua disponível em segundo plano. A causa do consumo relatado precisa de medição no OPPO com a reprodução pausada e ativa em janelas comparáveis.

- **DEC-RAES-025 (Felipe; disponibilidade de lançamentos, capas e navegação de faixas reais).**
  1. Na prateleira regional, falhas de rede ou HTTP 503 permitem uma nova tentativa curta no primeiro carregamento. Preservar o último resultado da região durante recargas. Respeitar o limite do provedor.
  2. Publicar metadados assim que chegarem. Acrescentar capas do YouTube Music em segundo passo, com correspondência única de artista e álbum. Manter o placeholder tonal para os demais resultados. A validação inclui abrir a mesma edição com a capa associada.
  3. Os links Ver álbum e Ver artista de uma faixa real usam o catálogo de origem e a correspondência de metadados. Rotas sem edição ou perfil identificado exibem estado de indisponibilidade e faixas disponíveis. A validação cobre ambos os links no player e o retorno.
  4. **Detalhes a partir do player:** validar também o conteúdo do identificador encontrado. Álbum exige faixa correspondente na edição; artista exige uma discografia carregável. Se o provedor falhar, manter capa, título e faixa atual enquanto o app tenta outra fonte ou oferece nova tentativa. Campos opcionais da playlist, como capa e crédito, não bloqueiam a leitura das faixas.

- **DEC-RAES-026 (V19, continuidade visual com catálogo real).** As rotas reais de álbum, artista e playlist usam a mesma composição editorial, com cabeçalho colapsável, hierarquia e proporções da referência aprovada. A capa da entidade determina a paleta da tela e da barra de navegação. O player e o mini player acompanham a faixa em reprodução. Ausência de arte verificada usa placeholder tonal, com dimensões reservadas. As rotas abertas pela faixa preservam a aba de origem. A verificação no OPPO usa também o piloto com dados reais, inclusive com falhas do provedor. O [mapa da auditoria](V19_VISUAL_AUDIT.md) registra as diferenças e os limites.

- **DEC-RAES-027 (Felipe, 2026-12-03; catálogo InnerTube e polimento flagship de design e motion).**
  1. **Catálogo via InnerTube (`InnerTube.kt`, derivado do Prism@38b926d082, GPL-3.0-or-later):** busca (músicas, álbuns, artistas, playlists), página completa de artista (`ytm-artist/{id}` com foto/banner, ouvintes, músicas populares, discografia, bio e artistas relacionados), página de álbum/playlist com paginação, feed personalizado `FEmusic_home` (autenticado quando há sessão, com fallback anônimo e 3 páginas) e recomendações da fila (`next`). O áudio continua na escada `visionOS → NewPipe` (`DEC-RAES-016/017`).
  2. **Início editorial personalizado:** ambient glow discreto no topo, chips preenchidos com tema ativo (chips do `FEmusic_home` + temas curados ao vivo), carrossel editorial de destaque (`EditorialFeatureCard`) semeado pelas recomendações reais do histórico e mixes, prateleiras estruturadas do `FEmusic_home` e seção dinâmica baseada no artista ouvido, filtrando itens com capa verificada.
  3. **Ações contextuais (`TrackActionsSheet`) e continuidade cromática:** o menu de opções do Player e das listas usa `ModalBottomSheet` M3 Expressive na paleta tonal da faixa (com rolagem e insets). A paleta da faixa é propagada como fallback para detalhes de álbum e artista (eliminando o flash azul de `Neutral`).
  4. **Motion e revisão RAES:** `LocalSurfaceContinuity` em `compositionLocalOf` com provider na fase de desenho, `Equalizer` congelando na pausa e suspenso sob o Player expandido, `PredictiveBackHandler`, `tactilePress` + respiração da capa no Player, transições diferenciadas no `NavHost` e `sharedKey` nas capas reais. Achados das lentes Lens/Pulse e Sentinel/Nexus fechados na mesma rodada (ver [V19_VISUAL_AUDIT.md](V19_VISUAL_AUDIT.md)).

- **DEC-RAES-033 (Felipe, 2026-12-11; remoção das chamadas logadas do player).** As requisições de player com a sessão logada (cliente IOS_MUSIC em music.youtube.com e cliente visionOS com Cookie e SAPISIDHASH) retornam HTTP 400 INVALID_ARGUMENT em todas as faixas testadas no OPPO (log de debug, 2026-12-11). A hipótese do identificador de visitante anônimo foi testada e refutada. Felipe aprovou remover as duas tentativas: `VisionOsClient.player` usa só o caminho anônimo (visionOS, ANDROID_VR, iOS), sem o atraso de cerca de 400 ms por faixa. O áudio fica em cerca de 130 kbps. Os formatos de 258 e 269 kbps do YouTube Music Premium exigem assinatura de link ou token de verificação, o que é contorno e permanece fora do escopo. Os logs de debug passam a registrar o status do googlevideo com a família de IP do link. Nota de numeração: o worktree `v19-01` usa DEC-RAES-028 a 032 para outras mudanças.

- **DEC-RAES-034 (Felipe, 2026-12-12; melhorias de UX inspiradas no Cider, branch `feat/cider-ux`).**
  1. **Divergência autorizada do Stitch:** Felipe autorizou divergir da composição do Stitch quando a experiência de uso pedir. O critério passa a ser o uso no aparelho, preservando a identidade visual do Pulse, o movimento reduzido, os alvos de 48 dp e os rótulos de acessibilidade. Este item relaxa a fidelidade à composição nas telas afetadas pelos itens abaixo.
  2. **Região do catálogo:** o parâmetro `gl` das chamadas ao YouTube Music vem da região do catálogo, depois do país do sistema quando suportado, depois BR, com nova tentativa em HTTP 400. O onboarding ganhou um passo para escolher a região (commit 87896fd).
  3. **P1, haptics de limiar:** entregue na rodada anterior, em `SwipeThreshold.kt` (commit a5cadf9). Não faz parte deste lote.
  4. **P2, troca de faixa pelo arraste da capa:** implementado. A capa vizinha entra pelo lado acompanhando o dedo e título e artista fazem crossfade proporcional ao deslocamento (144 dp para a mistura completa). Soltar além do limite de 72 dp, ou fling acima de 650, troca uma vez. No fim da fila não há capa vizinha e o arraste tem resistência. "Anterior" só mostra vizinha nos primeiros 3 s, igual à regra do motor que reinicia a faixa depois disso. Lógica em `TrackSwipe.kt`, com testes.
  5. **P3, mini player em bolha:** implementado. Rolar para baixo 24 dp colapsa o mini player numa bolha de capa de 56 dp ao lado da barra de navegação, ou acima dela em telas estreitas e com fonte grande. Inverter a rolagem em 12 dp reabre com mola. Tocar na bolha abre o player. Sem movimento, a troca é instantânea. O colapso automático fica desligado com leitor de tela em exploração por toque. A rolagem vem de um `nestedScroll` na raiz, porque não havia mecanismo de rolagem anterior para a barra flutuante. Lógica em `MiniCollapse.kt`, com testes.
  6. **P5, controles sobre o artista na fila:** sem alteração. `QueueNowPlaying` usa uma `Row` em que o texto tem `weight(1f)`, até 2 linhas com reticências, e o botão de 48 dp é irmão, então não há sobreposição, nem com fonte 1,5x. A fila é uma tela cheia sobre o player, que apenas reduz a escala para 0,94.
  7. **P4, fechar o player por arraste:** o player já seguia o dedo, usava velocidade (fling acima de 0,7 do curso por segundo decide) e não tem scrim. Faltava o limite lento: fechava com 24% do curso e agora só fecha acima de 40%, em `PlayerSettle.kt`, com testes.
  8. **Verificação:** build, testes unitários e lint no ambiente de desenvolvimento. Nenhum item foi testado em aparelho nesta rodada.
