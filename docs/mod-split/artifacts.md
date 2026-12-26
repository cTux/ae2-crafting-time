# Mod directories

Invoke these tasks with `./gradlew` (Windows: `./gradlew.bat`).
Run `:fabric_1_20_1:splitArtifacts`, `:mc_1_20_1_forge:splitArtifacts`,
`:mc_1_21_1_neoforge:splitArtifacts` and `:mc_26_1_2_neoforge:splitArtifacts`
for the five production modules on each target. Run the same paths with
`splitDrivers` for isolated development modules. `checkSplitArtifacts` inspects
each production set and writes a repository-relative path and SHA-256 manifest.
Run `./gradlew.bat checkAllSplitArtifacts` to build and inspect all production
and development artifacts.

Production JARs are in `build/split-artifacts/<target>/`. Development JARs are
in `build/split-drivers/<target>/`. Set versions in
[mod-versions.properties](../../gradle/mod-versions.properties).

| Mod directory | Loader ID |
| --- | --- |
| [ae2-crafting-core](../../ae2-crafting-core/) | `ae2craftingcore` |
| [ae2-crafting-time](../../ae2-crafting-time/) | `ae2craftingtime` |
| [ae2-crafting-guide](../../ae2-crafting-guide/) | `ae2craftingguide` |
| [ae2-crafting-issues-monitor](../../ae2-crafting-issues-monitor/) | `ae2issuesmonitor` |
| [ae2-crafting-debug](../../ae2-crafting-debug/) | `ae2craftingdebug` |
