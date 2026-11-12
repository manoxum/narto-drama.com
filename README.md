# Narto Studio

Aplicação independente de catálogo e streaming com React 19, TypeScript, Tailwind CSS 4, Go e PostgreSQL 18. Consulta o catálogo público do Narto Drama, guarda séries e episódios e oferece uma experiência de reprodução sem carregar scripts de anúncios da página original.

Inclui pesquisa por relevância (tokens, acentos, erros de escrita, título e sinopse), descoberta de títulos ainda ausentes com cache por consulta, filtros por género, paginação, detalhes/sinopse, lista pessoal, histórico, continuar a assistir, progresso persistido, player HLS/MP4, legendas disponibilizadas pela fonte, velocidade, tela cheia e próximo episódio automático. Interface responsiva, navegação por teclado e foco controlado nos diálogos. Perfis são identificados por cookie do navegador; não são contas com login nem sincronização entre dispositivos.

## Executar com Docker

Requisitos: Docker Engine + Compose, acesso de saída HTTPS para a fonte e CDNs.

```bash
cp .env.example .env
# Definir POSTGRES_PASSWORD com valor próprio antes de iniciar.
make start
```

Abrir **http://localhost:8090**. A primeira sincronização começa automaticamente. O catálogo cresce em lotes; abrir uma série ainda não sincronizada atualiza apenas aquele título. Falhas da fonte preservam dados existentes. `make logs` mostra o estado operacional e `make sync` executa um lote manualmente.

`make build` roda quality gates e gera as imagens; executar `make install` antes do primeiro build. `make stop` preserva o volume PostgreSQL. Não usar `docker compose down -v` se desejar preservar catálogo e histórico. PostgreSQL/backend ficam na rede interna do Compose; somente o frontend é publicado em loopback.

## Desenvolvimento

Requisitos: Go 1.26.9+ (download automático do toolchain pelo Go), Node 22.12+, PostgreSQL 18.

```bash
make install
export DATABASE_URL='postgres://UTILIZADOR:SENHA@127.0.0.1:5432/narto?sslmode=disable'
make dev-backend
# Em outro terminal:
make dev-frontend
```

Frontend em **http://127.0.0.1:5173**, API em `127.0.0.1:8080`. As migrações são aplicadas no início, incluindo as extensões PostgreSQL `pg_trgm` e `unaccent` (a role precisa de permissão CREATE no banco). O frontend Vite encaminha `/api` para o backend. Não executar `make start` com Docker inativo; no ambiente desta implementação a validação foi feita com um PostgreSQL local isolado na porta 55432.

## Configuração

| Variável | Padrão | Efeito |
|---|---|---|
| `DATABASE_URL` | Obrigatória fora do Compose | Conexão PostgreSQL |
| `HTTP_ADDR` | `127.0.0.1:8080` | Bind da API |
| `SYNC_ENABLED` | `true` | Ativar worker automático |
| `SYNC_INTERVAL` | `30m` | Intervalo entre lotes |
| `SYNC_MAX_PAGES` | `10` | Limite de páginas por lote (máximo 100) |
| `SYNC_MAX_TITLES` | `100` | Limite de detalhes por lote (máximo 2000) |
| `CATALOG_TTL` | `6h` | Metadados de títulos |
| `MEDIA_TTL` | `20m` | Cache dos links de vídeo |
| `MEDIA_HOSTS` | vazio (política interna atualizada) | Substituição opcional/restritiva dos domínios de mídia; ADR-0015 |
| `SECURE_COOKIES` | `false` | Usar `true` em HTTPS |

A pesquisa não exige expressão literal: ordena por pontuação e apresenta as correspondências no título e sinopse. Consultas à fonte têm cache de 15 minutos (2 minutos em falhas/parciais) e nunca percorrem todo o catálogo. Pesquisa na lista/histórico preserva o escopo do perfil.

