# M1 audit and old-world baseline

[Scope and status](spec.md) · [M1 issue #818](https://github.com/cTux/ae2-crafting-time/issues/818)

M1 completion and per-target verification are recorded in the
[completion evidence](https://github.com/cTux/ae2-crafting-time/issues/818#issuecomment-7854769198).
The retained local evidence is under `build/m1/5d9c58e014709d0b6d2afd49e6fb1c60451326d2/`;
the merged checkpoint is `ce3461f10ecf528cdb6ae377f2d39b681152774f`.
The plan below describes that capture scope, not a pending extraction.

M1 records the current monolith and captures restorable worlds before extraction.
It does not move production code, introduce a new API, change registry ownership
or test unreleased split combinations. Keep the original requirements in
[migration.md](migration.md). A completed plan is not fixture evidence.

## Audit the current build

Freeze the source revision and record the exact loader, Java, AE2, guide framework,
Monitor and optional addon versions for each of the four release targets. Resolve
these from the build and artifact manifests, not from a latest-version search.

Produce one inventory with a row for every source set, packet registration and
layout, persisted field, registry entry, integration and release artifact. Each
row needs its current location, current caller or reader, proposed owner, target
differences and compatibility action. Include build metadata and resources, not
just Java packages. Every old key and identifier gets exactly one future owner.

Compare the pinned AE2 interfaces for CPU enumeration, job status, elapsed time,
progress and requester callbacks. Record the signature on each target and the
remaining learned-data gap before proposing a Core method. Record thread, units,
unknown values and access rules for each proposed result.

Trace `ExternalCpuProfiling` on Forge through `ProfilerBridge`, and search the
actual dependency JARs as well as repository sources for callers. Preserve its
legacy binary entry points until a reviewed compatibility path replaces them;
do not infer that there are no external callers from a source-only search.
Trace `NetworkDiagnostics` through `MonitorMenu`, `IssueService` and the highlight
packet. Separate immutable reads from authorized operations without weakening
the current menu, grid, dimension and provider checks. Record the exposed
`IssueHistory.Filter` dependency explicitly.

## Prepare disposable capture worlds

Use the existing [prepared client workflow](../dev-client.md) and its source-only
markers. The runner selects the Forge source world for both 1.20.1 targets and
the matching source world for each NeoForge target. Fabric's
`ae2-crafting-time/1.20.1-fabric/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/FabricBaseFixture.java`
provides its native setup; the absence of a separate Fabric source marker is not
a reason to invent another source world. Check that setup against M1 content
before capture, and extend only development fixtures where it is insufficient.

Verify all four prepared `launch.json` manifests, guest Java 17/21/25 paths,
dependency hashes, source markers and clean process lifecycle before launching.
Reuse the existing VM and runner; prepare a missing exact native installation
through that workflow. Never use an unrelated player world. Source worlds remain
read-only, and all setup and missing-addon experiments run on marked copies.

For each target, create custom client and server settings, learned samples,
active and resolved incidents, a placed and inventoried monitor, and actual guide
stacks. Record expected values and the actual book tags or components. Record
active incidents before stopping and the documented restart closure afterward;
do not require transient jobs or active warnings to survive shutdown.

For the Fabric capture, prepare a marked copy of the Forge source world with
`scripts/copy-ui-smoke-fixture.ps1` using target `1.20.1-fabric` and the
appropriate scenario. This keeps the fixture coordinates and overlay while
replacing `level.dat` and `level.dat_old` with Fabric-native metadata. Verify
the resulting copy and leave the source world unchanged; do not launch Fabric
against the Forge metadata, which references unavailable Blood Magic dimensions.

Stop cleanly and preserve the world, client configuration, world serverconfig,
original JAR set and a manifest containing relative paths and SHA-256 hashes.
Keep archives outside tracked source and link retained evidence from the report.
Record the source revision and exact artifact identities separately from later
documentation commits. Existing generic smoke worlds alone do not satisfy M1.

## Verify and review the baseline

Restore each archive into a new disposable instance with its original JAR set.
Confirm settings, samples, incident history, block placement and guide identity.
Retain both the before-stop and restored observations and explain expected
transient changes. Check source hashes stayed unchanged.

Investigate missing-addon behavior on fresh copies. Record which existing owner
provides each registry ID and whether removal would discard content. Stop before
saving when that risk exists. A missing Guide or Monitor content owner must have
a reviewed preservation strategy before extraction; M1 does not claim that
unimplemented split combinations work. Rehearse restoring the complete matching
backup and original binaries together.

Review the per-target inventory, API gaps, caller compatibility, registry-owner
decisions and restore evidence against #818's three acceptance checks. Record
the PR, tested revision, versions, evidence paths and unresolved gaps in #817.
An unresolved preservation decision or missing target capture blocks M1
completion. The full #817 milestone sequence is authorized. M2 still
starts only after M1 evidence passes review and the existing `backlog` hold is
removed for that milestone.

## Development-only M1 driver contract

The separate Monitor test driver can add M1 observations to its existing
two-launch disposable scenario with `-Dae2issuesmonitor.test.m1=true`. Keep
`-Dae2craftingtime.test.scenario=monitor`, the `monitor-<12 hex>` world name,
and the matching `.monitor-disposable` marker. Use
`-Dae2issuesmonitor.test.reload=true` on the second launch. The M1 mode seeds
one item sample for `minecraft:diamond` (amount 4, duration 60 ticks), puts a
Monitor and the target's actual guide stack in inventory slots 0 and 1, and
checks the placed Monitor, saved sample, exact guide item and data, and the
original active incident's resolved state after restart. It writes the original
incident UUID to `.m1-active-id` in the marked world and writes
`m1-before-stop.txt` and `m1-restored.txt` to the
scenario output directory. Client and server settings are prepared and archived
by the runner; the driver does not invent config values.
