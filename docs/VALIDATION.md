# Validação do protótipo

O APK debug V2 foi compilado com Java 17, Gradle 9.4.1 e Android SDK 37 e instalado no OPPO Find X9 Ultra (CPH2841). O SHA-256 do APK instalado corresponde ao binário local. A coleta cobre as dez experiências e contém capturas por fase, comparativos do Stitch, renderizações dos HTMLs de Mini player e Letras, gravações e métricas do aparelho. [Relatório V2](../validation/ui-review-v2/REPORT.md) · [Pacote V2](../validation/resonance-ui-review-v2.zip)

- Build debug e cinco testes unitários concluídos. [APK](../app/build/outputs/apk/debug/app-debug.apk) · [JUnit](../validation/ui-review-v2/testes-unitarios.xml)
- Três testes instrumentados passaram no OPPO com AndroidJUnitRunner. [Saída ADB](../validation/ui-review-v2/instrumentacao.txt)
- Lint com zero erros e 21 avisos. [HTML](../validation/ui-review-v2/lint.html)
- A pasta não contém um repositório Git. O roteiro de instalação permanece em [ADB.md](ADB.md).

A auditoria anterior permanece disponível para comparação. [V1](../validation/ui-review/REPORT.md)

## V3

A V3 preserva o relatório e o pacote V2. As novas evidências incluem painéis Stitch × V2 × V3, capturas em etapas da transformação e amostras de frames por cenário. [Relatório V3](../validation/ui-review-v3/REPORT.md) · [Pacote V3](../validation/resonance-ui-review-v3.zip) · [Handoff](../HANDOFF.md)

## V4

A V4 foi reinstalada no OPPO e exercitada com testes de regressão de movimento. A validação inclui três repetições de framestats por versão e por cenário, um traço Perfetto e comparações Stitch × V3 × V4. Modos que exigem alteração dos ajustes do aparelho foram adiados. [Relatório V4](../validation/ui-review-v4/REPORT.md) · [Acessibilidade V4](../validation/ui-review-v4/ACCESSIBILITY.md) · [Pacote V4](../validation/resonance-ui-review-v4.zip)

## V5

A auditoria V5 registra as quatro variantes de faixas, comparativos recortados das listas, estados locais, teste de reordenação com faixas duplicadas e investigação comparável de troca de faixa e transição cromática. [Relatório V5](../validation/ui-review-v5/REPORT.md)

## V6

As evidências incluem as dez telas, recortes de fila e componentes flutuantes, estados de navegação e reprodução, slider em três posições, ocorrências duplicadas e capturas intermediárias do gesto. A medição usa gfxinfo e traços FrameTimeline alternando V5 e V6. [Relatório V6](../validation/ui-review-v6/REPORT.md)
