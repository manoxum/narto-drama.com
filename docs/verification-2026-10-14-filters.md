# Advanced catalog browsing — 2026-10-14

Implemented in the web and autonomous Android clients: multiple genres, explicit audio/dubbing, release year and completed/ongoing/unknown state; relevance, discovery recency, release year, source popularity/views, episode-count length, alphabetical and reverse sorts. OR within genres, AND across fields. Pagination follows filtering and ordering. Free-text candidate ranking remains typo/accent tolerant with explicit sorts applied to those candidates.

The web uses a responsive draft/apply/cancel panel, searchable genre choices, active chips, an accessible portal dialog and stored validated preferences. Android exposes an icon-only catalog action, a compact filter/sort panel and searchable multiple-choice genre dialog. Native ranking/filtering/facets remain on the replaceable background queue, and preferences survive recreation/restart.

Source inspection covered public catalog, detail/watch and source-owned provider section responses without executing scripts. Genre/dubbing labels and an explicit 2025 title year were observed. Reliable completion states, popularity and view metrics were absent in the inspected responses. Nullable fields and notices preserve this distinction; episode counts never imply completion. Synthetic shared metadata fixtures exercise explicit fields that the live source may omit. Popularity supports an explicit source value or rating count, not the rating score or private local watch histories.

PostgreSQL v6 adds metadata/indexes; v7 privately versions detail metadata for lazy/background enrichment of existing caches. Native SQLite v2 preserves identities/relations and backfills an immutable discovery timestamp. At native startup, old detail TTL keys are invalidated once, without clearing episode cache entries or history; the next successful detail fetch follows the normal episode refresh and JIT-renewal behavior. Web detail closure refreshes facets after enrichment. Already-current catalog migrations skip redundant DDL under the same transactional advisory lock.

## Completed gates

- `TEST_DATABASE_URL=… make check`: structure, Go formatting/vet/unit/integration/race/build, web format/TypeScript/ESLint/Vitest/production build passed. Evidence: `.runtime/filters/check-complete.log`.
- `make integration` with the dedicated PostgreSQL test database passed, including combined filters, unknown values, ranked search plus sorting, deterministic pagination, metadata merging, identity preservation, parser-version cache renewal and unchanged profile isolation. Evidence: `.runtime/filters/integration-ready.log`.
- `make e2e`: 22 passed; 10 source/domain live opt-in cases skipped. Both desktop and mobile projects covered filter request composition, preferences, cancel/reset, genre search, viewport containment and keyboard/focus handling, plus existing catalog/list/pairing/player flows. Evidence: `.runtime/filters/e2e-ready.log`.
- `make android-check`: 17 JVM tests passed; Android lint, application APK and instrumentation APK builds passed. Evidence: `.runtime/filters/android-ready.log` and Gradle XML reports.
- Live browser playback after metadata enrichment: episodes 1, 2 and 59 of the reported Mudar pro Interior title advanced time and decoded video frames in desktop and mobile projects (2 passed). Evidence: `.runtime/filters/playback-live.log`.
- OpenAPI YAML parsed successfully; filter/facet contracts present. No dependencies or allowed source/media hosts changed.

## Deployment and data preservation

Updated only the existing Narto backend/frontend services; PostgreSQL volumes and Bindnet DNS/certificates/hotspot were preserved. A consistent protected pre-upgrade dump (validated with `pg_restore --list`) is `.runtime/filters/pre-filters.dump`. Identity snapshots confirmed all 107,653 existing `(table,id,sid,uid)` records across series, episodes, watch progress and library entries remained present after deployment; normal background crawling added new records.

Real HTTPS smoke with normal TLS verification passed: `Mudar pro Interior, Casar com um Bilionário!` enriched to year 2025 and retained 59 episodes; year+length and dubbed+Romance+alphabetical queries worked; facets included the learned year; invalid sort returned 400. At that snapshot the dubbed Romance filter matched 146 titles. Source-wide popularity/views remained unavailable and were reported as such. Actual production-browser smoke also passed in desktop and 393px mobile viewports against HTTPS with normal certificate verification: combined dubbing/genre filters, length ordering, learned-year selection, visible apply controls and no horizontal overflow. Screenshots were inspected. Evidence: `.runtime/filters/browser-production.log` and `production-filters-*.png`. Both production services passed health checks. The legacy development API was rebuilt and restored for the Vite proxy as well.

## Android delivery and pending physical checks

`artifacts/narto-studio-debug.apk` and its SHA-256 are updated. `artifacts/narto-studio-androidTest.apk` and checksum are also ready. No ADB/device operations were attempted in this task: the user explicitly disconnected the phone and asked to continue without waiting.

The prepared device gate adds native filter/spinner/genre behavior, actual SQLite-v1 upgrade with preserved IDs/progress/follows, and one-time metadata-cache TTL invalidation checks. These device tests were compiled, not executed. Existing real phone playback/pairing tests also remain for the next connected-device session. Use `make android-device` after reconnection; its APK replacement preserves app data.
