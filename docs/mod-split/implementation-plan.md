# Migration milestones

[Specification and status](spec.md) · [Orchestrator #817](https://github.com/cTux/ae2-crafting-time/issues/817)

Use the parent issue to coordinate approvals, dependencies and evidence.
Each row links to a separate milestone issue. The full sequence is authorized.
The remaining milestones stay on `backlog` until their prerequisites pass and
their implementation holds are removed. The table shows technical prerequisites.

| Milestone | Depends on | Acceptance evidence |
| --- | --- | --- |
| [M1 · Audit AE2 APIs and freeze the pre-split compatibility baseline](https://github.com/cTux/ae2-crafting-time/issues/818) | None | Reviewed AE2 gap list, existing callers, ownership map and restorable fixtures |
| [M2 · Build five independent artifacts for all four targets](https://github.com/cTux/ae2-crafting-time/issues/819) | M1 | 20 production JARs, correct required dependencies, isolated drivers |
| [M3 · Move profiling, diagnostics and persisted state into Core](https://github.com/cTux/ae2-crafting-time/issues/820) | M2 | Core alone learns, persists and authorizes reads. No duplicated samples |
| [M4 · Move optional data integrations behind the internal Core API](https://github.com/cTux/ae2-crafting-time/issues/821) | M3 | Per-integration evidence with optional mods present, absent and incompatible |
| [M5 · Share configuration and custom UI components through Core](https://github.com/cTux/ae2-crafting-time/issues/822) | M3 | Configure works alone. Existing UI, migrated values and server permissions survive |
| [M6 · Move TTC presentation and suspension controls to Time 2.0.0](https://github.com/cTux/ae2-crafting-time/issues/823) | M4, M5 | Baseline screens and warning behavior match. Unauthorized suspension fails |
| [M7 · Extract the independent ecosystem Guide 1.0.0](https://github.com/cTux/ae2-crafting-time/issues/824) | M5 | Legacy books open. Chapters follow the installed set on both guide systems |
| [M8 · Decouple Issues Monitor 1.1.0 from Time and Guide](https://github.com/cTux/ae2-crafting-time/issues/825) | M5 | Usable without Guide. Old blocks, filters and private highlights work |
| [M9 · Include Debug 1.0.0 and dedicated diagnostic logs in the split](https://github.com/cTux/ae2-crafting-time/issues/826) | M4, M5 | Correlated sanitized traces, rotation and failure handling. No gameplay change |
| [M10 · Verify upgrades and addon combinations across all supported targets](https://github.com/cTux/ae2-crafting-time/issues/827) | M6, M7, M8, M9 | Two-start upgrade comparisons, multiplayer checks and recovery rehearsal |
| [M11 · Prepare and release all five mods in dependency order](https://github.com/cTux/ae2-crafting-time/issues/828) | M10 | Approved files, independent histories and clean install checks for each target |

## Sequence

M9 follows the [Debug diagnostics plan](m9-debug.md), with actual connected
production traces and separate writer/privacy failure checks.

M8 follows the [Monitor extraction plan](m8-monitor.md), including the independent
recipe, intact old-grid restoration and recipient-only highlight evidence.

M7 follows the [Guide extraction plan](m7-guide.md). Its contribution contract
does not substitute for M8 Monitor or M9 Debug feature qualification.

M6 follows the [Time extraction plan](m6-time.md), including compatible UI
graphs, production remapping and no-Time collection comparisons.

M5 follows the [settings ownership and migration plan](m5-settings.md).

M4 follows the [integration plan](m4-integrations.md), retaining excluded and
unpinned target boundaries rather than claiming universal addon qualification.

M3 uses the [Core extraction and verification plan](m3-core.md), including
the historical SavedData transplant and separate grid-incident checks.

M1 completion is linked from the [canonical status](spec.md). M2 follows the
[artifact and loader plan](m2-artifacts.md); bootstrap acceptance does not complete
the behavior assigned to M3 through M9.

M1 identifies API gaps and protects existing data. Review the findings against
the [design](design.md) and [migration requirements](migration.md) before M2.
Use the [M1 audit and capture plan](m1-baseline.md) to produce and review that evidence.
If a loader cannot preserve an identifier or existing caller, record the
conflict and resolve it before extraction.

M2 prepares the build and M3 gives data a single owner. M4 and M5 can then
proceed independently. M6 through M9 use those contracts. Agree on Debug
event fields early so each owner supplies its own evidence. M9 needs a full
installation for its final trace even if its logging work starts earlier.
Do not publish intermediate combinations.

## Verification matrix

The [M10 plan](m10-upgrade.md) enumerates all six addon pairs and defines
current-run versus prior-SHA evidence reuse for each contract.

Repeat the following on Forge 1.20.1, Fabric 1.20.1, NeoForge 1.21.1 and
NeoForge 26.1.2. Include the target's guide framework whenever Guide is present.

| Installation | Check |
| --- | --- |
| AE2 and Core | Configure, approved collection and restart. No addon gameplay UI |
| Core with each addon separately, always with AE2 | Time displays, Guide navigation, Monitor crafting and Debug logs work independently |
| Core and pairs of addons with AE2 | Chapters appear correctly, the monitor recipe works with Guide, consumers agree on one history |
| Complete set | Compare the same job across displays, incidents and logs. Remove and restore optional consumers on copies |
| Missing or incompatible requirements | Clear loader errors for hard dependencies. Optional hooks fail locally |
| Integrated and dedicated servers | Side-safe startup, authorized requests, two viewers, stale edits, grid changes and reconnects |

Use the repository's coverage rules for changed executable behavior, packet
and save checks for changed formats, and remapped target and client checks
for changed optional presentation hooks. Record each tested revision, exact
versions, CI results, live evidence and gaps in the milestone and parent.
Distinguish simulations from live multiplayer evidence.

M10 signs off the [upgrade checklist](migration.md). M11 prepares the release
matrix, separate version histories, dependency metadata, player instructions
and dry runs. Obtain release approvals before publishing Core, then the four
addons including Debug. Verify downloads and dependency resolution on each
platform. Close #817 only when every milestone has evidence.

The current staged release scope and implementation checks are in [M11 release execution](m11-release.md). Its explicit holds apply before the full publication sequence above.
