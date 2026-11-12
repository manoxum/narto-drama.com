# Verificação — gestos verticais de episódios

Data: 2026-10-19. Referência: ADR-0017.

## Resultado

Web mobile e Android passam a interpretar deslizar para cima como próximo episódio e para baixo como anterior sobre a área do vídeo, fora e dentro da tela cheia. A navegação respeita as extremidades e a preferência de reprodução contínua não impede gestos manuais. Controlos continuam acessíveis.

A revisão final manteve o reconhecimento separado da composição do player. Na web, a transferência de captura do elemento video para a superfície não cancela o gesto; perdas efetivas de captura removem o ponteiro para permitir o gesto seguinte. A expansão ao viewport mantém o DOM nos navegadores sem fullscreen de elementos. No Android, a mesma SwipePlayerView acompanha a janela FullscreenSession existente.

## Gates executados

- `make check`: aprovado, incluindo estrutura, Go/race com PostgreSQL de teste, Prettier, TypeScript, ESLint, 27 testes Vitest e build. Após a revisão final dos eventos, TypeScript, ESLint e build foram repetidos com sucesso.
- `make integration`: aprovado contra PostgreSQL 18 dedicado e temporário, ligado apenas ao loopback. O contentor temporário foi encerrado; volumes da aplicação foram preservados.
- `make e2e`: 57 aprovados, 29 ignorados por configuração (26 fluxos reais opcionais e 3 casos de gesto exclusivos do projeto mobile).
- `playwright test e2e/playback/swipe.spec.ts --project mobile`: 3 aprovados após o refinamento final. Inclui primeiro/último episódio, ida/volta, fullscreen nativo/expandido, Escape, ignorar rato/controlos/arrastos curtos/horizontais, múltiplos dedos, cancelamento e perda de captura.
- `make android-check`: aprovado, com 51 testes JVM, lint e geração dos APKs de debug/instrumentação, incluindo EpisodeSwipeViewTest atualizado.
- Estrutura e `git diff --check`: aprovados.

## Pendências de ambiente

`adb devices` não apresentou dispositivos. EpisodeSwipeViewTest foi compilado e incluído em `make android-device`, mas a execução instrumentada e a validação física do gesto permanecem pendentes. Os fluxos reais opt-in não foram ativados; os E2E acima usam mídia/rotas determinísticas.

Logs locais: `.runtime/swipe-check.log`, `.runtime/swipe-integration.log`, `.runtime/swipe-e2e.log`, `.runtime/swipe-e2e-targeted.log`, `.runtime/swipe-android-check.log` e `.runtime/swipe-final-build.log`.
