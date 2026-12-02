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
- Letras e Mini player foram comparados com os HTMLs originais renderizados em Chromium. [Relatório V2](../validation/ui-review-v2/REPORT.md)

## Orientação temporária em retrato

A MainActivity declara a orientação retrato no AndroidManifest.xml. A política vale para toda a navegação, inclusive o player maximizado, e mantém a configuração de rotação do Android sob controle do usuário. O AppScaffold continua responsável por Edge-to-Edge e insets. O bloqueio fica no manifesto para poder ser removido quando os layouts adaptativos forem validados.

## Fidelidade de movimento V3

O player é uma apresentação vinculada à entrada de origem. A origem fica montada enquanto o player expande e recolhe. O progresso de 0 a 1 interpola os limites medidos da capa, do container e dos metadados e controla a opacidade da navegação e as cores do AppScaffold. A mola usa a velocidade da soltura. Cancelar retorna à âncora de origem.

O slider compartilhado ganha onda mais alta e traço mais espesso. Ao pausar, a fase para e a amplitude diminui. O player e a miniatura suspendem a onda decorativa quando seus controles estão ocultos.

As novas artes fictícias foram produzidas para lançamentos, mixes e gêneros. Elas preservam as capas do catálogo e os estados de reprodução. Retrato temporário e targetSdk 36 foram mantidos. [Relatório V3](../validation/ui-review-v3/REPORT.md) · [Handoff](../HANDOFF.md)

## Direção técnica após o refinamento da V3

- **Aprovado.** Brink orienta a direção artística e a expressividade, Stitch orienta as telas e Material 3 Expressive fundamenta o DesignSystem. Prism e BitChord são referências técnicas de estudo conforme os respectivos escopos documentados. [Referências técnicas](TECHNICAL_REFERENCES.md)
- **Aprovado para fases futuras.** Separar as responsabilidades do domínio e preservar a independência da interface em relação aos provedores musicais. As implementações de repositórios devem permitir a substituição dos dados simulados sem reconstruir as telas. Os mocks permanecem no desenvolvimento e nos testes. Os contratos concretos e limites de módulos seguem em aberto. [Arquitetura](ARCHITECTURE.md) · [Roadmap](ROADMAP.md)
- **Implementado na V3.** O protótipo mantém catálogo e reprodução simulados, persistência local de favoritos e buscas recentes e os refinamentos visuais e de movimento registrados no relatório. [Evidências da V3](../validation/ui-review-v3/REPORT.md)
- **Escopo atual.** A fase ativa permanece em UI/UX e Motion Design. Integração com YouTube Music, autenticação, dependências de reprodução e refatoração estrutural ficam para depois. A inclusão de código de Prism ou BitChord depende de revisão de licenciamento e de aprovação explícita.

## Acabamento V4

A V4 refina caixa tonal e proporções do player, slider compartilhado, tipografia de Letras, densidade de álbum e playlist e fotografia sob o inset de status no perfil do artista. O gesto mantém o progresso único da V3 e passa a congelar a acomodação ao detectar novo toque na área interativa.

Os recursos locais e as paletas são preparados fora da thread principal. O caminho do slider é reaproveitado. O tamanho de verso muda por faixa de hierarquia, com ênfase cromática ainda animada. A revisão de desempenho foi feita sem gravação de tela no roteiro comparativo. [Relatório V4](../validation/ui-review-v4/REPORT.md)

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

## V15 · piloto MusicBrainz no build de debug (V15-09)

Aplica DEC-RAES-007 sobre o adaptador de V13-02 e o contrato de V14-03.

