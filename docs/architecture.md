# Architecture

The detailed profiler and packet paths below cover Minecraft 1.20.1 and newer.
Forge [1.18.2](dependencies.md#forge-1182) and [1.19.2](dependencies.md#forge-1192)
use a separate whole-job history in `data/ae2craftingcore_jobs.dat`.

The [five mods](mod-split/spec.md) build separately. Standalone bundles Core,
Time and Guide.

AE2 Crafting Time watches real autocrafting throughput on the logical server so
it can explain slow or stalled jobs. The client only displays what the server
sends: TTC estimates, delay warnings, prediction accuracy, and bottleneck clues
supported by the available data, plus whether scheduled outputs are waiting
for their first dispatch. Singleplayer uses the same path because an integrated
world still has a logical server.

## Supported Targets

The [release matrix](../scripts/release-matrix.json) defines the supported
Minecraft versions, loaders, Gradle modules and project directories.
Run `./gradlew projects` to list the registered modules.

Targets marked `client: prism` use the [legacy Forge fixtures](dev-client.md#forge-1182).
They share the Forge 1.19.2 sources through [legacy-forge.gradle](../gradle/legacy-forge.gradle).
Other targets use the [prepared client profiles](../scripts/run-client-versions.json)
and share the profiler bridge in Core's `mcCommon` directory.

## Code Boundaries

- `<mod>/src/main/java`: Minecraft-free profiling, estimates, DTOs, cache, and
  helpers.
- `<mod>/src/mcCommon/java`: AE2/Minecraft-facing code shared by the prepared client targets.
- `<mod>/src/mc1201/java`: Minecraft 1.20.1/1.21.1 API boundary.
- `<mod>/src/mc2612/java`: Minecraft 26.1.2/AE2 26 API boundary.
- `ae2-crafting-core/src/neoforge/java`: code shared by both NeoForge targets; Forge also
  includes the optional CPU mixin directory for AdvancedAE support.
- `versions/<minecraft>-<loader>`: loader entrypoints, packet glue, config,
  saved-data glue, metadata, and loader tests.

### Check Java dependencies

Run `./gradlew :shared:classes :shared:timeClasses checkJavaBoundaries` from
the repo root. To inspect one loader, use its module from the release matrix,
for example `./gradlew :mc_1_20_1_forge:checkJavaBoundaries`. CI runs the
portable compilation with the tests and the loader checks through
`checkAllSplitArtifacts`.

| Code | Allowed dependencies |
| --- | --- |
| Portable Core | Only `java.base` and its own classes. |
| Portable Time | The same JDK limit plus portable Core. |
| Shared Minecraft code | Its own mod, Core, Minecraft and AE2 APIs available on the target side. Keep decisions portable where possible. |
| Loader adapters | The same product direction plus the target loader and applicable optional APIs. Time, Guide, Monitor and Debug can use Core. Core can't depend on them and they can't depend on each other. |
| Client entrypoints and presentation | The same product direction plus client APIs. Keep rendering and input here. |

[Portable compilation](../shared/build.gradle) restricts the module path and
classpath. The [loader check](../gradle/architecture.gradle) reads direct
type references in each target's five production JARs before remapping.
It uses actual JAR ownership, including legacy Forge and relocated Time
classes. Drivers and the combined Standalone bundle are outside this check.

Read each failure from left to right. For `core … -> time …`, move the
consumer call out of Core or pass the required data through a Core contract.
For `common … -> client …`, move the client work behind a client entrypoint.
Keep new client code in a dedicated `client` package or register a client
mixin in the config's `client` list. Time packages alternate mapping variants,
so the check reads its client lists across targets. A common or server
registration takes precedence. Existing screens and side-dispatched callbacks
outside those packages have named exceptions. Avoid exempting a whole
networking package.

This checks direct references to Minecraft, AE2 and loader client packages,
Blaze3D and project `client` packages. It can't prove that a side guard runs
before a callback or resolve reflective class names. For changes to class
loading, also [start the affected dedicated servers on Ubuntu](dev-client.md#ubuntu-live-checks).

## How It Runs

```text
AE2 CraftingCpuLogic mixins on the server
  -> ProfilerBridge
  -> CraftProfiler tick-batched completion intervals
  -> end-server-tick SavedData snapshot
  -> per-CPU first-dispatch waiting timers
  -> frozen job TTC versus successful completion accuracy
  -> delayed-output diagnostics and recent parallel-dispatch capacity
  -> Ae2CraftingTimeSavedData world save snapshot
  -> StatsRequestC2S for visible output ids
  -> server looks up stats for the active AE2 network
  -> StatsSnapshotS2C aggregate entries
  -> ClientStatsCache
  -> AE2 / optional integration UI text
```

The Crafting Status CPU list uses a separate bounded path. In TTC modes the
client observes the complete menu list, prioritizes the selected and six
visible CPUs, and fills each 32-serial request from a persistent round-robin
queue. Replies merge per entry into the screen-session cache; values expire
after `max(3, ceil(busy / 25) + 2)` seconds so large stable lists can refresh
without starving off-screen jobs. AE2-order mode retains only visible/selected
values with the three-second bound. The frozen per-frame snapshot drives the
title, badges, display sorting, rendering, and hit testing without changing the
server list, profiler, selection, packet limits, or one-request-per-second cap.

The server owns profiling, retained samples, persistence, resets, and aggregate
stats. The client owns the display cache, request cooldowns, formatting, sort
state, and click handling.

Job-accuracy samples are a bounded runtime diagnostic. The prediction is frozen
only after AE2 accepts a plan, and completion is recorded only when
`finishJob(true)` runs. They are not persisted and never alter throughput
samples or displayed TTC calculations.

Live stall tracking is runtime-only. For the selected crafting CPU, the
server tracks the last accepted output and AE2's rolling pattern-dispatch use.
An output is delayed after at least 10 seconds without progress and at least
twice its learned average completion-interval duration. Partial output resets the
timer. The client only renders the server snapshot alongside AE2's active and
scheduled amounts.

Live first-dispatch waiting tracking is runtime-only too. The server registers every
crafted output when AE2 accepts a job, removes each output after its first
pattern dispatch, and sends elapsed waiting ticks for requested rows. This lets
the client distinguish work that has never started from a later gap between
batches.

Missing-provider diagnostics record actual empty pattern-provider lookups per
CPU. Before sending a status snapshot, the server rechecks those exact patterns
and removes restored providers. A combined output stays blocked if any of its
scheduled patterns still lacks a provider. The client shows normal-weight red
`NO PROVIDER` only for pending work and the matching menu/CPU context.
Live missing-provider tracking clears with the job, disable, or sample reload.
The saved remembered-status fallback is separate from these live trackers:
delayed, waiting, and no-provider rows can survive a reload until live
observations supersede them. See [world-save persistence](world-save-persistence.md).
See the [specification](no-provider-status/spec.md),
[technical design](no-provider-status/technical-design.md), and
[implementation plan](no-provider-status/implementation-plan.md).

The client never reads profiler state directly. That rule matters in
singleplayer too: local UI still requests snapshots from the integrated server
instead of using a separate client-side profiler.

## Profile Keys

Runtime and persisted stats are scoped by AE2 network plus output:

```text
networkId + outputId
```

For controller-backed networks, `networkId` is derived from the connected
controller anchor position. A controllerless network uses its own
[saved grid ID](world-save-persistence.md) so two grids crafting the same
output keep separate throughput histories.

## UI Surfaces

The core AE2 screens are always available when AE2 is present:

- craft-confirm plan row TTC lines, color hints, total TTC, sort button, and TTC
  details/reset clicks
- crafting status waiting and TTC lines, total TTC, sort button, and TTC
  details/reset clicks, plus each busy CPU card's own remaining total

Optional integrations add UI only when the target mod is installed:

- AE2: Crafting Tree: node TTC lines and details/reset clicks
- ME Requester: row labels and total TTC hints
- Applied Mekanistics: chemical key normalization and display

There is no fallback profiling screen. If an optional UI mod is missing, its
integration simply stays out of the way.

## Persistence

Retained samples are saved through Minecraft `SavedData` as:

```text
<world>/data/ae2-crafting-time.dat
```

The saved payload stores `version`, `networkId`, `key`, `unit`, and retained
`samples`. Returns from the same tick become one observation, even across CPUs.
Pending crafts and unfinalized intervals are runtime-only and are not persisted.
Separate provider links, locate records, and bounded remembered statuses are
saved beside samples. Live trackers are rebuilt; remembered statuses do not
restore runtime warning plates by themselves.

## Startup and integration diagnostics

IntegrationDiagnostics owns a fixed, process-local capability report.
IntegrationLog receives actual loader metadata, completed registrations, and
observed hooks. The startup summary counts integrations once; unexercised hooks
remain pending. Native integrations report shared AE2 hooks without claiming
that an addon-specific job was verified. See the
[startup diagnostics design](startup-integration-diagnostics/technical-design.md).

Only read-only optional UI/selected-CPU lookups recover from incompatible
reflection contracts. Tree and Requester additions stop after a failed read;
selected-CPU lookup keeps network aggregates available. These paths never reset
samples or suppress loader, Mixin, CPU, or persistence failures.
