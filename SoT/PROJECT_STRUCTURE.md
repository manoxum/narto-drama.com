# Project structure
Production/test code belongs to named domains under `services/backend/internal` and `services/frontend/src`. Entry points only under cmd/main and src/main.tsx. Normative docs in SoT, decisions in adr, containers in docker, scripts under named domains. Each implementation/test file <=200 lines and each directory <=20 such files. Domain entry points compose their leaves, use named exports; no wildcard barrels. Go package APIs provide domain composition.

The autonomous Kotlin Android client lives in `services/android/app/src/{main,test,androidTest}` with named model/source/storage/pairing/playback/screen domains. `assets/brand` holds the canonical vector identity, `scripts/branding` renders shared web/Android variants. Gradle-generated `build`/`.gradle` trees are excluded from source gates. Bindnet's versioned site/provisioner belong to its own repo, never its persistent volumes.

`archive` é o domínio do arquivo partilhado; `archivepg`, `mediafetch` e `silo` são adaptadores de PostgreSQL, mídia pública e S3. Clientes compõem `offline` para downloads/cache e `playback` para leitura/recuperação/ecrã completo.
