# Handoff · Resonance Expressive V3

A aplicação é um protótipo Android Compose. A reprodução continua simulada e o catálogo funciona offline. A pasta compartilhada não contém metadados Git. As referências em references/stitch e references/brink permanecem como fonte visual. A V2 e sua auditoria foram preservadas. [V2](validation/ui-review-v2/REPORT.md) · [V3](validation/ui-review-v3/REPORT.md)

## Onde retomar

- MainActivity.kt mantém a tela de origem montada sob o player. O ID da entrada de navegação é o dono da apresentação. Fila, Letras e detalhes seguem como rotas. Voltar de uma delas restaura o player expandido na entrada de origem.
- O progresso do player é normalizado de 0 a 1. Mini player e player registram os limites da capa e do título em coordenadas da raiz. A capa é desenhada uma vez durante o gesto. Container, metadados, controles, pílula e cores das barras respondem ao mesmo progresso. A velocidade da soltura escolhe a âncora. ACTION_CANCEL retorna à âncora de origem.
- NowPlaying.kt concentra PlayerControls e ExpressiveProgress. A onda congela a fase ao pausar e perde amplitude em transição. O desenho animado do slider compacto é suspenso quando a miniatura fica oculta.
- Browse.kt contém a transição geométrica das capas salvas por chave de coleção, dentro de SharedTransitionLayout. O hero do artista tem toolbar sobre a foto e proteção tonal progressiva ao rolar.
- A MainActivity permanece em retrato no manifesto. O targetSdk é 36. Retomar paisagem com layouts adaptativos e validar as mudanças de configuração antes de remover a restrição. [Roadmap](docs/ROADMAP.md)

## Verificação

    ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest
    adb devices -l
    adb install -r app/build/outputs/apk/debug/app-debug.apk
    adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    adb shell am instrument -w -r com.resonance.music.test/androidx.test.runner.AndroidJUnitRunner
    adb shell am start -W -n com.resonance.music/.MainActivity

O roteiro V3 usa o OPPO CPH2841, SDK 37. Testes de Compose exercitam inversão, cancelamento e recolhimento preservando a faixa. Para comparar desempenho, usar snapshots de gfxinfo framestats antes e depois de uma ação e manter o mesmo PID e as mesmas condições de captura. Os resultados coletados com gravação são observacionais. [Testes](docs/TESTING.md) · [ADB](docs/ADB.md)

## Próxima rodada

Retomar a matriz móvel pelos modos que estiverem marcados como pendentes no relatório V3. Conferir teclado virtual sem teclado físico, TalkBack, escala ampliada, duração de animação zero e navegação por três botões. Investigar os trechos acima do orçamento de 8,33 ms com FrameTimeline em rodadas sem screenrecord. Validar se o recorte tonal do status bar no perfil deve dar lugar a uma foto literalmente sob o inset.

## V4 · acabamento e continuidade

O APK V4 mantém a arquitetura e os dados simulados. MainActivity continua com um progresso compartilhado para miniatura e player. A superfície móvel aceita o toque de interrupção antes do limiar de arrasto e retoma a partir da posição visual. A grade, as abas e a reprodução simulada foram preservadas. O perfil Artista desenha a foto sob o inset superior, com máscara tonal e toolbar segura.

Em Design.kt, os quatro recursos locais e suas paletas são preparados em background. Em NowPlaying.kt, o slider usa um caminho reaproveitado e o texto do tempo recebe atualizações por segundo. Letras preserva realce cromático animado e evita reformatar a altura dos versos a cada frame.

O roteiro repetível no OPPO compara três execuções sem gravação de tela em cada APK debug. As medianas por cenário constam no relatório. A investigação de variações de frames deve continuar em um APK representativo de produção. O traço Perfetto e as amostras brutas estão no pacote. [V4](validation/ui-review-v4/REPORT.md) · [Pacote V4](validation/resonance-ui-review-v4.zip)

