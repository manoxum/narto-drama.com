# ADR-0017 — Navegação vertical entre episódios no mobile

Data: 2026-10-19. Estado: aceite.

## Decisão

No player web com toque e no Android, deslizar sobre o vídeo para cima abre o próximo episódio; para baixo abre o anterior. O gesto usa a mesma seleção dos botões existentes, respeita os limites da série e funciona independentemente da reprodução contínua. A troca conserva a sessão de tela cheia e o fluxo existente de gravação de progresso/libertação da mídia anterior.

O reconhecimento exige deslocamento mínimo de 56 CSS px na web/56 dp no Android e predominância vertical de 1,5 vezes o deslocamento horizontal. Uma intenção horizontal inicial bloqueia a troca. Toques, arrastos curtos, cancelamentos e múltiplos dedos não navegam. Cada gesto concluído causa no máximo uma troca. Estado transitório permanece fora do ciclo de renderização React.

A superfície do vídeo recebe o gesto; listas e controlos externos conservam a rolagem/interação. A web reserva os últimos 48 CSS px do vídeo aos controlos nativos e usa `touch-action: pan-x pinch-zoom`. O Android usa uma especialização de PlayerView que interceta arrastos verticais e deixa botões e TimeBar entregues ao Media3, incluindo quando a mesma view muda para a janela imersiva.

Na web, navegadores sem Fullscreen API para elementos usam a expansão do diálogo ao viewport. Isso conserva o DOM e os gestos da aplicação em vez de abrir o player nativo isolado. O botão de sair e Escape restauram a apresentação normal; navegadores compatíveis continuam a usar a Fullscreen API.

## Validação

Vitest e JUnit cobrem direção, distância, predominância, intenção horizontal, cancelamento e consumo único. Playwright envia toques reais por CDP no projeto mobile e cobre ida/volta, primeiro/último episódio, cancelamento, vários dedos e continuidade em fullscreen nativo e expandido. EpisodeSwipeViewTest cobre dispatch/interceção do Media3 e navegação nas duas apresentações; execução requer um dispositivo Android autorizado.
