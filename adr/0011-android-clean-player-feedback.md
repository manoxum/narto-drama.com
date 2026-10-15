# ADR 0011 — Feedback e informações do leitor Android

Aceite em 2026-10-15 por pedido explícito do utilizador; refina ADR-0009.

Botões partilhados usam raios de 8 dp; o player integrado usa 8 dp e o menu 12 dp. Os seis controlos do player partilham uma barra discreta com ripple individual sem molduras; alvos mínimos de 48 dp e nomes acessíveis permanecem. Um intervalo de 12 dp separa vídeo e controlos. A contagem de episódios aparece uma única vez no título Episódios · n, removendo a linha separada abaixo do título da série.

PlaybackStatus apresenta carregamento/recuperação com uma animação sobre o vídeo, sem labels persistentes nem mudança de altura do layout. Os nomes dos estados permanecem acessíveis. Uma interrupção definitiva mostra uma ação de retry com nome/tooltip explícito. A camada está em PlayerView.overlayFrameLayout e acompanha o leitor ao mover-se para a janela imersiva; a espera entre episódios usa o mesmo indicador. Não existem spinners concorrentes do Media3.

O botão i no canto superior direito do cabeçalho abre EpisodeInfo. Mostra título do episódio/série, posição, duração, resolução quando conhecida, tamanho, estado offline, data de conclusão do download, legendas e prazo de limpeza temporária quando aplicável. Todos os valores provêm do leitor e dos metadados privados; não há pedidos de rede nem URLs temporárias no diálogo. Fechar/libertar o leitor fecha também o diálogo.

OfflineStore acrescenta completed_at com leitura retrocompatível. A conclusão grava a data uma vez; promoção/atualizações não a mudam. Um novo download após remoção reinicia a data. Registos anteriores sem data de conclusão mostram Última atualização em vez de inventar uma data de download.

Testes de instrumentação verificam feedback sem TextViews de estado, retry, contagem única, seis ações na mesma fila com 320 dp/fonte 1,3, espaço entre vídeo/controlos, posição do botão i, conteúdo do diálogo e estabilidade da data de download. Fullscreen/AutoNextFullscreen continuam a exigir a mesma janela e posição durante trocas.
