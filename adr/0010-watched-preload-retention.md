# ADR 0010 — Expiração de pré-carregamentos assistidos

Aceite em 2026-10-14 por pedido explícito do utilizador; complementa ADR-0008.

Android e web eliminam automaticamente arquivos locais temporários 48 horas após o episódio ser considerado assistido (fim ou progresso ≥95%, alinhado com o histórico). A primeira conclusão fixa o prazo; releituras e novas escritas de progresso não o estendem. Downloads definitivos e pré-carregamentos ainda não assistidos não expiram por essa regra. Promover um pré-carregamento a download definitivo preserva o arquivo. Limites de espaço/LRU para temporários continuam aplicáveis.

No Android, OfflineStore conserva watched_at entre atualizações do download. WorkManager agenda limpeza sem restrição de rede após 48 horas, com tarefa periódica horária e limpeza no arranque/ao libertar o leitor. A eliminação física passa pela mesma fila serial de Downloads usada para pedidos/remoções; não concorre com promoção manual e não apaga o episódio ativo. Trabalhos cancelados não podem ressuscitar metadados removidos. Mudar de janela de pré-carregamento não elimina imediatamente episódios anteriores. O sistema pode adiar trabalhos em suspensão; a limpeza é retomada quando permite execução.

Na web, IndexedDB v2 acrescenta um registo de conclusão independente do estado da transferência. A migração conserva os stores/Blobs existentes. A conclusão é persistida mesmo quando o servidor está inacessível; downloads concluídos depois dela herdam a data. Eliminação verifica prazo e pinned dentro da mesma transação que remove metadados e Blobs. Limpeza ocorre no arranque, ao ler downloads/reprodução, ao voltar ao navegador e a cada minuto enquanto executa. Navegadores fechados/suspensos limpam ao retomar; URLs Blob de um vídeo já aberto continuam válidos.

O arquivo partilhado no Silo conserva a política de até 60 dias e é independente da duração do pré-carregamento local. Nenhum download manual é removido por idade. Os testes verificam o instante de fronteira das 48 horas, preservação manual, promoção, ausência de extensão do prazo, remoção física e migração/registro de conclusão offline.
