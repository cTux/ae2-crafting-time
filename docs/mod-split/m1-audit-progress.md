# M1 audit working record

This is a source and local-binary audit at `c3bf9ef7f82edf40528e09ed9984c9e056917b1f`, the merged #830 documentation revision. It is **not** the M1 capture or restore result. The four runtime captures, their manifests, and missing-addon experiments are still required by [the M1 baseline](m1-baseline.md) and #818.

## Compatibility boundaries found

| Boundary | Current location and caller | Candidate owner and action |
| --- | --- | --- |
| Learned samples | Each target's `Ae2CraftingTimeSavedData`; `ProfilerBridge` loads and flushes them | Core must retain the `ae2-crafting-time` saved identity and `version`/`outputs` format. Do not move the key without a migration. |
| Provider and status history | The same saved data writes `providers`, `locateRecords`, and `statuses`; `ProfilerBridge` consumes them | Core must own these old keys exactly once. Keep old readers until restored worlds prove migration. |
| 26.1.2 save ID | `SavedDataType` uses `ae2craftingtime:ae2-crafting-time`; the tracked source world contains both root `data/ae2-crafting-time.dat` and `dimensions/minecraft/overworld/data/ae2craftingtime/ae2-crafting-time.dat` | Treat the namespaced path as the candidate live 26.1.2 location. Determine which file the pinned game actually reads before choosing a migration or deleting either file. |
| Incident history | Target `IssueStorage` and shared `IssueService` store entries with `IssueHistory.Filter` (`ALL`, `ACTIVE`, `RESOLVED`); `MonitorMenu` reads through `NetworkDiagnostics` | Core owns persisted incident format and read service. Preserve the public `IssueHistory.Filter` type and monitor linkage until a reviewed binary-compatible path exists. Active records close at restart by design. |
| Forge external CPU API | Forge `ExternalCpuProfiling` delegates to `ProfilerBridge` | Keep all six public static method descriptors (`startJob`, `expectOutput`, `acceptOutput`, `finishJob`, `setSuspended`, `remainingMillis`) as legacy entry points during extraction. `server()` requires the current server thread; `remainingMillis` uses an empty `OptionalDouble` for unavailable data. |
| Monitor read and action API | `NetworkDiagnostics.page` reads through `IssueService`; `highlight` rechecks the selected record's dimension and provider positions and sends `ProviderHighlightS2C` | Separate immutable paging from authorized highlight in a future API. Keep current `MonitorMenu.authorizedGrid` and `stillValid` checks: owner, open menu, same grid, and monitor usability. Keep loaded-block, grid, dimension, and crafting-provider checks on highlight. |
| Monitor registry | `ae2-crafting-issues-monitor` registers `ae2issuesmonitor:monitor` and its menu; its recipe consumes the TTC guide | Monitor retains the block, item, block entity and menu IDs. TTC or a reviewed Guide owner must retain the guide identity and recipe input. Missing Guide is a content and recipe risk, not a safe removal case. |
| Wire protocol | Four target `StatsNetwork` registrations call the packet codecs in `mc1201`/`mc2612` | Core owns server data, Time owns presentation messages, and loader adapters retain their wire registration and exact layout until a versioned protocol change. Forge uses ordered numeric channel registrations, Fabric identifiers, and NeoForge typed payloads. See the packet inventory below. |

The registration inventory below is from each target's `StatsNetwork.java`. Each packet's current reader is its `handle` method. Semantic data belongs to Core where applicable; wire registration and the existing codec stay with the loader adapter. None may be silently renumbered or renamed during extraction.

