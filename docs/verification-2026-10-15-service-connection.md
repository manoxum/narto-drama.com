# Recuperação da ligação ao serviço

Acesso HTTPS a `/api/health` e `/api/catalog` reproduziu HTTP 502. O nginx frontend usava o endereço antigo `10.90.8.9:8080`; DNS Docker e inspeção do backend indicavam `10.90.10.2:8080`, com saúde normal. Recarregar nginx restaurou o serviço.

A configuração passa a resolver o upstream dinamicamente através do DNS Docker, com zona partilhada e validade de cinco segundos. A imagem frontend foi reconstruída e instalada sem reiniciar PostgreSQL ou alterar volumes.

Regressão: `scripts/tests/proxy-dns.sh` inicia dois alvos com IPs distintos, verifica o proxy, para o alvo inicial e transfere o alias backend para o segundo endereço. A configuração anterior falha (`FAIL: proxy retained the old backend address`); a corrigida passa (`PASS: proxy recovered after backend address changed`). O teste não toca nos serviços da aplicação.

`make check` passou. `make integration` passou com PostgreSQL 18 efémero dedicado; a tentativa inicial pela porta publicada em loopback não tinha conectividade, pelo que a execução usou o endereço privado do container de teste. O container de teste foi removido.

Verificação após instalação: HTTPS com a CA Bindnet devolve HTTP 200 em `/api/health` e `/api/catalog`.

`make e2e` passou; os cenários live opt-in não foram ativados.
