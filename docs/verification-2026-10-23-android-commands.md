# Verificação dos comandos Android — 2026-10-23

`make android-connect-wifi` verificou e guardou o transporte Wi-Fi existente do TCL T774H. `make android-install` recompilou o APK atual e terminou com `Success`; `make android-adb ARGS='shell pm path studio.narto.android'` confirmou a instalação pelo transporte guardado. Uma escolha explícita inexistente falhou sem usar o telefone disponível. A preferência permaneceu em `.runtime/android-device.json`, ignorada pelo Git.

28 testes Python passaram, incluindo seleção de zero/um/vários dispositivos, offline/unauthorized, precedência de variáveis/preferência, reconexão, identidade alterada, gravação atómica/0600, TCP/IP/repetição limitada e compilação obrigatória antes de instalar. A troca efetiva USB→Wi-Fi foi exercitada com ADB simulado; a verificação física usou o transporte Wi-Fi já ativo.

`make check` passou: limites estruturais, testes Python, Go/vet/race/build e formatação/tipos/lint/testes/build web. `make integration` passou contra PostgreSQL 18 temporário, isolado do banco da aplicação; o container de teste foi removido ao terminar. `make android-check` passou (testes JVM, lint e APKs).

`make android-device` usou automaticamente o Wi-Fi guardado, instalou os dois APKs com `Success` e executou 46 testes: 45 passaram e CatalogBackTest falhou com `Missing catalog destination: Explorar catálogo`. O gate permaneceu vermelho; nenhuma asserção foi alterada.

`make e2e` não passou: a primeira execução perdeu o servidor web; a segunda iniciou um novo servidor e passou fluxos de catálogo/pesquisa/filtros/emparelhamento, mas apresentou falhas no checkbox Reprodução contínua (span intercepta o clique), PiP/fullscreen/legendas, offline e descodificação HEVC. A segunda execução foi interrompida após confirmar essas falhas, fora do escopo dos comandos ADB. O gate completo continua pendente; nenhuma asserção/configuração foi alterada para o tornar verde.

Instalação USB adicional concluída: após o utilizador ativar e autorizar Depuração USB, o Samsung SM-A165F apareceu como `RFGL22620RL`. `make android-install ADB_SERIAL=RFGL22620RL` recompilou o APK atual e terminou com `Success`. A consulta `pm path studio.narto.android` confirmou o pacote no Samsung. A seleção explícita USB conservou a preferência Wi-Fi do TCL para as próximas execuções sem serial.
