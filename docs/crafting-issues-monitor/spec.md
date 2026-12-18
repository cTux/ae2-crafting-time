# AE2 Crafting Issues Monitor

Status: ready-to-implement

Scope: [#801](https://github.com/cTux/ae2-crafting-time/issues/801) · [Reviewed plan](implementation-plan.md) · [Design](technical-design.md)

Place an AE2 Crafting Issues Monitor on your ME network to see recent crafting problems. You can inspect other players' jobs on that network if you can use the monitor. Existing TTC chat links stay private.

1. Each network remembers its newest 100 incidents across reloads, even without a controller or monitor. A continuous warning counts once. Recovery marks it resolved in place. A recurrence starts a new incident.
2. Open Latest to see ten rows at a time, newest first. Active and Resolved filter before paging. Show up to ten pages. Reset to the first page on filter change and clamp the page when the list shrinks. Explain an empty list.
3. Click a row to highlight related providers for TTC's usual 15 seconds. A provider is a clue. The machine beside it might be the cause. Explain missing or stale targets without marking another block.
4. Reject requests after the monitor disconnects, changes networks or becomes inaccessible. Never show another grid's history.
5. Ship ae2-crafting-issues-monitor separately for Forge and Fabric 1.20.1 and NeoForge 1.21.1 and 26.1.2. TTC works alone. No Flux Networks requirement or bundled test driver.
