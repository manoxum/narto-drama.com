# ADR 0020 — Seleção de variantes públicas HLS

Aceite em 2026-10-24 após relato de “O formato deste vídeo ainda não é compatível” em Patrimônio Secreto(Dublado) no Android, com reprodução disponível na web.

O refresh-source publica uma ligação principal num host não aprovado e alternativas H.264 de 1080p, 720p e 540p em `multi_resolutions`, no host aprovado stream.narto-drama.com. As alternativas são manifestos HLS opacos `/e/m/`. A seleção Go/Kotlin exigia `.mp4` e descartava todas, classificando o episódio como incompatível antes de iniciar o leitor. Uma fixture sanitizada da renovação reproduziu a rejeição nas duas implementações; a alternativa pública de 720p respondeu HTTP 200 com manifesto HLS e CORS.

Os adaptadores selecionam a maior variante H.264/AVC até 720p, tanto MP4 como HLS reconhecido pela política existente. O formato acompanha o recurso selecionado, independentemente da flag da ligação principal. Candidatos cifrados, hosts não aprovados e formatos desconhecidos não ocultam uma variante inferior válida. As recusas de áudio separado, HTTPS, portas, credenciais e hosts mantêm-se. Não se ampliam hosts nem se modificam assinaturas.

O parser passa a v5 no backend e v8 no Android. O mecanismo existente expira decisões antigas de mídia/detalhe, sem substituir identidades, apagar histórico ou remover downloads. A política não promete disponibilidade de provedores nem suporte a formatos desconhecidos.

Regressões: fixture compartilhada Go/JVM para detalhe e renovação; matriz de formato, codec, resolução e endereços adversariais; renovação/cache em PostgreSQL com UID preservado; upgrade SQLite de política v7; E2E desktop/mobile com manifesto opaco e frames; reprodução real da série no Android e na web. O teste Android HlsVariantsTest amostra início, meio e fim, exige frames e progresso, e comunica apenas número do episódio/código de erro.
