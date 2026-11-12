# Verificação de legendas — 21/10/2026

Foram consultados os 54 fornecedores publicados em `/home/providers/sections`. Renovaram-se 115 episódios e carregaram-se 47 recursos WebVTT com cues. Os detalhes amostrados anunciaram 936 faixas de episódio. A classificação é da amostra de um título por fornecedor; não afirma que um fornecedor inteiro não ofereça legendas, nem que todos os seus episódios tenham sido testados.

A série reportada, `tenho-6-anos-e-meus-irmaos-sao-lendas`, anunciou legendas em todos os 24 episódios; todos os 24 renovaram e carregaram WebVTT com cues, usando `-all-episodes`. O título MovieBox `mudar-pro-interior-casar-com-um-bilionario`, conhecido de verificações anteriores, não anunciou faixa separada nos 59 episódios do HTML nem nas três renovações amostradas.

| Fornecedor | Estado da amostra | Episódios no título | Renovados | Legendas carregadas |
|---|---|---:|---:|---:|
| AnyReel | Verificação parcial | 59 | 0 | 0 |
| BibiShort | Sem legendas na amostra | 46 | 3 | 0 |
| CandyJar | Legendas verificadas | 50 | 3 | 3 |
| CubeTV | Legendas verificadas | 42 | 3 | 3 |
| DotDrama | Sem detalhe público verificado | 0 | 0 | 0 |
| DotDrama II | Sem episódios públicos | 0 | 0 | 0 |
| Dramabite | Sem legendas na amostra | 66 | 3 | 0 |
| DramaBox | Sem detalhe público verificado | 0 | 0 | 0 |
| DramaNova | Legendas verificadas | 83 | 3 | 3 |
| DramaShorts | Legendas verificadas | 52 | 3 | 3 |
| DramaTV | Legendas verificadas | 52 | 3 | 3 |
| DramaWave | Sem detalhe público verificado | 0 | 0 | 0 |
| DreameShort | Legendas verificadas | 60 | 3 | 3 |
| FlareFlow | Sem legendas na amostra | 80 | 3 | 0 |
| FlexTV | Sem legendas na amostra | 40 | 3 | 0 |
| FlickReels | Sem legendas na amostra | 40 | 3 | 0 |
| FreeDrama | Verificação parcial | 91 | 1 | 0 |
| FreeReels | Legendas verificadas | 62 | 3 | 3 |
| Fun Drama | Sem legendas na amostra | 40 | 3 | 0 |
| GoodShort | Sem legendas na amostra | 68 | 3 | 0 |
| HappyShort | Sem legendas na amostra | 92 | 3 | 0 |
| iDrama | Legendas verificadas | 30 | 3 | 3 |
| JoyReels | Sem legendas na amostra | 40 | 3 | 0 |
| KalosTV | Sem detalhe público verificado | 0 | 0 | 0 |
| Melolo | Sem legendas na amostra | 85 | 3 | 0 |
| MicroDrama | Sem detalhe público verificado | 0 | 0 | 0 |
| MiniShorts | Sem detalhe público verificado | 0 | 0 | 0 |
| MinuteDrama | Legendas verificadas | 85 | 3 | 3 |
| MoboReels | Legendas verificadas | 60 | 3 | 3 |
| My Drama | Legendas verificadas | 67 | 3 | 3 |
| MyRelle | Sem títulos públicos | 0 | 0 | 0 |
| NetShort | Legendas verificadas | 36 | 3 | 3 |
| OhMyTV | Legendas verificadas | 40 | 3 | 3 |
| PineDrama | Sem legendas na amostra | 50 | 3 | 0 |
| Playlet | Sem legendas na amostra | 45 | 3 | 0 |
| RapidTV | Sem detalhe público verificado | 0 | 0 | 0 |
| RapidTV II | Sem legendas na amostra | 60 | 3 | 0 |
| RaptDrama | Sem legendas na amostra | 35 | 3 | 0 |
| Reelala | Sem legendas na amostra | 77 | 3 | 0 |
| ReelBuzz | Verificação parcial | 45 | 0 | 0 |
| Reelife | Verificação parcial | 66 | 2 | 2 |
| ReelShort | Sem legendas na amostra | 61 | 3 | 0 |
| SAROS TV | Sem legendas na amostra | 60 | 3 | 0 |
| Sereal+ | Sem legendas na amostra | 60 | 3 | 0 |
| Shortical | Legendas verificadas | 77 | 3 | 2 |
| ShortMax | Sem detalhe público verificado | 0 | 0 | 0 |
| SixthShort | Sem legendas na amostra | 33 | 3 | 0 |
| StardustTV | Sem legendas na amostra | 58 | 3 | 0 |
| StarShort | Verificação parcial | 58 | 0 | 0 |
| Storeel | Sem legendas na amostra | 30 | 3 | 0 |
| TopDrama | Sem legendas na amostra | 60 | 3 | 0 |
| Velolo | Verificação parcial | 57 | 1 | 1 |
| Vigloo | Legendas verificadas | 51 | 3 | 3 |
| Vyntage | Sem detalhe público verificado | 0 | 0 | 0 |

