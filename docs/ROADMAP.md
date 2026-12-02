# Roadmap e gates

## Roteiro inicial do protótipo

1. Inventário: git status, SDK/JDK/Gradle, ADB, leitura dos arquivos; decidir versões e registrar. 2. Fundação: app compilável, design tokens, temas contextuais, MotionSystem, componentes/previews. 3. Fatia vertical: Início → Álbum → mini player → player completo, estado compartilhado e animações; build/test/install/launch. 4. Demais telas: Buscar, Biblioteca, Playlist, Artista, Fila, Letras; mock consistente, ações funcionais. 5. Refinar motion global, acessibilidade, insets, desempenho e consistência álbum/playlist. 6. APK debug, testes e validação ADB real; registrar resultados. 7. Depois da aprovação do usuário: investigação da integração musical e Android Auto.
Gate final: 10 experiências navegáveis, dados simulados explicitamente, 3 destinos, componentes compartilhados, paletas diversas, sem crashes observados, testes executados, APK instalado/aberto se ADB autorizado. Não declarar etapa concluída sem evidência.

## Layouts adaptativos

Consolidar primeiro a experiência em retrato. Em seguida, implementar e validar paisagem e janelas expandidas no AppScaffold, no player e na navegação. Remover a restrição da MainActivity no manifesto após verificar insets, transições e preservação dos estados de reprodução e navegação em mudanças de configuração.

## Roadmap aprovado

A fase ativa é o refinamento V3 de UI/UX e Motion Design. A sequência registra prioridades aprovadas para a evolução do projeto. O estado implementado e as pendências da V3 estão no relatório e no handoff. [Relatório V3](../validation/ui-review-v3/REPORT.md) · [Handoff](HANDOFF.md)

1. Consolidação do design visual.
2. Motion Design global.
3. Interface orientada por dados reais e variáveis.
4. Auditoria técnica aprofundada do Prism e BitChord.
5. Definição dos contratos de domínio.
6. Integração com o catálogo do YouTube Music, após validar a viabilidade.
7. Autenticação e sincronização da biblioteca.
8. Motor de reprodução.
9. Letras sincronizadas palavra por palavra.
10. Gapless, Crossfade, Automix e Canvas.
11. Android Auto, Chromecast e widgets.
12. Recursos avançados de áudio.

A terceira etapa prepara a interface para estados e formatos de dados variáveis, usando fontes simuladas até que os contratos e a integração de catálogo sejam validados. Os mocks permanecem disponíveis para desenvolvimento e testes. [Arquitetura](ARCHITECTURE.md)

## V9 · fronteiras e preparação

Consulte [Contratos](PROVIDER_CONTRACTS.md), [Internacionalização](INTERNATIONALIZATION.md), [Cache](CACHE_STRATEGY.md), [Licenciamento](LICENSE_REVIEW.md), [Prism](PRISM_AUDIT.md), [BitChord](BITCHORD_AUDIT.md) e [Proposta V10](V10_PROPOSAL.md). A aprovação externa da V8 e o primeiro provedor permanecem pendentes.

## RAES · roadmap adaptativo (RM)

Direção inicial definida por Felipe em 2026-12-02; o Atlas pode reorganizar, dividir e antecipar versões com justificativa registrada em `docs/plans/<versão>-PLAN.md`.

- RM-V9. Architecture & Integration Readiness: auditar, consolidar, validar i18n, Data-Ready, catálogo e reprodução simulados e contratos.
- RM-V10. Real Catalog Integration, condicionada a viabilidade técnica e decisão de licenciamento.
- RM-V11. Playback Engine: reprodução real, sessão, fila, segundo plano e recuperação, com fontes autorizadas.
- RM-V12. Advanced Music Experience: letras, qualidade, gapless, crossfade.
- RM-V13. Android Ecosystem: Android Auto, Bluetooth, notificações, MediaSession.
- RM-V14. Personalization: biblioteca, histórico, favoritos, preferências.
- RM-V15. Production Readiness: estabilidade, segurança, acessibilidade, desempenho, distribuição.
- RM-V16+. Planejado pelo Atlas a partir de necessidades, problemas, oportunidades técnicas, qualidade percebida, feedback, riscos e evidências.
