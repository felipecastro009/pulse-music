# Plano V16: Fechamento das pendências V9-V15: dívida de arquitetura e i18n, contraste e acessibilidade, Design Freeze sobre o HEAD e inventário InnerTube

**Objetivo:** Zerar a dívida herdada de V9 a V15 (meta da DEC-RAES-013) e abrir os dois portões. Os portões são o Design Freeze e a Integration Readiness, medidos sobre um único APK identificado pelo SHA-256 e pelo commit do HEAD de raes/integration. Em paralelo, preparar a integração com o YouTube Music com o inventário por arquivo do Prism e do BitChord exigido pelas DEC-RAES-006 e 013, sem incorporar código.

**Justificativa:** A V15 terminou passed_with_pending, com os dois portões fechados. Primeiro bloqueio: a evidência de dispositivo veio do APK do commit 1a4d12b, não do HEAD. Segundo: functional_tests falhou sem reexecução depois da V15-FIX-625201. Terceiro: oito critérios subjetivos seguem not_measured. Há ainda dívida confirmada no código: R.drawable no domínio, 'Simulação' fixo, 67 textos fixos, slider de 20dp e contraste sob translucidez. A DEC-RAES-013 pede que a V16 entre sem pendências herdadas, então a V16 é uma versão de fechamento antes de qualquer integração real. A ordem foi desenhada para não repetir falhas. V16-01 e V16-02 são sequenciais porque mexem em NowPlaying.kt, Browse.kt e res/values (FM-005, conflitos). Só o Archivist edita docs/, e as tarefas impl não tocam docs/DECISIONS.md, o que evita o conflito de merge que derrubou a V15-12. As tarefas impl são revisadas por código e testes, e a evidência visual fica só em V16-06 e V16-07 (FM-007). V16-06 depende de V16-05 para que o androidtest_build novo exista antes do instrumented (FM-010), e o apk_identity é registrado nas duas tarefas para amarrar o parecer ao HEAD (FM-011). Os relatórios das auditorias precisam ser gravados em disco, porque V15-07-F07 e V15-08-F06 ficaram só em memória. O inventário InnerTube (V16-04) é independente e é o pré-requisito contratual da DEC-RAES-006 para a próxima versão. Ele não incorpora código, porque o LICENSE e o Media3 dependem de passos posteriores. O Pulse não entra: performance passou, e a coleta do log ResonanceRecompose (V15-08-F01) ficou na spec de V16-06, com leitura pelo Nexus. O histórico de busca com lixo de teste não é limpo, porque apagar dados é proibido.

## Critérios de aceitação
- Os gates build, unit, lint, androidtest_build, secrets_scan, scope_guard, docs_links e apk_identity passam no HEAD de raes/integration depois de V16-01 a V16-04.
- Os gates smoke, instrumented, perf_gfxinfo, perf_hybrid_off, fontscale_captures, tour_captures e apk_identity passam no mesmo APK. O SHA-256 e o commit registrados em apk_identity.txt conferem com os de V16-05.
- Nenhum R.drawable/R.mipmap e nenhum import android.* aparecem em MusicModel.kt nem no modelo de domínio de MusicBrainz.kt (verificável por grep).
- A UI não acessa o singleton Catalog diretamente fora de CatalogRepository (grep 'Catalog\.' em Browse.kt, NowPlaying.kt e MainActivity.kt sem ocorrências fora do repositório).
- O texto 'Simulação' não aparece literal em NowPlaying.kt. Os textos visíveis de UI vêm de R.string/stringResource e existem em values e nas traduções presentes.
- O slider compacto do mini player tem alvo de toque de pelo menos 48dp, verificado em teste de UI ou de semântica.
- validation/raes/V16/reports/V16-07.md existe em disco com o parecer da Lens (pronto ou não pronto), o SHA-256 do APK e a comparação com os PNG Stitch da biblioteca, busca, álbum, playlist, fila e artista.
- validation/raes/V16/reports/V16-08.md existe em disco e mede architecture, i18n, persistence e traceability com evidência (arquivo:linha). Nenhum desses critérios fica not_measured sem motivo declarado.
- docs/KNOWN_ISSUES.md lista todo achado aberto com tarefa associada ou marcado como 'aceito' ou 'decisão de Felipe', e os links de licença em docs/TECHNICAL_REFERENCES.md apontam para o LICENSE fixado em commit.
- docs/reports/YTM_INVENTORY.md lista, por arquivo candidato do Prism e do BitChord, caminho@SHA, cabeçalho de licença, licenças das dependências, função e forma de integração. Nenhum código externo entra no app.

## Tarefas
- `V16-01` (forge, impl): Dívida de arquitetura e i18n: domínio sem recursos Android, Catalog via repositório, textos em R.string
- `V16-02` (forma, impl): Contraste sob translucidez, slider de 48dp e seções da Home conforme o PNG Stitch
- `V16-03` (archivist, docs): Rastreabilidade: KNOWN_ISSUES completo, definições dos achados antigos, links de licença fixados e ARCHITECTURE atualizado
- `V16-04` (scout, research) [externa, aguarda decisão humana]: Inventário por arquivo do acesso InnerTube e da resolução de stream no Prism e no BitChord (sem incorporar)
- `V16-05` (sentinel, gates): Gates objetivos e identidade do APK no HEAD de raes/integration
- `V16-06` (sentinel, device): Gates de dispositivo sobre o APK identificado, com wm density e log ResonanceRecompose
- `V16-07` (lens, audit): Parecer de Design Freeze sobre o APK da V16 (referência substituta DEC-RAES-008)
- `V16-08` (nexus, audit): Auditoria de Integration Readiness: arquitetura, i18n, persistência, rastreabilidade e recomposição

## Bloqueios estratégicos
- DEC-RAES-009: Felipe ainda não definiu qual métrica de jank vale (atual ou legacy). O legacy passa de 10% em 7 de 8 janelas (V15-08-F05), e o critério performance só é confiável depois dessa decisão.
- Media3 e as dependências de reprodução novas continuam sem decisão de Felipe (DEC-RAES-013). Sem ela, a reprodução real do YouTube Music (RM-V11) não pode começar, mesmo com o inventário da V16-04 pronto.
- A promoção dos relatórios subjetivos da Lens e do Nexus para status na matriz de gates aguarda Felipe (citada na avaliação da V15).
- Para o piloto MusicBrainz rodar no aparelho, Felipe precisa fornecer RESONANCE_MB_USER_AGENT no ambiente de build (DEC-RAES-007/012). O contato nunca é commitado.

## Alterações de roadmap
- Desvio declarado: a V16 vira 'Fechamento V9-V15' em vez de iniciar uma frente nova. Motivo: a DEC-RAES-013 fixa como objetivo que a V16 entre sem pendências herdadas, e a V15 terminou com os dois portões fechados, functional_tests em fail e oito critérios not_measured.
- Integração real com o YouTube Music (DEC-RAES-013) e incorporação de código GPLv3 adiadas para a V17. A V16 entrega só o inventário por arquivo (V16-04), que é a pré-condição da DEC-RAES-006. A V17 só deve incorporar código se V16-07 e V16-08 declararem os portões prontos ou com bloqueios aceitos por Felipe.
- A V18 fica proposta para o Playback Engine real (RM-V11), condicionada à decisão sobre o Media3.
