# Verificação — Android autónomo, QR e Bindnet

## Implementação

Cliente Kotlin/SQLite/Media3, fonte pública direta com cursor/cache/ranking e políticas de hosts partilhadas por fixtures; cofre de credenciais Android Keystore; perfis/dispositivos/tickets PostgreSQL com identidades imutáveis; QR de uso único, aprovação de código e sincronização transacional de histórico completo/lista. Interface Android redesenhada com navegação inferior, tipografia DM Sans/Cormorant Garamond, capas e telas simples. Marca original SVG com ícones web e Android adaptativos.

## Resultados observados

- `make check integration`: estrutura, gofmt, vet, testes Go/race, migração/identidade/isolamento/conflictos em PostgreSQL, TypeScript, ESLint, Vitest e build web aprovados.
- Android: testes unitários de parsing/ranking/segurança/QR/DNS, lint e builds APK aprovados, com Java 17/SDK 36.
- SQLite real no dispositivo: persistência, merge idempotente, tombstones e rejeição de progresso antigo aprovados. VaultTest: uma troca antiga não confirma/apaga o código de um novo emparelhamento pendente; credenciais origem/token/endereço são lidas atomicamente.
- “O Marido Rejeitado é o Rei Oculto”: vídeo real com frames renderizados e histórico gravado no Android.
- “Rejeitando as Cinco Destinadas”: pesquisa “rejeitando as cindo destinadas”, reprodução real com frames e histórico no Android.
- QR gerado na web HTTPS foi decodificado pelo leitor Android; confirmação web, troca bidirecional e reenvio sem duplicação aprovados, usando base/cofre de teste isolados. O perfil/dispositivo de teste não fica ligado ao cofre real do app.
- Web: testes determinísticos desktop/mobile de catálogo, pesquisa, reprodução, QR/aprovação/revogação e teclado aprovados; verificações live HTTPS/CSP/QR em desktop/mobile aprovadas.
- `nginx -t` aprovado; HTTP 308 → HTTPS; HTTPS/API 200 com verificação normal do certificado. SANs narto.local.com e *.narto.local.com; expiração 2027-10-13. Certificado visível pela API de certificados do nginx-ui.
- DNS do host: narto.local.com → loopback atribuído pelo Bindnet; containers Narto → gateway Bindnet após upstream DNS por serviço, sem alterar/reiniciar o daemon global.
- Backup/restauro copiou catálogo/históricos existentes para narto_live; bases/volumes originais preservados. O backend de desenvolvimento partilha essa base para permitir transferência a partir do perfil antigo de localhost.

## Ajustes durante a verificação

O DNS do router do telefone não resolvia o domínio; QR passa a transportar um endereço RFC1918 configurado e o APK incorpora apenas a CA pública desta instalação, mantendo Host/SNI e validação TLS. Não se alteraram o DNS nem a store global do telefone. O executor UTP do Gradle desinstalou a instalação de teste ao ser interrompido; o fluxo foi substituído por adb install -r + instrumentação sem limpeza de dados. Testes de reprodução aceitam Assistir/Continuar para preservar o histórico existente. Campos JSON null são ausentes no parser; versão do cache invalida apenas media, preservando históricos. Renovação do navegador não encurta a retenção de um perfil com dispositivo de 180 dias. Uma troca antiga não confirma novo emparelhamento pendente. Cache nginx via expires preserva CSP/cabeçalhos herdados.

## Operação e limites

APK local de debug, sem publicação em loja. Instalação de release exige assinatura própria. Os testes reais dependem de disponibilidade externa e da mesma LAN; não derrotam login, CAPTCHA, DRM ou recursos cifrados proprietários. O endereço privado do QR deve ser atualizado se o servidor mudar de LAN/IP. Segredos/URLs assinados não constam neste relatório; traces de testes live estão desativados. Autorizações do utilizador foram obtidas para instalar/testar no telefone e ativar Docker; não foram comandadas ações de hotspot.

## Refinamento dos controles mobile

Ícones vetoriais substituem símbolos de teclado e botões textuais de voltar, emparelhar, guardar, sincronizar, desligar, renovar e navegar entre episódios. Ripple, alvos de 48 dp e nomes/dicas acessíveis; ações principais com ícone e rótulo. Fontes locais com pesos/espaçamento explícitos, incluindo fonte base nos diálogos e menus. Velocidade em menu compacto e continuação automática em switch. ControlsTest no telefone valida callbacks, estados desativados e fonte ampliada a 1,3; quatro testes de dispositivo aprovados (controles, SQLite e cofre), além de Android unit/lint/build, make check integration e 18 E2E web determinísticos. Os oito E2E live opt-in foram ignorados nesta verificação de aparência.

