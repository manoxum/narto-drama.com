# Verificação — persistência e retomada do pré-carregamento

2026-10-15. Reportado no Android; web também revista a pedido do utilizador. O Android conservava preload=true, mas o controlo agendava a janela uma vez e deixava de a recuperar após falha. PreloadContinuationTest reproduziu o comportamento antes da correção: esperava um segundo agendamento após interrupção e recebeu somente um. O teste usa preferências/arquivos/rede/tempo/agendamento privados, sem descarregar mídia ou alterar arquivos pessoais.

PreloadSchedule usa relógio monotónico e intervalo mínimo de 60s para revisitar ausentes, falhados, pausados ou expirados. Respeita desativação/Wi-Fi e não substitui trabalhos ativos/concluídos nem reinicia falhas de espaço. A preferência existente não é migrada nem redefinida.

Na web, a escolha do checkbox perdia-se ao reabrir o leitor. O teste de reabertura falhou antes da persistência; agora passa com false e true, troca de episódio e reload. O booleano é guardado em narto:preload:v1. Confirmação de Wi-Fi é separada; dados móveis, economia de dados e offline impedem o automatismo. A fila tenta os restantes mesmo quando um episódio falha e retoma os incompletos após 60s ou regresso da rede. Uma transferência partilhada abortada podia impedir a nova vista de iniciar: download.test.ts reproduziu AbortError antes da correção e passou depois.

A revisão delimitada extraiu a decisão Android em PreloadSchedule e o ciclo de vida web em usePreloading. Não foi adicionada instrumentação de debug. Os limites de arquivos/domínios passam. ADR-0013 e SoT registam as regras.

Gates:

- make check passou: estrutura, Go/tests/race, formatação/typecheck/lint, 12 testes unitários web e build (.runtime/preload-check.log).
- make integration passou com configuração PostgreSQL dedicada (.runtime/preload-integration.log); o contentor temporário foi removido depois.
- make android-check passou: unitários, lint e APKs (.runtime/preload-android-check.log).
- make android-device passou: 36 testes, 65,583s (.runtime/preload-device.log), incluindo a reprodução original no controlo real e os gates anteriores de player/offline/ecrã completo.
- Os quatro cenários específicos web passaram em desktop/mobile, incluindo falha, preferência, bloqueio móvel, regresso Wi-Fi e desativação (.runtime/preload-web-e2e-final-scoped.log).
- make e2e passou na repetição isolada: 48 passaram, 12 live opt-in não selecionados, 2,3 minutos (.runtime/preload-web-e2e-final.log).

APK instalado via ADB Wi-Fi com install -r e preservação de dados. O hash instalado coincide com artifacts/narto-studio-debug.apk. Após a instrumentação, a preferência pessoal preload permanece true.

Frontend recompilado e substituído com Compose apenas no serviço frontend, conservando backend/volumes. HTTPS narto.local.com serve o novo bundle principal; o offline-worker servido coincide byte a byte com o da imagem instalada. A compilação local e a Docker têm o mesmo inventário de assets, embora a ordem desse inventário gere versões diferentes do worker. Verificação feita com a CA Bindnet, sem desativar TLS.

A primeira execução completa web teve interferência de dois processos Playwright nos mesmos arquivos de resultados. A repetição completa usa uma única sessão, sem enfraquecer checks ou alterar a aplicação por essa falha do teste.
