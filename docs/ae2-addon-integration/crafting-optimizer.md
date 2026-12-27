# AE2 Crafting Optimizer coexistence

[Issue #441](https://github.com/cTux/ae2-crafting-time/issues/441) tracks
[ACO](https://github.com/syarukasu/ae2-crafting-optimizer).
Keep it out of the ordinary prepared clients. Use the
[isolated matrix](../../scripts/crafting-optimizer-versions.json) with
`scripts/run-client.ps1 -VersionMatrix scripts/crafting-optimizer-versions.json`,
a target, `-ResolveOnly -Packaged` and a disposable `-RuntimeDirectory`.

## Release boundaries

The investigation used Crafting Time 2.0.3 and Core 1.0.4 with default
addon settings on both sides of an integrated server. As of December 27,
2026 the published targets did not include Fabric 1.20.1 or NeoForge 26.1.2.

| Minecraft and loader | AE2 | ACO | Observation |
| --- | --- | --- | --- |
| Forge 1.20.1, 47.4.23 | 15.4.10 | [3.0.6](https://github.com/syarukasu/ae2-crafting-optimizer/releases/tag/v3.0.6) | Two simultaneous native crafting jobs returned 32 planks from eight logs in 82 ticks. Core recorded zero samples. The control recorded eight. |
| NeoForge 1.21.1, 21.1.251 | 19.2.18 | [3.0.0](https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-optimizer/files/10201287) | Creating a grid failed even without Core or Crafting Time. ACO required four injections into provider registration and removal and found two. |
| NeoForge 1.21.1, 21.1.251 | 19.2.18 | [2.0.5](https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-optimizer/files/9491693) | The addon's experimental engine requires AE2 19.2.17. The isolated matrix uses that version. |

## Provider lookup

ACO 2.0.5 redirects the provider's adapter lookup. Core used to redirect
the same call and failed startup when ACO applied first. Core now observes
the returned target. It leaves the lookup, its arguments and its result
under the control of AE2 and any installed provider optimizer.

## Qualification

Compare each diagnostic profile with ACO removed. Submit two equivalent
calculations in one tick and assign the resulting jobs to different CPUs.
Check both final outputs and samples. Run a separate processing chain through
completion and inspect its live estimate, cleared total and profiler records.
Exercise the CPU list through cancellation, replacement and world reload.
A standard crafting CPU retains its byte limit. The native fixture does
not qualify extended orders or third-party CPU engines.
