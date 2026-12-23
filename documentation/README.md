# Developer documentation

Road Conquest's [project overview](../README.md) and [release notes](../RELEASE_NOTES.md) are at the repository root. The separate `docs/` directory is the public Cloudflare Pages deployment; keep developer-only material here instead.

## Android development and testing

- [Physical-device validation checklist](ANDROID_TEST_CHECKLIST.md)
- [Android lint triage](LINT_TRIAGE.md)
- [International compatibility and release criteria](INTERNATIONAL_SUPPORT.md)
- [Town completion and achievements](TOWN_COMPLETION.md)
- [Point economy](ECONOMY_BALANCE.md)
- [Backups and weekly challenges](BACKUP_AND_CHALLENGES.md)
- [Verified exploration and leaderboard security](LEADERBOARD_SECURITY.md)
- [Google Play VIP setup](PLAY_VIP_SETUP.md)

## Services and deployment

- [Service providers, fallbacks and limits](SERVICE_PROVIDERS.md)
- [Free operations services](FREE_SERVICES.md)
- [Community forum setup](COMMUNITY_FORUM.md)
- [Cloudflare Pages website setup](SITE_SETUP.md)
- [Account server setup](../server/README.md)
- [Server quota review](../server/QUOTA_REVIEW.md)
- [Map accuracy review](../server/maps/ACCURACY_REVIEW.md)
- [Map usage limits](../server/maps/USAGE_LIMITS.md)

## Developer tools and historical evidence

The [tools directory](../tools) contains the GPS replay scripts, release-startup and municipality checks, and replay fixtures used for manual or CI validation. The [allocation probes](../tools/probes) are optional local JDK benchmarks, not part of the active CI test suite. The server-specific build and verification tools remain in [server/tools](../server/tools).

Past resource, quota and map-capacity measurements are kept under [evidence](evidence/). These are historical snapshots, not current performance guarantees. Their recorded paths and baseline commit IDs refer to the repository as it existed at measurement time. In particular, the allocation probes previously lived directly under `tools/`.

Four one-off source-equality scripts (`check-lookup-sources.mjs`, `check-session-export-sources.mjs`, `check-overlay-buffer-sources.mjs` and `check-response-decoding-sources.mjs`) compared the exact source changes made in individual past reviews and are no longer valid as current checks. Their versions remain in Git history. The ongoing Android and server test suites are unchanged.