| Packet registrations | Direction | Targets | Compatibility action |
| --- | --- | --- | --- |
| `RowStatsJobS2C` | server to client | all four | Keep row job layout and request association. |
| `StatsRequestC2S` | client to server | all four | Keep server-side request authorization and bounds. |
| `StatsSnapshotS2C` | server to client | all four | Keep snapshot fields and units. |
| `StatsChatC2S` | client to server | all four | Keep server-side chat request validation. |
| `ProviderHighlightS2C` | server to client | all four | Keep dimension, network, positions and highlight semantics. |
| `ProviderLocateC2S` | client to server | all four | Keep provider lookup authorization. |
| `CpuTtcRequestC2S` | client to server | all four | Keep CPU request validation. |
| `CpuTtcSnapshotS2C` | server to client | all four | Keep status and unknown estimate representation. |
| `PlanRecurrenceS2C` | server to client | all four | Keep plan recurrence representation. |
| `PlanStoredVariantsS2C` | server to client | all four | Keep stored variant representation. |
| `WarningPreferenceC2S` | client to server | all four | Keep option identity and server checks. |
| `ServerOptionsSnapshotS2C` | server to client | all four | Keep server option identifiers and values. |
| `ServerOptionsUpdateC2S` | client to server | all four | Keep update authorization. |
| `CraftingSuspensionC2S` | client to server | Forge only | Preserve Forge channel ID 13 and its server-side action checks. |
| `CraftingSuspensionS2C` | server to client | Forge only | Preserve Forge channel ID 14. |

Forge registers the 15 entries in this exact order with numeric IDs 0 through 14. Fabric and both NeoForge targets register the first 13 as their loader-specific identifiers or typed payloads. The field and primitive audit below records the shared writer boundary; exact nested codecs remain listed by source.

The packet envelope/field inventory below follows the target packet records and the shared codecs. It identifies the semantic fields; codec primitive order, bounds and version-specific byte differences still need an independent pass against the `write`/`read` methods before any protocol edit.

Primitive audit of the shared writers: `StatsPacketCodec.writeKeys` writes VarInt count then bounded UTF keys; `writeRequestId` writes three fixed longs (`session`, `sequence`, `cpuContext`) then UUID; `writeJob` writes fixed long context then UUID. `writeSnapshot` writes requested keys; four map counts as VarInts with bounded UTF keys and respectively VarLong amounts, VarLong waiting ticks, enum reasons and VarInt chance counts; then a VarInt entry count. Each entry writes bounded UTF output ID, enum unit, VarInt sample count, three doubles (average duration ticks, amount per tick, amount per second), VarLong last duration ticks, boolean reliability, VarInt used sample count, double outlier multiplier, VarInt sample-list length, that many VarLong durations and VarLong amounts, then presence booleans and nested accuracy/stall codecs. It ends with the estimate codec, fixed long CPU context and request ID. `CpuTtcPacketCodec` requests write VarInt container ID, VarLong session and sequence, VarInt serial count and VarInt serials; snapshots write VarLong session and sequence, VarInt entry count and nested entries. `ProviderHighlightCodec` writes bounded UTF dimension, VarInt position count and block positions, bounded UTF output, VarInt duration, boolean plate flag, bounded UTF network, marker byte `0x42`, boolean chat flag and optional display key codec; its reader accepts absent trailing legacy network/display fields. Keep these exact sequences and old-read behavior. Nested codec primitives and direct packet writers are linked by the packet record table below and still need field-by-field review before changing bytes.

The Forge direct writers add bounded UTF `outputId` for `ProviderLocateC2S`; bounded UTF output, VarLong amount and enum action for `StatsChatC2S`; one boolean for `WarningPreferenceC2S`; and a byte array with a 64-byte read limit for each server-options packet. Forge suspension packets use the fixed `CraftingSuspension.LENGTH` byte encoding and reject another length. Fabric and NeoForge packets reuse the shared semantic codecs where present, but their loader-specific buffer implementations and type identifiers remain distinct protocol boundaries.

Nested writer review: `TtcEstimatePacketCodec` writes presence boolean, then double milliseconds and boolean reliability when present. `TtcAccuracyPacketCodec` writes two VarInt sample counts, seven doubles (coverage, signed error, absolute percentage error, ratio, last predicted seconds, last wall seconds, last tick seconds), then two VarInt row counts. `StallDiagnosticPacketCodec` writes VarLong idle ticks, double typical duration ticks and three VarInt slot/batch counts. `CpuTtcPacketCodec` snapshot entries each write VarInt serial followed by the estimate codec. `PlanRecurrenceCodec` writes VarInt container ID, VarLong revision, VarInt entry count, offset and row count, then raw mask bytes; `PlanStoredVariantsCodec` prefixes that with VarLong update revision. Both plan readers consume malformed payloads to the end on decode failure. These methods and their read inverses are the byte order to retain until a versioned protocol is reviewed.