O teclado virtual foi exercitado na configuração atual. TalkBack, fonte ampliada, animações desativadas e três botões foram adiados a pedido de Felipe. A preparação de uma interface orientada a dados continua no roadmap aprovado. As lacunas de acessibilidade e desempenho devem acompanhar o próximo handoff. [Acessibilidade](validation/ui-review-v4/ACCESSIBILITY.md) · [Roadmap](docs/ROADMAP.md)

## V5 · fidelidade dos componentes de faixa

`MusicTracks.kt` define AlbumTrackItem, PlaylistTrackItem, ArtistPopularTrackItem e QueueTrackItem. O Álbum mostra os controles de download simulado e favorito diretamente. A Playlist mantém numeração original sob filtro e separa duração do título. O Artista abre as faixas populares em uma lista dedicada. Identidade de faixa e ocorrência são distintas para permitir repetições na fila e em playlists.

Os mocks da playlist incluem título extenso, múltiplos artistas, arte ausente, duração desconhecida e indisponibilidade. Os downloads são marcações persistidas no protótipo e a reprodução segue simulada. Edge-to-Edge, Outfit Variable, retrato e o progresso compartilhado da transformação do player foram mantidos. A integração de dados segue no roadmap já aprovado.

A rodada física, os comparativos recortados e a análise do jank estão no relatório V5. TalkBack, fonte ampliada, redução de movimento e navegação por três botões continuam adiados. [Relatório V5](validation/ui-review-v5/REPORT.md) · [Pacote V5](validation/resonance-ui-review-v5.zip) · [Componentes](docs/COMPONENTS.md)

## V6 · componentes flutuantes e fila

`FloatingTokens` governa navegação neutra, superfície do Mini player e acento da fila. A fila tem seletor em cápsula, cartão Tocando agora, slider expressivo, ações inferiores conectadas e confirmação para limpar as próximas ocorrências. Alterações no layout do player mantêm a transição interativa e a moldura externa.

O relatório V6 reúne as comparações Stitch × V5 × V6, recortes de componentes, evidência de gestos e medições em ordem V5, V6, V6, V5. O FrameTimeline e o gfxinfo devem ser interpretados separadamente. A ferramenta de acessibilidade do dispositivo e os modos globais adiados seguem fora desta rodada. [Relatório V6](validation/ui-review-v6/REPORT.md) · [Pacote V6](validation/resonance-ui-review-v6.zip)

## V7 · integração em andamento

Busca e Biblioteca usam SearchTrackItem, com a arte preservada na faixa atual. A fila mantém as variantes V6. A matriz registra a suíte e as capturas intermediárias e identifica as verificações pendentes. Para fechar a V7, a referência mais recente dos componentes flutuantes exige ícones acima dos textos e acento da faixa numa cápsula externa neutra. O APK, os testes, o ADB e o ZIP únicos dependem da confirmação dessa implementação no workspace. [Rastreabilidade](REQUIREMENTS_TRACEABILITY.md) · [Protocolo de desempenho](validation/ui-review-v7/metrics/PROTOCOLO.md)

## V7 · versão conjunta e evidências

A especificação final é vertical, com cápsula externa neutra e acento musical após o primeiro play. A navegação e o mini player recebem a mesma paleta animada. A Busca usa resultados tipados. Biblioteca, favoritas e downloads simulados usam as mesmas linhas musicais. Fila, histórico e recomendações mantêm as variantes compartilhadas.

A sonda opt-in percorre seis condições no OPPO com relógio real. O comportamento corrente preserva a onda e as transições. O relatório distingue a sensibilidade experimental de causas de produção e registra a ausência da imagem definitiva para conferência direta. [Relatório V7](validation/ui-review-v7/REPORT.md) · [Matriz](REQUIREMENTS_TRACEABILITY.md) · [ZIP único](validation/resonance-ui-review-v7.zip)

## V8 consolidada

A integração da V8, da Opção F, da política de visibilidade e do cabeçalho adaptativo está descrita no [handoff técnico](docs/HANDOFF.md). A pasta `validation/ui-review-v8` reúne as evidências do APK consolidado.
