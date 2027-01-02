# Code Map and Runtime Invariants

Start here before adding code. Find the path that already owns the behavior,
then recheck the current files because supported targets and upstream APIs move.

## Source Layers

Use the owning root directory in place of `<mod>`. Core and Time share the
portable test harness. Guide, Monitor and Debug own their separate resources.

| Path | Owns |
| --- | --- |
| `<mod>/src/main/java` | Minecraft-free profiling, value types, TTC/accuracy/stall calculations, cache, sorting, color, limits, cooldowns, and rate limits. |
| `<mod>/src/mcCommon/java` | AE2/Minecraft code shared by the four prepared clients: server hooks, request handling, codecs, chat, client text/cache bridges, and common UI mixins. |
| `<mod>/src/mc1201/java` | AE2 15/19 and Minecraft 1.20.1/1.21.1 API adapters, UI mixins, input, and NBT access. |
| `<mod>/src/mc2612/java` | AE2 26 and Minecraft 26.1.2 ports of the API-sensitive adapters. |
| `ae2-crafting-core/src/neoforge/java` | Config and integrations shared by NeoForge targets; Forge also includes the optional CPU mixin directory for AdvancedAE. |
| `versions/<target>` | Gradle configuration and dependency pins only. |
| `<mod>/<target>/src` | Loader adapters, network and SavedData glue, tests and drivers. See [porting](../../../../docs/porting.md). |
| `ae2-crafting-time/resources` | English and Ukrainian translations. |
| `<mod>/<target>/resources` | Mixin registration, pack metadata, and loader dependency metadata. |
| `scripts` | Git hook setup, development-client dependency resolution, multi-target builds, and release automation. |

Run `./gradlew projects` for `:shared` and the eight modules registered from
`scripts/release-matrix.json`. Use Java 8 for 1.16.5, 17 for 1.18.2 through 1.20.1, 21 for 1.21.1 and
25 for 26.1.2. Forge 1.18.2 and 1.19.2 share the `legacy-forge` roots. Check
`gradle/legacy-forge.gradle` and the Prism fixtures for those two ports.

The flow below applies to the four prepared clients. Core's `mcCommon`
`ProfilerBridge` keeps one server session and uses `PersistedSamplesTag`
with version-specific `SampleTagAccess`. Portable sample calculations live
in `core/internal/samples`. Keep Core independent of Time.

## The Pure-Java Core

- `CraftProfiler` owns pending work per CPU identity, network-wide completion intervals, retained samples, weighted throughput, outlier filtering, stall timing, capacity freshness, import/export, and reset behavior.
- `TtcAccuracyTracker` freezes accepted-plan estimates and records successful completion accuracy. Cancelled, invalid, and partially covered jobs must not pollute fully covered accuracy.
- `TimeEstimate`, `TtcSort`, and `TtcColor` are the reusable display calculations. Never reimplement their math in a mixin.
- `ClientStatsCache` replaces requested keys before applying a response so omitted entries remove stale client state.
- `PacketLimits`, `PlayerRequestRateLimit`, `PlayerMessageRateLimit`, and `RequestCooldown` enforce trust and traffic bounds.
- `ProfileKey`, `ProfileStats`, `StatsEntry`, persistence records, accuracy records, `StallDiagnostic`, and enums are immutable boundary values; preserve defensive copies.

## Server-To-Client Flow

```text
CraftingCpuLogic or AdvancedAE mixin
  -> ProfilerBridge
  -> CraftProfiler and TtcAccuracyTracker
  -> Ae2CraftingTimeSavedData
  -> StatsRequestC2S
  -> StatsRequestHandler and StatsRequestContext
  -> StatsSnapshotS2C
  -> ClientStatsCache and network amounts
  -> AE2 or optional-mod UI mixins
```

`CraftingCpuLogicMixin` and `AdvancedCraftingCpuLogicMixin` capture expected output, accepted output, job finish, accepted plan, and recent parallel-slot use. `ProfilerBridge` normalizes AE keys, scopes data by network, hydrates SavedData, marks snapshots dirty, and combines profiler, accuracy, and stall data into `StatsEntry`.

