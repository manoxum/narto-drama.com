# Verificação — início por carrosséis e catálogo Android

2026-10-15. Âmbito: página inicial Android/web, adaptação das funções de catálogo observadas no Tomato e correção do regresso de Explorar. O utilizador excluiu uma nova área social. ADR-0014 e SoT registam a composição e os contratos.

As capturas autorizadas do Tomato foram feitas por USB e guardadas em `.runtime/tomato/`: `current.png`, `home-more.png`, `detail-top.png`, `detail-synopsis.png` e `detail-list-another.png`. A análise identificou cabeçalho compacto, capas horizontais/verticais por coleção, continuação/histórico e detalhes com sinopse/episódios/ordenação. Nenhuma ação social foi executada. O ADB foi depois transferido para Wi-Fi em `192.168.12.148:5555`.

Os dois clientes apresentam coleções de continuação, downloads manuais, temporários disponíveis, favoritos, histórico, recentes, áudio e estado/géneros conhecidos. Coleções vazias são omitidas e episódios offline da mesma série são agrupados. A continuação usa o último progresso e os episódios disponíveis; séries concluídas permanecem no histórico. Pesquisa/filtros conservam a apresentação dos resultados. Android mantém tabs somente com ícones/sublinhado, capas carregadas ao aparecer e listas de episódios com pontinhos de disponibilidade.

Detalhes Android incluem capa/metadados, continuação explícita, favorito, chooser de partilha, sinopse recolhível e lista/grelha com ordenação persistente. A partilha contém só o endereço público da série. Episódios inicialmente limitados a 24 expandem por ação explícita. Não houve alterações de retenção, hosts, autenticação ou volumes.

Explorar tinha sido representado como paginação do início, sem destino próprio nem tratamento no botão Voltar. CatalogNavigation separa os destinos; a seta e o dispatcher Android regressam ao início, incluindo pesquisa e tabs. O restauro migra a antiga paginação; filtros ficam guardados, mas não escondem a página inicial. Uma captura da aplicação real revelou ainda margens dependentes de um callback de insets que não chegava em todas as substituições de página neste aparelho. ScreenInsets agora aplica a margem base imediatamente e depois incorpora as barras quando recebe o callback.

A revisão delimitada separou projeção, cartões, carrosséis, capas, navegação e detalhes em módulos nomeados. Contagem e disponibilidade de episódios partilham políticas; DownloadsPanel e início web partilham uma subscrição IndexedDB. Os limites de arquivos/domínios passaram.

Gates concluídos:

- `make check`: estrutura, Go/vet/tests/race, formatação/typecheck/lint, 17 testes web e build (`.runtime/home-explore-check-final.log`).
- `make integration`: PostgreSQL dedicado, incluindo migração/identidade/biblioteca/filtros; o contentor temporário foi removido (`.runtime/home-tomato-integration.log`).
- `make e2e`: 50 passaram, 12 live opt-in não selecionados (`.runtime/home-tomato-web-e2e-final.log`). A presença de novos botões offline exigiu qualificar a correspondência exata do botão de gestão nos testes anteriores.
- Android: verificação final em curso.

HomeScreenTest usa SQLite/preferências isolados e verifica continuação, reprodução local, capas visíveis, carrossel/pesquisa e filtros persistidos sem esconder o início. DetailFeaturesTest verifica os detalhes com fonte ampliada a 1,3. CatalogNavigationTest cobre destinos/paginação/restauro; CatalogBackTest exercita a MainActivity real, margens e ambos os caminhos de regresso. O teste mantém o ecrã ligado durante a interação e aguarda foco da janela, sem alterar bloqueio/segurança do aparelho. Uma primeira execução completa teve 38 testes aprovados e uma falha de ciclo de vida no teste MainActivity; a execução isolada desse teste passou. A validação completa final permanece registada separadamente.

Capturas web desktop/mobile em `.runtime/home-web-*` foram inspecionadas. Capturas de fixtures Android em `.runtime/home-native-carousels.png` e `.runtime/detail-native-tomato.png`; os dados e capas dessas fixtures são sintéticos e uma das capturas contém sobreposição do relógio do sistema. A captura `.runtime/narto-home-current.png` é da aplicação real e foi usada para identificar o problema das margens.

Frontend recompilado e substituído apenas no serviço frontend com Compose; backend e volumes foram conservados. HTTPS foi validado com a CA Bindnet: bundle `index-KgO9jZ4y.js` e worker servido idêntico ao da imagem instalada (`.runtime/home-web-https-verified.log`). A instalação Android usa substituição com `adb install -r`, preservando histórico/downloads.
