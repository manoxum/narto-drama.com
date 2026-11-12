# ADR 0016 — Descodificação web de MP4 HEVC

Aceite em 2026-10-15 após verificar a imagem, além do avanço do relógio, em `(Dublado)Eu Não Serei Padrasto!`.

Permitir `melolo2.narto-drama.com` resolveu o HTTP 502, mas não bastou: o MP4 público contém vídeo HEVC 720×1280 e áudio AAC. No Chromium sem HEVC nativo, o áudio/tempo avançavam e `videoWidth` continuava em zero. A fonte oferece um fallback adicional; inspecionámos os seus dados/código sem executar nem incorporar scripts da página.

A reprodução nativa continua primeiro. `mp4Recovery` reconhece ausência persistente de imagem após dois segundos ou erro de formato/descodificação, e solicita uma única reconstrução usando o orçamento de descodificação do ADR-0007. A escolha fica na memória do elemento/episódio, sem guardar endereços ou criar ciclos. Posição e pausa seguem o estado de recuperação existente. HLS mantém a sua ligação própria.

`decodedMP4` usa MP4Box 2.4.1 para segmentar o MP4 progressivamente e `@hevcjs/core` 1.4.8 para converter HEVC em H.264 num worker local, com AAC preservado. Os buffers de áudio/vídeo são registados antes de publicar qualquer init segment. A integração usa `processInitSegment`, deixando o primeiro resultado de transcodificação fornecer o init AVC; não usa `prepareInit`, cujo buffer transferido não pode ser reutilizado nesta sequência. `createFile(true)` conserva amostras até segmentar, e `releaseUsedSamples` liberta-as depois. A fila aplica contrapressão acima de oito fragmentos, a leitura tem limite de 200 MiB/cinco minutos, a inicialização do descodificador tem limite de vinte segundos. Fecho/troca aborta a leitura, termina todos os workers e revoga o object URL. Falhas de rede mantêm orçamento independente de renovação.

Os três recursos do descodificador são publicados pela build a partir das dependências fixadas, no próprio servidor, e entram no inventário offline. Não há scripts/iframes da fonte, servidor de transcodificação, reconstrução de assinaturas nem descodificação de DRM. A CSP acrescenta apenas `wasm-unsafe-eval` para compilação WebAssembly; JavaScript continua restrito a `self`. Navegadores sem MSE/WebCodecs adequados podem continuar incompatíveis.

A inicialização aguarda explicitamente `waitReady` antes de enviar o init segment. O worker trata mensagens de forma assíncrona e aceitar `initParsed` não garante que o WASM terminou de carregar. Um teste unitário controla essa ordem, cancelamento e timeout; a regressão de navegador atrasa o WASM para reproduzir a condição observada na build HTTPS.

Um MP4 HEVC/AAC sintético criado com FFmpeg exige frames renderizados, posição retomada e encerramento dos workers em desktop/mobile. O teste da série real exige dimensões e frames, não apenas `currentTime`, nos episódios 1, 2, 41 e 81. A amostra real passou em ambos os perfis com o código da nova ligação.

Também corrigimos o reconhecimento dos manifestos públicos opacos `/e/m/` do domínio Narto quando `direct_play_is_hls` vem falso. A mesma regra existe em Go/Kotlin, inclusive ao reutilizar mídia anterior durante uma falha de renovação. Parser v3/web e v6/Android invalidam decisões antigas mantendo identidades e histórico. Regressões cobrem o contrato e fallback de cache em PostgreSQL.

Referências das dependências: https://github.com/lid-labs/hevc.js e https://github.com/gpac/mp4box.js.
