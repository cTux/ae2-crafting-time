# Split AE2 Crafting Time into five mods

Status: finished

Scope: First coordinated release of five independently versioned mods in the existing `ae2-crafting-time` repository.

Issue: [Migration tracker #817](https://github.com/cTux/ae2-crafting-time/issues/817)

Planning: [Milestones and acceptance checks](implementation-plan.md)

The [M10 upgrade checks](https://github.com/cTux/ae2-crafting-time/issues/827#issuecomment-7912175609)
covered 154 cases across four targets. The [release workflow](https://github.com/cTux/ae2-crafting-time/pull/852),
[Discord routing](https://github.com/cTux/ae2-crafting-time/pull/854) and
[launcher fix](https://github.com/cTux/ae2-crafting-time/pull/855) are merged.
The [M11 release record](https://github.com/cTux/ae2-crafting-time/issues/828#issuecomment-8041794435)
links all twenty verified downloads on GitHub and CurseForge and the eight clean
installation checks. Modrinth was outside this release.

## What players install

M3's Core engine is merged at `7f103688b6f2461c3c746b3ec0bfc92c33bc2dc9`.
M4 and M5 are complete through `ca8ef03581c3235bc449e3693066dd706d31e65d`.
M6 through M10 are complete; see the [migration tracker](https://github.com/cTux/ae2-crafting-time/issues/817) for per-target evidence.
M3 native-engine evidence does not qualify optional addon paths.

Core collects the approved crafting data even when installed alone with AE2.
It exposes Configure in the mod list. It adds no gameplay screens, blocks,
overlays or player notifications. Players choose the features they want by
installing addons. None requires another addon.

| Artifact | First split version | Required dependencies | What it owns |
| --- | --- | --- | --- |
| `ae2-crafting-core` | 1.0.0 | AE2 | Server engine, data integrations, read-only queries, shared settings and UI |
| `ae2-crafting-time` | 2.0.0 | AE2, Core | Time to craft (TTC) displays, notifications, controls and integrations with existing screens |
| `ae2-crafting-guide` | 1.0.0 | AE2, Core, GuideME on Forge and NeoForge, Fabric API on Fabric | Book, recipes, navigation and chapters for installed mods. Fabric uses AE2's native guide support |
| `ae2-crafting-issues-monitor` | 1.1.0 | AE2, Core, Fabric API on Fabric | ME Crafting Issues Monitor block, menu and custom screen |
| `ae2-crafting-debug` | 1.0.0 | AE2, Core, Fabric API on Fabric | Optional dedicated diagnostic logs for the whole installation |

Publish all five for Forge and Fabric 1.20.1, NeoForge 1.21.1 and NeoForge
26.1.2. Keep [the release matrix](../../scripts/release-matrix.json) as the
target inventory. Version the mods independently. Declare required dependencies
in loader metadata and on each CurseForge and Modrinth file so launchers can
resolve them. A manually copied JAR still needs its dependencies installed.
Reject missing required versions with a clear loader message. Check optional
capabilities before use and disable only the affected integration.

To use an existing monitor, install AE2, Core and Monitor. Add Guide to craft one.
Adding Time should display estimates based on the history Core already learned.
Adding Guide should reveal the relevant chapters. Removing Debug should stop
its file output without changing crafting.

## Where to look

- [Ownership and interfaces](design.md) covers collection, integrations, permissions, public reads and internal operations.
- [Settings, screens and the guide](presentation.md) covers contributions from our mods and the limits of the UI work.
- [Debugging](debugging.md) defines the logging contract and privacy checks.
- [Upgrade and recovery](migration.md) covers existing worlds, settings, IDs, mixed installations and release checks.
- [Implementation plan](implementation-plan.md) maps acceptance checks to GitHub issues.

The [current architecture](../architecture.md), [dependency inventory](../dependencies.md)
and [release instructions](../release.md) continue to describe the existing
build. This proposal changes no runtime behavior, metadata or release files.
