# M8 independent Issues Monitor

[Scope and status](spec.md) · [M8 #825](https://github.com/cTux/ae2-crafting-time/issues/825)

Monitor 1.1.0 owns its existing block, entity, item, menu, screen and translations.
It requires AE2 and Core directly, with no Time or Guide runtime class linkage.
Preserve existing identifiers, behavior and M5 shared controls. Core remains the
single incident-history owner. Do not introduce another history store.

## Recipes and guide contribution

Keep the legacy `ae2issuesmonitor:monitor` guide recipe and its existing pattern
`QFQ / FBF / QFQ`: certus quartz corners, fluix dust edges, matching guide center.
Enable that route only when Guide's capability and applicable framework are
available, retaining native Fabric tagged-book matching. Evaluate availability
without linking Monitor classes to Guide classes.

Add `ae2issuesmonitor:monitor_without_guide` with the same corners/edges and a
vanilla `minecraft:comparator` center. A comparator avoids overlapping Fabric's
tagged vanilla guide book with a plain-book ingredient. Both routes yield one
existing Monitor item. Preserve loader/version ingredient and recipe syntax.
Document the comparator and guide routes in English/Ukrainian Guide content and
the Monitor recipe documentation before release.

Register actual Monitor capability/content through M7's internal contribution
contract without loading Guide classes. Verify navigation, search, recipes and
cross-links with Guide present and absent. Do not make Debug a dependency.
Pinned Forge/NeoForge AE2 requires GuideME transitively; minimal Monitor tests
retain upstream requirements while omitting the Guide addon. Monitor gains no
direct GuideME dependency, and no framework-free AE2 startup is claimed.

## Core diagnostics and private delivery

`NetworkDiagnostics` currently reads Core `IssueService` but calls Time's
`StatsNetwork`, highlight packet and command constants. Split that boundary:
Core validates and resolves incidents/providers; Monitor owns a bounded private
highlight transport and client registration. Reuse suitable shared rendering
primitives without importing Time's client/network bootstrap. Preserve the
historical diagnostic boundary for compatible callers where necessary.

`MonitorMenu` captures the original grid. Every filter, page and locate action
must verify owner identity, currently open menu, valid monitor and original grid.
Preserve `MonitorHost.canUse`: same dimension, nonspectator, distance under eight
blocks, same live block entity, permitted block interaction, ready/active node.
Recheck loaded provider position and current grid before sending any coordinates.
Do not trust a client-supplied grid, row ID or recipient. Keep coordinates and
incident identities server-side until an authorized private highlight is sent.

Treat `mayInteract` as block-interaction authority, not proof of an unrelated AE2
security permission. Preserve existing rules; validate any additional native
security requirement against the actual API before changing authority. Reject
stale menu/grid, removed block, moved player, inactive node and unavailable target.

## Preserve actual world storage

Keep `ae2issuesmonitor:monitor` and the existing block-entity/menu IDs. The monitor
entity saves its managed AE2 node in block-entity NBT. Incidents live in Core's
`IssueService` through AE2 grid storage under its existing prefixed entries; they
are not profiler SavedData or necessarily all owned by the monitor block.

Verify the M1 archive manifest and create a new disposable world copy. Preserve
its complete grid/chunk data, placed monitor and inventory items. Retain required
owners/frameworks for historical books. Never open/save the original archive or
remove an unresolved content owner before saving. A monitor item or profiler
SavedData transplant alone cannot establish incident migration.

Load the copied world with split Core and Monitor plus required content owners,
compare block/item identity, count, grid attachment and incident list, then stop
cleanly and start again. Repeat the comparison after the second start. Record
active-before-stop and expected resolved-after-restart behavior separately.
On any unexplained loss stop and retain evidence; restore a matching backup and
binaries before retrying. Keep source hashes unchanged.

## Driver and privacy evidence

Adapt the existing `ae2-crafting-issues-monitor/driver/.../MonitorScenario.java`
and target adapters to split Core/Monitor. Reuse its marked fixture, real craft,
latest-100/paging, unavailable-location and reload checks. Driver-only seeded
incidents can test capacity/UI deterministically; distinguish those from actual
craft-generated incidents and preserved historical records.

Use one persistent dedicated server and two distinct genuine player identities,
A and B, with only one rendered VM client running at a time. A opens/clicks and
sees its highlight; retain actual outbound channel/recipient observations.
Disconnect A, connect B, and prove no replay or leaked A highlight. B then opens
and requests its own highlight. Record both identities and connection phases
without publishing personal account information.

Additionally, while a genuine client is connected, create a controlled concurrent
server-side second-player fixture and observe the actual outgoing packet boundary
for both recipients. Assert the requester's payload and zero corresponding
payloads to the other player, including stale/denied requests. This is controlled
concurrent recipient evidence, not two simultaneous genuine clients or visual
proof for the fixture. If the fixture cannot observe the real transport boundary,
report that gate blocked rather than substituting only an in-memory callback test.

## Verification gates

Run all four targets on Java 17/17/21/25 using existing prepared clients,
dedicated provisioning, sealed graphs and source markers. Use the current VM
guard, bounded phases, exact processes and clean shutdown. One rendered client
at a time plus the dedicated server is the required lifecycle.

| Case | Required evidence |
| --- | --- |
| Minimal installation | AE2 + Core + Monitor and upstream libraries, no Time/Guide/Debug: actually craft comparator recipe, place, open and operate |
| Guide route | Guide-present old recipe plus actual Monitor chapter in English/Ukrainian; Guide-absent independent route and safe loading |
| History UI | Newest 100, all/active/resolved, ten-row pages, empty and oldest/newest boundaries, unavailable target |
| Reauthorization | After opening: grid replacement, monitor removal/inactivation, player movement and stale action rejection |
| Privacy | Sequential genuine A/B sessions on one persistent server plus concurrent controlled second-player outbound evidence as specified |
| Migration | Hash-verified M1 copied world, old block/item/grid incidents and two clean starts |
| Visual behavior | English/Ukrainian labels, icons, tooltips, paging and actual hit testing; review screenshots |
| Dedicated/packaging | Side-safe startup, no Time/Guide class linkage, correct metadata/IDs, no duplicate Core storage or bundled driver |

Use existing Forge/Fabric remapping and NeoForge production pipelines. Keep
legacy Monitor distributions separate from split artifacts sharing the same ID.
Report tested SHA, artifact/world hashes, timings and limits in #825/#817;
separate local evidence from CI. Do not claim simulated or sequential checks as
simultaneous two-client gameplay proof.

## Implemented driver contract

The split Monitor driver is `ae2issuesmonitordriver` 1.1.0. Its `monitor-engine`
scenario takes `ae2issuesmonitor.test.case` with `minimal`, `guide`,
`migration-first`, `migration-restart`, or `privacy`; the world name is
`monitor-<12 lowercase hex>` and its `.monitor-disposable` text must equal that
name. Guide is present for the guide and historical migration cases, and is
absent for minimal. Connected privacy uses one persistent server, sequential
Alpha/Beta identities, a shared control directory and explicit server output
path. The driver writes per-player server receipts, a client receipt, PNGs, and
`monitor-privacy-boundary.json` for the concurrent in-memory recipient. It
checks the actual outgoing packet on both recipient channels after a positive
observer probe. These are development-only protocols; no driver marker or
second-player fixture is packaged in Monitor production.