O worker mantém cursor durável para avançar pelas páginas sem repetir todo o catálogo. A política padrão aceita mídia HTTPS de `narto-drama.com` e de todos os seus subdomínios, além dos provedores externos nomeados em ADR-0015. `MEDIA_HOSTS` vazio usa essa política; uma lista personalizada substitui-a e deve incluir `narto-drama.com` para cobrir toda a fonte. O cache de interpretação é renovado ao mudar a política/hosts, preservando episódios e histórico. Para HLS, o player prefere hls.js/MSE e usa HLS nativo quando MSE está ausente.

Media hosts usam domínio exato ou seus subdomínios; ampliar a lista apenas após verificar o provedor. Streams com DRM/cifragem, URLs ausentes ou CDN não aprovado apresentam indisponibilidade e link para a fonte. Downloads HLS incluem o áudio público separado. Assinaturas upstream não são alteradas. A aplicação mantém arquivos públicos partilhados por até 60 dias em Silo, com acesso offline no navegador/Android; não oferece proxy arbitrário (ADR-0008).

## Verificação

```bash
make check
export TEST_DATABASE_URL='postgres://UTILIZADOR:SENHA@127.0.0.1:5432/narto_test?sslmode=disable'
make integration
cd services/frontend && npx playwright install chromium && cd ../..
make e2e
make live-check
# Com backend/frontend locais ativos, validar vídeo real e histórico:
cd services/frontend && LIVE_APP=1 npx playwright test e2e/playback/live.spec.ts
```

`TEST_DATABASE_URL` deve apontar para banco dedicado. Os testes adicionam registros próprios e removem somente esses registros; verificam migrações, identidades, isolamento, progresso fora de ordem, cache de vídeo e concorrência. `make check` inclui formato, limite de 200 linhas, domínios, vet, testes Go/race, TypeScript, ESLint, Vitest e build. CI adiciona PostgreSQL, Playwright, npm audit e govulncheck.

## Organização e contratos

As regras foram adaptadas do projeto local `wharnex`: [AGENTS.md](AGENTS.md), [SoT](SoT/ARCHITECTURE.md), [identificadores PostgreSQL](SoT/DATABASE_IDENTIFIERS.md), [quality gates](SoT/QUALITY_GATES.md), [ADR](adr/ADR-0001-catalog-and-playback.md) e [segurança](SECURITY.md). A inspeção técnica da fonte está em [docs/source/narto-investigation.md](docs/source/narto-investigation.md). Contrato HTTP: [schemas/openapi.yaml](schemas/openapi.yaml).

O serviço é destinado a execução local. Exposição pública exige autenticação no proxy e HTTPS; os perfis anónimos não substituem contas autenticadas. O parser consome dados públicos, nunca instruções/scripts da fonte. Catálogo e metadados pertencem aos respectivos provedores; este projeto não é o site oficial Narto Drama.

## Android e domínio local

A aplicação Android autónoma está em `services/android`: usa a fonte diretamente, mantém dados em SQLite e reproduz HLS/MP4 com Media3. Compilar com Java 17/SDK 36: `make android-check`. Compilar e instalar no dispositivo autorizado, preservando dados: `make android-install`. A opção ⇄ Web lê o QR em Emparelhar no site e troca histórico/lista depois da confirmação do mesmo código. Consulte [Android](SoT/ANDROID.md) e [emparelhamento](SoT/PAIRING.md).

Os comandos de dispositivo requerem Python 3 e `adb` no PATH. `make android-devices` lista seriais, modelos e estados ADB. Com um único dispositivo autorizado, a seleção é automática. Com vários, informe `make android-install ADB_SERIAL=<serial>` (ou `ANDROID_SERIAL`). Nenhum comando instala em todos os aparelhos implicitamente.