| Packet | Fields passed to codec or written directly | Reader |
| --- | --- | --- |
| `RowStatsJobS2C` | `RowStatsJob(cpuContext, jobId)` | row job client handler |
| `StatsRequestC2S` | `keys`, `RowStatsRequestId` | stats request server handler |
| `StatsSnapshotS2C` | `requestedKeys`, `entries`, `networkAmounts`, `waitingTicks`, `blockReasons`, `chanceOutputs`, `totalTtcEstimate`, `cpuContext`, `requestId` | stats client cache |
| `StatsChatC2S` | `outputId`, `amount`, `action` | chat server handler |
| `ProviderHighlightS2C` | `networkId`, `dimensionId`, `positions`, `outputId`, `durationSeconds`, `plateOnly`, `displayKey`, `chatLocate` | highlight client handler |
| `ProviderLocateC2S` | `outputId` | locate server handler |
| `CpuTtcRequestC2S` | `Request(containerId, session, sequence, serials)` | CPU request server handler |
| `CpuTtcSnapshotS2C` | `Snapshot(session, sequence, entries)` | CPU client cache |
| `PlanRecurrenceS2C` | `PlanRecurrenceChunk(containerId, revision, entryCount, offset, rowCount, mask)` | plan recurrence client handler |
| `PlanStoredVariantsS2C` | `updateRevision`, `PlanRecurrenceChunk` | stored-variants client handler |
| `WarningPreferenceC2S` | `receive` | preference server handler |
| `ServerOptionsSnapshotS2C` | serialized option `bytes` | options client handler |
| `ServerOptionsUpdateC2S` | serialized option `bytes` | options server handler |
| `CraftingSuspensionC2S` | `Request(containerId, cpuContext, jobId, desired)` | Forge suspension server handler |
| `CraftingSuspensionS2C` | `Snapshot(containerId, cpuContext, jobId, supported, enabled, suspended)` | Forge suspension client handler |

## Binary caller search

Searched `.class` entries in 191 locally present JAR paths whose filenames contain `neoeco`, `ae2lt`, `lightning`, or `monitor`, under the Gradle cache and `E:/games/mc-instances`, for JVM internal names `com/ctux/ae2craftingtime/api/ExternalCpuProfiling` and `com/ctux/ae2craftingtime/api/NetworkDiagnostics`. No matching constant-pool bytes were found in those filename-selected JARs. A separate scan of the complete five-JAR historical set for each target found `NetworkDiagnostics` referenced by the production Monitor `MonitorMenu` on all four targets, and by the Monitor test driver's `MonitorScenario`. TTC's own API classes naturally contain self-references. No non-TTC historical binary directly referenced `ExternalCpuProfiling`. This does **not** prove absence of external callers: the first scan is filename-scoped, includes duplicates, and neither scan covers unavailable installations or reflective dotted-name references. The repository's Forge TTC test driver calls `ExternalCpuProfiling.remainingMillis`.

## Pinned native AE2 surface

| Target | Pinned loader, AE2, guide framework from `scripts/run-client-versions.json` | Cached AE2 JAR inspected |
| --- | --- | --- |
| Forge 1.20.1 | Forge 47.4.23, AE2 15.4.10, GuideME 20.1.15 | `appliedenergistics2-forge-15.4.10.jar` |
| Fabric 1.20.1 | Fabric loader 0.19.5, AE2 15.1.0, AE2 built-in guide | `appliedenergistics2-fabric-15.1.0.jar` |
| NeoForge 1.21.1 | NeoForge 21.1.251, AE2 19.2.18, GuideME 21.1.19 | `appliedenergistics2-19.2.18.jar` |
| NeoForge 26.1.2 | NeoForge 26.1.2.109, AE2 26.1.10-beta, GuideME 26.1.12-beta | `appliedenergistics2-26.1.10-beta.jar` |

