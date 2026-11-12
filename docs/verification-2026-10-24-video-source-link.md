# Verificação — vídeo HLS e atalho da fonte — 2026-10-24

## Defeito de Patrimônio Secreto(Dublado)

A renovação pública oferece uma ligação principal em video-v6.mydramawave.com e variantes H.264 1080p/720p/540p em stream.narto-drama.com. As variantes são HLS opaco `/e/m/`. Go e Kotlin só selecionavam variantes contendo `.mp4`, ignorando alternativas permitidas e produzindo a recusa antes de iniciar o leitor. O manifesto de 720p respondeu HTTP 200, MIME HLS e CORS `*`.

Reprodução determinística, antes da alteração:

- `cd services/android && ./gradlew :app:testDebugUnitTest --tests '*SourceTest.reportedPatrimonioTitleSelectsPublicHlsForDetailAndRenewal'`: falhou em `episode.playable` com AssertionError.
- `cd services/backend && go test ./internal/source -run TestReportedPatrimonioTitleSelectsPublicHLS -count=1`: falhou com “public HLS alternatives must prevent incompatible-format rejection”.

Os mesmos testes passaram após aceitar HLS reconhecido pela política existente em `multi_resolutions`. A fixture é sanitizada e compartilhada Go/JVM, sem tickets reais. Seleção mantém o limite de 720p e H.264/AVC, ignora candidatos inseguros/cifrados e deriva o formato da variante escolhida. Não foram acrescentados hosts. Parser v5/backend e v8/Android invalidam decisões antigas usando os mecanismos existentes, preservando identidades/histórico/downloads. A revisão final reduziu leituras JSON repetidas e separou a identificação de formato na seleção Go.

## Atalho Android

O topo dos detalhes tem “Abrir no Narto Drama”, ao lado de Partilhar, com ícone externo, tooltip e alvo de 48 dp. SeriesSource abre `https://narto-drama.com/detail/watch/{slug}?lang=pt-PT` por ACTION_VIEW/CATEGORY_BROWSABLE, após validar o slug. Só transmite o endereço público da série. Falha ao abrir navegador apresenta aviso e conserva a tela. A página pública da série reportada respondeu HTTP 200 no domínio solicitado.

O teste JVM cobre endereço e slugs adversariais; DetailFeaturesTest verifica o clique real, Intent/URL, ausência de extras, acessibilidade com fonte ampliada e ausência de navegador. O APK final foi instalado com `-r`, preservando dados; o SHA-256 do APK instalado corresponde ao artefato entregue.

## Resultados

- `make check`: passou; logs `.runtime/patrimonio-check-final.log` e verificação estrutural final após o atalho.
- `make integration`: passou num PostgreSQL 18 dedicado em loopback, incluindo renovação HLS, cache e UID preservado. O container de teste foi parado, sem apagar volumes.
- `make android-check`: passou com o atalho, testes JVM, lint e ambos os APKs; `.runtime/patrimonio-source-shortcut-android-check.log`.
- Gate Android anterior: `make android-device`, 46 testes passaram. Após acrescentar o atalho, a mesma lista de classes do gate foi executada no aparelho com o APK final, 47 testes passaram; `.runtime/patrimonio-source-shortcut-device.log`.
- LiveFlowTest da série reportada: frames, progresso e retomada após recriação passaram; MetadataCacheTest passou, 3 testes no conjunto.
- HlsVariantsTest: renovação e frames nos episódios inicial/central/final passaram no telefone, sem usar cache de mídia.
- Auditoria real Go: amostras de início/meio/fim de patrimonio-secreto-dublado, patrimonio-secreto e meu-dom-da-riqueza-dublado passaram.
- HLS web determinístico: manifesto opaco, progresso, dimensões e frames passaram em desktop/mobile.
- Web HTTPS local atualizada: reprodução real da série reportada passou em desktop e mobile; `.runtime/patrimonio-web-live.log`.
- Backend/frontend foram reconstruídos e reiniciados preservando os volumes. Ambos ficaram saudáveis.

## Pendências do E2E geral

`make e2e` executou 102 casos: 65 passaram, 31 foram ignorados pelos opt-ins/perfil e 6 falharam. A execução identificou um interruptor cujo desenho interceptava a caixa clicável; a área real de toque foi corrigida sem alterar os testes. A repetição dos oito casos das áreas afetadas deixou 5 aprovados e 3 falhas: timeout de janela flutuante em desktop/mobile e altura do vídeo em fullscreen mobile (556 px, esperado >587,3 px). O HLS nativo que falhou sob carga passou na repetição. Os três erros restantes não são recusas de formato e permanecem documentados; não foram enfraquecidos assertions nem alterados limites para obter um gate verde.

Logs: `.runtime/patrimonio-e2e.log` e `.runtime/patrimonio-e2e-scoped.log`. A validação desta correção não constitui garantia de disponibilidade futura de todos os provedores nem de suporte a formatos que a fonte ainda não publicou.

Artefato: `artifacts/narto-studio-video-source-link-2026-10-24.apk`, com SHA-256 adjacente. Endereços de mídia reais capturados temporariamente foram removidos; os relatórios conservam somente hosts/contratos sanitizados.
