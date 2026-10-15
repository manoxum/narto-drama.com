# ADR-0005 — Cached facets and explicit source metadata

Status: accepted, 2026-10-14.

The web and autonomous Android clients need combined genre, audio, year and release-state filtering without crawling the source on every selection. Free-text discovery and its typo-tolerant relevance ranking remain independent of those selections.

PostgreSQL migration v6 adds nullable release year, source views and source popularity, plus explicit audio/release-state values. Missing values stay unknown. Native SQLite v2 preserves identities, progress and follows, backfills an immutable discovery timestamp and stores optional metadata in the existing series JSON. Existing explicit title labels are interpreted on migration/read. Detail refresh enriches the cache through its normal TTL; selecting filters does not request every detail.

Genres combine with OR; different fields combine with AND. Unknown metadata has an explicit filter choice. Audio is dubbed, subtitled or original only when labelled, never inferred from absence. Completion is never inferred from episode count. Years come from an explicit year/title suffix or a structured TVSeries publication date.

Source popularity is an explicit popularity value or published rating count (engagement volume, not the rating score). Views require explicit source view counts / TVSeries WatchAction statistics. The source pages inspected on this date did not expose those metrics or reliable completion states. These orderings remain available, show a clear absence notice when no cached metrics exist, and put unknown values last. No local histories are presented as global popularity.

Sorts cover relevance, discovery recency in both directions, release year, popularity, views, episode count in both directions and title A–Z/Z–A. “Mais longos” explicitly means more episodes; total runtime is unavailable. Stable identity tie-breakers prevent pagination drift at equal values. Relevance still determines the matching candidate set when another sort is selected. Default personal views preserve activity/relevance order.

The API accepts only whitelisted values and bounded, parameterized filters. `/api/facets` reads distinct cached genres/years and metric availability. Filters are applied before pagination. Personal library filtering remains scoped to its authenticated browser profile. Web preferences are optional versioned localStorage; Android preferences are versioned validated JSON and survive process/activity recreation. Native ranking, filtering, facets and ordering run on the existing cancellable background queue.

Interfaces use a compact advanced-filter panel with draft/apply/cancel/reset, genre search and multiple selection. Android's catalog action remains icon-only with an accessible label. No additional source hosts, embedded scripts or third-party dependencies are introduced.

Migration execution keeps the existing transactional advisory lock and skips DDL once the latest catalog marker is committed. This avoids unnecessary table locks when independent processes open an already migrated store.

Catalog schema v7 records the source detail parser's metadata version separately from stream renewal. Existing cache entries are enriched on normal background/detail access once; genuinely unknown fields do not cause repeated fetches. Android invalidates only its old detail-metadata TTL keys once. The migration/startup invalidation preserves watch progress, follows and existing per-episode cache entries. Subsequent successful detail fetches use the normal episode-write/invalidation path, with per-episode JIT renewal on playback. Closing a web detail refreshes cached facets so newly learned years become selectable.