- **Somente debug.** `INTERNET` existe apenas em `app/src/debug/AndroidManifest.xml`. `BuildConfig.MB_PILOT` é `true` em debug e `false` em release; em release, `remoteSearchSource()` retorna `null` e nenhum código de rede é acionado.
- **Identidade.** `BuildConfig.MB_USER_AGENT` vem de `RESONANCE_MB_USER_AGENT` no momento do build de debug (formato `Resonance/<versão> ( <contato> )`, ver ATTRIBUTION.md). Sem a variável, o valor é vazio, a fonte responde `NotConfigured` e nada é enviado. O valor nunca é impresso; ele fica embutido no APK de debug, que não entra no Git (DEC-RAES-003).
- **Transporte.** `HttpURLConnection` em `Dispatchers.IO`, timeout de 10 s, sem redirecionamento, e só aceita URLs sob `https://musicbrainz.org/ws/2/`. Nenhuma dependência HTTP de terceiros. Limite de 1 req/s, lista de permissão de `inc=` e ausência do Cover Art Archive continuam como em V13-02 (capas usam o placeholder atual).
- **Escopo da interface.** Apenas a Buscar consulta o MusicBrainz: busca de lançamentos e de artistas, em série, com cursor ("Carregar mais"). Home, Biblioteca e reprodução continuam no catálogo simulado (o tour de V14-06 depende da Home). Busca de gravações não entra na tela nesta fatia: gravações sugerem reprodução, e itens reais são apenas metadados.
- **Itens reais.** Não tocam nem navegam para telas de detalhe (que dependem do catálogo simulado); a linha mostra "Reprodução indisponível: apenas metadados". A lista exibe "Dados: MusicBrainz (CC0)".
- **Fallback.** Offline, 429, 503, resposta inválida, falha HTTP ou configuração ausente mostram o catálogo simulado com o rótulo "Catálogo simulado: MusicBrainz indisponível". Falha ao carregar a página seguinte mantém os resultados já exibidos.

## V15 · piloto MusicBrainz na Home e nas páginas de detalhe (V15-11)

Estende a seção V15-09 (DEC-RAES-007 e DEC-RAES-012), somente no build de debug. Os itens "Escopo da interface" e "Itens reais" de V15-09 passam a valer como descrito abaixo.

- **Home.** Apenas "Lançamentos em alta" consulta o MusicBrainz: busca de lançamentos oficiais do ano corrente (`date:[AAAA-01-01 TO AAAA-12-31] AND status:official`, até 10 itens), uma vez por sessão do `MusicModel`. "Ouvir novamente" e seus nomes (Maré de Neon, Acústico & Brisa, Horizonte Submerso, Mostarda & Vinil), "Mixes para você" e "Artistas" continuam simulados e tocáveis. O MusicBrainz não oferece ranking de popularidade; "em alta" significa lançamentos recentes, e a relevância segue a ordem da busca.
- **Detalhe.** Itens reais (Home e Buscar) abrem as rotas `mb-record/{id}` e `mb-artist/{id}`, renderizadas por `RemoteDetail`. A tela reaproveita a barra superior, o fundo em gradiente, a capa placeholder, os títulos de seção e as linhas de coleção das telas existentes. O `Detail` simulado não é reutilizado diretamente porque depende de reprodução, favoritos e downloads do catálogo fictício. Álbum mostra título, artista (link para a página do artista), data, tipo (`release-group.primary-type`, via `inc=release-groups`, CC0) e gravações com duração quando houver. Artista mostra o nome e os lançamentos (`artistReleases`).
- **Reprodução.** Itens reais não tocam. As telas mostram "Reprodução indisponível: apenas metadados". O motor simulado não muda.
- **Fallback.** Offline, 429, 503, resposta inválida, falha HTTP, resultado vazio ou configuração ausente mantêm a prateleira simulada na Home e listam o catálogo simulado no detalhe, sempre com o rótulo "Catálogo simulado: MusicBrainz indisponível". Durante o carregamento, a Home mostra a prateleira simulada com o rótulo de carregamento.
- **Limitador.** Buscar, Home e detalhe usam a mesma instância `MusicModel.remote`, portanto o mesmo `Mutex` de 1 req/s.
- **Cache.** Cache em memória por sessão no `MusicModel`: registros reais já vistos (título do artista antes do carregamento) e resultados de detalhe bem-sucedidos, por tipo e MBID. Falhas não entram no cache e são tentadas de novo. Não há TTL nem limite de tamanho: o volume é limitado pela navegação e o processo descarta tudo. Um cache por URL dentro de `MusicBrainzCatalog.fetch` foi descartado porque mudaria o contrato de espaçamento de requisições coberto por `requestsAreSpacedByAtLeastOneSecond`. TTL e limite de tamanho (CACHE_STRATEGY.md) ficam para quando houver persistência.
- **Atribuição.** "Dados: MusicBrainz (CC0)" na Home e no detalhe quando há dados reais (ATTRIBUTION.md). Nenhuma string nova: os rótulos `mb_*` já existem em todos os idiomas suportados.
