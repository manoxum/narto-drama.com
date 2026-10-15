# Verificação — Android, continuação e pré-carregamentos

2026-10-14. O APK final foi instalado com adb install -r pelo transporte Wi-Fi 192.168.100.199:5555; os dados permanentes/histórico foram preservados. A web foi recompilada e o serviço frontend atualizado sem recriar PostgreSQL/Silo.

Implementado: menu inferior apenas com ícones e borda inferior na seleção; portrait fixo no app/QR; janela imersiva conservada entre episódios/renovações; pontinho verde preenchido para download definitivo e azul contornado para temporário concluído; player integrado com cantos suaves, seis ações na mesma fila e configurações persistentes; topo EPISÓDIO x / n e tamanho, sem rótulos inferiores de episódio/pré-carregamento. Estado de download conserva tooltip/acessibilidade.

ContinueEpisode retoma o último incompleto, avança após conclusão para o próximo reproduzível e oferece Rever no último concluído. A regressão JVM reproduziu o retorno indevido ao episódio 1 antes da correção; a instrumentação exige o callback real para o próximo disponível. HistoryStore continua a fornecer posição de retomada.

Pré-carregamentos locais assistidos expiram após 48h (fim/≥95%, primeira conclusão fixa). Android usa WorkManager/fila de Downloads; web usa IndexedDB v2 e limpeza ao executar/retomar. Downloads definitivos/promoções permanecem. Arquivo Silo mantém até 60 dias. Execução em suspensão depende do sistema; reads não oferecem um pré-carregamento já expirado.

Gates concluídos:
- make check: passou (.runtime/player-complete-check.log).
- make integration: passou em PostgreSQL dedicado, depois removido (.runtime/player-app-integration.log).
- make e2e: 44 passaram, 12 testes live opt-in não selecionados (.runtime/player-final-e2e.log).
- Após otimização de persistência, 10 E2E específicos de offline/retenção passaram, incluindo conclusão real do vídeo offline e migração v1→v2 (.runtime/player-final-offline-e2e.log).
- make android-check: unitários/lint/APKs passaram (.runtime/player-android-final-check.log).
- make android-device: 31 testes passaram, 42,673s (.runtime/player-device-complete-gate.log), incluindo Fullscreen/AutoNextFullscreen/PlayerLayout/Controls/EpisodeGrid/OfflineRetention/DownloadSettings.
- Imagens das fixtures no telefone foram inspecionadas: .runtime/player-modern.png e .runtime/catalog-modern.png.

O primeiro ensaio com relógio simulado usou limpeza global e removeu dois pré-carregamentos temporários fora da fixture antecipadamente. O teste foi isolado por série, mantendo as assertivas exatas de fronteira e eliminação física; a tarefa agendada por série usa o mesmo domínio. Downloads definitivos e histórico não foram afetados. Os testes seguintes passaram.
