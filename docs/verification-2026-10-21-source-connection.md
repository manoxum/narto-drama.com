# Pesquisa e atualização da fonte — 21/10/2026

A API local e o PostgreSQL estavam disponíveis. A pesquisa HTTPS `rejeitando as cinco destinadas` devolvia HTTP 503, embora o adaptador real encontrasse o título na fonte. O catálogo tinha mais de 28 mil títulos. `EXPLAIN ANALYZE` mostrou uma varredura com comparações por token: só a contagem demorava cerca de 7,2 segundos, sendo a classificação repetida ao obter a página. A seleção por consultas laterais indexáveis reduziu essa contagem para cerca de 2,1 segundos, preservando os resultados. A pesquisa mais longa `sono de 300 anos meus pets mandam em tudo` também excedia 15 segundos; a classificação passou a ser materializada uma vez por candidato, com contagem por janela na mesma consulta da página. A paginação além do fim mantém o total.

A sincronização repetia falhas desde 15/10. A fonte redirecionava `/detail/watch/de-rejeitado-a-principe/1` para a página do título, declarava zero episódios e não publicava `episodeItemsRaw`. Tratar isso como quebra de contrato mantinha os mesmos títulos sem atualização nos primeiros lugares de cada lote. Os adaptadores Go/JVM agora aceitam apenas o estado vazio explicitamente identificado por título, painel `Episódios (0)` e nota de ausência. HTML incompleto continua a falhar. Atualizar metadados não remove episódios nem altera suas identidades.

Regressões:

- `TestPostgreSQLSearchRespondsWithLargeCatalog`: 28 mil títulos sintéticos; antes, `context deadline exceeded`; depois, resposta dentro do orçamento de cinco segundos.
- `TestExplicitEmptyDetailIsMetadataNotContractFailure`: antes, `episodeItemsRaw missing`; depois, metadados válidos e recusa das variantes incompletas.
- `TestPostgreSQLExplicitEmptyDetailRefreshPreservesEpisodes`: atualização concluída, timestamp guardado e episódios/UIDs preservados.
- Testes de classificação verificam total na primeira página, última página e página além do fim.
- `SourceTest.explicitEmptyDetailIsMetadataNotContractFailure` usa a mesma fixture no Android.

A instalação substitui somente o backend, sem reiniciar PostgreSQL/Silo ou modificar volumes. A primeira sincronização corrigida terminou com `state=success`, `titles=239`, `Catálogo atualizado`, e atualizou os metadados de 100 títulos entre 09:28:11 e 09:30:06 UTC. As pesquisas com a grafia correta e com `cindo` passaram a HTTP 200; a segunda confirmou descoberta remota (`source_search=updated`).

A sincronização após a instalação final também terminou com sucesso: 237 títulos processados entre 09:32:28 e 09:34:23 UTC, confirmando avanço do cursor/lote seguinte.

Após a instalação da consulta de passagem única, a pesquisa longa por `sono de 300 anos meus pets mandam em tudo` respondeu HTTP 200 em 11,50 segundos, com o título correto em primeiro lugar e 5.251 correspondências. `rejeitando as cinco destinadas` respondeu em 2,63 segundos com 1.097 correspondências. Os totais refletem a descoberta de novos títulos entre testes; não são valores fixos do contrato.

`make integration` passou no PostgreSQL 18 efémero dedicado, incluindo detector de corridas, classificação/paginação e regressão de escala. O contentor efémero foi removido após os testes.

`make check` passou: estrutura, formatação, análise Go/TypeScript/ESLint, testes Go com detector de corridas, 27 testes Vitest e build de produção. O teste real de catálogo/detalhe e o de pesquisa (`LIVE_SOURCE=1 go test -count=1 -run 'TestLiveTargetSearch|TestLiveSource$' -v ./internal/source`) passaram.

`make e2e` executou 56 cenários com sucesso, 29 opt-in/plataforma ignorados e uma falha de prazo de cinco segundos no pré-carregamento Wi-Fi mobile. Sem alterar código ou prazo, `npx playwright test e2e/playback/preload.spec.ts --project=mobile --workers=1` passou na repetição isolada. A execução completa inicial não ficou verde; essa instabilidade fica registada.

Não havia dispositivo Android conectado via ADB; instalação e instrumentação no aparelho não foram executadas.

`make android-check` passou com 52 testes JVM, lint, APK de debug e APK de instrumentação. Duas invocações Gradle inicialmente sobrepostas disputaram o cache incremental; foram encerradas e a validação foi repetida numa única execução após limpar somente os outputs de build Android. Nenhum dado da aplicação foi apagado.

Após confirmação de que o problema também aparecia no Android, `LIVE_SOURCE=1 ./gradlew :app:testDebugUnitTest --tests studio.narto.android.source.SourceConnectionTest` passou através do próprio `SourceHttp`/OkHttp, `CatalogParser` e `Ranking`: catálogo público não vazio, paginação restrita à fonte, pesquisa longa pelo título `Sono de 300 Anos: Meus Pets Mandam em Tudo` e ordenação correta no Android. O teste é opt-in; para repetir a rede sem reutilizar resultados Gradle, acrescentar `--rerun-tasks`. Esse teste JVM usa a rede do computador e não comprova DNS/TLS/conectividade no telefone. Não havia dispositivo ADB para reproduzir o estado da instalação do utilizador.

O gate `make android-check` passou novamente após acrescentar o contrato live. O APK corrigido está em `artifacts/narto-studio-source-fix-2026-10-21.apk`, com SHA-256 adjacente. `apksigner verify` confirmou assinatura válida e o mesmo certificado do APK anteriormente entregue; permite atualização sobre a instalação existente, sem desinstalar nem limpar dados.
