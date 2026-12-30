# Working With This Project

## Project Purpose

AE2 Crafting Time helps players understand slow or stalled AE2 autocrafting.
The server keeps the performance history used for TTC estimates, delay checks,
prediction accuracy, and bottleneck clues around machines, Pattern Providers,
and Crafting Co-Processors.

## Start Here

Find the [feature spec](feature-coverage.md), then follow the data from the
[server to the client](architecture.md). The [repo layout](repo-layout.md)
shows which source sets each mod owns. From the repo root, run
`./gradlew projects` to see the modules registered from the
[release matrix](../scripts/release-matrix.json).

| Change | Start here | What to verify |
| --- | --- | --- |
| Profiling or TTC math | [CraftProfiler](../ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/CraftProfiler.java) and [sample history](../ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/internal/samples) | Cover the calculation in a portable test, including empty history, reset and overflow. |
| Saved data | [Save format](world-save-persistence.md) and [sample tags](../ae2-crafting-core/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/PersistedSamplesTag.java) | Read an existing-format fixture and check the written fields independently. |
| Windows and controls | [UiPrimitives](../ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/UiPrimitives.java) and [settings](mod-split/m5-settings.md) | Test geometry and input, then inspect the screen at different GUI scales. |
| Optional add-on | [Adapter selection](ae2-addon-integration/spec.md) and [contract fixtures](../shared/src/test/resources/integration-contracts) | Test absent, supported and incompatible versions. Check which mixins actually load. |
| Build or packaging | [Gradle settings](../settings.gradle) and [artifact ownership](mod-split/artifacts.md) | Check the affected production JARs and test drivers separately. |

## Add a feature or target

For a feature, put the decision in the owning mod's portable code and call
it from the thinnest shared adapter that works. For a new TTC status, add
the toggle, English and Ukrainian text, GuideME entry and wiki documentation.
Keep optional execution hooks in Core and presentation hooks in Time.
Use the [test driver](test-driver/spec.md) to exercise the native UI.

For a target, create its build under `versions/<minecraft>-<loader>` and
register the matching directory and unique module in the release matrix.
Check `./gradlew projects`, then run the target's tests and inspect its JARs
before including the target in a release. Check the
[client setup](dev-client.md) and [dependency pins](dependencies.md) too.

## Code Boundaries

Use the [Java review checklist](java-and-modding-conventions.md#pull-request-review)
when planning a change and again before merging it.

- Reuse existing shared code, resources, docs, tests, and Gradle wiring as much
  as possible before adding version-specific copies.
- Put Minecraft-free logic in `<mod>/src/main/java`.
- Put AE2/Minecraft code shared by the four prepared clients in `<mod>/src/mcCommon/java`.
- For Forge 1.18.2 and 1.19.2, check [shared legacy sources and overrides](repo-layout.md) and verify both consumers.
- Put Minecraft 1.20.1/1.21.1 API-specific code in `<mod>/src/mc1201/java`.
- Put Minecraft 26.1.2/AE2 26 API ports in `<mod>/src/mc2612/java`.
- Put NeoForge-shared code in `ae2-crafting-core/src/neoforge/java`. Forge also includes
  its shared optional CPU mixin directory for AdvancedAE support.
- Put loader-only entrypoints, networking glue, saved-data glue, metadata, and tests under the matching `versions/<minecraft>-<loader>` folder.
- Keep `scripts/release-matrix.json` as the source of truth for build/release rows.

## Documentation Status

The [documentation coverage audit](audits/documentation-coverage.md) links the
open-issue documentation inventory and recurring audit procedures.

Use the [documentation lifecycle](documentation-status.md) to distinguish draft
plans, work ready to implement, implementation in progress, and verified completion.
The canonical status lives in each feature specification; designs and plans link to it.

## Everyday Development

Commit each fix or feature so the post-commit hook opens or updates its PR. Do
not run local tests before that PR exists. Afterward, run the checks required
by the applicable skill and report GitHub CI separately.

After the PR opens, use `./gradlew fastCheck` for portable code and guide
edits. Run `./gradlew test jacocoTestReport` for loader changes and
`./gradlew checkAllSplitArtifacts` for packaging. See the
[build guide](building.md) for focused tests and the
[Ubuntu workflow](dev-client.md#ubuntu-live-checks) for runtime checks.

## TTC And Profiling Rules

- Server owns profiling, retained samples, persistence, and aggregate stats.
- Client owns display cache and UI formatting only.
- Singleplayer and dedicated server-client play use the same logical-server
  stats request/response flow.
- Status row TTC estimates use `activeAmount + pendingAmount`.
- The running-job total uses the selected CPU's remaining dependency critical
  path instead of summing rows that may execute in parallel.
- Throughput samples record completion intervals for each network/output.
  Same-tick returns combine into one observation across CPUs; the server-tick
  flush publishes it while the order can still have pending work.
- Pending batches are scoped by crafting CPU and cleared when its job finishes
  or its retained stats are reset.
- Job-accuracy diagnostics compare a submission-time frozen total with successful
  completion wall/tick time; cancelled jobs are excluded and partial-plan
  predictions do not contribute to aggregate error metrics.
- Delayed-output diagnostics require a 10-second minimum and twice the learned
  raw completion-interval duration by default. Partial output resets the no-progress timer.
- AE2 co-processors increase the rolling pattern-dispatch budget; describe it as
  recently used parallel slots, not as machines that stay busy until output returns.
- Fluid estimates must be checked in normalized units before changing math.
- If a value looks wrong, inspect saved/runtime samples before editing the estimator.

## UI Rules

- Reuse the existing TTC display, color, and sort helpers before adding UI code.
- Keep crafting plan and crafting status behavior consistent unless the difference is intentional.
- Prefer mixins that append to AE2's existing text/tooltip paths over renderer replacement.

## Release Work

Read [release.md](release.md) first.

Build the JARs and run the offline release check with PowerShell 7.3+ (`pwsh`).

```powershell
.\gradlew.bat splitArtifacts
pwsh -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-split-release.ps1
```

Verify the registered module produces the expected JARs before publishing.
