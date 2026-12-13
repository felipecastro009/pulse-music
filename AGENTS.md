# AGENTS.md

Pulse Music é um player nativo (Kotlin, Jetpack Compose, Media3) para YouTube Music e podcasts. Felipe usa o app todos os dias no próprio celular e publica pré-releases no GitHub (repositório público). O público é quem quer um player com acabamento premium, no Android 8.0 ou superior.

## Regra central

- Toda informação do projeto fica centralizada em `docs/PROJECT.md`.
- Todo agente (Claude, Codex, Antigravity/Gemini) lê esse arquivo antes de trabalhar.
- O agente atualiza `docs/PROJECT.md` no mesmo commit de cada mudança: estado atual, decisões, o que Felipe aprovou ou rejeitou.
- Nenhum outro documento de projeto é criado. `README.md` e `CHANGELOG.md` são para o público.
- `CLAUDE.md` e `GEMINI.md` apenas apontam para este arquivo.

## Regras de trabalho

- Idioma da interface e das respostas: pt-BR.
- Felipe valida no próprio celular antes de cada beta. O agente instala e confere no aparelho via ADB antes de entregar e nunca afirma resultado que não verificou.
- Uma mudança por commit, para que reverter seja um `git revert`.
- Só duas branches vivas: a release atual e `fix/googlevideo-403`. O resto vira tag `archive/*`.
- Commits locais são permitidos. Push e publicação de release só com permissão explícita de Felipe ("Só publique novas versões quando eu permitir").
- A direção visual é aprovada antes da implementação, com mockup ou referência gravada, e não depois.
- Mudanças de motion partem de uma gravação de referência, comparada quadro a quadro com o app.
- Nenhum segredo, token ou credencial no repositório, em logs ou em memória.
- Sem contorno de DRM. O login Google é feito pelo próprio Felipe no aparelho.
- O repositório é público: nenhum dado pessoal, e-mail, caminho local ou número de série de aparelho em arquivos versionados.

## Comandos

- Build e testes: `RESONANCE_REAL_PLAYBACK=1 RESONANCE_YTM_PILOT=1 ./gradlew :app:assembleDebug testDebugUnitTest`
- Lint: `./gradlew :app:lintDebug`
- Linha de base do lint: 9 erros pré-existentes (6 MissingTranslation `podcast_*`, 2 LogTagMismatch, 1 MissingIntentFilterForMediaSearch). Qualquer erro novo é regressão.
