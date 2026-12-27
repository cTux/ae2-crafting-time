# Data Energistics Trinity CPU profiling

Implementation and runtime evidence are tracked in [PR #912](https://github.com/cTux/ae2-crafting-time/pull/912).

Trinity CPU profiling supports Data Energistics 3.3.5 and
[3.4.7](https://github.com/ModularMCLib/DataEnergistics/releases/tag/v3.4.7-1.21)
on NeoForge 1.21.1. The compatible client keeps 3.3.5. The latest diagnostic
client uses 3.4.7. Both adapters check the worker methods and inventory calls
before attaching. In 3.4.7 the plan uses fastutil collections and the exact
dispatch and withdrawal callbacks moved.

The focused 3.4.7 check used NeoForge 21.1.251 with AE2 19.2.20, GuideME
21.1.22 and LDLib2 2.2.52, the addon's minimum versions for those three mods.
It also needed MixinExtras NeoForge 0.5.5 and AE2 Wireless Terminals 19.6.1.
Without Wireless Terminals, Data tried to register its hotkey after AE2 had
finished registration. The counted craft and reload checks passed. The
follow-up Plan showed learned TTC with all three completed copies in ME.
On 3.3.5, collect the copies before requesting another batch
([#751](https://github.com/cTux/ae2-crafting-time/issues/751)).

Issue: [#740](https://github.com/cTux/ae2-crafting-time/issues/740)

Planning: [Technical design](technical-design.md) and [implementation plan](implementation-plan.md).

## What needs to change

Trinity runs crafting jobs through its own CPU logic. Crafting Time's native AE2
CPU hooks cannot observe that execution. The disposable real Trinity fixture
confirmed the gap on implementation PR #748 at commit
`bc8a8d4884c86a0e36712d23f67ba9f7851ed759`: a nonzero native worker
completed a sand-to-glass craft with accepted waiting decrement and network
inventory change, while the server recorded no new profiling sample. The
retained evidence is under `build/issue-740/baseline-20261021-bc8a8d48/`.

## Split module behavior

The compatible group passed the ordinary provider, glass, three book copies,
cancellation and replacement, global profiling, blocked dispatch and admission
checks with AE2 19.2.18 and LDLib2 2.2.40. The separate native lifecycle
also passed without Data Energistics.

Core validates the selected worker against the native menu and the grid CPU
list. The native worker can write its final tag after its grid detaches.
Core keeps the original network in the saved estimate and checks the live
network, job UUID and output again when attaching it. The reload fixture
holds one physical output back across two launches and checks that completing
it advances the estimate without adding timing for work started before exit.

[#518](https://github.com/cTux/ae2-crafting-time/issues/518) qualified a native AE2
CPU with an Adaptive Pattern Provider. Its [qualified boundary](../ae2-addon-integration/data-energistics.md)
stays valid and separate. This work does not qualify every Data Energistics
machine, provider mode, custom key type, or addon combination.

## Required behavior

| ID | Acceptance criterion |
| --- | --- |
| TR-01 | A disposable fixture forms the real Trinity main and CPU structures, publishes their CPUs on the fixture network, selects Trinity, and completes a real craft. Before adapter implementation, retain independent dispatch, accepted-output and completion evidence alongside the missing new server sample. A fake host, direct profiler call, or ordinary CPU is not this baseline. |
| TR-02 | Use the actual executing worker `ICraftingCPU` as the profiler scope. Preserve `networkId + outputId`, normalized item/fluid amounts, job identity and worker isolation. Coordinator submission must not create a second sample or job estimate. A completed supported craft creates exactly the samples justified by its accepted outputs and learns TTC for a reopened Plan and active worker Status. |
| TR-03 | Account committed logical quantities, including counted batches and partial returns. Preparation, rejected dispatch, simulated insertion, duplicate callbacks and returned reusable tools must not create output samples. Include reusable registration, rollback, completed outputs and cancelled suffixes in the accounting contract. |
| TR-04 | Finish or cancel only when the upstream job actually terminates. Clear unfinished accounting on cancellation, failed submission, worker replacement and invalid recovery. A fresh job in the same logical worker slot (with Trinity's new native worker object and job UUID) must not inherit pending quantities or timings. Reload must preserve valid learned history and recover only a matching job/network/output estimate through the existing recovery lifecycle; it must not manufacture a sample from unknown pre-reload timing. |
| TR-05 | Quantity and capacity conversions must be checked. Representable counted and reusable quantities work normally. If a quantity cannot fit the existing profiler representation, suppress that job's live profiling/estimate, clear its pending accounting and emit one diagnostic; continue the native craft unchanged. Never truncate, saturate into a misleading sample, or loop once per enormous logical count. CPU storage and provider admission capacity are not measured parallel slots. |
| TR-06 | Select the optional adapter by a checked API contract only on NeoForge 1.21.1. Addon-absent and incompatible-contract cases skip it safely with existing diagnostics. Keep Data Energistics optional, its minimum at 3.3.5 without a new upper cap, and other targets unchanged. Production JARs contain no fixture code or bundled addon classes. |
| TR-07 | Add a server integration switch for Trinity profiling, default On like the existing CPU integrations. Global Profiling and this switch both apply to worker samples, live estimates and recovery. Turning it off clears live tracking; turning it on must not resume stale pending work. Preserve already learned history. Update English/Ukrainian option text, GuideME and wiki documentation together. |
| TR-08 | Verify real Trinity CPU selection, Plan and active/completed Status contents, accepted dispatch/output, learned TTC, cancellation/new job and restart. Retain exact source/JAR identities, observations, screenshots and manual review. Verify ordinary native crafting both with Data present and absent. Keep unsupported or untested modes explicit in the final support boundary. |

## Limits and completion

Use [Data Energistics 3.3.5](https://github.com/ModularMCLib/DataEnergistics/releases/tag/v3.3.5-1.21)
with AE2 19.2.18 on NeoForge 1.21.1. The reference JAR is
`data_energistics-1.21.1-3.3.5.jar` from CurseForge project `1565514`, file
`9095664`. The focused Crafting Status run passed
all 14 checks, including the live renderer probe, and restored the options
after a restart. [Issue #672](https://github.com/cTux/ae2-crafting-time/issues/672)
records the artifact hashes.

Data Energistics 3.2.2 is incompatible with AE2 19.2.18. Its required mixin
targets `CPUSelectionList.formatStorage`, which that AE2 version lacks.
Data 3.3.5 uses the byte amount and info bar calls in `drawBackgroundLayer`.
A successful Crafting Plan check alone misses this failure.

The focused Data check runs separately from Lightning Tech and Thunderbolt
Core. [Issue #742](https://github.com/cTux/ae2-crafting-time/issues/742)
covers the combinations that passed with both addons installed.

Counted/reusable correctness is mandatory; a hook firing is not proof. Pure
boundary tests can prove arithmetic and lifecycle policy, but actual Trinity
execution must prove the adapter reaches those boundaries. If a required runtime
case cannot be constructed, record it as an unmet gate rather than broadening a
support claim or silently excluding that criterion. Truly unrepresentable
quantities are the explicit fail-closed case in TR-05, not permission to exclude
ordinary counted or reusable work.

Completion requires the fixture baseline, implemented adapter, current-head
review and CI, required focused runtime evidence, and truthful support docs.
Automatic screenshot gates may remain `REVIEW_REQUIRED` without qualified
baselines; record the separate manual review and never relabel them as passed.
