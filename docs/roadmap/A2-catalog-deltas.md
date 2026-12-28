# A2 · Catalog refresh differences (PX15)

Baseline: ci.248. Source summary already showed TV/radio/movie/series counts and last successful catalog time.
The full index replaced source rows transactionally but did not preserve changes between snapshots.
Before replacement, capture prior metadata in a transaction-scoped SQLite temporary table with indexed ID.
Calculate exact additions, removals, and metadata changes by ID in SQL; save summary within the same transaction.
Fully invalid or interrupted refresh rolls back, preserving previous healthy catalog and its previous diff.
Partial movie/series update preserves other kinds and marks the summary as partial.
No additional stream URL or credential is stored; changed stream addresses and actual playback are not measured.
Reporting is in existing source health/report screen, no duplicate menu. Migration 3 -> 4 adds one table only.
Verification: local Python SQL executed from Kotlin source plus 46 regressions; Android instrumentation includes
large existing index case, actual delta, source isolation, rollback, partial update and removal. CI required before release.
