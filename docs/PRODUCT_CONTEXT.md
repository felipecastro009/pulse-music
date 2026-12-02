# Contexto do produto

Estado em 2026-12-02 (fonte: [HANDOFF](../HANDOFF.md), [DECISIONS](DECISIONS.md), [V8_AUDIT_IN_V9](V8_AUDIT_IN_V9.md)).

- PC-001. Protótipo offline com catálogo fictício (20 faixas, 4 coleções) e reprodução simulada claramente identificada. Favoritos e buscas recentes persistem localmente.
- PC-002. Dispositivo de referência: OPPO Find X9 Ultra (CPH2841, serial autorizado em `raes/config.toml`). SDK de compilação 37, alvo 36, mínimo 26. AGP 9.2.0, Gradle 9.4.1.
- PC-003. A V9 prepara fronteiras: contratos, i18n, cache, licenças, Prism, BitChord e proposta V10 (MusicBrainz como piloto de metadados). Aprovação externa da V8 e o primeiro provedor seguem pendentes.
- PC-004. Os originais de imagem aprovados da V8 não estão no workspace; as decisões geométricas textuais continuam vigentes. Nenhum parecer visual pode alegar comparação direta com eles.
- PC-005. A árvore original não tinha Git. O RAES inicializou o repositório (commit de baseline) e trabalha em `raes/integration`; `main` nunca é escrita pelo RAES.
- PC-006. O texto "Escopo ativo da V3" em AGENTS.md é histórico; ver DEC-RAES-002.
