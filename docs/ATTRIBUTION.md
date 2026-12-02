# Atribuição

Atribuição de dados de terceiros usados pelo Resonance. Exigida por DEC-RAES-007 ([DECISIONS](DECISIONS.md)), além da exibição na interface. Fonte dos requisitos: `validation/raes/V13/reports/V13-03.md` (consulta em 2026-12-02).

## MusicBrainz

Texto de atribuição (pt-BR), usado também na interface:

> Metadados de artistas, lançamentos e gravações fornecidos pelo MusicBrainz (https://musicbrainz.org), dedicados ao domínio público sob CC0 1.0. MusicBrainz é um projeto da MetaBrainz Foundation.

Rótulo curto exibido na Buscar quando há resultados reais (V15-09, build de debug): "Dados: MusicBrainz (CC0)", traduzido em todos os idiomas suportados (`mb_attribution`).

Desde V15-11 o mesmo rótulo aparece na prateleira "Lançamentos em alta" da Home quando ela mostra lançamentos reais e nas páginas de Álbum e Artista abertas a partir de itens reais. Telas em fallback mostram "Catálogo simulado: MusicBrainz indisponível" no lugar da atribuição.

Escopo do piloto (DEC-RAES-007): metadados de artistas, lançamentos (releases e release groups) e gravações, sem streaming e sem login.

## Licença por conjunto de dados

Licenças confirmadas nos arquivos do commit `metabrainz/musicbrainz-server@5a68314ae3145015c3494f713a548bb8140b8af2`.

| Conjunto | Licença | Situação no piloto |
| --- | --- | --- |
| Dados centrais: Areas, Artists, Events, Genres (entidade), Instruments, Labels, Mediums, Places, Recordings, Release Groups, Releases, Series, Works, Relationships & URLs, CD Stubs | CC0 1.0 ([COPYING-PublicDomain](https://github.com/metabrainz/musicbrainz-server/blob/5a68314ae3145015c3494f713a548bb8140b8af2/admin/COPYING-PublicDomain)) | Artistas, lançamentos e gravações em uso |
| Dados suplementares: `annotation`, `tags` (inclusive associações de gênero `genres`), `rating`/`ratings`, estatísticas derivadas, índices de busca, histórico de edições | CC BY-NC-SA 3.0 US ([COPYING-CCShareAlike](https://github.com/metabrainz/musicbrainz-server/blob/5a68314ae3145015c3494f713a548bb8140b8af2/admin/COPYING-CCShareAlike)) | Excluídos: o mapeamento descarta `tags`, `genres`, `rating` e `annotation` |
| Imagens do Cover Art Archive | Não verificada | Fora do piloto; capas simuladas permanecem |

CC0 não obriga atribuição; o projeto a registra por decisão (DEC-RAES-007). Se algum conjunto CC BY-NC-SA for aprovado no futuro, a atribuição passa a ser obrigatória, com uso não comercial e ShareAlike. Isso depende de nova decisão de Felipe.

## Uso da API

- Limite: no máximo 1 requisição por segundo, em média, por IP de origem. Ao exceder, o serviço responde HTTP 503. Há também um limite separado por User-Agent. Fonte: trecho de busca das páginas oficiais, pendente de confirmação humana (V13-03, seção 3).
- User-Agent: lido da variável de ambiente `RESONANCE_MB_USER_AGENT`, no formato `Resonance/<versão> ( <contato> )`. O contato real é fornecido por Felipe, nunca commitado e ausente de documentos, logs e testes. Testes usam valor fictício, como `Resonance/0.0-test ( contato-ficticio )`. Sem a variável, o adaptador não faz requisições e não usa User-Agent genérico.

## Apoio comercial (V13-03-F07)

Dados CC0 não têm restrição de uso comercial. Dados CC BY-NC-SA exigem licença comercial da MetaBrainz Foundation ("All of our data is available for commercial licensing"); o uso pessoal dos conjuntos é gratuito ("Personal use of our datasets will always be free", metabrainz.org/datasets). Qualquer uso comercial do Resonance com dados do MusicBrainz depende de decisão de Felipe.
