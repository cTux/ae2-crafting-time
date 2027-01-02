# M3 Core extraction

[Scope and status](spec.md) · [M3 #820](https://github.com/cTux/ae2-crafting-time/issues/820)

Replace Core's generated logging-only bootstrap with the native AE2 server
engine. Preserve collection switches, units, persistence and authorization.
Optional addon adapters remain M4; configuration screens remain M5; Time's
presentation remains M6. Adapt the isolated Core driver as part of this work.

## Ownership and call flow

Move server startup, tick flush and shutdown ownership from the target
`Ae2CraftingTime` entrypoints to Core. Startup registers `IssueService`, loads
server settings and SavedData, and initializes the profiler. Native CPU hooks
report submission, dispatched and accepted outputs, cancellation and completion
to `ProfilerBridge`, which updates `CraftProfiler` and accuracy state and flushes
changed histories to the target's SavedData adapter. Keep the `mc1201` and
`mc2612` implementations where APIs differ.

Separate `DelayedNotificationServer` delivery and presentation packet consumers
from the engine's observations. Core may determine warning conditions but must
not send player notifications or register gameplay screens. Preserve internal
provider lookup and suspension operations with their server-thread, current
menu/grid, dimension, provider and permission checks. New public observations
are immutable, bounded and read-only; mutable stores and operation entrypoints
are not the public API. Retain unknown estimates as unknown.

Keep Forge `ExternalCpuProfiling` binary signatures as an isolated legacy bridge,
with its current server-thread and tracking checks. Document its mutating methods
as compatibility exceptions, not part of the new public read contract. Preserve
native gameplay hooks as required injections. Give Core its own explicit mixin
list; do not copy the monolithic presentation and optional-adapter lists.

Keep legacy builds usable in separate installations. Do not install legacy Time
with split Core or package the same engine classes/hooks into split consumers.
Inspect production artifacts for duplicate ownership and client-only references.

## Historical data and incidents

Verify the original M1 manifest before copying only SavedData and server settings
into a fresh, marked disposable world. Use the target's actual path, including
the 26.1.2 namespaced path in [migration.md](migration.md). Preserve the original
archive and any legacy root file. Record transplanted hashes and expected values.
This checks historical saved-data loading; it does not prove a complete world
upgrade. Do not open M1 Monitor/book worlds with their owners absent.

`IssueService` persists incident history through AE2 grid storage, separately
from profiler SavedData. A SavedData transplant cannot prove incident migration.
Use a new Core-only grid fixture to create active and resolved incidents, retain
its grid storage and verify restart closure and retained history. Test grid split
and merge with actual topology changes, including old-scope closure and new-grid
identity. Full old-world incident/content migration remains M10.

## Reuse the runtime infrastructure

`scripts/prepare-dedicated-ui-smoke-server.ps1` supports all four targets using
the sealed bundle, prepared launch manifest, separate source/cache/report roots
and exact Java major. Existing dedicated fixture roots have children for all
four targets. Revalidate their source markers and dependency hashes against the
new Core bundle; their existence alone does not qualify them for reuse. Provision
a new source when the graph differs, then run only a marked disposable copy via
the existing connected dedicated runner. Never repair an unrelated source in place.

Do not use `run-dedicated-adapter-smoke.ps1` unchanged: its startup paths pin older
loader versions and its scenarios target existing addon adapters. Use the prepared
manifest and current provisioner instead. Adapt existing lifecycle infrastructure
for the Core scenario without creating another server launcher.

The guest is started only through the current `use-codex-vm` workflow. Its client
guard copies and verifies input hashes before native launch. Keep bounded phase
timeouts, exact process ownership, logs and clean shutdown. Build on the host.

## Driver and checks

The current split Core driver only logs. Adapt native fixture construction and
real AE2 job submission/output/cancellation into its isolated source set. Reuse
`ae2-crafting-time/src/testDriver1201/.../NativeCpuFixture.java` for older targets and
`ae2-crafting-time/26.1.2-neoforge/src/testDriver/.../NativeCpuFixture.java` for 26.1.2,
with each target's existing `src/testDriver` platform adapters. Fabric also needs
its `FabricBaseFixture` native supply setup. Reuse `ResourceProcessingFixture`
and profiler observation hooks where compatible, without importing the UI suite
or its legacy Time dependency. Never count injected profiler samples as proof
that native collection hooks work.

| Target | Java | Required native checks |
| --- | --- | --- |
| Forge 1.20.1 | 17 | Core cases below, legacy bridge signatures and server-thread rejection |
| Fabric 1.20.1 | 17 | Core cases below using native Fabric fixture and lifecycle |
| NeoForge 1.21.1 | 21 | Core cases below using target SavedData and event adapters |
| NeoForge 26.1.2 | 25 | Core cases below using `mc2612` hooks and namespaced SavedData |

On every target, verify one native completed craft produces exactly the expected
normalized samples. Repeat with cancelled jobs, disabled collection, excluded
keys/scopes and Save History off/on. Compare the same controlled craft with
bootstrap consumers installed to prove there is still one producer. Observe no
gameplay UI or notification delivery with Core alone.

Restore the transplanted history, run clean stop/start, and compare units, sample
counts and settings. Verify new incident persistence separately as above. Replay
actual grid split/merge and cancellation. Check bounded immutable queries,
unknown values and stale/unauthorized operation rejection. Keep existing focused
profiler, persistence, `IssueService`, grid identity and suspension tests; unit
identity tests do not substitute for live topology checks.

Run dedicated startup on each target to prove side safety, and exercise
server-authorized operations through the adapted driver. Retain per-case results,
source/JAR hashes, baseline expectations and exact tested revision. Report local
verification separately from CI in #820 and #817. Missing driver coverage or a
failed target blocks M3; M2's 43 dependency cases do not prove this behavior.
