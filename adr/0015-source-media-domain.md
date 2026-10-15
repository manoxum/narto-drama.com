# ADR 0015 — Mídia do domínio Narto e seus subdomínios

Aceite em 2026-10-15 por instrução explícita do utilizador: aceitar mídia de `narto-drama.com` e `*.narto-drama.com`.

O episódio 1 de `(Dublado)Eu Não Serei Padrasto!` devolvia HTTP 502 com “Vídeo indisponível nesta fonte”. A renovação pública oferecia MP4 em `melolo2.narto-drama.com`; os 81 episódios usavam esse host. A amostra de mídia respondeu HTTP 206, `video/mp4`, CORS `*` e cabeçalho MP4 `ftyp`. O adaptador descartava os endereços porque a lista enumerava apenas alguns CDNs da própria fonte. Adicionar cada novo subdomínio repetia o mesmo incidente.

A fronteira de confiança de mídia passa a ser o domínio nomeado `narto-drama.com`, incluindo o próprio domínio e qualquer profundidade de subdomínios. O adaptador Go e o Android aplicam a mesma regra, sem distinguir maiúsculas/minúsculas. A comparação exige limite de etiqueta DNS: `evil-narto-drama.com` e `narto-drama.com.evil.test` continuam recusados. HTTPS, ausência de credenciais/porta explícita e os limites de mídia permanecem obrigatórios. Provedores externos continuam sujeitos à lista explícita; a política não admite todos os hosts da internet. A alteração não habilita execução de scripts, iframes, autenticação, CAPTCHA ou DRM. As rotas de descoberta/renovação continuam limitadas aos dois hosts da API pública, distintos da política de mídia.

Compose e `.env.example` deixam `MEDIA_HOSTS` vazio por padrão; `source.New` fornece a política vigente, evitando uma segunda lista congelada no deployment. Uma configuração não vazia continua sendo uma substituição deliberada/restritiva. Um teste compara a política nativa à web e impede regressão dos defaults de deployment.

O fingerprint do conjunto de hosts já invalida as decisões anteriores no PostgreSQL e Android. Não há migração nem remoção de episódios, histórico, listas, downloads ou volumes. Testes de integração partem de uma recusa recente sob a política anterior e exigem renovação, cache/coalescência e preservação de UID.

`make source-audit` verifica todos os episódios declarados reproduzíveis nas primeiras dez páginas públicas (até 240 títulos), usando o cliente real com limites de resposta, timeout e frequência. Falha se o parser rejeitar mídia que a fonte declara disponível. Não é uma verificação de todos os bytes de cada vídeo, nem promete disponibilidade futura do provedor. O E2E real da série reportada exige avanço de reprodução e dimensões de vídeo nos episódios 1, 2, 41 e 81, em desktop e mobile. Fixtures e relatórios não guardam URLs assinadas.

Esta decisão substitui a enumeração individual de CDNs Narto descrita nos ADRs 0003 e 0006; suas demais regras continuam aplicáveis.
