# Java and Minecraft Modding Conventions

Use this page to review changed Java code. Leave unrelated formatting alone.
The tables below describe project requirements. Reviewers check the rules
that the build can't verify.

## Pull request review

- [ ] **Ownership.** Which mod owns the decision? Keep portable rules in Java,
      game access in the adapter and rendering on the client. Check the logical
      server's authority and the thread that changes world state.
- [ ] **Contract.** What can callers pass and what can they observe? Check
      missing values, units, limits, permissions and failure behavior.
- [ ] **Compatibility.** Trace every affected [target](../scripts/release-matrix.json).
      Check saved worlds, packets, remapped hooks and optional mods present
      and absent. Explain any version-specific copy.
- [ ] **Regression evidence.** For a fix, write the failing case first.
      Show the result after the fix at the nearest useful boundary. Include
      client or server evidence when the change depends on game behavior.
- [ ] **Cost.** How often does this run? For a performance claim, compare the
      same workload before and after. Report timing or allocations, workload
      size and target. Check retained state after the job ends.

### Two examples

- [TimeEstimate.milliseconds](../ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/TimeEstimate.java)
  divides the amount by units per second and converts seconds to milliseconds.
  An unavailable estimate differs from a zero-duration job. Check invalid
  rates and subsecond precision in [TimeEstimateTest](../ae2-crafting-core/src/test/java/com/ctux/ae2craftingtime/core/TimeEstimateTest.java).
  Keep display rounding out of the calculation.
- [CraftingCpuEstimate1201Mixin](../ae2-crafting-core/src/mc1201/java/com/ctux/ae2craftingtime/mc1201/mixin/CraftingCpuEstimate1201Mixin.java)
  writes an estimate only when the CPU has a job compound. Keep the required
  injection and preserve native and addon fields. [SavedEstimateTag1201Test](../ae2-crafting-core/1.20.1-forge/src/test/java/com/ctux/ae2craftingtime/mc1201/SavedEstimateTag1201Test.java)
  checks the data. For a hook change, also verify the remapped target and
  save and reload a running job on both 1.20.1 loaders.

## Design and readability

Keep one reason to change in each component. For example, compose a packet
decoder with an existing validator. Keep loader registration separate.
Expose only the operations a caller needs. Give an addon an immutable
snapshot and copy mutable collections and their mutable elements before
sharing them. A record alone only protects its field references.

State where null is accepted and what it means. Reject invalid required
arguments at entry. Use an explicit result for expected absence, as in
`TimeEstimate.milliseconds`. Name lifecycle states such as `PENDING` and
`SKIPPED` when callers must distinguish them. Include units in names such
as `durationMs` and `amountPerSecond`.

Pause for review above **30 lines per method**, **300 lines per class**,
**four parameters**, **three nesting levels**, **10 cyclomatic complexity**
or **15 cognitive complexity**. Cyclomatic complexity counts decision paths.
Cognitive complexity estimates how hard control flow is to follow. Record
the tool and counting rules when comparing scores.

These are prompts for judgment. A loader callback may need a fixed signature.
A table of cases may be easiest to check in one place. Explain the constraint
and extract a decision only when it can be named and tested independently.

## Java conventions

