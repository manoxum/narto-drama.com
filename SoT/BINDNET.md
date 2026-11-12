# Domínio e operação com Bindnet

Acesso principal: **https://narto.local.com**. O nginx-ui existente termina TLS, redireciona HTTP com 308 e encaminha ao alias `${STAGE:-main}.frontend.narto.wnet:8080` na rede externa `wnet`. `compose.bindnet.yml` acrescenta esta rede apenas ao frontend, remove portas publicadas e ativa cookies Secure no backend; PostgreSQL/backend continuam na rede privada do Narto. `PUBLIC_ORIGIN` é HTTPS. A configuração de site fica versionada em `../bindnet/services/gateway/narto-nginx-ui-site.conf` e é instalada pela API autenticada do nginx-ui, que valida e recarrega nginx. Não se escreve diretamente nos volumes do Bindnet.

O certificado `narto.local.com` é emitido pela CA EXISTENTE do Bindnet, com SAN `narto.local.com` e `*.narto.local.com`, e importado pelo próprio Bindnet para a lista de certificados do nginx-ui. Não são regeneradas CAs nem eliminados volumes. Os containers Narto usam o DNS do gateway da bridge proxy Bindnet (`BINDNET_DNS`, padrão 10.91.0.1), evitando que o resolver do host devolva loopback dentro dos containers. A zona concreta `narto.local.com` é acrescentada a `DOMAINS` preservando as zonas existentes. Neste host, o sufixo `local.com` já era gerido pelo resolved/Bindnet, pelo que não é necessário reaplicar DNS/reiniciar o hotspot para resolver o novo site. Dispositivos devem usar o DNS do Bindnet; O APK desta instalação incorpora o certificado público da CA, confiado apenas neste domínio. PUBLIC_LAN_ADDRESS fornece ao QR uma indicação privada do servidor para telefones cujo DNS do router não conhece o domínio; HTTPS mantém o hostname e valida o certificado.

## Operação

1. `make bindnet-plan` mostra site, upstream e SANs sem alterar serviços.
2. Com Docker/Bindnet ativos, uma senha PostgreSQL local e `wnet` existente, `docker compose --env-file .runtime/docker.env -f compose.yml -f compose.bindnet.yml up -d --build --wait` inicia apenas Narto.
3. `make bindnet-register` solicita credenciais Bindnet e token nginx-ui e usa apenas as APIs. Tokens podem ser definidos em `NGINX_UI_TOKEN`; configurações com 2FA exigem `NGINX_UI_SECURE_SESSION`. `--apply-dns` opcional aplica rotas pelo worker se o domínio/sufixo ainda não tiver rota DNS no host. Certificados existentes válidos são preservados; sites diferentes não são sobrescritos.
4. Verificar `nginx -t` dentro do nginx-ui, DNS split-horizon e HTTPS sem `--insecure`. O certificado deve aparecer nas listas Bindnet e nginx-ui. Sem Docker/serviços/autenticação não afirmar que o domínio foi ativado.

A autorização do utilizador continua necessária antes de subir/reiniciar serviços Bindnet; seguir o seu AGENTS.md. Nenhum alvo Narto inicia, para ou reconfigura o hotspot. Docker pode reativar containers preexistentes ao arrancar.

## Migração local em 2026-10-13

O catálogo e os históricos do PostgreSQL local foram copiados com pg_dump/pg_restore para uma base nova `narto_live` no volume Narto. `NARTO_DATABASE=narto_live` em `.runtime/docker.env` seleciona esta base; a base original local e a base inicial `narto` foram preservadas. Segredos e dump ficam apenas em `.runtime`, com permissão 0600 e fora de Git. Para novas instalações o nome padrão é `narto`. O endpoint de desenvolvimento em localhost:8080 também foi ligado à base narto_live, sem worker de crawl duplicado, para permitir transferência pelo QR do perfil antigo. Cookies são por origem: ao trocar de localhost para o domínio, o navegador usa um perfil diferente; emparelhar o Android com cada perfil permite trocar o histórico sem expor cookies.

`make start/stop/logs/sync/build` usam a integração Bindnet por padrão e selecionam `.runtime/docker.env` quando existe, ou `.env` em instalações novas. `make COMPOSE_FILES="-f compose.yml" start` permite explicitamente o modo de acesso por porta. Alterar a LAN/endereço do servidor exige atualizar PUBLIC_LAN_ADDRESS e gerar um novo QR para dispositivos que usavam a indicação antiga; histórico preserva-se.

O nginx frontend usa expires para cache de HTML/assets, preservando a herança de CSP, X-Frame-Options e outros cabeçalhos de segurança nas localizações. HTML revalida; assets com hash têm max-age de um ano.

O proxy interno frontend → backend usa upstream Nginx com zona partilhada e resolução dinâmica pelo DNS Docker (`127.0.0.11`, validade de cinco segundos). Uma mudança de IP do backend é absorvida sem recarregar o frontend. `scripts/tests/proxy-dns.sh` valida a recuperação com dois endereços distintos e o backend anterior parado.
