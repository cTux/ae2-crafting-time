# M2 split bootstrap artifacts

Invoke these tasks with `./gradlew` (Windows: `./gradlew.bat`).
Run `:fabric_1_20_1:splitArtifacts`, `:mc_1_20_1_forge:splitArtifacts`,
`:mc_1_21_1_neoforge:splitArtifacts` and `:mc_26_1_2_neoforge:splitArtifacts`
for the five production modules on each target. Run the same paths with
`splitDrivers` for isolated development modules. `checkSplitArtifacts` inspects
each production set and writes a repository-relative path and SHA-256 manifest.
Run `./gradlew.bat checkAllSplitArtifacts` to build and inspect all production
and development artifacts.

Production JARs are in `build/split-artifacts/<target>/`. Development JARs are
in `build/split-drivers/<target>/`. They do not enter legacy `dist` or the
publishing matrix. Versions are independent in [version.properties](version.properties).

| Artifact stem | Loader ID | Bootstrap version |
| --- | --- | --- |
| `ae2-crafting-core` | `ae2craftingcore` | 1.0.0 |
| `ae2-crafting-time` | `ae2craftingtime` | 2.0.0 |
| `ae2-crafting-guide` | `ae2craftingguide` | 1.0.0 |
| `ae2-crafting-issues-monitor` | `ae2issuesmonitor` | 1.1.0 |
| `ae2-crafting-debug` | `ae2craftingdebug` | 1.0.0 |

The loader entrypoints log `AE2 split bootstrap: <loader ID> <version>` when
executed. Core now owns native server profiling, persistence, and incident services; see
[the Core boundary](core/README.md). Time, Guide, Monitor, and Debug remain
bootstrap-only consumers until their later milestones. None registers the legacy
gameplay screens or content.
