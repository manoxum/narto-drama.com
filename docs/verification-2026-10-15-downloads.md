# Verificação — biblioteca offline Android

2026-10-15. Interface Android atualizada; APK instalado por ADB Wi-Fi com `install -r`, preservando os dados da aplicação. O SHA-256 do APK instalado coincide com `artifacts/narto-studio-debug.apk`.

Downloads apresenta resumo de quantidade disponível e tamanho da categoria selecionada, filtros Todos/Guardados/Temporários, agrupamento por série e cartões com número, tamanho, estado e ações compactas. Downloads concluídos têm reprodução; transferências incompletas têm animação e bytes recebidos. O pontinho verde preenchido distingue guardados e o azul contornado distingue temporários. Remover exige confirmação; cancelar conserva o arquivo. O estado vazio explica como começar e oferece Explorar séries. O menu conserva somente ícones com sublinhado da seleção.

DownloadLibrary faz leituras SQLite fora da thread da interface, agrega notificações e rejeita resultados antigos. Os cartões mantêm identidade durante o progresso, evitando saltos e reconstruções. A revisão delimitada separou carregamento, apresentação de cartão e composição da página. Os arquivos respeitam o limite de 200 linhas e o diretório offline respeita o limite de 20 arquivos. Ver ADR-0012.

O botão de continuação apresenta `Continuar · Ep. n` e o nome acessível `Reproduzir episódio n`, usando o alvo escolhido por ContinueEpisode. Conserva a retomada do incompleto e a seleção do próximo reproduzível após conclusão.

Gates concluídos:

- `make check`: passou, incluindo estrutura, Go, testes/race e compilação web (`.runtime/downloads-design-check.log`).
- `make integration`: passou num PostgreSQL dedicado; o contentor temporário foi removido após os testes (`.runtime/downloads-design-integration.log`).
- `make e2e`: 44 passaram; 12 testes live opt-in não selecionados (`.runtime/downloads-design-web-e2e.log`).
- `make android-check`: unitários, lint e compilação dos APKs (`.runtime/downloads-design-android-final.log`).
- `make android-device`: 35 passaram em 49,217 segundos (`.runtime/downloads-design-device-final.log`).

DownloadsScreenTest verifica agrupamento, resumo por filtro, reprodução somente quando disponível, progresso sem substituir cartões, confirmação/cancelamento/remoção, preservação de outro episódio e estado vazio. Usa SQLite/preferências privados e limpeza/remoção injetadas; não opera sobre downloads pessoais. DownloadSizeTest cobre decimais/unidades e ControlsTest verifica o número/callback da continuação. Os testes existentes de retenção, reprodução offline, recuperação e ecrã completo continuam verdes.

Capturas inspecionadas: `.runtime/downloads-modern.png`, `.runtime/downloads-empty-modern.png` e `.runtime/detail-controls.png`. A biblioteca e o botão Continuar foram verificados com fonte ampliada a 1,3. Os dados apresentados nas imagens são fixtures locais.
