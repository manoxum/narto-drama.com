# Verificação — 13/10/2026

- `make check`: passou. Limites de arquivo/domínio, gofmt, vet, Go tests, race, Prettier, TypeScript, ESLint, Vitest e build.
- `make integration` com PostgreSQL 18 real: passou. Migrações repetíveis, identidades imutáveis, upsert, perfis isolados, progresso fora de ordem, vídeo em cache, cursor durável e 12 atualizações concorrentes com pool de duas conexões.
- Playwright: 10 cenários offline passaram em desktop/móvel. Os dois cenários de fonte real ficam opt-in na execução offline.
- Playwright com `LIVE_APP=1`: cenário real passou tanto em desktop como em móvel. HLS reproduzido e histórico recuperado após reload, com API/PostgreSQL reais e proxy Vite.
- `make live-check`: passou contra o catálogo e página de episódios da fonte pública.
- `npm audit`: zero vulnerabilidades reportadas.
- `govulncheck`: zero vulnerabilidades reportadas, usando Go 1.26.9 e dependências atualizadas.
- Revisão visual: capturas desktop 1440px e móvel 390px; sem overflow horizontal no móvel; diálogos com teclado e foco testados.
- `docker compose config --quiet`: passou. Imagens e stack Compose não foram executados porque o Docker daemon não está disponível neste ambiente.
- O build Vite informa que o chunk HLS excede 500 kB; ele é importado dinamicamente somente ao abrir um stream HLS, separado do catálogo e do player.

Ambiente local: frontend 127.0.0.1:5173, API 127.0.0.1:8080 e PostgreSQL isolado 127.0.0.1:55432, com estado ignorado em `.runtime/`. No momento do levantamento, 480 séries e 11.356 registros de episódios haviam sido importados. O catálogo continua em lotes, e disponibilidade de mídia varia por provedor; contagem de episódios não equivale a vídeos reproduzíveis.

## Correção de pesquisa e validação do título pedido

A reprodução inicial da API mostrou zero resultados para “rejeitando as cindo destinadas”, para o título correto e para “rejeitando”; a série estava ausente no catálogo e a consulta usava ILIKE da expressão completa. O teste PostgreSQL de ranking falhou com a consulta do utilizador antes da correção. Após a migração e descoberta da fonte, o comando de reprodução encontrou a série no topo.

Validação da alteração: `make check integration` passou; 12 E2E offline passaram (quatro casos externos ficam opt-in). O cenário real de “Rejeitando as Cinco Destinadas” passou em desktop e móvel: pesquisa com “cindo”, pontuação/ordem, 50 episódios, reprodução automática com avanço do tempo nos episódios 1, 2 e 50, histórico após fechar e zero pop-ups. Uma captura mostrou a série em primeiro com relevância 82/100. A auditoria Go manteve zero vulnerabilidades reportadas. O backend foi reconstruído/reiniciado e a sincronização automática permanece ativa.


## Depuração em tempo real do título reportado

- Reprodução inicial de o-marido-rejeitado-e-o-rei-oculto: API stream HTTP 502, currentTime 0, readyState 0 e 58 episódios classificados como indisponíveis.
- Fonte original: is_playable=true, CDN dramabox-stream.narto-drama.com, HTTP 206/Range, video/mp4, CORS *, MP4 ftyp. Causa: allowlist omitia o CDN da própria fonte.
- O teste do cache também falhou antes da correção: um timestamp recente preservava uma rejeição calculada pela política antiga. Fingerprint/migração v3 corrigiu sem recriar episódios, identidades ou progresso.
- Reprodução real corrigida: episódio 1 avançou além de 20 segundos com quadros decodificados, troca para episódio 2 e histórico passaram em desktop e móvel. Os testes reais não gravam traces com URLs assinadas.
- A Guerreira Esquecida apresentou a mesma exclusão de CDN e uma segunda falha no caminho HLS nativo anunciado como maybe pelo Chromium. Forçar MSE, alterando somente essa seleção, permitiu avanço além de 20 segundos. O player passou a preferir hls.js quando MSE está disponível. A reprodução real então passou sem a intervenção de diagnóstico.
- Regressões HLS: teste de suporte nativo anunciado mas falho passou em desktop/móvel após a correção; fallback nativo sem MSE também passou. Fixtures MPEG-TS sintéticas usam extensão .mpegts, não se confundindo com TypeScript.
- Gates finais: make check/integration passou; 16 E2E offline passaram (6 cenários externos são opt-in), mais 2 testes externos do título reportado passaram; govulncheck sem vulnerabilidades reportadas. Sincronização automática restaurada após a depuração.
