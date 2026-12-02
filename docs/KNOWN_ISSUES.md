# Problemas conhecidos

Gerado pelo RAES. IDs estáveis `KI-<tarefa>-F<nn>`. Só entram achados confirmados ou ainda não verificados (marcados).

Triagem da V16-03 (plano em [V16-PLAN](plans/V16-PLAN.md)). A coluna "Triagem V16" usa uma de quatro formas: a tarefa V16 que corrige ou mede o achado; `resolvido` com a evidência; `aceito` com o motivo; ou `aguarda Felipe` com a decisão pendente. Os achados que a V15 dá como corrigidos foram verificados pela Lens no APK `f596c3ff` do commit `1a4d12b99a40` ([V15-07](../validation/raes/V15/reports/V15-07.md), linhas 42 a 57).

Decisões de Felipe na DEC-RAES-015 ([DECISIONS](DECISIONS.md), fim do arquivo) fecham a licença (GPLv3, `LICENSE` na raiz), a métrica de jank ("Janky frames", limite de 10%; o legacy é só informação), o Media3 e a DEC-RAES-004. O item 6 da mesma decisão descarta o plano V16-01 a V16-08: as tarefas V16 citadas na coluna abaixo são o destino proposto pela V16-03 e precisam ser remapeadas quando o Atlas replanejar a V16.

