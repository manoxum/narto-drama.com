# ADR 0008 — Pré-carregamento, arquivo partilhado e acesso offline

Aceite em 2026-10-14 por pedido explícito do utilizador. Substitui a exclusão anterior de armazenamento de mídia nos ADRs/SoT.

O servidor conserva os episódios públicos assistidos ou solicitados para download em Silo (`docker.io/pgsty/silo:latest`), num bucket privado. PostgreSQL mantém a identidade do episódio, estado da tarefa, tamanho e inventário de objetos. Um episódio tem um único arquivo partilhado entre perfis; a retenção máxima de 60 dias começa na conclusão e não é estendida pelas leituras. Objetos expirados são recusados imediatamente e removidos pelo trabalhador de limpeza. Volumes PostgreSQL/Silo sobrevivem a rebuilds e reinícios.

O trabalhador resolve somente episódios do catálogo e obtém recursos HTTPS em hosts de mídia aprovados. Valida redirecionamentos, playlists e segmentos, limita duração/tamanho/número de recursos e concorrência, e recusa cifragem e DRM. Não aceita URLs do cliente nem executa ffmpeg/scripts de terceiros. HLS é materializado com referências relativas a objetos próprios; a API serve apenas objetos concluídos do inventário, com suporte a Range. Erros e métricas não incluem URLs assinadas.

A web guarda os ficheiros de vídeo, playlists e segmentos em IndexedDB, com metadados suficientes para voltar a abrir a série offline. Downloads explícitos são preservados até remoção pelo utilizador; os episódios pré-carregados usam armazenamento temporário limitado e limpeza. Um service worker guarda o shell e metadados para permitir reabrir a aplicação sem rede. A reprodução usa primeiro o download local, depois o arquivo partilhado, depois a fonte. O servidor recebe trabalhos de cache ao assistir ou pedir download; o cliente não necessita aguardar o trabalho para reproduzir a fonte.

Android mantém a autonomia: Media3 guarda mídia localmente e trabalhos de download persistentes permitem acesso sem servidor. A reprodução lê o cache antes da rede. O catálogo e o histórico continuam na base local. Downloads explícitos são distintos do pré-carregamento temporário.

Ao reproduzir, cada cliente prepara o episódio atual e os cinco seguintes, por ordem, sem competir com cinco transferências simultâneas. Só redes Wi-Fi permitem pré-carregamento automático; pedidos manuais são explícitos. No Android, a política verifica o transporte Wi-Fi. Na web, browsers que não expõem o tipo de ligação exigem confirmação de Wi-Fi no controlo do leitor, e uma ligação identificada como móvel bloqueia o automatismo.

Ecrã completo reutiliza o mesmo leitor/posição/velocidade. Web usa Fullscreen API e Android usa uma janela imersiva nativa, com saída pelo botão ou Back. Falhas de disponibilidade/espaço são visíveis e não removem downloads explícitos silenciosamente.

A versão dublada possui áudio em playlists distintas. O arquivo conserva uma representação de vídeo até 720p/3 Mbps e o áudio do grupo/default correspondente, com playlists próprias e nomes de recursos sem colisões. Android persiste os StreamKeys escolhidos e filtra tanto o download como a reprodução; browsers materializam recursivamente as playlists em URLs Blob. A perda de ligação retoma o arquivo local concluído imediatamente. A CSP inclui blob em connect-src somente para esses recursos locais.