A auditoria respeitou HTTPS/hosts aprovados, três operações simultâneas limitadas, um pedido da fonte por segundo, tamanho/tempo limitados e ausência de execução de scripts. Os resultados não guardam mídia assinada, tickets nem HTML do player. As falhas de renovação/ausência de rotas públicas não foram contornadas.

`make check` passou (estrutura, Go/vet/testes/race, TypeScript, ESLint, 29 testes Vitest e build). `make integration` passou em PostgreSQL 18 efémero dedicado, removido no fim. `make android-check` passou com 54 testes JVM e um contrato live opt-in ignorado, lint e ambos os APKs.

O gate em aparelho `ADB_SERIAL=a6f63b0 make android-device` passou com 42 testes, incluindo SubtitlesTest (cues reais, desligar/ligar sem substituir vídeo), SavedSubtitleTest (reparação do arquivo antigo, preservação de pin/retenção e leitura sem rede), migração e histórico. O teste live ReportedSourceTest#reportedTitlePublishesPortugueseSubtitlesAtBeginningMiddleAndEnd passou no telefone, lendo pela rede as faixas dos episódios 1, 13 e 24.

A execução completa `make e2e` teve 62 sucessos, 29 cenários opt-in/plataforma ignorados e uma falha intermitente no cenário mobile de recuperação, antes de encontrar o controlo de reprodução contínua. A repetição isolada desse cenário passou sem alterar código ou timeouts. Os quatro casos adicionais de recusa/timeout de legendas passaram em desktop/mobile. Os testes de legenda verificam cues, seleção entre episódios, faixas integradas e reparação de um bundle antigo sem alterar pin/timestamps, com nova materialização offline pelo mesmo ponto de entrada da reprodução.

O teste real contra `https://narto.local.com`, com validação do certificado e sem traces/screenshots de mídia, confirmou cues carregados e ativos, avanço do vídeo e ligar/desligar nos episódios 1, 13 e 24. Não guardou URLs assinadas nem alterou o histórico do utilizador.

Backend e frontend foram reconstruídos e instalados com Compose, sem reiniciar PostgreSQL/Silo nem alterar volumes. O APK `artifacts/narto-studio-subtitles-2026-10-21.apk` foi instalado sobre a versão existente no aparelho autorizado; a assinatura coincide com a distribuição anterior e o SHA-256 instalado coincide com o artefato entregue. Nenhum app foi desinstalado e nenhum histórico foi apagado.

Os pedidos web de legenda têm prazo total de 20 segundos e leitura de 2 MiB. Testes com relógio controlado confirmaram timeout e HTTP 403 explícitos, sem interromper o vídeo. A versão final mantém o mesmo APK verificado e foi novamente publicada após essa validação.

## Atualização de aparência

Retirou-se a caixa preta nos dois clientes. As legendas usam texto branco de peso médio, contorno escuro e fundo transparente; a web acrescenta sombra suave. O Android mantém a escala de texto de acessibilidade. Testes por pixels confirmam texto/contorno e imagem visível no espaço entre palavras, incluindo `STYLE ::cue` preto no WebVTT e spans/janelas pretos no Android. A primeira execução web reproduziu o fundo preto definido pela fonte; a regra de transparência tem prioridade explícita para corrigir esse caso. As imagens de teste foram revistas visualmente.

Após a alteração, `make check`, `make integration` (PostgreSQL 18 efémero, `GOFLAGS=-count=1`) e `make android-check` passaram. A suite completa `make e2e` terminou com 69 sucessos, 29 cenários opt-in/plataforma ignorados e nenhuma falha. O gate Android no aparelho passou com 43 testes, incluindo desenho das legendas, seleção e reprodução offline.

O frontend foi reconstruído/publicado com Compose e ficou saudável; os demais serviços e volumes foram conservados. A verificação de aparência no HTTPS publicado passou em desktop/mobile com o vídeo sintético. O primeiro ensaio encontrou 404 para o SID fictício: o service worker de produção enviava o pedido à API real, fora das rotas Playwright. Repetiu-se com service workers bloqueados somente na configuração temporária dessa fixture, sem alterar o aplicativo nem as verificações de pixels. A validação TLS permaneceu ativa.

O APK `artifacts/narto-studio-subtitle-style-2026-10-21.apk` foi instalado com substituição no aparelho ligado, sem desinstalação. A assinatura coincide com a anterior e o SHA-256 instalado coincide com o artefato. O aplicativo ficou aberto na versão atualizada.
