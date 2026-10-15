# Inspeção da fonte Narto Drama

Inspecionado em 13/10/2026 por HTTP, análise de HTML, testes de contrato e reprodução real no Chromium.

## Rotas e dados confirmados

| Recurso | Rota pública | Evidência usada |
|---|---|---|
| Domínio principal | https://narto-drama.com/ | HTTP 200 com tela `Checking your browser`, cookie JavaScript e script de verificação |
| Catálogo acessível | https://edge.narto-drama.com/?lang=pt-PT | HTML renderizado no servidor, 24 `article.card` por página |
| Página seguinte | `/?lang=pt-PT&page=N` | `link[rel=next]`; não assumir o último número da paginação visual |
| Episódios | `/detail/watch/{slug}/1?lang=pt-PT` | JSON atribuído a `const episodeItemsRaw` |
| Página sem episódio | `/detail/watch/{slug}?lang=pt-PT` | Em títulos testados respondeu página de erro; o adaptador usa `/1` |
| robots | https://edge.narto-drama.com/robots.txt | Permite `/`; proíbe `/search` e URLs com `q=` |
| Poster | https://img.nartodrama-api.online/ | Imagens apontadas pelo próprio catálogo |

A página de catálogo também publica JSON-LD `CollectionPage/ItemList`. Os cards possuem `data-movie-id`, `data-watch-url`, `h3.title`, `img.poster`, `.episode-badge` e `.movie-tag`. O adaptador usa o slug da URL como identidade estável e extrai somente esses metadados.

A página `/1` inclui todos os episódios do título, não apenas o episódio em reprodução. Cada objeto observado contém `route_episode_number`, `title`, `watch_url`, `is_playable`, `play_url`, `direct_play_is_hls`, `direct_audio_url` e `subtitle_url`, além de atributos internos da fonte. Um decoder JSON lê a atribuição sem executar JavaScript. A sinopse vem de `.desktop-intro`/`.info-intro`, com JSON-LD como fallback.

## Vídeo e disponibilidade

Confirmados streams HLS em subdomínios de `wolftv.online`, URLs de vídeo de `netshort.com`, e HLS de `crazymaplestudios.com` (HTTP 200, CORS `*`). O manifesto HLS testado respondeu HTTP 200, `application/x-mpegurl` e CORS `*`. Um episódio de “A Inocente Amante da Máfia” foi reproduzido no Chromium: duração 99 segundos, dados carregados (`readyState=4`) e tempo de reprodução avançando. O histórico foi persistido pelo backend.

URLs podem ser assinadas (`auth_key`) e expirar. Não colocar assinaturas, tokens ou HTML integral do player em logs/documentação/fixtures. Quando a fonte oferece `direct_play_url` num CDN aprovado, o adaptador prefere esse endereço a wrappers/proxies do player. O cache de vídeo tem TTL de 20 minutos; a opção de tentar novamente pode renovar uma série após no mínimo 1 minuto. Legendas VTT expostas são suportadas quando pertencem aos hosts aprovados e oferecem CORS. Nem todo provedor implementa o mesmo contrato: URLs ausentes, CDN não aprovado, áudio separado e `.encrypt.*` são considerados indisponíveis.

## Publicidade e experiência limpa

Foram observados scripts de popunder/redirecionamento, anúncios VAST opcionais, `hilltopDirectLinkConsentRequired`, `adsGateEnabled`, endpoints `player/ads/gate-*` e detecção de wrappers. O serviço não chama esses endpoints, não executa scripts do HTML e não injeta flags no site. Usa os endereços públicos de mídia já presentes nos dados da página.

A web app renderiza sua própria interface e um player nativo/HLS. Uma inspeção de rede da reprodução real encontrou somente `127.0.0.1`, `img.nartodrama-api.online` e `bsyvideo.wolftv.online`; não carregou domínios de publicidade. Isso remove anúncios da página, pop-ups e trackers desse fluxo. Anúncios incorporados ao próprio vídeo/manifesto, dependência de CORS, restrições de acesso e mudanças de provedor não são eliminados.

## Estratégia de sincronização

1. Descoberta em lotes limitados: 10 páginas por execução, um pedido por segundo por instância.
2. Cursor persistido após cada página. A próxima execução continua onde a anterior parou; volta ao início ao atingir a última página.
3. Upsert por slug preserva IDs; não apagar títulos apenas por falha ou ausência numa página.
4. Atualizar até 100 títulos por execução, com TTL de metadados de 6 horas.
5. Abrir um título ainda sem episódios permite uma atualização pontual, sem varrer o catálogo.
6. Navegação normal, pesquisa e listas consultam exclusivamente PostgreSQL.
7. Locks PostgreSQL impedem sincronização global simultânea e agrupam renovação de uma mesma série entre processos.

O catálogo é ampliado progressivamente. Não se afirma que todos os títulos do site já foram importados. Ao consultar a fonte principal bloqueada, o serviço apresenta erro de acesso e preserva dados, sem resolver CAPTCHA, autenticação ou DRM.

## Cobertura e manutenção

Fixtures preservam o formato observado e substituem URLs assinadas por valores de teste. `make live-check` verifica catálogo e `/1` contra a fonte real. Testes offline detectam mudança de contrato, duplicidade de episódios, paginação hostil, tamanho excessivo e hosts de mídia não aprovados. Testes PostgreSQL verificam upserts e atualização concorrente com um pool de apenas duas conexões.

## Pesquisa pública — atualização após teste do utilizador

A pesquisa da fonte usa `/search` com Accept JSON e `X-Requested-With: XMLHttpRequest`, limite 50 e idioma. O autocomplete separa tokens por espaços/pontuação e destaca título e descrição. A API devolve `ok`, `items` e `failed_providers`; cada item inclui `title`, `description`, `poster_url`, `tags`, `url`, `source_type`, `language_code`, `_score`. Para “rejeitando as cindo destinadas” devolveu primeiro “Rejeitando as Cinco Destinadas”, seguido da edição Dubbing, incluindo correspondências apenas na descrição mais abaixo. A ordem invertida também encontrou a série. O valor `_score` observado decresce por posição; não se assume que representa uma probabilidade ou se conhecem os pesos privados do backend. A aplicação usa pontuação própria documentada em ADR-0002 e aproveita a API apenas para descoberta/cache de metadados públicos.

Foram observados EOF e HTTP 500 intermitentes na pesquisa; tentativas limitadas recuperam falhas transitórias, mantendo os resultados locais disponíveis. A reprodução de “Rejeitando as Cinco Destinadas” foi validada com manifesto e segmentos HLS de crazymaplestudios.com; no navegador os episódios 1, 2 e 50 avançaram normalmente.
