# Android: avanço automático e contador em ecrã completo

2026-10-15. Instalado no TCL T774H por ADB Wi-Fi (`192.168.100.199:5555`), com `install -r`, sem desinstalação nem limpeza dos dados pessoais.

O avanço automático conserva a janela imersiva e os controlos voltam a ocultar-se sem toque. O controlador mostra EPISÓDIO x / n, atualiza ao avançar, acompanha a ocultação das ações e não duplica o cabeçalho do player integrado. Em pausa, os controlos continuam disponíveis.

## Diagnóstico e regressão

O teste existente AutoNextFullscreenTest foi ampliado antes da correção. O comando `bash .runtime/run-fullscreen-test.sh studio.narto.android.playback.AutoNextFullscreenTest .runtime/fullscreen-red-device.log` reproduziu a falha em 7 segundos: `Controls stayed visible after automatic next`.

Durante a preparação, o controlador usa timeout zero. Se o próximo vídeo começar durante a animação de apresentação, o Media3 pode não reagendar a ocultação. Repor somente showTimeoutMs também falhou: a instrumentação confirmou reprodução ativa e timeout 2500, mas os controlos continuavam visíveis. A correção rearma o controlador visível no início da reprodução e quando a animação acaba, cobrindo ambas as ordens de eventos. Não abre um controlador oculto e mantém a pausa nativa. Instrumentação temporária de diagnóstico removida.

## Verificação

- `make check`: passou; evidência em `.runtime/fullscreen-check-final.log`.
- `make android-check`: testes JVM, lint, APK e APK de instrumentação passaram; `.runtime/fullscreen-android-verified.log`.
- Instrumentação por Wi-Fi: AutoNextFullscreenTest, FullscreenTest, PlayerLayoutTest e PlaybackStatusTest; `OK (5 tests)` em 27 segundos; `.runtime/fullscreen-device-verified.log`.
- A regressão termina um vídeo local, verifica a mesma janela no episódio 2, aguarda ocultação sem toque, revela os controlos e o contador atualizado, pausa, retoma e sai da janela imersiva.
- Captura do contador conferida visualmente: `.runtime/fullscreen-counter.png`.
- `make e2e`: 54 passaram, 26 testes opcionais ignorados; `.runtime/fullscreen-e2e.log`.
- `make integration`: indisponível sem TEST_DATABASE_URL. PostgreSQL local e Docker também não estavam ativos; `.runtime/fullscreen-integration.log`. Nenhuma alteração de banco nesta tarefa.
- Revisão final do escopo, limites estruturais e `git diff --check`: passaram. Alterações preexistentes preservadas.