`javap` on all four pinned JARs found the same exposed AE2 methods: `ICraftingService.getCpus(): ImmutableSet<ICraftingCPU>`, `ICraftingService.submitJob(ICraftingPlan, ICraftingRequester, ICraftingCPU, boolean, IActionSource): ICraftingSubmitResult`, `ICraftingCPU.isBusy(): boolean`, and `ICraftingCPU.getJobStatus(): CraftingJobStatus`. The status record has `crafting(): GenericStack`, `totalItems(): long`, `progress(): long`, and `elapsedTimeNanos(): long` on each target. `ICraftingRequester` exposes `getRequestedJobs(): ImmutableSet<ICraftingLink>`, `insertCraftedItems(ICraftingLink, AEKey, long, Actionable): long`, and `jobStateChange(ICraftingLink): void` on each target. These signatures establish CPU enumeration, current status, progress, elapsed nanoseconds, and callback surfaces. They do not supply retained per-output samples, incident history, provider locations, or a guaranteed estimate for unknown or external jobs; those remain TTC data. A future Core result should keep nanoseconds distinct from tick and millisecond units, allow unknown/absent values, and be read on the owning server thread. No new API is proposed at M1.

## Source-set ownership pass

The tracked source roots are `shared/src/main` (pure Java model and tests), `shared/src/mcCommon` (shared Minecraft/AE2 services and UI), `shared/src/mc1201` and `shared/src/mc2612` (version-specific game adapters), `shared/src/neoforge` (common NeoForge adapters), `shared/src/mc1201Test`, `shared/src/test`, `shared/src/testDriver1201`, and `shared/src/testDriverAddons`. Each of the four `versions/<target>/src/main` roots supplies its loader entry points, networking, saved-data integration and resources, with its own `src/test` and `src/testDriver` roots. The separate `ae2-crafting-issues-monitor` root contains common Monitor classes, target loader modules, resources and its driver. Future Core takes server-owned profiling, issue semantics and optional data adapters; Time takes presentation, commands, options screens and client packets; Guide takes guide pages, recipes and identity; Monitor retains its own block, menu and UI; loader and game adapters retain target-specific implementations. The tables below expand this map to tracked resource groups and release outputs; individual class ownership still needs review.

The Gradle source-set assignments make target differences explicit:

| Target | Shared production Java roots | Shared production resource roots | Target-local root and owner |
| --- | --- | --- | --- |
| Forge 1.20.1 | `main`, `mcCommon`, `mc1201`, NeoForge optional mixin subset | `main`, `mc1201` | `versions/1.20.1-forge/src/main`: Forge adapter, metadata, optional mixins, guide recipe |
| Fabric 1.20.1 | `main`, `mcCommon`, `mc1201` | `main`, `mc1201` | `versions/1.20.1-fabric/src/main`: Fabric adapter, metadata, guide recipe |
| NeoForge 1.21.1 | `main`, `mcCommon`, `neoforge`, `mc1201` | `main` | `versions/1.21.1-neoforge/src/main`: NeoForge adapter, metadata, guide recipe |
| NeoForge 26.1.2 | `main`, `mcCommon`, `neoforge`, `mc2612` | `main` | `versions/26.1.2-neoforge/src/main`: NeoForge adapter, metadata, guide recipe |

Within those roots, these path/name groups identify the main ownership decisions. Overlapping names need a class-level decision before extraction; target-local registration and codec files remain adapters even when they forward Core or Time data.

