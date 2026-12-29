# Repo Layout

Each published mod has a root directory. In the paths below, `<mod>` means
`ae2-crafting-core` or `ae2-crafting-time`. Guide, Issues Monitor and Debug keep
their loader code, resources and drivers under their own roots. The shared
Gradle project runs the portable tests and holds cross-mod test fixtures.

```text
<mod>/src/main/java       Pure Java profiling, estimates, cache, and helpers
<mod>/src/mcCommon/java   AE2/Minecraft code shared by the four prepared clients
<mod>/src/mc1201/java     Minecraft 1.20.1/1.21.1 API boundary
<mod>/src/mc2612/java     Minecraft 26.1.2 and AE2 26 API boundary
ae2-crafting-core/src/neoforge/java   Code shared by both NeoForge versions
versions/<target>/         Loader build, target-specific adapters and tests
scripts/                   Build and release automation
docs/                      Design, workflow, and release notes
```

Forge 1.18.2 and 1.19.2 share the latter's sources with overrides in
`versions/1.18.2-forge`. Check [the legacy build](../gradle/legacy-forge.gradle)
before changing either target.

The [release matrix](../scripts/release-matrix.json) maps each target to
its directory and Gradle module. See the [contributor guide](working-with-project.md)
for where to start a change and how to check it.
