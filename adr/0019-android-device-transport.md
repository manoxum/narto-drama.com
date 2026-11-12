# ADR-0019 — seleção ADB e preferência Wi-Fi local

Data: 2026-10-23. Estado: aceite.

Instalar/testar com ADB implícito falha com vários transportes, inclusive USB e Wi-Fi do mesmo telefone. Uma escolha arbitrária pode atingir outro dispositivo. Centralizamos seleção e conexão nos comandos Python de `scripts/android`, sem dependências externas.

A escolha explícita `ADB_SERIAL`/`ANDROID_SERIAL` prevalece. Sem ela, uma preferência Wi-Fi verificada prevalece sobre a seleção automática de um único dispositivo autorizado. Vários dispositivos sem preferência exigem serial explícito. Um destino escolhido/guardado indisponível nunca permite fallback silencioso. Instalação recompila o APK e usa `install -r`; falha de compilação impede instalar um APK antigo.

A troca USB→Wi-Fi exige autorização ADB existente, mesmo IPv4 de `wlan0`, `tcpip` com porta validada e confirmação de `ro.serialno` após conexão. Conexões Wi-Fi/TLS existentes não são reiniciadas. A preferência é JSON local ignorado, gravado atomicamente com 0600, sem segredos e sem avaliação de shell. Reconexão verifica identidade para recusar reutilização de IP; não constitui autenticação adicional ao ADB.

O modo TCP legado não cifra o transporte e expõe a porta no telefone: usar apenas rede de confiança e regressar a USB ao terminar. Não altera firewall, autorização RSA, bloqueio do ecrã nem pareamento TLS. Este comando não implementa pareamento por código. `make android-forget-device` só esquece a seleção e não encerra a escuta TCP. O servidor ADB do computador conserva o bind local padrão.

Referência do protocolo e seleção de transportes: [documentação oficial ADB](https://developer.android.com/tools/adb).

Instrumentação e emparelhamento recebem o mesmo serial; comandos externos ao projeto precisam de `-s`/`ANDROID_SERIAL` porque Make não altera o ambiente do terminal pai. Os testes Python exercitam seleção, identidade, reconexão, falhas limitadas e contrato de compilação/instalação, integrados em `make check`.