| Current path/name group | Current reader or caller | Future owner and compatibility action |
| --- | --- | --- |
| `ae2-crafting-issues-monitor/**` | Monitor block/menu/driver and Monitor users | Monitor; retain `ae2issuesmonitor:monitor` registrations, recipe and UI. |
| `**/CraftingTimeGuideBook*`, `**/CraftingTimeGuideRecipeMixin*`, `**/GuideMeJeiPlugin*`, `**/guide_book.json`, `**/guideme_guides/**`, `**/guides/**` | Guide recipe, item use and guide renderer | Guide; preserve `ae2craftingtime:guide` identity and all stack representations. |
| `shared/src/main/java/**/{*Profiler*,*Tracker*,*Recovery*,*History*,Persisted*,SavedSample*,ProviderPosition*,IntegrationCatalog*,IntegrationContract*,IntegrationDiagnostics*,IntegrationSelection*,ServerConfig*,ServerOptionsWire*,CraftingSuspension*}.java` | `ProfilerBridge`, `IssueService`, server request handlers | Core for server state, clocks, data integrations, access and persistence; keep old format/API boundary. Name groups are logical sets, not shell globs for a build script. |
| `shared/src/main/java/**/{Client*,*Layout*,*Display*,*Color*,*Text*,*Symbols*,*Sort*,Plan*Client*,RowStats*,StatsChat*,WarningPreferences*}.java` | Client caches, renderers and input | Time; keep request/session identity and packet format. |
| `shared/src/mcCommon/java/**/api/NetworkDiagnostics.java`, `**/IssueService.java`, `**/ProfilerBridge.java`, `**/ProviderLocateServer.java`, `**/CpuTtcRequestHandler.java`, `**/StatsRequestHandler.java` | Monitor API and server request paths | Core; preserve legacy public facade and menu/grid authorization. |
| `shared/src/mcCommon/java/**/{*Screen*,*Text*,*Client*,*Menu*,*Layout*,*Click*}.java`, presentation mixins in `shared/src/mc1201`, `mc2612`, `neoforge` | AE2 and addon UI | Time; preserve behavior, options and render hooks. |
| Data/dispatch/clock mixins in `shared/src/mc1201`, `mc2612`, `neoforge` | AE2 and optional CPU lifecycle | Core; keep optional hooks optional and required hooks required. |
| `versions/*/src/main/java/**/StatsNetwork.java`, `**/net/**`, saved-data classes, loader entry points, loader-specific mixins and resources | Loader startup and wire/persistence adapters | Target adapter owned by the relevant Core, Time or Guide artifact according to the forwarded feature; preserve loader ID, packet layout and save keys. |
| `shared/src/test/**`, `mc1201Test/**`, `testDriver1201/**`, `testDriverAddons/**`, `versions/*/src/test/**`, `ae2-crafting-time/*/src/testDriver/**` | Verification and disposable world preparation | Development fixtures follow the feature owner; never ship in production artifacts. |

The shared resource inventory has 110 GuideME guide page/image files, two translations, and `guideme_guides/guide.json` in `shared/src/main/resources`; `shared/src/mc1201/resources` has the base mixin config and pack metadata. Target resource roots contain loader metadata, mixin lists and one guide recipe each (Forge: five files; Fabric: three; NeoForge 1.21.1: four; NeoForge 26.1.2: four). The separate Monitor common resource root has seven blockstate/model/texture/translation files, and each target Monitor module has loader metadata, a monitor recipe and loot/resource files. All guide resources and the old `ae2craftingtime:guide` identity go to Guide; Monitor resources and `ae2issuesmonitor:monitor` go to Monitor; loader metadata, mixin lists and packet registrations stay with adapters. Retain recipe identifiers and translated keys until a reviewed migration proves compatibility.

`distMod` produces four TTC release JAR names, all with version 1.4.2 at this revision: `ae2-crafting-time-1.4.2-forge-1.20.1.jar`, `ae2-crafting-time-1.4.2-fabric-1.20.1.jar`, `ae2-crafting-time-1.4.2-neoforge-1.21.1.jar`, and `ae2-crafting-time-1.4.2-neoforge-26.1.2.jar`. The Monitor `distMod` produces corresponding `ae2-crafting-issues-monitor-1.0.4-<loader>-<game>.jar` files; its `monitorArtifacts` also produces matching `-test-driver.jar` development artifacts and checks that TTC classes are absent from both Monitor JARs. The four TTC JARs remain adapter artifacts; later split Core and Guide artifacts need new, separately reviewed coordinates and dependencies. The Monitor JARs retain their identity and version history.

## Integration ownership

