# M10 upgrade, combinations and recovery

[Scope and status](spec.md) · [M10 #827](https://github.com/cTux/ae2-crafting-time/issues/827)

Verify the implemented split on copies of the audited worlds. Reuse M8 Monitor,
M9 Debug and M1 archive launch infrastructure. Change production only to correct
discovered failures; add narrowly scoped receipt/scenario support where needed.
Do not create another launcher. M10 does not publish or replace M11 release gates.

## Per-target graph matrix

On Forge/Fabric 1.20.1, NeoForge 1.21.1 and NeoForge 26.1.2, include AE2, Core
and their required upstream libraries in every row. Java remains 17/17/21/25.
GuideME required by pinned AE2 is not the Guide addon. Retain existing optional
integration exclusions and exact sealed dependency graphs.

| Addons | Required observation |
| --- | --- |
| None | Configure, actual collection and restart; no addon gameplay UI |
| Time | Displays, warnings and supported controls |
| Guide | Core book content, opening and navigation |
| Monitor | Place an existing Monitor, check incidents and highlight a provider |
| Debug | Native job trace |
| Time + Guide | Time chapters and actual display |
| Time + Monitor | Same job/history in display and incident views |
| Time + Debug | Job correlation through display/notification |
| Guide + Monitor | Monitor chapter and crafting with the guide book |
| Guide + Debug | Guide discovery/diagnostic path and Core trace |
| Monitor + Debug | Job, page and highlight/incident correlation |
| Time + Guide + Monitor + Debug | Same stalled/recovered job across displays, incidents and logs |

These are 12 graph rows per target, 48 total, including all six pairs. Full-set
success does not prove pair independence. Each row requires observable behavior,
not metadata alone. Reuse qualifying prior evidence under the rules below;
run missing or invalidated cases through existing harnesses.

## Complete-world upgrade

1. Verify the M1 archive manifest and original world, settings and JAR hashes.
   Copy the complete cleanly stopped world/settings to a new marked disposable
   instance. Preserve source archives and previous evidence.
2. Before boot, inspect the selected graph against world content owners. Require
   Monitor for its registered blocks/items and the framework for historical book
   stacks. Reject an unsafe graph before loading the world. Keep owner-guard
   evidence separate from a native startup result.
3. Install the matching split set. On first start compare IDs, placed/inventory
   items, book tags/components, grid attachment, profile network/output identities,
   normalized units/sample counts, incident history and owner-scoped settings.
4. Stop cleanly and edit a migrated setting. A recorded host-side edit to the
   copied destination file between stopped launches is allowed; retain old/new
   values and hashes. Existing M5 evidence covers interactive editing separately.
5. Start again and repeat comparisons. Prove legacy import did not overwrite the
   edited value. Separate new observations from baseline sample counts; pending
   crafts remain transient and active incidents follow documented restart closure.

For the four exact M1 archives, run the tracked read-only preboot guard before
every marked descendant launch. Supply loader mod IDs from the sealed installed
JAR set, not filenames or expected graph labels:

```powershell
scripts/assert-mod-split-m1-owners.ps1 -Target 1.20.1-forge `
  -M1ArchiveDirectory E:\path\to\m1\archive `
  -CandidateWorldDirectory E:\path\to\saves\monitor-2e10a818f001 `
  -GraphModId @('ae2','ae2craftingcore','ae2issuesmonitor','guideme') `
  -RequireOriginalCopy `
  -ReceiptPath E:\path\to\evidence\m1-owners.json
```

The guard pins the archived complete `SHA256SUMS` digest by target, checks each
source file against that manifest, checks the candidate's exact M1 name and
disposable marker, and rejects missing `ae2craftingcore` or
`ae2issuesmonitor`. Forge/NeoForge also require `guideme` for the historical
book stack; Fabric's AE2 guide does not. Its receipt is a source/owner
preflight, not proof that migrated content survived runtime loading. Use
`-RequireOriginalCopy` on the initial untouched copy to hash every candidate
world file against the M1 manifest; omit it only after a recorded clean stop
and copied descendant. A changed
manifest or non-M1 world needs a separate reviewed owner inventory.
The candidate must be outside the source archive, without filesystem links;
receipts must be outside both protected trees.

For an original-binary recovery boot, add `-OriginalRecovery` and
`-RequireOriginalCopy` to the same command and provide the original loader mod
IDs. This mode requires `ae2craftingtime`, `ae2issuesmonitor`, AE2 and the
target's historical book framework; it rejects split Core, Guide and Debug.
It still checks every original world byte. Independently verify the complete
original JAR and configuration set before launch: this guard checks content
ownership and world provenance, not binary versions or runtime recovery.

Use M8 `monitor-engine` cases `migration-first` and `migration-restart` as the
existing full-grid seam. Extend receipts only as needed. A profiler-only or book
stack transplant is not complete-world evidence. Incidents live in AE2 grid
storage. Preserve the actual 26.1.2 namespaced SavedData and any legacy root file.

## Removal and recovery

Use fresh disposable copies. Removing Time must leave collection intact and
suppress its presentation/delivery; reinstall without duplicate samples. Removing
Debug leaves gameplay/history intact and no dedicated logging. Removing Guide
retains the underlying stack owner/framework; reinstall and verify opening.

Monitor removal from a world containing its registered content is unsafe to save.
The preflight owner guard must reject that graph before boot and explain the
required owner. If an unexpected unresolved registry item appears during any
other launch, stop before saving. Do not claim destructive owner removal is a
supported migration. Restore the matching copy and binaries before retrying.

Rehearse actual recovery on each target: stop, create another disposable instance
from the original untouched world/config backup and matching original JAR set,
boot the old build, and verify original values, blocks, items, grid incidents and
profiles. Never run old binaries against a converted world as a substitute.
Retain source equality and recovery readback receipts.

## Dedicated and compatibility checks

Use M9's dedicated stalled/recovered-job harness for full-set parity/correlation
and M8's privacy harness for sequential genuine Alpha/Beta identities on the same
persistent server plus controlled concurrent recipient-boundary observations.
Distinguish those from simultaneous genuine clients. Exercise stale settings,
grid/menu changes, denied operations and reconnects. One rendered guest client
at a time remains mandatory; use the current guard and exact shutdown workflow.

Every target needs integrated and dedicated evidence. Map each scenario to its
mode; do not multiply every positive graph by both modes without a coverage need.
Keep loader-required dependency negatives and incompatible legacy/split release
checks explicit. Require genuine diagnostics and protocol capability rejection,
not assumptions that an old client understands a new payload. Reuse unchanged
qualified negatives where justified below.

Core's loader metadata rejects a legacy Time release below `2.0.0` or a
legacy Monitor release below `1.1.0` on the same side. Forge and NeoForge use
optional dependency version constraints with no ordering edge; Fabric uses
`breaks`. Test actual old artifacts for each target. The metadata check does
not establish protocol compatibility for a separate remote peer.

## Evidence ledger and reuse

Key each receipt by target, graph, scenario, source SHA and production/driver
artifact hashes. Record loader/Java/dependency versions, timestamps, duration,
result, evidence paths and limits. For reused M2–M9 evidence retain its original
tested SHA and exact contract. Review all relevant production, resource, driver,
protocol and launcher changes since that SHA. Record the delta and why the old
result remains applicable; rerun when the contract or artifact behavior changed.
Never relabel an old capture as a current-head run. Historical test counts alone
are not evidence of current coverage.

Record registry/save/settings comparisons separately from visual checks, runtime
startup, remapped-target inspection, focused tests and GitHub CI. Bind remapping
and startup to the actual production artifact or a documented unchanged artifact.
Maintain an explicit uncovered/blocked list. Report matrix and recovery evidence
in #827 and #817.

## Staging and release boundary

Verify locally staged manual-install JAR sets and prepared-launcher graphs during
M10, including required dependencies and correct artifact ownership. Public
launcher download/resolution, platform metadata, independent release histories,
dry runs and approval remain M11. No upload occurs in M10.

Block release on unexplained lost data, duplicate profiling, broken identifiers,
unsafe repeated import, inaccessible content, unauthorized access, incompatible
requirements or missing evidence. Do not close the migration tracker at M10.