| ID | Severidade | Estado | Título | Triagem V16 |
|---|---|---|---|---|
| V9-05-F01 | critical | unverified | Prism e BitChord são GPL-3.0, e o Prism ainda depende do NewPipe Extractor (GPL-3.0) | V16-04 (inventário por arquivo); LICENSE do Resonance resolvido: DEC-RAES-015 item 1 (GPLv3, `LICENSE` na raiz) |
| V12-01-F01 | high | unverified | Gate `automated_tests` inexistente: a assinatura de falha fica vazia e o RAES bloqueia com | resolvido: a matriz da V15 registra `automated_tests=pass` (V15 REPORT, linha 32) |
| V12-07-F01 | high | unverified | V12-06 sem capturas: critérios visuais em not_measured e Design Freeze não pronto | V16-06 e V16-07 |
| V12-07-F02 | high | unverified | LENS.md não gravado e SHA-256 do APK não calculado (bloqueio de ferramenta) | V16-05 (apk_identity) e V16-07 (relatório em disco) |
| V12-09-F01 | high | unverified | Todo o caminho de catálogo, busca e stream dos dois projetos depende de acesso não oficial | aceito: DEC-RAES-013 autoriza o acesso não oficial só no build de debug; inventário na V16-04 |
| V12-09-F02 | high | unverified | O Resonance não tem LICENSE; incorporar código GPLv3 obriga a relicenciar o APK | resolvido: DEC-RAES-015 item 1 (Resonance em GPLv3, `LICENSE` na raiz) |
| V13-04-G-androidtest_build | high | confirmed | Gate androidtest_build falhou na linha de base | resolvido: V13-FIX-916980; V15-05 registra androidtest_build=pass |
| V13-05-G-instrumented | high | confirmed | Gate instrumented falhou na linha de base | resolvido: V13-FIX-e898c6; V14-06 registra instrumented=pass |
| V13-06-F01 | high | unverified | Não há capturas da V13-05: o Design Freeze não pode ser avaliado | V16-06 e V16-07 |
| V13-06-F02 | high | unverified | Referência substituta sem SHA-256 do APK: DEC-RAES-008 ainda não pode ser aplicada | V16-05 e V16-06 (apk_identity) |
| V13-07-F01 | high | unverified | V13-07 bloqueada: não há framestats da V13-05 | resolvido: V14-08-F01 mostra que a evidência existia; perf_gfxinfo=pass na V15 |
| V14-01-F01 | high | unverified | Gate instrumented roda um APK de teste antigo quando androidtest_build falha | V16-06 (depende de V16-05, FM-010) |
| V14-01-F02 | high | unverified | As 3 tentativas da V13-FIX-e898c6 foram bloqueadas por permissão e não alteraram nada | aceito: registro histórico; instrumented passou na V14-06 |
| V14-07-F01 | high | unverified | Falta o SHA-256 do APK da V14-05, então as capturas não valem como referência substituta ( | V16-05 e V16-06 (APK novo identificado) |
| V15-06-G-instrumented | high | confirmed | Gate instrumented falhou na linha de base | V16-06 (reexecutar sobre o HEAD após V15-FIX-625201) |
| V9-04-F01 | high | unverified | Translucidez da navegação e do mini player deixa o texto do conteúdo legível atrás dos rót | V16-02 (correção) e V16-07 (medição) |
| V9-05-F02 | high | unverified | As políticas do YouTube impedem usar a Data API como fonte de áudio de um cliente de músic | aceito: DEC-RAES-013 usa o acesso do Prism e do BitChord, não a Data API |
| V12-01-F06 | info | unverified | Canário não executado: o caminho de escrita e o gate filtrado dependem de permissões e cam | aguarda Felipe (infraestrutura em `raes/`, protegida) |
| V12-07-F08 | info | unverified | REPORT.md da V12 está desatualizado em relação ao código | V16-03: nota em [VERSION_HISTORY](VERSION_HISTORY.md); `validation/` fica fora do escopo de escrita |
| V12-09-F06 | info | unverified | Lacunas de cobertura | V16-04 |
| V13-03-F07 | info | unverified | Uso comercial: o núcleo CC0 não tem restrição, mas a MetaBrainz pede apoio a usuários come | aceito: protótipo sem uso comercial |
| V14-01-F05 | info | unverified | O ambiente do aparelho não é a causa | aceito: constatação |
| V14-07-F08 | info | unverified | Home sem diferença perceptível entre a V13 e a V14 | aceito: constatação |
| V14-08-F06 | info | unverified | "Janky frames (legacy)" passa de 10% em 5 de 6 janelas; DEC-RAES-009 não define qual métri | resolvido: DEC-RAES-015 item 3 (vale "Janky frames"; legacy só informativo) |
| V14-08-F07 | info | unverified | V9-06-F03 (recomposição da raiz durante gestos) continua como hipótese | V16-06 (log ResonanceRecompose) e V16-08 |
| V15-03-F07 | info | unverified | Persistência: favoritos sobrevivem ao reinício pelo código, sem medição no dispositivo | V16-08 (persistence) |
| V15-07-F06 | info | unverified | Corrigidos: V14-07-F06 (capa do Álbum), V14-07-F07 (histórico de teste), V9-04-F08 no Álbu | resolvido: constatação da Lens no APK do commit `1a4d12b99a40` |
| V15-07-F07 | info | unverified | Relatório não gravado em disco | V16-07 (V16-07.md em disco) |
| V15-08-F05 | info | unverified | DEC-RAES-009: o jank legacy passa de 10% em 7 das 8 janelas lidas, e a escolha da métrica  | resolvido: DEC-RAES-015 item 3 (vale "Janky frames"; legacy só informativo) |
| V15-08-F06 | info | unverified | O relatório V15-08.md não foi gravado em disco | resolvido: `validation/raes/V15/reports/V15-08.md` existe |
| V9-03-F08 | info | unverified | Documentação desatualizada em ARCHITECTURE.md | V16-03: seção V16 em [ARCHITECTURE](ARCHITECTURE.md) |
| V9-03-F09 | info | unverified | Pontos conformes: simulação identificada, fixtures restritas ao debug, persistência local | aceito: constatação |
| V9-04-F09 | info | unverified | Decisões da V8 que conferem com as capturas | aceito: constatação |
| V9-04-F10 | info | unverified | Limitação: os originais aprovados de imagem da V8 estão ausentes e não há PNG Stitch do mi | aceito: DEC-RAES-008 (referência substituta) |
| V9-05-F06 | info | unverified | Prism e BitChord sem novos commits desde a auditoria V9 | V16-04 (revisão fixada no inventário) |
| V9-05-F07 | info | unverified | O Resonance continua sem dependência de terceiros que tenha risco de licença | aceito: constatação |
| V9-06-F05 | info | unverified | Relógio de reprodução isolado da raiz; nenhum quadro renderizado com o player pausado | aceito: constatação |
| V9-06-F06 | info | unverified | Picos isolados de dequeueBuffer nos dois modos | aceito: performance=pass na V15 |
| V9-07-F04 | info | unverified | Redução de movimento tratada por código; validação física pendente | V16-07 |
| V9-07-F05 | info | unverified | Manifest e segurança estática em conformidade | aceito: constatação |
| V9-07-F06 | info | unverified | Orientação travada em retrato | aceito: decisão "Orientação temporária em retrato" em DECISIONS |
| V12-01-F04 | low | unverified | A configuração diverge de DEC-RAES-004: a implementação roda em Claude, não em Codex | resolvido: DEC-RAES-015 item 5 (implementação em Codex ou Claude) |
| V12-01-F05 | low | unverified | FAILURE_MEMORY registra a causa da V11 de forma enganosa | aguarda Felipe (`raes/`, protegida) |
| V12-07-F06 | low | unverified | V9-04-F05 (título encostando na capa): corrigido no código; fade dos rótulos sobre a Home  | V16-06 (quadros intermediários) e V16-07 |
| V12-07-F07 | low | unverified | V9-04-F06, F07 e F08 continuam abertos | V16-07 (F06, F07 e F08 na Busca); F08 no Álbum resolvido |
| V12-09-F05 | low | unverified | Candidatos de baixo risco: lógica pura de fila e busca local | V16-04 |
| V13-03-F04 | low | unverified | V9-05-F05: os links de licença em TECHNICAL_REFERENCES.md ainda apontam para a raiz dos re | resolvido na V16-03 (links fixados no commit) |
| V13-03-F05 | low | unverified | ATTRIBUTION.md exigido por DEC-RAES-007 ainda não existe | aguarda Felipe (fora do plano V16) |
| V13-03-F06 | low | unverified | Capas (Cover Art Archive) não foram verificadas e ficam fora do piloto | aceito: fora do piloto (DEC-RAES-007) |
| V13-07-F04 | low | unverified | V9-06-F04: as lacunas de medição continuam abertas | V16-06 (wm density) |
| V14-07-F04 | low | unverified | V9-04-F02: a cápsula de navegação não cresce em 1,5x e os rótulos não são cortados | V16-06 (wm density) e V16-07 (dp) |
| V14-07-F05 | low | unverified | Texto do conteúdo aparece legível através da navegação e do mini player | V16-02 e V16-07 |
| V14-07-F06 | low | unverified | Álbum: a capa tem cantos superiores arredondados e base reta, encostada no título | resolvido: captura 06-album no APK do commit `1a4d12b99a40` |
| V14-07-F07 | low | unverified | Buscar: o histórico do aparelho contém lixo de teste ('zzsdfapoz') | resolvido como artefato de teste: ausente em 02-buscar no APK do commit `1a4d12b99a40` |
| V14-08-F03 | low | unverified | V9-06-F01 (Buffer Stuffing) não verificado: o gfxinfo não informa o jank_type | aceito: Pulse fora da V16; performance=pass |
| V14-08-F04 | low | unverified | V9-06-F02 (custo do blur no RenderThread) não verificado; os sinais indiretos apontam no m | aceito: Pulse fora da V16; performance=pass |
| V14-08-F05 | low | unverified | O jank piorou da V13 para a V14 nos dois modos, dentro do limite e sem significância estat | aceito: dentro do limite de 10% |
| V15-03-F05 | low | unverified | Adaptador MusicBrainz depende do provedor fictício para comparar textos | V16-01 e V16-08 |
| V15-03-F06 | low | unverified | Chave de artista nos favoritos ainda usa o ID de Record | V16-08 |
| V15-07-F03 | low | unverified | V9-07-F02: slider compacto do mini player continua com 20dp | V16-02 |
| V15-07-F04 | low | unverified | Capturas do tour feitas com escala de fonte 0,9 | V16-06 |
| V15-07-F05 | low | unverified | Estados intermediários (V9-04-F04, F05, F06; V12-07-F05) sem captura | V16-06 e V16-07 |
| V15-08-F03 | low | unverified | Na V15-06, o Hybrid custa mais que o Off em todas as métricas | aceito: performance=pass nos dois modos |
| V15-08-F04 | low | unverified | V9-06-F01 (Buffer Stuffing) e V9-06-F02 (blur no RenderThread) continuam não verificados | aceito: Pulse fora da V16 |
| V9-03-F04 | low | unverified | A cobertura de i18n é baixa: há textos fixos no domínio e na UI | V16-01 |
| V9-03-F05 | low | unverified | O motor simulado depende do tamanho e da ordem do catálogo | V16-08 |
| V9-03-F06 | low | unverified | Chamar next() depois de Ended não retoma a reprodução | V16-08 (verificar a correção da V15) |
| V9-03-F07 | low | unverified | As chaves de favoritos misturam três espaços de ID num único conjunto | V16-08 |
| V9-04-F05 | low | unverified | Na expansão parcial, o título encosta na capa | V16-06 e V16-07 |
| V9-04-F06 | low | unverified | Sem proteção superior durante a rolagem parcial do hero | V16-06 e V16-07 |
| V9-04-F07 | low | unverified | Rótulo 'Playlist editorial' quase encostado na capa | V16-06 e V16-07 (tela de Playlist) |
| V9-04-F08 | low | unverified | Faixa ativa em SearchTrackItem com fundo de cartão forte e cor fora da paleta da faixa | resolvido no Álbum (06-album, commit `1a4d12b99a40`); Busca na V16-07 |
| V9-05-F04 | low | unverified | O Media3 é Apache 2.0, mas as extensões de decoder trazem bibliotecas nativas com licença  | resolvido: DEC-RAES-015 item 4 (Media3 1.11.1 autorizado); licenças das extensões nativas entram no inventário da V16-04 |
| V9-05-F05 | low | unverified | TECHNICAL_REFERENCES.md aponta para a raiz dos repositórios em vez do LICENSE fixado no co | resolvido na V16-03 (links fixados no commit) |
| V9-06-F03 | low | unverified | Risco de recomposição da raiz a cada quadro durante o arrasto e o assentamento do player ( | V16-06 e V16-08 |
| V9-06-F04 | low | unverified | Lacunas nas medições impedem conclusões sobre taxa de atualização e latência | V16-06 (wm density) |
| V9-07-F02 | low | unverified | Slider compacto do mini player com altura declarada de 20dp | V16-02 |
| V9-07-F03 | low | unverified | Versos clicáveis das letras sem role nem onClickLabel | resolvido: `NowPlaying.kt:846`, conferido no commit `1a4d12b99a40` |
| V12-01-F02 | medium | unverified | O prompt de planejamento não informa quais nomes de gate são válidos, e o runtime aceita g | aguarda Felipe (`raes/`, protegida) |
| V12-01-F03 | medium | unverified | Erro de configuração vira retentativa do agente e desperdiça chamadas | aguarda Felipe (`raes/`, protegida) |
| V12-07-F03 | medium | unverified | V9-04-F02 (largura 288dp): corrigido no código, não verificado em captura | V16-06 (wm density) e V16-07 |
| V12-07-F04 | medium | unverified | V9-04-F01 (contraste sob translucidez): corrigido no código, não verificado em captura | V16-02 e V16-07 |
| V12-07-F05 | medium | unverified | V9-04-F04 (colisão Play/Pause × Próxima no recolhimento): corrigido no código; transbordo  | V16-06 e V16-07 |
| V12-09-F03 | medium | unverified | Os arquivos-fonte não têm cabeçalho SPDX nem GPL; licença por arquivo só pela declaração d | V16-04 |
| V12-09-F04 | medium | unverified | BitChord tem dependências com licença não identificada e código LGPL | V16-04 |
| V13-03-F01 | medium | unverified | As páginas oficiais da documentação do MusicBrainz não puderam ser lidas diretamente | aceito: limitação de ferramenta registrada |
| V13-03-F02 | medium | unverified | V9-05-F03: licenças por conjunto, limite e User-Agent agora estão consolidados | resolvido: constatação da V13-03 |
| V13-03-F03 | medium | unverified | Parâmetros inc= que trazem dados CC BY-NC-SA precisam ser bloqueados no adaptador | V16-08 |
| V13-06-F03 | medium | unverified | Achados V9-04 e V9-07 sem confirmação visual | V16-07 |
| V13-07-F02 | medium | unverified | V9-06-F01 (Buffer Stuffing) e F02 (RenderThread) sem verificação | aceito: Pulse fora da V16 |
| V13-07-F03 | medium | unverified | V9-06-F03 continua hipótese: o app não conta recomposições | V16-06 e V16-08 (contador em debug desde a V15) |
| V14-01-F03 | medium | unverified | Fonte do teste já corrigida no HEAD, sem evidência de que androidtest_build e instrumented | V16-05 e V16-06 |
| V14-01-F04 | medium | unverified | A assinatura do gate instrumented é constante e não distingue falhas | aguarda Felipe (`raes/`, protegida) |
| V14-07-F02 | medium | unverified | O REPORT.md da V14 diz que a V14-06 ficou BLOCKED, mas a evidência da V14-06 existe | V16-03: nota em [VERSION_HISTORY](VERSION_HISTORY.md); a tabela atual do REPORT da V14 já marca V14-06 como DONE |
| V14-07-F03 | medium | unverified | As definições de V9-04-F03..F08, V9-07-F01..F03 e V12-07-F03..F07 não estão no repositório | resolvido na V16-03 (seção "Definições dos achados antigos") |
| V14-08-F01 | medium | unverified | V13-07 marcou not_measured com a evidência de desempenho já registrada (falso negativo) | aceito: registro histórico; V16-08 mede com caminho absoluto |
| V14-08-F02 | medium | unverified | O critério performance da matriz depende só do perf_gfxinfo; a auditoria e o A/B Hybrid vs | aguarda Felipe (promoção dos relatórios subjetivos na matriz) |
| V15-03-F01 | medium | unverified | V9-03-F02 aberto: IDs de drawable Android no domínio e no adaptador MusicBrainz | V16-01 |
| V15-03-F02 | medium | unverified | V9-03-F03 resolvido só em parte: o mini player mantém "· Simulação" fixo em pt-BR | V16-01 |
| V15-03-F03 | medium | unverified | V9-03-F04 aberto: pelo menos 67 textos visíveis fixos em pt-BR contra 12 usos de R.string | V16-01 |
| V15-03-F04 | medium | unverified | Traceability: KNOWN_ISSUES.md não registra os achados abertos e tem KIs sem tarefa | resolvido na V16-03 (esta triagem) |
| V15-07-F01 | medium | unverified | V9-04-F01 / V14-07-F05: texto do conteúdo continua legível através do mini player e da nav | V16-02 e V16-07 |
| V15-07-F02 | medium | unverified | Contraste em pixels e conversão para dp: not_measured | V16-06 (wm density) e V16-07 (amostragem de pixels) |
| V15-08-F01 | medium | unverified | V9-06-F03 segue não verificada: a V15-06 não capturou nenhum log ResonanceRecompose | V16-06 e V16-08 |
| V15-08-F02 | medium | unverified | O jank atual cresce entre V13, V14 e V15 nos dois modos, mas fica abaixo do limite de 10% | aceito: abaixo do limite de 10% de "Janky frames" (DEC-RAES-015 item 3) |
| V9-03-F01 | medium | unverified | A UI ainda acessa o singleton Catalog diretamente, fora de CatalogRepository | V16-01 |
| V9-03-F02 | medium | unverified | O modelo de domínio ainda carrega IDs de recursos Android e o tipo Record agregado | V16-01 |
| V9-03-F03 | medium | unverified | A etiqueta de reprodução simulada está fixa em pt-BR, e o recurso traduzido não é usado | V16-01 |
| V9-04-F02 | medium | confirmed | Navegação flutuante com 308dp de largura, acima do máximo aprovado de 288dp | V9-FIX-619c8e; medição em dp na V16-06 e V16-07 |
| V9-04-F03 | medium | unverified | Documentos divergem sobre a paleta do indicador da navegação | resolvido: V15-07 confere o critério de `docs/COMPONENTS.md:33` no APK do commit `1a4d12b99a40` |
| V9-04-F04 | medium | unverified | No recolhimento parcial do player, o botão central sobrepõe o botão Próxima | V16-06 e V16-07 |
| V9-05-F03 | medium | unverified | A proposta V10 não registra as licenças por conjunto, o limite de requisições nem o User-A | resolvido: V13-03-F02 |
| V9-06-F01 | medium | unverified | Buffer Stuffing em 100% dos quadros da janela tocando-estável e na maioria das janelas com | aceito: Pulse fora da V16; performance=pass |
| V9-06-F02 | medium | unverified | Blur Hybrid se correlaciona com p95 de scroll maior e mais CPU no RenderThread | aceito: Pulse fora da V16; performance=pass |
| V9-07-F01 | medium | unverified | Capas clicáveis sem rótulo de acessibilidade repetem o alvo da legenda | corrigido em código (V15-07); TalkBack na V16-07 |

## Definições dos achados antigos

Critérios textuais reconstruídos dos títulos acima e da tabela "Critérios redefinidos" de [V15-07](../validation/raes/V15/reports/V15-07.md) (linhas 38 a 57), conferidos com os relatórios originais [V9-04](../validation/raes/V9/reports/V9-04.md), [V9-07](../validation/raes/V9/reports/V9-07.md) e [V12-07](../validation/raes/V12/reports/V12-07.md). A coluna de critério vale como medida a partir da V15.

| ID | Definição | Critério mensurável |
|---|---|---|
| V9-04-F03 | Os documentos divergem sobre a paleta do indicador ativo da navegação flutuante. | Indicador neutro antes da primeira reprodução e no tom de destaque da paleta musical depois dela (`docs/COMPONENTS.md:33`). |
| V9-04-F04 | No recolhimento parcial do player, o botão central Play/Pause sobrepõe o botão Próxima. | Nenhuma interseção entre os retângulos de Play/Pause e Próxima em qualquer quadro do recolhimento. |
| V9-04-F05 | Na expansão parcial do player, o título encosta na capa. | Distância de pelo menos 8dp entre o título e a capa na expansão parcial. |
| V9-04-F06 | Falta proteção superior durante a rolagem parcial do hero. | Faixa superior com scrim de opacidade de pelo menos 0,8 durante a rolagem parcial do hero. |
| V9-04-F07 | O rótulo 'Playlist editorial' fica quase encostado na capa. | Distância de pelo menos 8dp entre o rótulo 'Playlist editorial' e a capa. |
| V9-04-F08 | A faixa ativa em SearchTrackItem tem fundo de cartão forte e cor fora da paleta da faixa. | Faixa ativa sem fundo de cartão e com a cor da paleta da faixa, no Álbum e na Busca. |
| V9-07-F01 | Capas clicáveis sem rótulo de acessibilidade repetem o alvo da legenda. | Capa fora da árvore de acessibilidade quando a legenda já é o alvo clicável. |
| V9-07-F02 | O slider compacto do mini player declara 20dp de altura. | Slider interativo com área de toque de pelo menos 48dp. |
| V9-07-F03 | Os versos clicáveis das letras não têm role nem onClickLabel. | Verso clicável com role e onClickLabel. |
| V12-07-F03 | Reverificação de V9-04-F02: largura da navegação corrigida no código, sem captura. | Navegação com no máximo 288dp; com fonte 1,5x não cresce e não corta rótulos. |
| V12-07-F04 | Reverificação de V9-04-F01: contraste sob translucidez corrigido no código, sem captura. | Conteúdo atrás dos rótulos ilegível e contraste dos rótulos de pelo menos 4,5:1. |
| V12-07-F05 | Reverificação de V9-04-F04: colisão Play/Pause e Próxima corrigida no código; transbordo sem captura. | O mesmo de V9-04-F04. |
| V12-07-F06 | Reverificação de V9-04-F05: título encostando na capa corrigido no código; fade dos rótulos sobre a Home sem captura. | O mesmo de V9-04-F05, mais o fade dos rótulos sobre a Home. |
| V12-07-F07 | V9-04-F06, F07 e F08 continuavam abertos na V12. | Os critérios de V9-04-F06, F07 e F08. |
