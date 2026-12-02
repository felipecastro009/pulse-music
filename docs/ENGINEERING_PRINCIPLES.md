# Princípios de engenharia

- EP-001. Mudanças cirúrgicas, mínimas, no estilo existente; cada linha rastreável ao pedido.
- EP-002. UI independente dos provedores; mocks permanecem como infraestrutura de desenvolvimento e teste (ver [ARCHITECTURE](ARCHITECTURE.md)).
- EP-003. Princípios de design aplicados globalmente nos tokens e componentes reutilizáveis, não em ajustes isolados.
- EP-004. Nenhum resultado alegado sem medição; `not_measured` e `pending` nunca contam como aprovação.
- EP-005. Quem implementa não é o único responsável por aprovar; revisão em sessão independente.
- EP-006. Nunca editar `main`; branch de trabalho obrigatório. Sem force push, reset destrutivo, exclusão de branches ou publicação externa automática.
- EP-007. Sem credenciais em arquivos, logs ou memória. Instalação no dispositivo somente pelo gerenciador ADB exclusivo, sem uninstall, settings, clear ou reboot.
- EP-008. Comparações de tempo no aparelho usam também `adb shell cat /proc/uptime`.
- EP-009. Não copiar código de terceiros sem decisão explícita de licenciamento (Prism e BitChord são GPLv3 nas revisões auditadas).
