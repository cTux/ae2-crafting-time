# Issue history and monitor design

[Scope and status](spec.md) · [Implementation](implementation-plan.md)

## Server ownership

Observe the delayed, blocked and no-space sets in DelayedNotificationServer before notification preferences or owner lookup. Track each CPU job, output and reason once per continuous episode. Close missing episodes on reconciliation and clear live state at job end. Keep active identities after history eviction so polling can't reinsert them. Store immutable ID, start tick, output, reason, resolution and bounded dimension/position hints. Never expose owner or coordinates in list results.

Use a grid-local history. GridNetworkIds returns an empty key without a controller. Never use that as a shared bucket. Persist with AE2 grid storage on 1.20.1 and node data on newer AE2. Retain history on the owning component after a split, avoid copying to both sides, and deduplicate by incident ID on restore. Keep the newest 100. Treat absent data as empty. Skip malformed entries. Leave legacy timing saves unchanged. A server option controls collection and access.

AE2 15.4.10 on Forge still exposes the legacy grid callbacks but calls
`saveNodeData` and `addNode(node, tag)` instead. Implement both signatures on
1.20.1. Only the pivot writes the bounded history. Reload closes old episodes
and normal warning detection records any ongoing fault again.

## Public API and packets

TTC exposes server queries for a filtered row window and highlight by incident ID. Resolve a live monitor session on the server, including player, range, block, permission and original grid. Never trust client grid IDs or positions. Validate again on click. Require a loaded related provider on the same grid in the player's dimension. Reuse the highlight sender and keep ProviderLocateServer's owner checks. Fail closed on invalid requests.

Separate Gradle modules own the block, grid node, screen, input and driver. Send only bounded rows and scroll offsets. Draw up to ten rows below the hourglass, warning and check tabs. Only rows with a saved location respond to hover and clicks. Reject clicks on information rows on the server too. Localize labels in English and Ukrainian.

## Evidence

StandardAe2Scenario already observes rendered highlight edges and beams. It doesn't open this block or verify visible rows. A separate driver must exercise the actual monitor menu in a disposable world. Use server assertions for persistence and authorization and screenshots for visible UI.
