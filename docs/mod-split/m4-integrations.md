# M4 optional data integrations

[Scope and status](spec.md) · [M4 #821](https://github.com/cTux/ae2-crafting-time/issues/821)

Port maintained CPU, resource and provider behavior into Core. Keep screen hooks
with Time. Reuse M3's single profiler, normalization, persistence and internal
operations; do not register another producer for an addon using native AE2 hooks.
This plan maps the legacy [dependency inventory](../dependencies.md), not a new
promise that every listed version has passed split-Core testing.

## Ownership map

F means Forge 1.20.1, B Fabric 1.20.1, N NeoForge 1.21.1 and X NeoForge 26.1.2.
Targets below distinguish inventory/declarations from selected runnable graphs.
Resolve exact artifacts from `scripts/run-client-versions.json` and the sealed
bundle before each run. A dependency-table version alone is not a prepared pin.

| Dependency | Target boundary | M4 action |
| --- | --- | --- |
| Minecraft, Java, AE2 | F/B/N/X | Required native baseline; Java 17/17/21/25 |
| Forge | F | Required runtime |
| Fabric Loader and Fabric API | B | Required runtime |
| NeoForge | N/X | Required runtime |
| GuideME | F/N/X; AE2 native guide on B | Framework/transitive requirement; guide behavior stays M7 |
| Applied Enhancements | F | UI-only adapter stays Time/M6 |
| Crafting Tree | F/N pinned; B declaration without runtime artifact | UI stays Time; no Fabric qualification |
| Data Energistics | N | Native CPU and Adaptive Pattern Provider; Trinity and other modes unqualified |
| Applied Mekanistics | F/N | Native chemical keys and resource jobs |
| AdvancedAE | F/N/X | Custom CPU execution and saved-job recovery |
| ME Requester | F/B/N | Screen adapter stays Time; native submission baseline |
| NeoEco | F; N declared but 21.1.1 excluded | Legacy CPU contracts and Forge external bridge; retain exclusion |
| Lightning Tech | F/N custom CPU; X native CPU/provider | Time-wheel adapter only on F/N |
| OmniSequence | F; N pin excluded | Shared native CPU; no N passing claim |
| ExtendedAE | F/B/N/X | Native assembler/provider behavior |
| ExtendedAE-Plus | F/N | Native crafting changes and coexistence |
| BM Addon | F/N/X | Blood Assembler provider path |
| Crazy AE2 Addons | F | Composable native dispatch; CPU-list presentation stays Time |
| AE2 WCWT | F/N | Terminal UI stays Time; no custom Core producer |
| AE2 Wireless Terminals | F/B/N/X | Terminal UI stays Time; no custom Core producer |
| MEGA Cells | F/B/N | Native CPU |
| OMNI Cells | F/N/X | Native CPU |
| ProjectCell | F/N | Native storage/EMC supply |
| AppliedE / TPS Fix | F/N | Native keys/EMC supply; alternative artifacts |
| Applied Flux | F/N/X | Native energy key and units |
| Modern AE2 Additions | F | Native CPU with dense co-processors |
| AE2 Import Export Card | F/N/X | Tooltip presentation stays Time |
| AE2 Network Analyser | F prepared pin; B/N/X table entries have no selected client project | Coexistence only; no data adapter or new runtime claim |
| AEInfinityBooster | F/N/X | Wireless/native crafting coexistence only |
| Applied Botanics original | F/B pinned; N declared, unpinned | Raw mana units and historical conversion |
| Applied Botanics fork | F alternative graph | Same native mana integration; never install with original |
| Advanced Peripherals | F/N | Real ME Bridge submission; no ComputerCraft TTC API |
| AE2 Things | F/B pinned; N supported but unpinned | Native DISK supply; no machine UI |
| Expanded AE | F focused-only; N excluded | Native CPU; no full-graph coexistence claim |

The dependency prose also defines Forge Mekanism Precision Sawmill chance
detection: port its optional detector registration and verify the supported
live-recipe boundary. Mod Menu belongs to M5. Native recurrence/stored-variant
screen work is not optional data extraction. Pure presentation/framework and
coexistence rows need ownership/exclusion accounting, not invented independent
data assertions or a full UI campaign in M4.

## Production changes

Extract the data-only selection path from `IntegrationCatalog`,
`IntegrationSelection`, `IntegrationContract` and `IntegrationMixinPlugin`.
The existing plugin references `PresentationHooks` and `AelisPlanTtc`; avoid
bringing their closure into Core. Preserve raw-bytecode inspection before class
initialization, first compatible contract selection and immutable startup choice.
Expected absent/incompatible contracts skip only that family with dependency,
version, missing contract and lost capability diagnostics. Unexpected bootstrap
errors still propagate.

Package the AdvancedAE, legacy NeoEco and Lightning Tech execution/recovery
mixins with their target adapters. They feed the existing `ProfilerBridge`
start/output/finish path. Keep native `AeKeyAmounts`/`ProfileAmounts` handling for
resources rather than wrapping native keys in a new public API. Install the
Forge `MekanismSawmillChanceDetector` only when its dependency is available.

Preserve Forge `ExternalCpuProfiling` signatures and server-thread/tracking
checks. Qualify NeoEco 20.5's real external caller separately from old 20.3/20.4
mixins; use the retained focused fixture graphs, not the main 20.4.2 pin as proof
of 20.5. The NeoEco AE 20.5.9 and 20.5.10 bytecode resolves
`ExternalCpuProfiling` only after checking `ModList.isLoaded("ae2craftingtime")`.
In the Core-only graph, select a narrowly contract-matched binding for this
specific external caller so that its bridge works without split Time. When Time
is installed, preserve the normal unmodified path. Never fake a loaded mod ID or
change global `ModList` behavior. Test both Core-only and Core with split Time,
and prove each output is recorded once. Do not add a public
producer-registration API. Inspect JARs for optional-class safety, duplicate
producers and UI payload.

## Graphs and feasibility

The compatible native pins are AE2 15.4.10/15.1.0/19.2.18/26.1.10-beta with
Forge 47.4.23, Fabric 0.19.5, NeoForge 21.1.251 and 26.1.2.109. Include their
transitive libraries. Existing M3 prepared profiles, Core driver and dedicated
provisioner support the four runtimes; they do not yet qualify optional graphs.

Use separate N graphs for Data Energistics and Lightning Tech/Thunderbolt: their
metadata rejects coexistence. Data needs its pinned LDLib2/Configuration stack
and installed-addon minimums for JEI/Tree. Preserve NeoEco N #627 and OmniSequence
N #459 exclusions. ExpandedAE F remains focused-only without an OmniSequence
coexistence claim. Keep Botanics original/fork and AppliedE/TPS Fix alternatives
separate. Unpinned targets need artifact/fixture provisioning before any runtime
claim; do not silently substitute a newer version or change existing exclusions.

Reuse source-marker validation and `prepare-dedicated-ui-smoke-server.ps1` for
each exact sealed graph. Extend `Get-DedicatedGraph` in
`scripts/dedicated-source-contract.ps1` with a reviewed per-target dependency
inventory and artifact hashes plus focused graph checks before provisioning.
Retain fail-closed rejection of unknown, extra, missing and client-only inputs.
Requalify or provision a new source when dependencies differ; launch only
disposable copies. Preserve M1 archives and M3 baseline evidence. Use the current
VM client guard, bounded phase timeouts, exact process ownership and clean
shutdown. Do not launch the VM during planning.

## Driver adaptation and acceptance

Extend `ae2-crafting-core/driver/shared/java/com/ctux/split/core/driver/CoreDriverScenario.java`
and its version platform adapters. Reuse native behavior portions of the existing
Forge NeoEco baseline/pending/FastPath/status, LightningTech, AppMek, AppliedFlux,
AdvancedPeripherals and ExpandedAE fixtures; N equivalents include
`DataEnergisticsFixture`. Shared `AddonCpuFixture`, `MegaCellsFixture`,
`ExtendedAeFixture`, `AppliedBotanicsFixture`, `Ae2ThingsFixture`,
`ResourceProcessingFixture` and `ChanceOutputFixture` provide native setup seams.
Remove legacy Time/UI dependencies when adapting them; the legacy UI driver is
not a split-Core acceptance harness.

For applicable data paths, select the actual addon CPU/provider/key and complete
a real job. Compare accepted output and normalized sample deltas, cancellation
and saved-job recovery against the expected path. Test shared and external
observation overlap explicitly so each output contributes once. Mere addon
installation or a shared hook firing is not addon-specific proof.

Run addon-absent controls on the relevant target family. Use retained contract
fixtures under `shared/src/test/resources/integration-contracts` for unsupported
API variants, plus bounded native negative cases for changed adapter families.
Require actionable local diagnostics and a successful native craft afterward.
Keep unsupported contracts distinct from a selected adapter whose expected hook
never fires. Do not weaken required native gameplay injections.

Record one evidence row per integration/target with owner, exact graph, selected
contract, scenario, expected observation, result and exclusion reason where
applicable. Compare M1's audited consumers and the historical Forge bridge.
Report tested SHA/JAR hashes and local results separately from CI in #821/#817.
Missing applicable data-path evidence blocks completion; presentation-only rows
remain explicitly assigned to their later milestone.
