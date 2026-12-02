# V10 · primeiro catálogo real

Recomenda-se um piloto de leitura de metadados com a API MusicBrainz, condicionado à aprovação de atribuição, limites, licença do conjunto e condições comerciais. Artistas, lançamentos e gravações exercitam o catálogo sem prometer streaming. Para a prova pública de leitura, o plano não precisa de login. Se o objetivo obrigatório for biblioteca ou streaming do YouTube Music, a estratégia depende de uma interface e autorização compatíveis.

1. Aprovar fornecedor e escopo, regras de uso por país e atribuição.
2. Evoluir CatalogRepository para consultas suspensas, cursor opaco, cancelamento, estados offline e erro.
3. Integrar busca e páginas de artista e lançamento atrás do contrato. Isolar dependência HTTP e testar com respostas sanitizadas.
4. Definir TTL e limites após revisar os termos. Testar invalidação, paginação e retomada.
5. Aceitar após confirmar identidade estável, ausência de sobrescrita por operações antigas, estados de falha distintos e preservação da interface. Tratar Media3 e autenticação como decisão separada.

[MusicBrainz API e condições de uso](https://musicbrainz.org/doc/MusicBrainz_API)
