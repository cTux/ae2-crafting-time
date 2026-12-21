# Moving to the split mods

The split release is still being staged. Use these steps only after your Minecraft
version and loader have a verified, downloadable set. Keep the old JARs until you
have checked the upgraded world twice.

1. Stop the client or server cleanly. Copy the untouched world, client config,
   world `serverconfig` directory, and **every original mod JAR** to a backup
   outside the instance. Do not test against your only world copy.
2. Match all new JARs to the same Minecraft version and loader. Install AE2 and
   Core first. Add Time 2.0.0 if you use crafting time, Guide 1.0.0 if you have
   the existing guide book, Issues Monitor 1.1.0 if you have monitor blocks or
   items, and Debug 1.0.0 only if you want diagnostics. Forge and NeoForge Guide
   also require GuideME. Fabric Guide uses AE2's built-in guide. Keep Fabric API
   where the selected loader declarations require it.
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