For addon CPUs, check each execution method instead of treating
`ICraftingCPU` discovery as profiling coverage. `ICraftingCPU` exposes status
and capacity, but not pattern dispatch, accepted output, grid, or level. AE2's
concrete `CraftingService` also stores `CraftingCPUCluster` objects, so a
service mixin can observe only the CPUs the service actually exposes. Keep the
inherited `CraftingCpuLogic` hooks as the broad path, then add one optional
adapter only for a proven custom or overridden crafting loop.

`StatsRequestContext` resolves the active AE2 grid and selected standard or AdvancedAE CPU. `StatsRequestHandler` treats requested IDs as hints, resolves authoritative network data, and returns only aggregate entries plus current stored amounts. Network adapters must enqueue handling on the correct side/thread.

## Profiling Semantics

- Identity is `networkId + outputId`; controller-backed networks use the lowest controller anchor. Do not merge different networks.
- A throughput sample is one observed completion interval for a network/output. Same-tick returns combine across CPUs; the server-tick flush publishes the observation while work can still be pending. Job completion adds no duplicate whole-order sample.
- Pending work stays scoped by CPU identity and is cleared when that CPU finishes or its stats are reset.
- Retain only the configured latest sample window. Throughput is recent-weighted and rejects extreme duration-per-unit outliers using the configured multiplier.
- Item amounts stay in items. Fluid/chemical-style keys use normalized millibuckets through `AeKeyAmounts`; inspect normalization and saved/runtime samples before changing TTC math.
- Same-tick work has a one-tick minimum. Invalid, disabled, unmatched, or nonpositive events do not create samples.
- Stall output requires retained stats and pending work, then at least 200 idle ticks and twice the learned typical duration. Partial output restarts the idle clock; parallel capacity expires after 20 ticks.
- Capacity means recently used pattern-dispatch slots. Do not describe co-processors as machines remaining busy until outputs return.

## TTC and UI Semantics

- Plan-row TTC uses the row's `craftAmount`.
- Status-row TTC uses `activeAmount + pendingAmount`.
- Plan total adds known row estimates; rows without stats are omitted rather than assigned an invented TTC.
- Running-job total follows the remaining dependency critical path. Unknown or unreliable remaining rows and incomplete graphs make available totals low confidence; no elapsed-progress estimate is substituted.
- Sorting copies the AE2 list; known TTC rows precede unknown rows, equal TTC uses AE2 order, and unknown order stays stable.
- Color context is render-scoped across the current plan: green fastest, yellow midpoint, red slowest; equal known values are green.
- Ctrl-click shows server-authoritative details; Ctrl-Alt-click resets retained stats. Chat actions carry structured intent, never arbitrary client text.
- Prefer `CraftConfirmTableRendererMixin`, `CraftingStatusTableRendererMixin`, and existing screen mixins. `TtcText`, `ClientStats`, `ClientStatsRequests`, and `StatsChatMessages` are the shared UI paths.
- Crafting Tree supports 1.20.1 and 1.21.1. ME Requester also has a dedicated `mc2612` adapter. The legacy Forge Requester uses configured amounts instead of network shortfalls. Applied Mekanistics is handled through key normalization where supported. AdvancedAE profiling supports Forge 1.20.1 and both NeoForge targets.

## Wire, Persistence, and Configuration Boundaries

- Requests allow at most 256 output IDs, each at most 128 characters and matching the namespaced ID pattern. Per-player request cost is at most 512 IDs/second; chat detail/reset messages use a two-second player cooldown.
- Snapshot collections and sample lists must be bounded before allocation. Keep packet fields synchronized across Forge, Fabric, NeoForge 1.21.1, and NeoForge 26.1.2.
- SavedData ID is exactly `ae2-crafting-time`, producing `<world>/data/ae2-crafting-time.dat`. NBT version 1 stores retained `(networkId, key, unit, amount, durationTicks)` samples plus separate provider/locate records and remembered delayed/waiting/no-provider/no-power statuses. Pending work, unfinalized intervals, accuracy, and live diagnostic trackers are runtime-only. Remembered statuses cannot restore runtime warning plates by themselves.
- Config semantics are stable across loaders: `enabled`, `showInTree`, `showChatMessages`, `maxSamples`, and `outlierMultiplier`. Server behavior must not depend on a client-only setting.
- Mixin JSON must keep server mixins under `mixins` and renderer/input integrations under `client`. Optional string-target mixins use tolerant injection only where absence or upstream variation is expected.
- Required and optional dependencies must agree across Gradle, loader metadata, `docs/dependencies.md`, run-client profiles, and actual code.
