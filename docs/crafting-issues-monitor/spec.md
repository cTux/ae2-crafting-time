# AE2 Crafting Issues Monitor

Status: in-progress

[Implementation PR](https://github.com/cTux/ae2-crafting-time/pull/802) · Awaiting review and merge.

Local verification covers builds, separate driver JARs and tests on all four
targets. Forge 1.20.1 with AE2 15.4.10 restored 100 entries after a full
client restart. The live scenario uses one actual blocked job and fills
the remaining rows with fixture data. The recipient test uses two simulated
viewers. A live multiplayer run and live runs on the other loaders remain
unverified.

Scope: [#801](https://github.com/cTux/ae2-crafting-time/issues/801) · [Reviewed plan](implementation-plan.md) · [Design](technical-design.md)

Place an AE2 Crafting Issues Monitor on your ME network to see recent crafting problems. You can inspect other players' jobs on that network if you can use the monitor. Existing TTC chat links stay private.

1. Each network remembers its newest 100 incidents across reloads, even without a controller or monitor. A continuous warning counts once. Recovery marks it resolved in place. A recurrence starts a new incident.
2. Open Latest to see ten rows at a time, newest first. Active and Resolved filter before paging. Show up to ten pages. Reset to the first page on filter change and clamp the page when the list shrinks. Explain an empty list.
3. Click a **+** row to highlight related providers for 15 seconds. A provider is a clue. The machine beside it might be the cause. Dim rows with no known location, center the **i** marker and ignore clicks on those rows. Explain stale targets without marking another block.
4. Reject requests after the monitor disconnects, changes networks or becomes inaccessible. Never show another grid's history. Only the player who clicks sees that highlight.
5. Ship ae2-crafting-issues-monitor separately for Forge and Fabric 1.20.1 and NeoForge 1.21.1 and 26.1.2. TTC works alone. No Flux Networks requirement or bundled test driver.
