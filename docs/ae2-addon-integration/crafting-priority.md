# AE2 Crafting Priority coexistence

[Issue #442](https://github.com/cTux/ae2-crafting-time/issues/442) covers
[Crafting Priority 1.0.0](https://modrinth.com/mod/ae2-crafting-priority).
The December 27, 2026 checks used Crafting Time 2.0.3 and Core 1.0.4 at
`06673b3c` on both sides of an integrated server.

| Minecraft | Loader | AE2 tested | AE2 minimum in addon | Modrinth file |
| --- | --- | --- | --- | --- |
| 1.20.1 | Forge 47.4.23 with GuideME 20.1.15 | 15.4.10 | 15.0.0 | [LN7jfhUj](https://modrinth.com/mod/ae2-crafting-priority/version/LN7jfhUj) |
| 1.20.1 | Fabric 0.19.5 with Fabric API 0.92.11 | 15.1.0 | 15.0.0 | [TsLouaTt](https://modrinth.com/mod/ae2-crafting-priority/version/TsLouaTt) |
| 1.21.1 | NeoForge 21.1.251 with GuideME 21.1.19 | 19.2.18 | 19.0.0 | [v59VAncz](https://modrinth.com/mod/ae2-crafting-priority/version/v59VAncz) |

No NeoForge 26.1.2 file was published. AdvancedAE was absent. Its optional
mixin targets generated warnings on Forge. The native jobs ran successfully.

## What the addon changes

The [source](https://github.com/yuhhamu/AE2CraftPriority/tree/390f4111f0aea404704a279860275bd93ae8a43c)
and released mixins put an extra priority screen between amount and confirmation.
The addon passes the selected value through submission, sorts CPU iteration
by descending priority and clears the value when the job finishes. It appends
`@priority` to busy CPU labels in the status menu. The server still dispatches
native patterns and accepts outputs through AE2. Crafting Time uses its usual
profiling hooks and CPU identities. No new packet or timing adapter is needed.

## Reproduce the checks

Use [the isolated matrix](../../scripts/crafting-priority-versions.json) with
`scripts/run-client.ps1 -VersionMatrix scripts/crafting-priority-versions.json`
and a target from the table. Use `-ResolveOnly -Packaged` and a disposable
`-RuntimeDirectory` for staging. The NeoForge matrix also resolves GeckoLib
4.9.2 as requested by Modrinth. The initial native fixture ran without it.
Keep the addon out of the ordinary client profiles. The stock automation
expects AE2 confirmation directly after amount selection.

1. Connect two CPUs to one blocking provider facing a furnace. Block the
   input with cobblestone and submit 64 raw iron to ingots and two sand to glass.
   Set the first CPU to −10 and the second to 100 with `CraftPriorityApi.setPriority`.
2. Clear the input. Both dispatches must be sand. In the disposable driver
   the fixture exchanged each sand for a glass through the provider and held
   the machine again before cancelling iron. Two glass entered storage, the
   profiler recorded glass samples and both idle CPUs returned to priority zero.
3. Continue through the extra screen and check Plan, a fresh craft, partial
   progress, completion, cleared totals and Status controls. The temporary
   driver called the same confirmation handler as Next.
4. For the CPU list, expect `Gamma CPU@0` while busy. Keep the serial, tooltip,
   sort order, selection, cancellation, replacement and relaunch checks intact.

## Screen results

Plan, CPU and Status controls passed on all three targets, including the
CPU list after restart. Priority and TTC controls remained separate.
On 1.20.1 the Next button touches the last letter of the English hint on
the addon's own priority step. The same overlap appeared on Fabric with
Crafting Time and Core removed. NeoForge 1.21.1 places Next beside the input
and leaves the hint clear. Recheck the 1.20.1 screen when an updated addon
moves the button or the hint.
