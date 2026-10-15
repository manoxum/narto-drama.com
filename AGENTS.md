# Narto Studio — normative root
Adapted from `/home/zootakuxy/workspace/wharnex/AGENTS.md` and its SoT, 2026-10-13.

1. Authority: AGENTS.md > SoT > SECURITY.md > schemas/tests > implementation > prose.
2. Go domain and application code must not depend on HTTP transport. Source and PostgreSQL are adapters. React composes named domain entry points.
3. Implementation and test files have a hard 200-line limit. Domain directories have at most 20 implementation/test files. Entry points/build config are root exceptions. No catch-all helpers.
4. Every behavior needs tests at the lowest useful layer. Finish with a scoped refactoring pass; never weaken checks to obtain green gates.
5. All PostgreSQL tables have identity bigint `id`, immutable unique text `sid`, immutable unique UUID `uid`. Relationships use numeric IDs; APIs use SID/UID only. Upserts preserve identity. Migrations are transactional and locked.
6. New web UI uses React, TypeScript and Tailwind CSS. Custom CSS is reserved for theme tokens, global base and effects utilities cannot express. The autonomous Android client uses native Kotlin views and Media3; it follows the same named-domain, file-size, security and behavioral-test rules. See ADR-0004.
7. Never log credentials or signed media URLs. Source HTML is untrusted: parse data, never execute/embed scripts. Remote fetches are restricted to named source hosts, bounded and rate limited. Do not defeat authentication, CAPTCHA, DRM or paywalls.
8. Preserve database volumes on rebuild/restart. No destructive cleanup in build targets. Local defaults bind loopback.
9. Update SoT/ADR with architecture and security changes. Run `make check`, integration and E2E gates before completion; report unavailable gates.
10. Wharnex-specific planner, Desktop, sandbox and protocol rules are intentionally not imported: this application has no such capabilities.