## Menu, pesquisa e renovação de episódios

O menu inferior Android usa exclusivamente ícones, sem rótulos visuais, preservando destinos acessíveis, dicas e seleção. A pesquisa real bloqueava a thread da interface por 2122 ms. A sonda isolou 28 ms de leitura, 1984 ms de ranking e 112 ms de construção de cartões em 412 séries; após memoização, a medição com 423 séries deu 30/264/91 ms. A leitura/ranking passou para uma fila cancelável fora da interface, com debounce local/remoto e rejeição de resultados ultrapassados. O teste real de digitação/navegação cumpre o orçamento de 250 ms; um catálogo isolado de 502 séries verifica uma fonte remota lenta e a precedência da consulta mais recente.

“Mudar pro Interior, Casar com um Bilionário!” falhava na web com HTTP 428 e zero frames. O HTML fornecia ligação antiga; o endpoint público refresh-source devolveu recursos novos e variantes H.264 funcionais. Web/Android agora renovam o episódio selecionado por esse contrato, validam número/hosts/formato e preferem MP4 H.264 até 720p quando disponível. O CDN moviebox-edge.narto-drama.com foi explicitamente verificado/admitido. Não se executam scripts nem se chamam endpoints de desbloqueio de anúncios/autorização. PostgreSQL v5/SQLite guardam a renovação por episódio por 20 minutos, separada do cache de metadados. A migração preserva identidades e histórico. Encerramento de sockets TLS ocorre no executor de rede; os testes detetaram e corrigiram NetworkOnMainThreadException nessa limpeza.

Resultados finais: make check/integration com PostgreSQL/race aprovado; Android unit/lint/build aprovado; 12 testes reais no telefone aprovados, incluindo os três títulos com frames renderizados, recriação da Activity, retoma/histórico, SQLite, cofre, menu e busca. Web determinística: 18 aprovados, 10 live opt-in ignorados nessa execução. As execuções live separadas aprovaram os episódios 1/2/59 de Mudar pro Interior em desktop e mobile (2 testes) e os títulos anteriores Rejeitando/O Marido em desktop/mobile (4 testes). HTTPS de produção também reproduziu o vídeo com certificado verificado. Backend Docker atualizado e saudável; volumes preservados. APK final substituiu a instalação anterior sem limpar os dados. Os testes live dependem da disponibilidade da fonte externa; estes resultados não afirmam compatibilidade com todos os fornecedores do catálogo.

## Interface compacta e ações na mesma linha

Catálogo sem slogans/descrições repetidas: cabeçalho curto, contador e capas, com quantidade de episódios em badge. Sinopse e instruções de emparelhamento disponíveis pelo ícone de informação. Detalhes com título compacto e Continuar/Assistir + Guardar na mesma linha; Guardar é um ícone com rótulo acessível. Nenhuma instrução necessária para confirmar o código nem aviso de falha foi ocultado. A confirmação de desligar continua explícita.

Android unit/lint/build e make check/integration aprovados; web determinística 18 aprovada/10 opt-in ignorada. Os 10 testes de dispositivo de interface, pesquisa, SQLite e cofre passaram. O teste de geometria usa fonte 1,3 e confirma Continuação no episódio 3, callback Guardar, separação horizontal e centros verticais alinhados dos dois botões. Sinopse/ajuda não ocupam a tela inicial, mas abrem corretamente ao toque. Capturas são verificadas após estabilização das janelas. Sem alterações no protocolo de reprodução, base de dados ou sincronização. APK substituído sem limpeza de dados.

Os fixtures visuais usam uma Activity de debug não exportada, evitando que tarefas da MainActivity alterem a janela sob teste; as capturas aguardam estabilização. O alvo de dispositivo aguarda uma abertura do Narto em primeiro plano antes de iniciar a instrumentação, para evitar o adiamento de arranque em segundo plano pelo fabricante; não navega fora do app.

Confirmação final após isolamento dos fixtures: execução síncrona de ControlsTest, CompactScreensTest, CatalogSearchTest, SearchResponsivenessTest, HistoryTest e VaultTest terminou com OK (10 tests), em 12,869 segundos. Capturas finais de catálogo, detalhes com fonte 1,3 e emparelhamento foram inspecionadas; Continuar/Guardar permanecem alinhados e os textos explicativos estão sob procura.
