# ADR 0006 — HLS público de Meu Dom da Riqueza

Aceite em 2026-10-14 após reproduzir HTTP 502 no episódio 1 de `meu-dom-da-riqueza`.

O HTML e a renovação pública oferecem `play_url` em `stream.narto-drama.com`, com `direct_play_is_hls=true`. A lista permitida dos clientes Go/Kotlin não incluía esse domínio; ambos rejeitavam os 40 episódios. O endereço direto alternativo usa hosts externos mydramawave sem CORS e permanece fora da lista permitida.

O manifesto público, o submanifesto e o primeiro segmento foram verificados: HTTP 200 para HLS, HTTP 206 para Range do segmento MP4, CORS `*`, todos no mesmo host e sem EXT-X-KEY. Adicionar somente `stream.narto-drama.com` aos defaults Go, Kotlin, Compose e exemplo de ambiente. Não admitir o domínio pai narto-drama.com nem os hosts alternativos; nenhuma autorização, assinatura ou script da fonte é alterado.

O fingerprint existente muda com os hosts aprovados. A abertura web verifica também a política do detalhe e renova os episódios interpretados pela política antiga. No Android, uma alteração da política expira os links e os timestamps de detalhe uma única vez, para não manter botões indisponíveis durante o TTL de seis horas. Catálogo, identidade dos episódios, pesquisa, lista e histórico permanecem guardados.

O teste real no telefone revelou uma segunda diferença: com `NartoStudioAndroid/0.1`, a fonte oferece URLs diretas mydramawave. O Android passa a identificar o mesmo produto com o User-Agent do adaptador Go, solicitando a mesma representação pública com CDN/CORS. No mesmo aparelho, o contrato de detalhe/renovação antes rejeitado e a reprodução com recriação do ecrã passaram após mudar apenas esse cabeçalho. A política Android v5 invalida uma única vez os detalhes obtidos pela identificação anterior. Nenhum host alternativo, cookie, script ou endpoint de autorização é necessário.

Uma fixture sintética partilhada verifica o fallback HLS público nos detalhes e na renovação Go/Kotlin, sem gravar endereços assinados. A integração HTTP/PostgreSQL cobre renovação única e preservação de UID. A instrumentação Android cobre invalidação única/preservação de histórico; os testes reais web e Android verificam reprodução e continuidade.

A validação final usa `meu-dom-da-riqueza-dublado`, conforme solicitado: episódios 1, 2 e 40 na web desktop/mobile e contrato/reprodução/histórico no Android real.
