# Verificação — refinamento visual Android

2026-10-15. APK instalado por ADB Wi-Fi 192.168.100.199:5555 com install -r, preservando dados. Alterações de interface limitadas ao Android.

Implementado: cantos de 8 dp em botões/player e 12 dp no menu; barra de seis ações sem molduras individuais, alvos de 48 dp e intervalo de 12 dp após o vídeo; carregamento/recuperação por animação acessível sobre o vídeo, sem labels persistentes; retry após falha; contagem única em Episódios · n; botão i superior direito com fatos do episódio atual (título, série, duração, posição, resolução, tamanho, offline, data do download, legendas e prazo de limpeza quando disponível).

OfflineStore guarda completed_at na conclusão, conserva-o em promoção/atualização e reinicia-o numa nova transferência. Registos antigos sem a data continuam legíveis e mostram Última atualização; não é inventada uma data de download. O painel não pede rede nem apresenta ligações assinadas. É fechado ao libertar o player. A camada de feedback acompanha PlayerView em ecrã completo e a espera entre episódios.

Gates concluídos:
- make check: passou (.runtime/player-clean-check.log).
- make integration: passou em PostgreSQL dedicado, removido após teste (.runtime/player-clean-integration.log).
- make e2e: 44 passaram; 12 live opt-in não selecionados (.runtime/player-clean-web-e2e.log).
- make android-check: unitários/lint/APKs passaram (.runtime/player-clean-complete-android-check.log).
- make android-device: 33 testes passaram, 46,037s (.runtime/player-clean-verified-device-gate.log).

PlaybackStatusTest cobre ausência de TextViews de estado e retry. PlayerLayoutTest cobre geometria a 320 dp/fonte 1,3, distância vídeo/controlos, localização do botão i e título/tamanho/data/estado apresentados. ControlsTest exige contagem única. OfflinePlaybackTest cobre persistência, data estável, legado sem data e nova conclusão. Fullscreen/AutoNextFullscreen, continuação e retenção continuam verdes.

As imagens do player e do painel i foram inspecionadas em .runtime/player-clean.png e .runtime/player-clean-info.png. A captura aguarda a renderização do diálogo, e o teste aguarda a janela acessível/visível. A animação inicial não é usada como evidência de layout. O APK instalado tem o mesmo SHA-256 do artefacto entregue.
