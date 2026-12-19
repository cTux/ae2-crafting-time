# M6 Time presentation and controls

[Scope and status](spec.md) · [M6 #823](https://github.com/cTux/ae2-crafting-time/issues/823)

Replace Time's bootstrap with the existing TTC presentation, commands, stats,
notifications and supported suspension controls. Time 2.0.0 requires Core and
AE2, not Guide, Monitor or Debug. Preserve the existing screens and behavior.
Do not extract guide content, monitor gameplay or Debug logging in this milestone.

## Ownership and callers

Core keeps profiling, persistence, execution hooks, M4 data integrations and M5
settings. Compile Time against Core output with an explicit source/resource
allowlist. Do not package a second engine or duplicate native data mixins. Replace
the bootstrap-only artifact checker with exact ownership checks; do not simply
remove the rule that currently rejects legacy-package classes in non-Core JARs.

| Consumer | Existing path | Extraction boundary |
| --- | --- | --- |
| Plan/Status row reads | `StatsRequestHandler.collect`, `StatsRequestContext`, row request IDs | Authorized bounded Core snapshots for entries, reasons, chance output, waiting and remaining time; retain rate limits and stale-context rejection |
| CPU-list totals/sorting | `CpuTtcRequestHandler.collect` | Bounded current-grid CPU batch reads; preserve identity/order mapping and request bounds |
| Single selected CPU | `CoreReadApi.remaining` | Keep its selected-CPU authorization; do not weaken it to implement the whole list |
| Stats/details/reset commands | Existing command/menu handlers | Read Core snapshots; route changes through explicit authorized internal operations, not mutable store exposure |
| Private warnings and highlights | `CorePresentationSink.Delivery`, `DelayedNotificationServer`, preference and highlight packets | Time owns delivery/preferences; Core owns observations and authorized locate operations |
| Suspension control | Forge `CraftingSuspensionC2S` to `CoreSuspensionOperation` | Time owns control and packets; Core validates and changes execution |
| Settings | M5 owner registry and Core settings transport | Time contributes/consumes its existing keys; no second settings writer or legacy options transport |

`StatsRequestHandler` currently directly reads network identity, block reasons,
chance output, profile entries, waiting ticks and remaining estimates from
`ProfilerBridge`. `CpuTtcRequestHandler` reads estimates for several CPUs.
Introduce narrowly scoped internal Core queries where the current public API is
insufficient. Resolve menu/grid/player context on the server and return immutable
bounded results. Preserve unknown estimates as unknown. Keep plan batch and
command contexts explicit rather than allowing arbitrary client-supplied grids.

Install Time's `CorePresentationSink.Delivery` once. Preserve tick, clear-key,
clear-scope, logout and resynchronization behavior. Reinstall/reset in the correct
server lifecycle order so a second world works and removal leaves a no-op sink.
Time must not produce a sample while observing one. Keep notification switches
and private recipient behavior intact.

## Presentation and suspension

Preserve native plan/status rows and totals, CPU-card totals and TTC sorting,
confidence/accuracy tooltips, compact numbers, recurrence/stored-variant labels,
click details/reset/provider location, player commands and warning preferences.
Keep optional terminal, Tree, Requester, AELIS and NeoEco Status presentation with
Time. Keep Core's data-adapter selector separate from Time's UI selector.

Forge suspension remains limited to the standard native CPU/logic. Preserve
server-thread checks, enabled switch, valid menu, container and selected-CPU
context, exact supported CPU/logic types and matching job UUID. Do not enable
unsupported custom CPUs or imply support on Fabric/NeoForge. Live native cases
cover accepted pause/resume and a feasible stale/disabled request. Forced invalid
CPU types, mismatched job/container identities and wrong-thread requests belong
in focused operation tests when a native fixture cannot safely produce them;
label these separately from live UI evidence.

Create explicit Time mixin configurations. Optional presentation injections use
`require = 0`; verify their remapped production targets and native client startup
on each affected family. Required gameplay/data hooks remain strict in Core.
Use Forge reobfuscation, Fabric Loom remapping and existing NeoForge production
pipelines for Time and its isolated driver. Keep side-only classes off dedicated
startup and preserve connection capability checks before sending Time packets.

## Compatible graphs

Use `scripts/run-client-versions.json`, the effective suite catalogue and sealed
manifests to record actual selected leaves and hashes. Historical suite counts
are not proof that every leaf applies to the split. Native pins are Forge
47.4.23/AE2 15.4.10, Fabric 0.19.5/AE2 15.1.0, NeoForge 21.1.251/AE2 19.2.18,
and NeoForge 26.1.2.109/AE2 26.1.10-beta. Java is 17/17/21/25.

| Target | Applicable presentation graphs |
| --- | --- |
| Forge 1.20.1 | Compatible native and terminal/Tree/Requester graph; focused AELIS 1.1.4 and NeoEco 20.5 Status graphs where selected; main NeoEco 20.4.2 pin does not prove 20.5 |
| Fabric 1.20.1 | Native and compatible Requester/wireless paths; no Fabric Tree runtime artifact claim |
| NeoForge 1.21.1 | Native and compatible Tree/Requester/terminal paths; Data Energistics and Lightning Tech/Thunderbolt run separately |
| NeoForge 26.1.2 | Native target-specific rendering/input and compatible terminals; no pre-26 Tree/Requester claim |

Retain NeoForge NeoEco #627 and OmniSequence #459 exclusions, ExpandedAE's
focused-only boundary, unpinned targets and alternative same-ID addon graphs.
Do not qualify unsupported integrations by silently substituting a version.
Data's installed-addon JEI/Tree minimums and transitive dependencies still apply.
GuideME required transitively by AE2 is not the split Guide addon.

## Driver and verification sequence

Adapt existing `CraftPlanScenario`, `CpuListTtcScenario`, `CraftingTreeScenario`,
`MeRequesterFixture`, `CompactHoverNumbersScenario`, diagnostic scenarios and
terminal fixtures into the split Time driver. It must require actual split
Time/Core, not introduce legacy Time. Reuse existing native clients, world
markers, provisioner and runner contracts. Parent orchestration may select
isolated graphs around those scripts; no new launcher is needed.

1. Inspect production and driver JAR ownership and remapped targets. Run focused
   request/operation tests after PR creation, retaining existing bounds and
   permission checks. Check dedicated startup on every target.
2. Run the effective compatible existing presentation suite on all four targets,
   followed by affected focused graphs. Compare Plan/Status output, tooltips,
   sorting, details, warnings and controls to the recorded legacy baseline.
   Review actual captures; compilation and semantic checks alone do not prove UI.
3. On every target run AE2 + Core + Time without Guide/Monitor/Debug. Complete a
   controlled craft and record history/sample counts and visible presentation.
   Repeat without Time on a disposable copy: collection and saved units remain,
   Time UI/notifications disappear. Reinstall Time and prove no duplicate sample.
4. Use connected scenarios for request/response, private warning recipient,
   disconnect/reconnect and stale-menu behavior. Record whether recipient tests
   use one client sequentially or actual simultaneous viewers. Run Forge native
   suspension acceptance/denial and separate forced-negative operation tests.
5. Verify M5 Time settings affect its rendering/delivery through Core without
   reimporting legacy values or overwriting settings for absent owners.

Use copies rather than opening M1 worlds with missing content owners. Revalidate
graph hashes and source markers. Launch through the current VM guard with bounded
phases, exact process ownership and clean shutdown. Record scenario, timestamp,
duration, source/JAR hashes and tested SHA in #823/#817. Report local evidence and
GitHub CI separately. M6 does not qualify full-world migration or later addons.