| Priority | Convention | How it applies here |
| --- | --- | --- |
| Required | Use UTF-8, spaces only, braces for every control block, and one statement per line. | UTF-8 is already configured. Keep the existing four-space indentation instead of reformatting the repository to Google's two-space style. |
| Required | Keep lines near 100 characters and treat 120 as the normal upper bound. | Wrap code when it improves readability. Long imports, URLs, generated signatures, and identifiers are reasonable exceptions. |
| Required | Use explicit, sorted imports and remove unused imports. Never use wildcard imports. | Automate this when a formatter is added instead of spending review time on import order. |
| Required | Use `UpperCamelCase` for types, `lowerCamelCase` for methods and fields, and `UPPER_SNAKE_CASE` only for deeply immutable constants. | Follow the [Google Java naming rules](https://google.github.io/styleguide/javaguide.html#s5-naming). |
| Required | Use the narrowest useful visibility. Make implementation classes `final` unless extension is intentional. | Do not create speculative public APIs, interfaces, factories, or extension points. |
| Required | Use records for genuine immutable data carriers. | Records are available in the shared Java 17 baseline. Do not use them when a Minecraft, loader, serialization, or mixin API requires another class shape. See [Oracle's record documentation](https://docs.oracle.com/en/java/javase/17/language/records.html). |
| Required | Use `var` only when the type remains obvious at the declaration. | Avoid it when the initializer hides an important Minecraft, AE2, or loader type. |
| Required | Validate constructor and public-boundary invariants immediately. | Prefer a clear `IllegalArgumentException`, `Objects.requireNonNull`, or an existing domain type over a delayed failure. |
| Required | Catch the narrowest exception and preserve the cause. | Never silently swallow failures unless an operation is explicitly best-effort. Preserve interruption and use [try-with-resources](https://docs.oracle.com/javase/tutorial/essential/exceptions/tryResourceClose.html) for `AutoCloseable` resources. |
| Required | Use SLF4J parameterized messages. | Use `LOGGER.debug("Loaded {} samples", count)`, not string concatenation or `System.out`. Do not add a logging backend. See the [SLF4J manual](https://www.slf4j.org/manual.html). |
| Required | Comments explain why, invariants, compatibility constraints, or non-obvious API behavior. | Do not narrate straightforward code. Add Javadoc for useful contracts, not every private method. |
| Required | Do not use preview Java features. | Shared code stays Java 17-compatible. Code used only by Minecraft 1.21.1 may use Java 21, and code used only by Minecraft 26.1.2 may use Java 25. |
| Required | Test observable behavior and boundaries instead of implementation details. | Use [parameterized tests](https://docs.junit.org/5.14.1/writing-tests/parameterized-classes-and-tests.html) when one contract has several inputs. Changed executable behavior keeps 100% line and branch coverage. |

## Minecraft mod conventions

| Priority | Convention | How it applies here |
| --- | --- | --- |
| Critical | The logical server owns gameplay state; the client owns input and presentation. | Keep using packets in singleplayer. The client must not read profiler or world-save state directly. See [NeoForge's sides guide](https://docs.neoforged.net/docs/1.21.1/concepts/sides/). |
| Critical | Keep `net.minecraft.client` references out of common and server-loadable classes. | Isolate client entrypoints and rendering code. Any client/common boundary change needs a dedicated-server startup smoke test. |
| Critical | Treat every client-to-server packet as hostile input. | Bound collection and string sizes. Validate IDs, state, sender, permissions, and rate limits before mutation. Never load arbitrary chunks from client-provided positions. See [Forge's packet security guidance](https://docs.minecraftforge.net/en/1.20.x/networking/simpleimpl/). |
| Critical | Touch game and world state only on the correct main thread. | Use `enqueueWork` or the loader's documented payload context. Decode first, then mutate state on the game thread. |
| Critical | Treat packet and saved-data layouts as compatibility contracts. | Version incompatible changes, migrate intentionally, update every affected loader, and test maximum and malformed inputs. |
| Required | Prefer loader or mod events over mixins when an equivalent event exists. | Fabric notes that events commonly replace mixins. See [Fabric's event guide](https://docs.fabricmc.net/develop/events). |
| Required | When a mixin is necessary, use the least invasive injector. | Prefer `@Inject` or argument modification over `@Redirect`. Avoid `@Overwrite`; Sponge documents its conflict and maintenance risks in the [Mixin overwrite guide](https://github.com/SpongePowered/Mixin/wiki/Introduction-to-Mixins---Overwriting-Methods). |
| Required | Mandatory mixins fail when their target disappears. | Keep the normal nonzero `require`. Use `require = 0` for optional client presentation hooks. Preserve vanilla behavior if the target moves. Verify the remapped production target and client startup. Keep required gameplay and data hooks mandatory. |
| Required | Choose stable and precisely constrained injection points. | Prefer semantic calls or `HEAD`/`RETURN` when correct. Document why an ordinal or fragile target is safe, then verify it when updating AE2 or Minecraft. |
| Required | Use namespaced IDs and loader-supported deferred registration. | Do not query registries while registration is running. See [NeoForge's registry guide](https://docs.neoforged.net/docs/1.21.1/concepts/registries/). |
| Required | Share code at the highest compatible source-set level. | Put pure Java in `<mod>/src/main/java`, common Minecraft code in `mcCommon`, API-generation code in `mc1201` or `mc2612`, NeoForge-shared code in `neoforge`, and loader glue in the matching version module. |
| Required | Keep optional integrations optional. | Prefer compile-only dependencies and string-target mixins where appropriate. An absent optional mod must not prevent class loading. |
| Required | Avoid expensive work in ticks, rendering, and packet handlers. | Do not repeatedly scan registries, allocate unbounded collections, perform disk I/O, block, or spam logs. Add caching only after measuring a need. |
| Required | Use generated data only when the amount of data justifies it. | Do not add a data-generation framework for a handful of static files. If content grows, enable strict validation. |
| Required | Test at the nearest useful boundary. | Pure decisions get unit tests; codecs and NBT get round-trip and limit tests; client separation, mixins, and optional integrations get prepared-client or dedicated-server smoke tests. |

## What the build checks

The [test workflow](../.github/workflows/test.yml) checks changed Java and
Gradle lines for whitespace problems and runs Gradle tests and JaCoCo.
The [coverage rules](../gradle/java-conventions.gradle) require 100% line
and branch coverage for the measured `shared` classes. The
[shared build](../shared/build.gradle) includes portable Core and Time
in that check and limits their compile dependencies. Reviewers still need
evidence for loader behavior outside that coverage gate.

## Format changed Java files

Run these commands from the repository root with JDK 21. Use
`./gradlew.bat` on Windows.

```shell
git fetch origin master
./gradlew spotlessCheck
./gradlew spotlessApply
git diff
./gradlew spotlessCheck
```

Use `spotlessApply` when the check reports formatting changes. It formats
the **whole changed file** with four-space AOSP indentation and removes
unused imports. Replace wildcard imports with explicit names yourself.
Review the diff before staging the result.

[The file selection](../gradle/formatting.gradle) compares your working tree
with the common ancestor of HEAD and `origin/master`. It includes committed,
staged, unstaged and new non-ignored Java files under the mod, shared and
version source roots, including drivers and tests. It skips build output,
generated sources and vendor directories. Untouched files keep their style.

Pull requests use the exact base commit with full Git history. To reproduce
that comparison locally, fetch the base branch and pass `-PformatBase=<sha>`
to either task. Replace `<sha>` with the base commit ID.

The [quality tracker](https://github.com/cTux/ae2-crafting-time/issues/1128)
lists proposed static analysis and complexity checks separately.

## Reproduce the source inventory

From the repository root in PowerShell, count committed Java paths at a
specific revision. Shared sources count once even if several loaders use them.

```powershell
$revision = git rev-parse HEAD
$revision
(git ls-tree -r --name-only $revision | Where-Object { $_ -like '*.java' } | Measure-Object).Count
```

The [baseline audit](https://github.com/cTux/ae2-crafting-time/issues/1129)
includes the per-source counts, exclusions and script for comparing methods.
