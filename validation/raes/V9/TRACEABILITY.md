# Rastreabilidade V9

| Tarefa | Critérios | Gates (último estado) | Commit | Revisor independente |
|---|---|---|---|---|
| V9-01 | regressions | build=pass, unit=pass, lint=pass, androidtest_build=pass |  | n/a |
| V9-02 | functional_tests | smoke=pass, instrumented=pass |  | n/a |
| V9-03 | architecture, persistence, i18n | audit:nexus=pass |  | n/a |
| V9-04 | visual_fidelity, motion_design, contrast | audit:lens=fail |  | n/a |
| V9-05 | architecture | audit:scout=pass |  | n/a |
| V9-06 | performance | audit:pulse=pass |  | n/a |
| V9-07 | accessibility | audit:sentinel=pass |  | n/a |
| V9-08 | documentation, traceability | scope_guard=pass, secrets_scan=pass, docs_links=pass, review:sentinel=fail | 00fb51a746 | n/a |
| V9-FIX-619c8e | regressions | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, review:sentinel=pass | 324fad6737 | sim |
