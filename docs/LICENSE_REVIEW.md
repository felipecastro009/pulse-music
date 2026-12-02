# V9 · licenças e viabilidade

Prism e BitChord apresentam GPLv3 nas revisões auditadas. Distribuir uma obra derivada que incorpore código GPLv3 pode exigir licença compatível, avisos e oferta do Código-Fonte Correspondente. A análise de derivação depende da arquitetura e da distribuição efetivas. Nenhum código foi incorporado. Dependências transitivas e nativas exigem revisão quando selecionadas. [GPLv3, seções 4–6](https://www.gnu.org/licenses/gpl-3.0.en.html)

| Alternativa | Capacidade técnica | Termos, licenças e manutenção |
|---|---|---|
| YouTube Data API | Busca oficial de vídeos, canais e playlists; a documentação consultada não oferece o catálogo musical, recomendações ou biblioteca completa do YouTube Music | Usar escopos, quotas e player conforme políticas. Extrair áudio, baixar ou habilitar reprodução em segundo plano fora das condições da API estão fora da proposta. Dados regionais e tipos de conta ainda exigem teste |
| Interface interna do YouTube Music | Observada no Prism. Sem testes autenticados, contrato público ou autorização confirmada | Sujeita a mudança de formato, sessão, disponibilidade regional e tipo de conta. Integração e distribuição não aprovadas |
| MusicBrainz | Metadados e busca por artistas, gravações e lançamentos | Sem streaming. Validar licença por conjunto, limites de uso comercial, arte e atribuição. API pública com limites |
| Apple Music API | API oficial de catálogo e territórios, com autorização de conta nas operações que exigem biblioteca | Confirmar termos de distribuição, acesso regional e operação por plano. Reprodução exigiria estratégia própria pelo ecossistema autorizado |

A decisão V9 é permanecer offline com simulação explícita. A viabilidade de metadados, as permissões de reprodução e a conformidade de distribuição são decisões separadas. Nenhuma credencial foi usada.

[YouTube Data API](https://developers.google.com/youtube/data) · [Políticas do YouTube](https://developers.google.com/youtube/terms/developer-policies) · [MusicBrainz API](https://musicbrainz.org/doc/MusicBrainz_API) · [Apple Music API](https://developer.apple.com/documentation/applemusicapi/)
