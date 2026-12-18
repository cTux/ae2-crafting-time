# M2 artifact and loader boundaries

[Scope and status](spec.md) · [M2 #819](https://github.com/cTux/ae2-crafting-time/issues/819)

Build five real loader-recognized bootstrap modules for each supported target.
Core, Guide and Debug start at 1.0.0, Time at 2.0.0 and Monitor at 1.1.0.
Each has its own version, metadata, entrypoint, production output and isolated
development-driver output. These artifacts establish build boundaries; M3 through
M9 supply their gameplay behavior. Do not copy the monolith into Core or label
an empty archive as an implemented mod.

## Build structure

Keep the current target projects and legacy distribution tasks usable. Reuse
their pinned Minecraft, loader, mappings and Java toolchains for separate module
source sets and outputs. Use the existing Monitor packaging pattern without
bundling its legacy TTC dependencies. Stage split artifacts separately from
legacy `dist` outputs and leave publishing paths unchanged. Do not publish.

Forge 1.20.1 module outputs pass through the target's reobfuscation pipeline.
Fabric 1.20.1 outputs pass through Loom `RemapJarTask` with nested dependencies
disabled. Both NeoForge targets use their existing target compilation and
production namespace. Keep loader-specific entrypoints in their target adapters;
share only loader-independent bootstrap decisions. Do not register old gameplay
content from bootstrap entrypoints or include legacy mixin configurations.

Core metadata requires AE2. Each addon requires AE2 and Core. Guide also requires
GuideME on Forge and NeoForge; Fabric uses AE2's native guide support. Preserve
optional integrations as optional and keep them out of unrelated bootstrap
metadata. Use explicit compatible version ranges. Keep independent version
properties so changing one mod does not change the other four or the legacy build.

Only Guide declares a direct GuideME requirement among our modules. The pinned
AE2 builds also require it transitively: Forge AE2 15.4.10 declares
`[20.1.7,20.2.0)`, NeoForge AE2 19.2.18 declares `[21.1.1,)`, and NeoForge
AE2 26.1.10-beta declares `[26.1.10-alpha,)`. Include those upstream requirements
even in Core-only installations; removing Guide does not remove AE2's dependency.

## Artifact checks

Build and inspect all 20 production JARs. Require the exact target, mod ID,
version, dependency declarations and compiled entrypoint. Check that each
entrypoint belongs to its owning module and that the combined five-JAR set has
no duplicate registrations or unintended duplicate classes/resources. Reject
bundled third-party mods, development drivers, legacy monolith classes and stale
loader metadata. Validate development outputs separately. Keep a path/hash
manifest for the exact artifacts used by the loader checks.

Verify existing distribution tasks still produce the legacy artifact identities.
Never install bootstrap Time or Monitor alongside their legacy counterparts
with the same IDs. Neither set may silently replace the other in staging.

## Loader verification

Reuse the four prepared native installations and isolated-client procedure from
M1. Refresh the selected JAR sets and verify manifests, hashes and Java 17/21/25
on the launch machine. Use bounded runs with exact process ownership, retained
logs and clean shutdown through the existing VM workflow.

Check the complete declared dependency graph for every target: AE2 with Core;
each addon with Core and AE2; all five together; Core without AE2; each addon
without Core or AE2; and Guide without its applicable framework. Test the native
loader's dependency resolver against actual packaged metadata for these cases,
including incompatible versions. Require explicit missing-ID or incompatible-
version diagnostics; a failed process alone is insufficient. Account for AE2's
own transitive requirements when attributing a GuideME failure.

Run at least one real valid and one real invalid isolated client launch per
target. The valid launch uses all five modules with their required dependencies
and records loader recognition plus actual bootstrap execution for every module.
The invalid launch confirms a selected required-dependency diagnostic before
bootstrap execution. Native resolver tests cover the remaining minimal and
invalid graphs; if a resolver test cannot establish a combination, add its live
launch. A simulated dependency parser does not substitute for native resolution.

Record exact versions, tested revision, artifact hashes, cases, results and gaps
in #819 and #817. Keep local checks separate from GitHub CI. Passing M2 proves
packaging and loader boundaries, not Core collection, addon gameplay, old-world
migration or release readiness. Those retain their later milestone gates.