The explicit `IntegrationCatalog.CANDIDATES` list contains `appliedenhancements` Aelis plan presentation on Forge 1.20.1; AE2 tree layout/helper presentation on pre-26 targets; NeoEco external CPU and batched/pending accounting on Forge 1.20.1; NeoEco batched-int on NeoForge 1.21.1; AdvancedAE CPU variants on Forge 1.20.1 and both NeoForge targets; and AE2 Lightning Tech time-wheel on Forge 1.20.1 and NeoForge 1.21.1. Core takes their data collection, clock, dispatch and estimate adapters, including the Forge legacy `ExternalCpuProfiling` facade. Time takes Aelis, AE2 tree, NeoEco status-card and other screen/table presentation hooks. Keep absent-addon loading optional and retain the integration-contract checks. A data hook firing must still be verified for its expected addon; the generic hook alone is insufficient. The per-target mixin JSON files remain loader adapter resources, with each listed mixin routed to that data or presentation owner.

## Missing-addon preservation decision for M1

Preserve `ae2issuesmonitor:monitor` block, block-entity, item and menu registrations in the Monitor artifact. Do not open and save a world containing those blocks or stacks with Monitor missing: Minecraft's missing registry owner may discard them. Preserve the existing Guide stack representation rather than manufacturing a new item ID. Forge 1.20.1 uses `guideme:guide` with `{guideId:"ae2craftingtime:guide"}`; NeoForge uses `guideme:guide` with `guideme:guide_id=ae2craftingtime:guide`; Fabric uses a vanilla book marked by the `ae2craftingtime:guide` boolean tag and opens AE2's built-in guide. Keep GuideME installed for Forge/NeoForge restore and let the future Guide artifact continue to supply the old guide recipe and guide identity. A missing GuideME run must use a fresh marked copy and stop without saving if the guide stack cannot resolve. A TTC or Guide removal run likewise uses a copy, checks recipes and guide stacks, and stops before save on loss. Restore the complete matching backup with its original binaries after each experiment. This is the preservation policy; actual missing-addon behavior and item round-trip remain unverified until the disposable runs.

## Capture path and fixture gap

`ae2-crafting-issues-monitor/driver/java/com/ctux/monitor/MonitorScenario.java` already checks a `monitor-<12 hex>` disposable world with a matching `.monitor-disposable` marker, seeds 100 incident rows, creates a real job, checks active and resolved filters, and has a reload pass that expects 100 restored rows. Its README documents the two launches. Reuse that flow for monitor evidence, but extend a development fixture or capture procedure for custom client and server settings, learned sample values, a monitor in both world and inventory, actual guide stacks and tags/components, and before-stop versus restored observations. The existing screenshot and `reload.json` output alone do not establish all those facts. The Fabric `FabricBaseFixture` supplies a native CPU, drive cell, and cobblestone to a copied world; it does not create M1 guide, settings, or incident evidence.

Runtime capture is pending while the shared VM is occupied. Before launching, verify all four manifests, exact JARs and hashes, Java paths, source markers, and clean process lifecycle; copy the Forge source world through `copy-ui-smoke-fixture.ps1` for Fabric metadata. Keep source worlds unchanged, archive only marked copies with their original binaries and SHA-256 manifest, and restore each archive into a new disposable instance. Missing-addon experiments need fresh copies and must stop before saving if a removed owner would discard content. No such restore or missing-addon result is claimed here.

Historical Monitor copies are available as partial baseline evidence, separate from a current-head M1 capture. A read-only scan of occupied Anvil region chunks found 100 `ae2craftingtime:issues_v1_` occurrences and three `ae2issuesmonitor:monitor` occurrences per target. It found no `ae2craftingtime:guide` string; this cannot prove that a guide stack is absent or present. A gzip SavedData scan counted `durationTicks` keys: 37 each for Forge and Fabric 1.20.1, zero for NeoForge 1.21.1, and five in the 26.1.2 root save versus nine in the namespaced save. These are raw key counts, not validated learned sample values or proof of which 26.1.2 file is live. The historical copies include TTC 1.4.2 and Monitor 1.0.3, but their exact source revision has not been established.
