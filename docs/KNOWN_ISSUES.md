# Problemas conhecidos

Gerado pelo RAES. IDs estáveis `KI-<tarefa>-F<nn>`. Só entram achados confirmados ou ainda não verificados (marcados).

| ID | Severidade | Estado | Título | Correção |
|---|---|---|---|---|
| V9-05-F01 | critical | unverified | Prism e BitChord são GPL-3.0, e o Prism ainda depende do NewPipe Extractor (GPL-3.0) | - |
| V12-01-F01 | high | unverified | Gate `automated_tests` inexistente: a assinatura de falha fica vazia e o RAES bloqueia com | - |
| V12-07-F01 | high | unverified | V12-06 sem capturas: critérios visuais em not_measured e Design Freeze não pronto | - |
| V12-07-F02 | high | unverified | LENS.md não gravado e SHA-256 do APK não calculado (bloqueio de ferramenta) | - |
| V12-09-F01 | high | unverified | Todo o caminho de catálogo, busca e stream dos dois projetos depende de acesso não oficial | - |
| V12-09-F02 | high | unverified | O Resonance não tem LICENSE; incorporar código GPLv3 obriga a relicenciar o APK | - |
| V13-04-G-androidtest_build | high | confirmed | Gate androidtest_build falhou na linha de base | V13-FIX-916980 |
| V13-05-G-instrumented | high | confirmed | Gate instrumented falhou na linha de base | V13-FIX-e898c6 |
| V13-06-F01 | high | unverified | Não há capturas da V13-05: o Design Freeze não pode ser avaliado | - |
| V13-06-F02 | high | unverified | Referência substituta sem SHA-256 do APK: DEC-RAES-008 ainda não pode ser aplicada | - |
| V13-07-F01 | high | unverified | V13-07 bloqueada: não há framestats da V13-05 | - |
| V14-01-F01 | high | unverified | Gate instrumented roda um APK de teste antigo quando androidtest_build falha | - |
| V14-01-F02 | high | unverified | As 3 tentativas da V13-FIX-e898c6 foram bloqueadas por permissão e não alteraram nada | - |
| V14-07-F01 | high | unverified | Falta o SHA-256 do APK da V14-05, então as capturas não valem como referência substituta ( | - |
| V15-06-G-instrumented | high | confirmed | Gate instrumented falhou na linha de base | V15-FIX-625201 |
| V16-04-F01 | high | unverified | O caminho de stream funciona sem sessão Google nos dois projetos, contrariando a premissa  | - |
| V16-04-F02 | high | unverified | A geração de PoToken via BotGuard no BitChord contorna um controle de acesso e deve ficar  | - |
| V16-06-G-instrumented | high | confirmed | Gate instrumented falhou na linha de base | V16-FIX-67973e |
| V16-07-F02 | high | unverified | Texto do conteúdo legível através do mini player e da navegação (V9-04-F01 e V14-07-F05 co | - |
| V16-07-F03 | high | unverified | Saída de wm density ausente na evidência da V16-06 | - |
| V16-07-F04 | high | unverified | Sem quadros intermediários de animação: motion_design not_measured | - |
| V16-08-F01 | high | confirmed | Slider do mini player falha o alvo de 48 dp no dispositivo | V16-FIX-a0bb0e |
| V16-08-F02 | high | unverified | Import android.* em MusicModel.kt contra o critério de arquitetura | - |
| V16-08-F03 | high | unverified | KNOWN_ISSUES não lista os achados herdados (V16-03 não concluída) | - |
| V16-08-F04 | high | unverified | Relatório V16-08 não gravado em disco (V15-08-F06 se repete) | - |
| V17-06-G-instrumented | high | confirmed | Gate instrumented falhou na linha de base | V17-FIX-9d9d9f |
| V17-07-F01 | high | unverified | Evidência da V17-05 e da V17-06 ausente: freeze não avaliável | - |
| V17-07-F02 | high | unverified | SHA-256 do APK da V17 não registrado | - |
| V17-07-F03 | high | unverified | Contraste da V17-03 sem verificação em pixels | - |
| V17-07-F04 | high | unverified | Motion e slider de 48 dp sem medição no aparelho | - |
| V17-08-F01 | high | confirmed | UI acessa provedores concretos fora do CatalogRepository | V17-FIX-10b9a6 |
| V17-08-F02 | high | unverified | V17-05 e V17-06 inexistentes: persistência e recomposição não medidas | - |
| V9-04-F01 | high | unverified | Translucidez da navegação e do mini player deixa o texto do conteúdo legível atrás dos rót | - |
| V9-05-F02 | high | unverified | As políticas do YouTube impedem usar a Data API como fonte de áudio de um cliente de músic | - |
| V12-01-F06 | info | unverified | Canário não executado: o caminho de escrita e o gate filtrado dependem de permissões e cam | - |
| V12-07-F08 | info | unverified | REPORT.md da V12 está desatualizado em relação ao código | - |
| V12-09-F06 | info | unverified | Lacunas de cobertura | - |
| V13-03-F07 | info | unverified | Uso comercial: o núcleo CC0 não tem restrição, mas a MetaBrainz pede apoio a usuários come | - |
| V14-01-F05 | info | unverified | O ambiente do aparelho não é a causa | - |
| V14-07-F08 | info | unverified | Home sem diferença perceptível entre a V13 e a V14 | - |
| V14-08-F06 | info | unverified | "Janky frames (legacy)" passa de 10% em 5 de 6 janelas; DEC-RAES-009 não define qual métri | - |
| V14-08-F07 | info | unverified | V9-06-F03 (recomposição da raiz durante gestos) continua como hipótese | - |
| V15-03-F07 | info | unverified | Persistência: favoritos sobrevivem ao reinício pelo código, sem medição no dispositivo | - |
| V15-07-F06 | info | unverified | Corrigidos: V14-07-F06 (capa do Álbum), V14-07-F07 (histórico de teste), V9-04-F08 no Álbu | - |
| V15-07-F07 | info | unverified | Relatório não gravado em disco | - |
| V15-08-F05 | info | unverified | DEC-RAES-009: o jank legacy passa de 10% em 7 das 8 janelas lidas, e a escolha da métrica  | - |
| V15-08-F06 | info | unverified | O relatório V15-08.md não foi gravado em disco | - |
| V16-04-F09 | info | unverified | Não consegui gravar docs/reports/YTM_INVENTORY.md nesta sessão | - |
| V16-07-F10 | info | unverified | Gate instrumented com 2 falhas no mesmo APK | - |
| V16-08-F11 | info | unverified | UI acessa o catálogo só via CatalogRepository | - |
| V17-07-F06 | info | unverified | Divergências de Home e Player registradas como pendentes (DEC-RAES-P02) | - |
| V17-08-F08 | info | unverified | YouTube Music e login em conformidade com as DEC-RAES-013/015/016/017 | - |
| V9-03-F08 | info | unverified | Documentação desatualizada em ARCHITECTURE.md | - |
| V9-03-F09 | info | unverified | Pontos conformes: simulação identificada, fixtures restritas ao debug, persistência local | - |
| V9-04-F09 | info | unverified | Decisões da V8 que conferem com as capturas | - |
| V9-04-F10 | info | unverified | Limitação: os originais aprovados de imagem da V8 estão ausentes e não há PNG Stitch do mi | - |
| V9-05-F06 | info | unverified | Prism e BitChord sem novos commits desde a auditoria V9 | - |
| V9-05-F07 | info | unverified | O Resonance continua sem dependência de terceiros que tenha risco de licença | - |
| V9-06-F05 | info | unverified | Relógio de reprodução isolado da raiz; nenhum quadro renderizado com o player pausado | - |
| V9-06-F06 | info | unverified | Picos isolados de dequeueBuffer nos dois modos | - |
| V9-07-F04 | info | unverified | Redução de movimento tratada por código; validação física pendente | - |
| V9-07-F05 | info | unverified | Manifest e segurança estática em conformidade | - |
| V9-07-F06 | info | unverified | Orientação travada em retrato | - |
| V12-01-F04 | low | unverified | A configuração diverge de DEC-RAES-004: a implementação roda em Claude, não em Codex | - |
| V12-01-F05 | low | unverified | FAILURE_MEMORY registra a causa da V11 de forma enganosa | - |
| V12-07-F06 | low | unverified | V9-04-F05 (título encostando na capa): corrigido no código; fade dos rótulos sobre a Home  | - |
| V12-07-F07 | low | unverified | V9-04-F06, F07 e F08 continuam abertos | - |
| V12-09-F05 | low | unverified | Candidatos de baixo risco: lógica pura de fila e busca local | - |
| V13-03-F04 | low | unverified | V9-05-F05: os links de licença em TECHNICAL_REFERENCES.md ainda apontam para a raiz dos re | - |
| V13-03-F05 | low | unverified | ATTRIBUTION.md exigido por DEC-RAES-007 ainda não existe | - |
| V13-03-F06 | low | unverified | Capas (Cover Art Archive) não foram verificadas e ficam fora do piloto | - |
| V13-07-F04 | low | unverified | V9-06-F04: as lacunas de medição continuam abertas | - |
| V14-07-F04 | low | unverified | V9-04-F02: a cápsula de navegação não cresce em 1,5x e os rótulos não são cortados | - |
| V14-07-F05 | low | unverified | Texto do conteúdo aparece legível através da navegação e do mini player | - |
| V14-07-F06 | low | unverified | Álbum: a capa tem cantos superiores arredondados e base reta, encostada no título | - |
| V14-07-F07 | low | unverified | Buscar: o histórico do aparelho contém lixo de teste ('zzsdfapoz') | - |
| V14-08-F03 | low | unverified | V9-06-F01 (Buffer Stuffing) não verificado: o gfxinfo não informa o jank_type | - |
| V14-08-F04 | low | unverified | V9-06-F02 (custo do blur no RenderThread) não verificado; os sinais indiretos apontam no m | - |
| V14-08-F05 | low | unverified | O jank piorou da V13 para a V14 nos dois modos, dentro do limite e sem significância estat | - |
| V15-03-F05 | low | unverified | Adaptador MusicBrainz depende do provedor fictício para comparar textos | - |
| V15-03-F06 | low | unverified | Chave de artista nos favoritos ainda usa o ID de Record | - |
| V15-07-F03 | low | unverified | V9-07-F02: slider compacto do mini player continua com 20dp | - |
| V15-07-F04 | low | unverified | Capturas do tour feitas com escala de fonte 0,9 | - |
| V15-07-F05 | low | unverified | Estados intermediários (V9-04-F04, F05, F06; V12-07-F05) sem captura | - |
| V15-08-F03 | low | unverified | Na V15-06, o Hybrid custa mais que o Off em todas as métricas | - |
| V15-08-F04 | low | unverified | V9-06-F01 (Buffer Stuffing) e V9-06-F02 (blur no RenderThread) continuam não verificados | - |
| V16-04-F07 | low | unverified | As licenças de parte dos transitivos continuam sem verificação (V12-09-F04 segue aberta) | - |
| V16-04-F08 | low | unverified | O BitChord baixa a configuração do cipher em tempo de execução | - |
| V16-07-F08 | low | unverified | Home: diferenças de composição em relação ao Stitch | - |
| V16-07-F09 | low | unverified | Álbum: espaçamento vertical do cabeçalho mais folgado que no Stitch; destaque da faixa ati | - |
| V16-08-F09 | low | unverified | Strings do login YTM só em values e marcadas como translatable | - |
| V16-08-F10 | low | unverified | V9-06-F01 e F02 continuam não verificáveis pelo gfxinfo | - |
| V17-07-F05 | low | unverified | Letras sincronizadas sem PNG de referência | - |
| V17-08-F05 | low | unverified | Strings do login YTM só em pt-BR e textos fixos residuais | - |
| V17-08-F06 | low | unverified | NewPipe, Media3 e OkHttp entram no APK de release | - |
| V17-08-F07 | low | unverified | Cabeçalho de origem incompleto em YouTubeMusic.kt | - |
| V9-03-F04 | low | unverified | A cobertura de i18n é baixa: há textos fixos no domínio e na UI | - |
| V9-03-F05 | low | unverified | O motor simulado depende do tamanho e da ordem do catálogo | - |
| V9-03-F06 | low | unverified | Chamar next() depois de Ended não retoma a reprodução | - |
| V9-03-F07 | low | unverified | As chaves de favoritos misturam três espaços de ID num único conjunto | - |
| V9-04-F05 | low | unverified | Na expansão parcial, o título encosta na capa | - |
| V9-04-F06 | low | unverified | Sem proteção superior durante a rolagem parcial do hero | - |
| V9-04-F07 | low | unverified | Rótulo 'Playlist editorial' quase encostado na capa | - |
| V9-04-F08 | low | unverified | Faixa ativa em SearchTrackItem com fundo de cartão forte e cor fora da paleta da faixa | - |
| V9-05-F04 | low | unverified | O Media3 é Apache 2.0, mas as extensões de decoder trazem bibliotecas nativas com licença  | - |
| V9-05-F05 | low | unverified | TECHNICAL_REFERENCES.md aponta para a raiz dos repositórios em vez do LICENSE fixado no co | - |
| V9-06-F03 | low | unverified | Risco de recomposição da raiz a cada quadro durante o arrasto e o assentamento do player ( | - |
| V9-06-F04 | low | unverified | Lacunas nas medições impedem conclusões sobre taxa de atualização e latência | - |
| V9-07-F02 | low | unverified | Slider compacto do mini player com altura declarada de 20dp | - |
| V9-07-F03 | low | unverified | Versos clicáveis das letras sem role nem onClickLabel | - |
| V12-01-F02 | medium | unverified | O prompt de planejamento não informa quais nomes de gate são válidos, e o runtime aceita g | - |
| V12-01-F03 | medium | unverified | Erro de configuração vira retentativa do agente e desperdiça chamadas | - |
| V12-07-F03 | medium | unverified | V9-04-F02 (largura 288dp): corrigido no código, não verificado em captura | - |
| V12-07-F04 | medium | unverified | V9-04-F01 (contraste sob translucidez): corrigido no código, não verificado em captura | - |
| V12-07-F05 | medium | unverified | V9-04-F04 (colisão Play/Pause × Próxima no recolhimento): corrigido no código; transbordo  | - |
| V12-09-F03 | medium | unverified | Os arquivos-fonte não têm cabeçalho SPDX nem GPL; licença por arquivo só pela declaração d | - |
| V12-09-F04 | medium | unverified | BitChord tem dependências com licença não identificada e código LGPL | - |
| V13-03-F01 | medium | unverified | As páginas oficiais da documentação do MusicBrainz não puderam ser lidas diretamente | - |
| V13-03-F02 | medium | unverified | V9-05-F03: licenças por conjunto, limite e User-Agent agora estão consolidados | - |
| V13-03-F03 | medium | unverified | Parâmetros inc= que trazem dados CC BY-NC-SA precisam ser bloqueados no adaptador | - |
| V13-06-F03 | medium | unverified | Achados V9-04 e V9-07 sem confirmação visual | - |
| V13-07-F02 | medium | unverified | V9-06-F01 (Buffer Stuffing) e F02 (RenderThread) sem verificação | - |
| V13-07-F03 | medium | unverified | V9-06-F03 continua hipótese: o app não conta recomposições | - |
| V14-01-F03 | medium | unverified | Fonte do teste já corrigida no HEAD, sem evidência de que androidtest_build e instrumented | - |
| V14-01-F04 | medium | unverified | A assinatura do gate instrumented é constante e não distingue falhas | - |
| V14-07-F02 | medium | unverified | O REPORT.md da V14 diz que a V14-06 ficou BLOCKED, mas a evidência da V14-06 existe | - |
| V14-07-F03 | medium | unverified | As definições de V9-04-F03..F08, V9-07-F01..F03 e V12-07-F03..F07 não estão no repositório | - |
| V14-08-F01 | medium | unverified | V13-07 marcou not_measured com a evidência de desempenho já registrada (falso negativo) | - |
| V14-08-F02 | medium | unverified | O critério performance da matriz depende só do perf_gfxinfo; a auditoria e o A/B Hybrid vs | - |
| V15-03-F01 | medium | unverified | V9-03-F02 aberto: IDs de drawable Android no domínio e no adaptador MusicBrainz | - |
| V15-03-F02 | medium | unverified | V9-03-F03 resolvido só em parte: o mini player mantém "· Simulação" fixo em pt-BR | - |
| V15-03-F03 | medium | unverified | V9-03-F04 aberto: pelo menos 67 textos visíveis fixos em pt-BR contra 12 usos de R.string | - |
| V15-03-F04 | medium | unverified | Traceability: KNOWN_ISSUES.md não registra os achados abertos e tem KIs sem tarefa | - |
| V15-07-F01 | medium | unverified | V9-04-F01 / V14-07-F05: texto do conteúdo continua legível através do mini player e da nav | - |
| V15-07-F02 | medium | unverified | Contraste em pixels e conversão para dp: not_measured | - |
| V15-08-F01 | medium | unverified | V9-06-F03 segue não verificada: a V15-06 não capturou nenhum log ResonanceRecompose | - |
| V15-08-F02 | medium | unverified | O jank atual cresce entre V13, V14 e V15 nos dois modos, mas fica abaixo do limite de 10% | - |
| V16-04-F03 | medium | unverified | A decifração de signatureCipher e do parâmetro n executa o JS do player do YouTube e preci | - |
| V16-04-F04 | medium | unverified | O BitChord usa Media3 1.11.0, não a 1.11.1 citada na DEC-RAES-015 | - |
| V16-04-F05 | medium | unverified | Nenhum arquivo candidato tem cabeçalho de licença (confirma V12-09-F03) | - |
| V16-04-F06 | medium | unverified | O Prism grava cookie e visitorData em DataStore sem cifra | - |
| V16-07-F05 | medium | unverified | Detalhe de playlist sem captura (V9-04-F07 e Stitch de playlist em not_measured) | - |
| V16-07-F06 | medium | unverified | Relatório V16-07.md não foi gravado em disco (V15-07-F07 reaberto) | - |
| V16-07-F07 | medium | unverified | Player: a ação Favorita saiu da faixa de ações, diferente do Stitch | - |
| V16-08-F05 | medium | unverified | CatalogNavigationTest falha por injeção de toque | - |
| V16-08-F06 | medium | unverified | Ainda há textos visíveis fixos em pt-BR (pelo menos 23) | - |
| V16-08-F07 | medium | unverified | V9-06-F03 não pode ser classificada: logcat sem ResonanceRecompose | - |
| V16-08-F08 | medium | unverified | Persistência: migração testada, sobrevivência ao reinício não medida | - |
| V17-08-F03 | medium | unverified | MusicModel.kt segue pendente de decisão (DEC-RAES-P01) | - |
| V17-08-F04 | medium | unverified | KNOWN_ISSUES desatualizado depois da V17-04 | - |
| V9-03-F01 | medium | unverified | A UI ainda acessa o singleton Catalog diretamente, fora de CatalogRepository | - |
| V9-03-F02 | medium | unverified | O modelo de domínio ainda carrega IDs de recursos Android e o tipo Record agregado | - |
| V9-03-F03 | medium | unverified | A etiqueta de reprodução simulada está fixa em pt-BR, e o recurso traduzido não é usado | - |
| V9-04-F02 | medium | confirmed | Navegação flutuante com 308dp de largura, acima do máximo aprovado de 288dp | V9-FIX-619c8e |
| V9-04-F03 | medium | unverified | Documentos divergem sobre a paleta do indicador da navegação | - |
| V9-04-F04 | medium | unverified | No recolhimento parcial do player, o botão central sobrepõe o botão Próxima | - |
| V9-05-F03 | medium | unverified | A proposta V10 não registra as licenças por conjunto, o limite de requisições nem o User-A | - |
| V9-06-F01 | medium | unverified | Buffer Stuffing em 100% dos quadros da janela tocando-estável e na maioria das janelas com | - |
| V9-06-F02 | medium | unverified | Blur Hybrid se correlaciona com p95 de scroll maior e mais CPU no RenderThread | - |
| V9-07-F01 | medium | unverified | Capas clicáveis sem rótulo de acessibilidade repetem o alvo da legenda | - |
