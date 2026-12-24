# Monitor implementation plan

[Scope and status](spec.md) · [Design](technical-design.md)

For criterion 4 open the same grid with two authorized players. Verify only the requesting connection receives the highlight.

1. For criterion 1 add shared Java history tests for 0, 1, 10, 11, 100 and 101 entries, concurrent jobs, duplicate polls, eviction while live, recovery and recurrence. Implement the tracker and connect DelayedNotificationServer. Test save/load, old saves, malformed data, separate controllerless grids, split and reconnect under both AE2 storage APIs.
2. For criteria 2–4 test filtering, page clamps, disabled collection, stale IDs, permissions, wrong grid, missing blocks and valid highlights. Add the TTC API, option, translations, GuideME and wiki guidance. Keep private locate paths unchanged.
3. For criteria 2–5 build separate monitor modules on all four targets. Register the block and node, menu, packets, recipes, assets and screen. Check packet bounds, translations and artifact separation. Update docs/dependencies.md.
4. For criteria 1–5 build an independent opt-in test driver. In CodexVM use marked disposable fixtures, actual AE2 crafting faults, a second network and real row clicks. Capture empty, full, oldest rows, filtered, unavailable and in-world highlight states in English. Verify reload and access changes via structured results. Check screenshot bounds and client shutdown.
5. After PR creation verify shared line and branch coverage, loader boundary tests, JAR contents, smoke evidence and CI independently. Require all checks and merge before marking finished.
