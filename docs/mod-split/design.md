# Ownership and interfaces

[Split specification and status](spec.md) · [Upgrade requirements](migration.md)

## Follow a craft from submission to completion

1. AE2 owns the grid, CPUs, plans, keys, job state and requests. Core observes the job on the logical server. An optional CPU integration feeds the same observations into Core once.
2. Core profiles accepted outputs, estimates remaining time and detects stalls. It records approved history, resolves incidents and determines warning conditions even without a display addon. Server configuration still applies.
3. Time renders estimates in AE2 and supported addon screens. It owns player-facing statistics, status messages, warnings, commands and suspension controls. Monitor reads the same incidents for its block. Neither keeps a second history.
4. Core validates suspension requests and changes job state. It also checks provider lookups and sends highlights only to the requesting player. Debug can record the outcome. Removing a consumer leaves collection intact.

## API boundaries

| Caller | Can use | Excluded |
| --- | --- | --- |
| Any mod using AE2 | Native AE2 types and services for grids, CPU enumeration, current status, elapsed time, progress and requester callbacks where available | Duplicate Core wrappers for native queries |
| Third-party reader | Immutable, scoped views of learned estimates, profiles, prediction accuracy and issue history. Read-only event notifications for approved observations | Registering producers, writing samples, controlling jobs, extending settings, UI or guide content |
| Our addons | The same read contracts plus internal settings, UI, guide and diagnostic hooks and authorized operations | Direct access to mutable stores or bypassing permission checks |
| Core integrations | Internal adapters for supported CPUs, resources and providers | Requiring an external developer to register support |

For example, enumerate CPUs through `grid.getCraftingService().getCpus()`.
Use AE2's job status where supported. Ask Core for the learned remaining time
for that CPU. Keep unknown estimates distinct from zero. An event listener
observes a result and cannot veto or rewrite it.

Before adding a public method, record the AE2 equivalent or missing capability
on each supported version. Reuse native types such as `IGrid`, `ICraftingCPU`
and `AEKey`. Keep version adapters internal. Document the thread, units,
availability, bounds and compatibility promise for each public result.
Internal packages carry no public compatibility guarantee. Package names alone
cannot enforce server permissions.

Two existing boundaries need explicit review in M1.

- `NetworkDiagnostics.page` exposes `IssueHistory.Filter`. Keep storage details out of the new read contract. Preserve existing menu authorization and the behavior of legacy callers.
- Forge 1.20.1 has a public `ExternalCpuProfiling` bridge with write operations. Inventory callers and test the transition before moving or retiring any entry point. Keep required legacy compatibility isolated from the new public API.

## Server state and networking

The [M3 plan](m3-core.md) separates server lifecycle and native collection from
notification delivery. Core owns one engine instance and one set of native
hooks. Split consumers must never package a second copy. Keep the legacy build
as a separate installation, not as another consumer of the split Core runtime.

Keep profiling, retention, accuracy, resets, suspension and incident resolution
on the logical server, including singleplayer. Collect only existing or
explicitly requested measurements. A future dashboard alone does not justify
recording per-player histories or new utilization samples.

Preserve [world persistence](../world-save-persistence.md) and the existing
[request bounds](../architecture.md). Clients cache authorized snapshots,
format values and handle input. A server handler resolves the current network
from trusted context, verifies access and applies existing limits before
returning data. Recheck the open menu, original grid, dimension and provider
before locating an incident. Reject stale requests after a grid or menu
change. Never accept a client-supplied grid as proof of access.

Keep packets bounded and version changes explicit. Do not send addon packets
to a peer without the corresponding capability. Record which client/server
combinations are valid per loader before promising support for asymmetric installs.

## Integration ownership

The [M6 Time plan](m6-time.md) maps presentation consumers to Core reads and
authorized internal operations without adding a second producer.

Use the [M4 ownership and qualification map](m4-integrations.md) to separate
custom data adapters, shared native behavior, presentation and coexistence rows.
Split startup selection must not pull `PresentationHooks` or `AelisPlanTtc`
into Core. Keep the Forge legacy external bridge isolated from public reads.

Core ships and maintains optional data adapters behind its internal integration
API. Time owns hooks into AE2 and third-party screens. For a mod with both a
custom CPU and a screen, test data collection with Time absent, then install
Time and check the same job still contributes one sample.

Keep integrations optional at class loading and startup. Distinguish an absent
addon, an unsupported version and a loaded adapter that never observes its
expected job. A shared hook firing alone cannot prove an addon-specific path.
Preserve required gameplay hooks. For optional presentation mixins use
`require = 0`, verify the remapped target and start the client after changes.

Share Minecraft-free decisions across loaders. Keep the existing common,
Minecraft-version and loader adapters where their APIs differ. See the
[current source boundaries](../architecture.md#code-boundaries).
