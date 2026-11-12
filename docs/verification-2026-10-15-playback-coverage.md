# Reprodução e entrega — 2026-10-15

## Diagnóstico reproduzido

A API da instalação real devolvia HTTP 502 e «Vídeo indisponível nesta fonte» no episódio 1 de `(Dublado)Eu Não Serei Padrasto!`. Os 81 episódios anunciavam mídia em `melolo2.narto-drama.com`, rejeitado pela política anterior. A amostra pública respondeu 206, MP4 e CORS `*`.

Permitir o host revelou um segundo problema: o vídeo é HEVC 720×1280/AAC. No Chromium usado nos testes, áudio/relógio avançavam sem imagem. A nova ligação fornece descodificação local em worker quando a reprodução nativa não produz frames. Um teste da build HTTPS revelou ainda uma corrida entre inicialização WASM e entrega de segmentos; a ligação agora aguarda `waitReady`, com testes de carregamento lento, cancelamento e timeout.

Uma amostra distribuída de 64 séries anteriormente indisponíveis revelou outros provedores públicos rejeitados pela política antiga, MP4 sem CORS e HLS Narto opaco `/e/m/` anunciado sem a flag HLS. Os testes reproduziram cada contrato. Episódios ainda sem URL no HTML podem tentar a renovação pública, inclusive na seleção/continuação nativa.

## Correções entregues

- Backend e Android aceitam mídia HTTPS de `narto-drama.com` e qualquer subdomínio, com fronteira DNS; nomes semelhantes continuam recusados. Defaults de deployment usam a política central. Provedores externos observados permanecem explicitamente nomeados.
- MP4 nativo sem legendas deixa de exigir CORS. HLS/legendas e a conversão HEVC continuam a usar pedidos anónimos com CORS.
- Manifestos `/e/m/` são reconhecidos tanto ao interpretar a fonte como ao reutilizar cache durante falha de renovação. Versões da política invalidam decisões antigas, preservando identidades/histórico.
- A build publica o descodificador e suas licenças no próprio servidor. Não executa scripts da fonte nem incorpora a sua página. Limites e incompatibilidades estão no ADR-0016.
- Android distingue metadados ainda não resolvidos de decisões negativas já renovadas; a consulta final à fonte continua obrigatória antes de entregar um novo vídeo.

## Verificação

| Gate | Resultado |
| --- | --- |
| `make check` | Passou: limites estruturais, Go/vet/race, formatação, TypeScript, ESLint, 20 testes Vitest e build |
| `make integration` | Passou com PostgreSQL dedicado, incluindo invalidação da recusa anterior e reutilização HLS durante falha de renovação |
| `make live-check` | Passou: 24 títulos, primeiro título com 56 episódios |
| `make android-check` | Passou: testes JVM, lint, APK e instrumentação |
| `make e2e` | Passou: 54 testes, 26 testes reais opt-in omitidos nesta execução determinística |
| HTTPS publicado | Passou: 16 testes em 2,8 min; HEVC sintético com WASM atrasado, série real nos episódios 1, 2, 41 e 81 e seis provedores adicionais, em desktop/mobile |
| Wi-Fi ADB | Instalação com `adb install -r` bem-sucedida; gate completo passou com 39 testes; verificação real descrita abaixo |
| `make source-audit` | Não passou: 44 falhas HTTP/timeout da fonte numa amostra de 64 títulos; zero recusas de mídia na renovação pública respondida pela política nova |

Os testes reais exigem dimensões de vídeo e avanço; o caso HEVC exige frames descodificados. Não basta avançar `currentTime`. A instrumentação real exige buffers Media3 renderizados, progresso, recriação da Activity e histórico. Traces/screenshots/vídeos estão desativados nos testes com endereços assinados reais.

Na instalação Android final, `LiveFlowTest#reportedStepfatherHevcTitleRendersAndResumes` passou pelo Wi-Fi ADB (1 teste, 4,419 s, retomando histórico existente). O gate completo passou com 39 testes em 55,339 s. Os APKs correspondentes e seus checksums estão em `artifacts/`; SHA-256 do APK instalado foi comparado e coincide com o artefacto entregue. As fixtures de episódio definitivamente indisponível agora declaram `resolvedAt=1`; suas exigências de desativação e salto na continuação permanecem, juntamente com os novos casos de metadados pendentes.

## Alcance e limites

A auditoria não percorreu todos os episódios do catálogo: inventariou o HTML dos 64 títulos selecionados e consultou início/meio/fim pela renovação pública. HTTP não bem-sucedido, timeout, DNS indisponível, recursos cifrados e ausência de suporte do navegador continuam a ser limitações reais. A sonda MontageHub falhou em DNS. Não há promessa de disponibilidade permanente de todos os provedores.

A conexão ADB foi confirmada por Wi-Fi em `192.168.12.148:5555`, no mesmo TCL T774H antes ligado por USB. O cabo foi desconectado durante o trabalho e as instalações seguintes usaram explicitamente o serial Wi-Fi. Nenhum volume PostgreSQL foi removido; a instalação substitui APKs sem desinstalar nem limpar os dados do utilizador.

Evidência operacional local: `.runtime/playback-reliability-check-final.log`, `playback-reliability-integration-final.log`, `playback-reliability-android-final.log`, `playback-reliability-e2e-final.log`, `playback-reliability-production-verified.log`, `playback-reliability-device-verified.log`, `playback-reliability-source-audit.log`. Logs de execução não são fixtures versionadas e não devem conter URLs assinadas.