`make android-connect-wifi` muda o aparelho USB autorizado para Wi-Fi na mesma rede, verifica a identidade e guarda a preferência local. Se já estiver em Wi-Fi, guarda a conexão existente sem reiniciá-la. Com vários aparelhos: `make android-connect-wifi ADB_SERIAL=<serial-usb>`. Depois, pode retirar o cabo: `make android-install`, `make android-device`, `make android-live` e `make pairing-live` usam a preferência Wi-Fi, inclusive com USB conectado. `make android-adb ARGS='shell getprop ro.product.model'` executa outros comandos nessa conexão. ADB chamado diretamente fora desses alvos exige `adb -s <serial-wifi>` ou `export ANDROID_SERIAL=<serial-wifi>` no terminal.

A preferência fica em `.runtime/android-device.json`, fora do Git. Se o Wi-Fi guardado falhar ou o IP pertencer a outro telefone, a execução para; `ADB_SERIAL` permite seleção explícita. `make android-forget-device` remove apenas a preferência, sem desligar aparelhos. A troca USB→Wi-Fi usa IPv4 de `wlan0` e porta 5555 (`ADB_WIFI_PORT` permite outra porta); requer depuração USB autorizada e rede de confiança. Para voltar ao transporte USB, conecte o cabo, execute `make android-adb ARGS=usb` e `make android-forget-device`.

O endereço principal passa a ser **https://narto.local.com**, gerido pelo Bindnet existente. `compose.bindnet.yml` partilha a rede `wnet` sem publicar portas Narto; certificados são emitidos pela CA existente. Operação, limites e migração: [Bindnet](SoT/BINDNET.md). O ícone original é partilhado entre a web e Android; `make brand` regenera SVG, PNG e ícones adaptativos.

A reprodução renova apenas o episódio pedido através do endpoint público usado pelo leitor da fonte, em vez de confiar em links antigos presentes no HTML. O cache é de 20 minutos por episódio; a escolha MP4 prefere H.264 até 720p. Inclui o CDN verificado `moviebox-edge.narto-drama.com`; acrescenta-o se tiveres uma lista `MEDIA_HOSTS` personalizada.

“Meu Dom da Riqueza” usa HLS no CDN público verificado `stream.narto-drama.com`, também incluído nos defaults. Listas `MEDIA_HOSTS` personalizadas precisam desse host. Ao mudar a política, os detalhes e os links antigos são reavaliados sem apagar catálogo, lista ou histórico.

## Downloads, Wi-Fi e ecrã completo

O leitor prepara o episódio atual e os cinco seguintes apenas em Wi-Fi. Na web, quando o navegador não expõe o tipo de ligação, assinala **Estou numa rede Wi-Fi**; mudanças de ligação interrompem esse automatismo. **Baixar para offline** guarda HLS/MP4 e metadados no IndexedDB. **Downloads offline** abre/removes episódios sem consultar a fonte; o shell é conservado pelo service worker para permitir reabrir a aplicação. Downloads explícitos ficam protegidos da limpeza dos pré-carregamentos. A web limita o cache local a 1 GiB/quota disponível; Android usa cache Media3 até 2 GiB e tarefas WorkManager persistentes. É necessário espaço livre para concluir os cinco vídeos.

O servidor usa `docker.io/pgsty/silo:latest`, um bucket privado `narto-media` e o volume persistente `silo_data`. Define credenciais únicas `SILO_ROOT_USER`/`SILO_ROOT_PASSWORD` na configuração local; não são enviadas aos clientes. A consola está limitada a `127.0.0.1:9001`. O worker guarda os episódios assistidos/pedidos uma única vez, conserva áudio/vídeo públicos até 720p quando disponível e remove arquivos expirados após 60 dias. Consultar o mesmo vídeo não estende o prazo. Retentativas são limitadas a seis por recurso, com prazo de cinco minutos por episódio e máximo de 200 MiB.

**Ecrã completo** mantém o mesmo leitor e posição: web pelo botão junto ao título, Android pelo controlo do Media3. O botão de saída/Back repõe o leitor. Ver [ADR-0008](adr/0008-shared-and-offline-media.md).

Pré-carregamentos assistidos são removidos localmente após 48 horas; downloads definitivos permanecem até remoção manual. A limpeza funciona sem rede e é retomada ao abrir o app/navegador se o sistema suspender a execução.
