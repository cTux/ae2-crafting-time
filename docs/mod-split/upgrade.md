# Moving to the split mods

Choose the same target for every download. For current files, see the
[download options](../../README.md#downloads--compatibility). Standalone
replaces Core, Time and Guide together. Remove those separate JARs when
switching to the bundle. Keep Issues Monitor and Debug separate.

On Forge [1.18.2](../dependencies.md#forge-1182) and
[1.19.2](../dependencies.md#forge-1192), use matching newer files on both
sides. Neither needs GuideME. The versions and migration steps below cover
the original split from Time 1.x.

The first split release supports
Forge and Fabric 1.20.1, NeoForge 1.21.1 and NeoForge 26.1.2.

| Download | When to install it |
| --- | --- |
| [Core 1.0.0](https://github.com/cTux/ae2-crafting-time/releases/tag/core-release-1.0.0) | Install with AE2 for shared history and settings. Every addon requires both. |
| [Time 2.0.0](https://github.com/cTux/ae2-crafting-time/releases/tag/release-2.0.0) | Show estimates and warnings and control crafting jobs. |
| [Guide 1.0.0](https://github.com/cTux/ae2-crafting-time/releases/tag/guide-release-1.0.0) | Read the in-game guide and keep existing books working. |
| [Issues Monitor 1.1.0](https://github.com/cTux/ae2-crafting-time/releases/tag/monitor-release-1.1.0) | Keep monitor blocks and items and inspect crafting issues. |
| [Debug 1.0.0](https://github.com/cTux/ae2-crafting-time/releases/tag/debug-release-1.0.0) | Write diagnostic logs for troubleshooting. |

## Upgrade an existing world

1. Stop the client or server cleanly. Copy the untouched world, client config,
   world `serverconfig` directory, and **every original mod JAR** to a backup
   outside the instance. Do not test against your only world copy.
2. Replace the old JARs with the matching set above. Guide requires GuideME on
   Forge and NeoForge. On Fabric, Guide uses AE2's built-in guide support.
   Guide, Issues Monitor and Debug each require Fabric API on Fabric.
3. Do not combine Core with Time older than 2.0.0 or Issues Monitor older than
   1.1.0. Do not remove Guide or Monitor from an existing world that contains
   their book or monitor content; a missing owner can make that content
   unavailable when the world saves.
4. Start the copied world, inspect crafting history, settings, guide books and
   monitor blocks, then stop cleanly. Start it a second time and check again.
   Both history locations matter: older targets use
   `<world>/data/ae2-crafting-time.dat`; 26.1.2 uses
   `<world>/dimensions/minecraft/overworld/data/ae2craftingtime/ae2-crafting-time.dat`.
   Keep a legacy root file even if a namespaced file appears.
5. If content or history is missing, stop before another save. Restore the
   untouched world and configuration backup **with the original JAR set**.
   Never run old binaries against a world already converted by the new set.

See [migration requirements](migration.md) and the [M11 release gate](m11-release.md)
for the checks that must pass before player release.
