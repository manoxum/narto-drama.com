# ADR 0004 — Android autónomo, emparelhamento e domínio local

Aceite em 2026-10-13.

O Android usa Kotlin, SQLite e Media3, com os contratos de extração, hosts e cache do adaptador Go. Evita dependência de um WebView ou do serviço Narto para o consumo da fonte. Fixtures partilhadas verificam que ambos os parsers interpretam os mesmos dados.

A integração opcional associa um dispositivo a um perfil web por QR curto e confirmação em dois ecrãs. Cada token é aleatório, cifrado no Android, persistido como hash no PostgreSQL e revogável. Histórico completo e tombstones de lista usam timestamps originais, merge transacional e repetível, sem transportar URLs assinadas.

`narto.local.com` é servido pelo nginx-ui EXISTENTE do Bindnet, com certificado emitido pela sua CA persistida e upstream privado via rede `wnet`. Não são alterados volumes persistentes nem o hotspot. DNS acrescenta uma zona concreta e preserva as restantes configurações. O Compose Narto não publica portas na integração; HTTPS é o ponto de acesso, com cookies Secure. O serviço e CA existentes são reaproveitados por APIs autenticadas.

A operação e os testes estão descritos em SoT/ANDROID.md, SoT/PAIRING.md e SoT/BINDNET.md. Android e web partilham a mesma geometria do ícone, sem dependência de recursos gerados fora do repositório.

A verificação real revelou que o DNS do router do telemóvel não conhecia o domínio local. O QR passa a suportar um hint RFC1918 configurado pelo servidor, aplicado exclusivamente à resolução do hostname emparelhado, sem alterar URL/SNI/validação TLS. O certificado público da CA existente fica incorporado no domain-config Android, limitado a narto.local.com; não é alterada a store global. Este fluxo foi validado com leitura de QR real, confirmação web e troca bidirecional por HTTPS.
