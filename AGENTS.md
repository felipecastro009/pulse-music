# Resonance Expressive · instruções aos agentes
O agente é responsável por implementar, testar e instalar o protótipo Android nativo. Leia README.md e todos os documentos em docs/ antes de editar. Inspecione os HTMLs e PNGs em references/stitch e a referência Brink. Não use WebView nem converta HTML diretamente. Preserve a composição aprovada, não reinvente a identidade. Prioridade: este AGENTS e docs consolidados > PNG da tela correspondente > HTML > DESIGN.md históricos. Registre conflitos e decisões em docs/DECISIONS.md. Não altere referências.
Trabalhe em fases incrementais, executando build e testes a cada fase. Não pare na geração de código: execute o fluxo ADB em docs/ADB.md após a primeira fatia funcional e após a entrega. Se não houver dispositivo autorizado, informe o bloqueio e o comando exato; não alegue instalação. Não apague dados, não faça reset, root ou alterações de segurança. Não sobrescreva trabalho existente; confira git status. Não faça commits ou push sem solicitação.
Protótipo offline com catálogo fictício e reprodução local de áudio original/licenciado ou simulada claramente identificada. Não implemente login, scraping ou contorno de DRM. Nenhum segredo ou credencial. Idioma pt-BR. Motion Design global obrigatório desde o primeiro componente. Entregue APK debug e resumo verificável de testes, instalação e limitações. Não invente resultados.

## Escopo ativo da V3

Felipe mantém a fase atual no refinamento de UI/UX e Motion Design. O agente preserva o design aprovado, os dados simulados e a arquitetura existente. A integração com YouTube Music, a autenticação, as dependências de reprodução e a refatoração estrutural ficam para fases futuras. Em tarefas exclusivamente documentais, o agente limita a entrega à documentação.

Brink orienta a direção artística, Stitch orienta composição e fidelidade visual e Material 3 Expressive fundamenta o DesignSystem. Prism e BitChord são referências técnicas para estudos futuros. Qualquer incorporação direta de código exige avaliação prévia da licença e aprovação explícita de Felipe. [Referências técnicas](docs/TECHNICAL_REFERENCES.md) · [Continuidade entre agentes](docs/HANDOFF.md)


## RAES

A equipe autônoma RAES (pasta `raes/`) conduz a engenharia. Agentes do RAES trabalham em worktrees `raes/*`, nunca em `main`, e leem [docs/MEMORY_INDEX.md](docs/MEMORY_INDEX.md) primeiro. Commits locais em `raes/*` estão autorizados (DEC-RAES-001). Detalhes em [docs/RAES.md](docs/RAES.md).
