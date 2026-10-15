# ADR 0012 — Biblioteca offline Android

Aceite em 2026-10-15 por pedido explícito do utilizador.

DownloadsScreen apresenta uma biblioteca local com resumo de disponibilidade/tamanho, filtros Todos/Guardados/Temporários, títulos de série agrupados e cartões compactos por episódio. Os cartões apresentam número, tamanho, estado e ações com alvos mínimos de 48 dp. A reprodução está disponível apenas para arquivos concluídos e não expirados; transferências mostram progresso indeterminado e bytes recebidos, sem inventar percentagens. Cores/nomes distinguem guardados definitivos, temporários, fila, pausa e falha.

DownloadLibrary lê metadados privados e títulos SQLite fora da thread de interface. Coalesce notificações de progresso, rejeita resultados antigos e encerra trabalho/observação ao desmontar a página. Os cartões conservam identidade enquanto o progresso muda; ordenar por título/número evita reordenação a cada atualização. Disponibilidade é revalidada ao tocar Assistir. O estado vazio oferece acesso à descoberta; filtros vazios oferecem Ver todos.

Remover usa um ícone discreto e confirmação. A eliminação conserva o domínio Downloads existente, cancelando o trabalho/arquivo escolhido; cancelar a confirmação conserva os dados. A apresentação não descarrega capas nem mídia e pode funcionar sem rede. A retenção de temporários continua em ADR-0010 e os downloads definitivos são preservados.

OfflineStore permite namespace privado para composição/testes, usando offline-downloads por padrão. As fixtures usam preferências/SQLite isolados e remoção/limpeza injetadas; testes de apresentação não operam sobre arquivos pessoais.

Continuar identifica o alvo no texto Continuar · Ep. n e no nome acessível Reproduzir episódio n. O número provém de ContinueEpisode, conservando retomada do incompleto/próximo reproduzível após conclusão.
