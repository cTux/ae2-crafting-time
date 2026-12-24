# Running a Development Client

For a clean release download check, use `scripts/run-client.ps1` with
`-ResolveOnly -Packaged -PublishedOnly`, a new `-RuntimeDirectory`, the
`-Target`, a release `-VersionMatrix` and the selected `-ProjectId` values.
The resolver downloads the pinned files and dependencies, checks their hashes
and writes the profile and mod manifest. It skips the local mod and test
driver builds. This checks installation only. It does not start Minecraft.

For the reviewed VMware MCP options and why CodexVM keeps its existing SSH,
`vmrun`, and VNC paths, see the [CodexVM VMware MCP evaluation](codexvm-mcp-evaluation/results.md).

## Unattended evidence results

Known smoke scenarios run without controller decisions between actions. The
host command now returns an additional evidence gate and archives completed
attempts. Use `-ArchiveRoot <directory>` when the default archive is unavailable.
See [automated evidence](ui-smoke-evidence.md#automated-evidence-gate) for PASS,
FAIL and REVIEW_REQUIRED meanings. Missing visual references require review;
they never become a full automatic pass. Existing full/focused coverage and
native-loader requirements still apply.

Build all production and test-driver JARs on the host. CodexVM only runs the
client and smoke checks using copied artifacts. Keep the live Minecraft runtime
on guest-local NTFS, give it an 8 GiB maximum heap, and maximize the exact
Minecraft window before a visual check.

## Host build and VM staging

1. Keep `JAVA_HOME_17`, `JAVA_HOME_21`, and `JAVA_HOME_25` set on both the host
   and CodexVM, pointing to each machine's own installed JDK directories.
   Verify each `bin/java.exe -version` before using it. Use
   `JAVA_HOME_17` or `JAVA_HOME_21` for the Gradle process; the version modules
   select Java 17, 21, or 25 toolchains. Do not start the multi-project build on
   Java 25. If the variables are missing, locate and verify the installed JDKs
   before setting them; do not guess paths.
2. Make the changes in the session worktree. Build the exact release-matrix
   row's `distMod` task and, when needed, `testDriverJar` on the host. Pass the
   installed toolchain paths explicitly when Gradle does not discover them:

   ```powershell
   $env:JAVA_HOME = $env:JAVA_HOME_21
   $jdkPaths = "$env:JAVA_HOME_17,$env:JAVA_HOME_21,$env:JAVA_HOME_25"
   # Example: Forge 1.20.1 production and test-driver artifacts.
   .\gradlew.bat :mc_1_20_1_forge:distMod :mc_1_20_1_forge:testDriverJar "-Porg.gradle.java.installations.paths=$jdkPaths"
   ```

   Read the actual module name from `scripts/release-matrix.json`. Rebuild after
   source changes; reuse the resulting artifact across matching clients in the
   same campaign. A user-supplied exact JAR does not need rebuilding.
3. Add the session worktree directory as a CodexVM shared folder through VMware's
   shared-folder controls. Reuse a share only when it already points to that
   exact worktree. Keep unrelated shares, reuse the running VM, and verify the
   guest can read the built files. Do not edit a running VM's VMX or restart it
   just to add a share.
4. Copy/replace the exact production and matching test-driver JARs in the needed
   guest-local client or modpack. Remove older enabled copies of our replaced
   JARs, leave one of each required artifact, and compare their SHA-256 hashes
   with the host files. Keep the existing client and dependencies when they
   already match the requested target and profile.
5. Launch the installed client with Java 17 for Minecraft 1.20.1, Java 21 for
   1.21.1, or Java 25 for 26.1.2. Run the requested smoke, review screenshots,
   return logs and evidence through the share, and stop only the tested client.

The PowerShell launchers resolve these variables from the current process,
then saved user settings, then machine settings. They reject missing executables
and wrong Java versions. `scripts/get-java-home.ps1 -Major 21` returns the
verified directory for a direct Java 21 launch on either machine. The Bash
launcher expects all three variables exported in its shell.

Host Gradle client launchers use these three variables as their toolchain
inventory, with automatic discovery and downloads disabled. Minecraft 26.1.2
uses `JAVA_HOME_25` for its client toolchain and `JAVA_HOME_21` for Gradle.

For Prism, inspect and use only the **Codex** group. If it lacks the exact
requested modpack release, download and install that release into **Codex**.
A matching pack elsewhere is not eligible: do not launch, copy, move, or modify
it. Keep temporary guest-local test instances in **Codex** as well.

Before opening Prism for a test, run this on the machine that will run the client:

```powershell
.\scripts\set-prism-java.ps1 -InstanceDirectory '<exact Codex instance directory>'
```

It checks Codex membership and the installed Minecraft version, resolves that
machine's matching `JAVA_HOME_*`, and sets the instance's Java executable with
automatic Java selection disabled. Run it again after changing a variable or
moving the instance between machines. For a staged guest-local instance, copy
its Codex group membership too. Do not edit settings while Prism or that client
is running. Prism needs the resolved executable path, not a literal environment
variable in its Java-path field.

## Prepared UI smoke

Run `scripts/run-ui-smoke.ps1` on the host for all four compatible suites in
matrix order. Use `scripts/run-ui-smoke-matrix.ps1 -Target <id>` for one target,
or `-Latest` for a separate diagnostic campaign. The campaign builds and resolves
on the host, stages exact production/driver JARs, and launches Java directly in
CodexVM. It continues with later targets after a failure and returns non-zero
for any compatible failure. If a client exit cannot be confirmed, it stops before
launching another target. Timestamped reports are under `build/ui-smoke/campaigns`.

The prepared guest loader manifests live at
`C:/Users/Public/Documents/AE2CraftingTimeSmoke/prepared/<target>/launch.json`.
Each contains `target`, `java`, and the installed native launch `arguments`.
The runner replaces all old test properties, game directory and disposable-world
arguments. Loader libraries/assets stay in their existing prepared installation.
The manifest must match the resolved loader; missing or different installations
are setup failures, or diagnostics for latest profiles. Pass `-PreparedLaunchRoot`
to use another prepared installation. Neither preparation nor launch runs Gradle
inside the guest.

For a matrix containing different loader versions, install each additional
manifest at `<target>/<resolved-loader>/launch.json` under the same prepared
root, for example `1.20.1-forge/1.20.1-47.4.23/launch.json`. The dispatcher
prefers that exact version and otherwise uses `<target>/launch.json`. The
existing strict loader check still rejects a mismatched installation.

The dispatcher creates or reuses a share for the exact host worktree. Pass `-GuestSourceRoot` to select an existing mapping. Keep the live runtime on local
NTFS. Archive and inspect every campaign before removing the worktree.
Rebase only when explicitly requested. A rebase alone does not require a full
smoke run; choose additional verification from the actual changes and task scope.

## Dependency profiles

Ordinary clients use a complete version lock: loader, AE2, Fabric API where
needed, the maximum mutually compatible addon set, every required library, and
JEI. These are the lowest full-stack versions currently kept as the working
compatibility baseline, not the oldest file from each project.

Latest clients ignore that lock and resolve every project again. A dependency
conflict or startup failure is expected evidence; the launcher does not hide it
or fall back to the compatible version. Latest clients use `run-latest`, so
their mods, configs, and worlds do not touch the ordinary `run-dev` sandbox.
The tracked `versions/*/run` tree is the read-only UI-smoke fixture source;
ordinary dev clients run in `run-dev`, so loading a client never dirties git.

Update every client in one place: `scripts/run-client-versions.json`. Change
`projects` when the candidate set changes. Change `compatible` and its exact
`versions` map only after the full target is known to work together. The latest
profile resolves Modrinth and loader releases at launch. CurseForge-only files
have explicit `compatible` and `latest` records because CurseForge has no
anonymous version API; update their file IDs, names, and hashes in the matrix.

Before adding a Modrinth integration, audit every supported row from its
official artifacts:

```powershell
.\scripts\audit-optional-integration.ps1 -ProjectId <id>
```

The command selects the oldest stable artifact whose embedded Minecraft,
loader, and AE2 ranges admit the pinned row. It falls back to a compatible beta
when that target has no stable artifact, but never selects alpha files. Rows
without a compatible official artifact are reported as `UNSUPPORTED`.

The same matrix is the known-issues list. Keep incompatible candidates in
`projects`, set `compatible` to `false`, and record the concrete `reason`.
When issues exist, add `issue_url` for this repository and
`upstream_issue_url` for the dependency. Promote a latest version into
`compatible` only after the whole target starts and its requested smoke checks
pass together. For an explicitly scoped maximum-version-only audit, one
addon with its required prerequisites and its corresponding client scenario
can qualify that addon version. Record this as focused coverage; it does not
qualify the combined addon graph. Preserve minimum versions and integration
code. Any required code, driver, or dependency-graph change needs a separate
issue instead of promotion in that audit.

ExtendedAE-Plus is included in the Forge 1.20.1 and NeoForge 1.21.1 compatible
profiles. Expanded AE stays excluded because its Applied Flux pattern-provider
mixin conflicts with other candidates in both rows.

## Choosing smoke coverage

See the [measured four-client smoke](automated-ui-testing/prepared-clients-2026-09-08.md)
for full coverage, per-phase timings and evidence limits.

Run these commands from the repository root on the host, after the PR exists.
Add `-PlanOnly` to any example to print the selected targets, cases, dependency
graphs and reasons without building or accessing CodexVM. A dependency graph is
one resolved set of installed mods and loader versions.

| What to check | Command |
|---|---|
| All supported targets, full coverage | `.\scripts\run-ui-smoke.ps1` |
| Full coverage on one target | `.\scripts\run-ui-smoke.ps1 -Target 1.20.1-fabric` |
| Standard AE2 group on one target | `.\scripts\run-ui-smoke.ps1 -Target 1.21.1-neoforge -Scenario standard-ae2` |
| One case on one target | `.\scripts\run-ui-smoke.ps1 -Target 1.20.1-forge -Scenario delayed-status` |
| One case on every supported target | `.\scripts\run-ui-smoke.ps1 -Scenario delayed-status` |
| Coverage selected from changes | `.\scripts\run-ui-smoke.ps1 -Changed -BaseRef origin/master` |

Valid target IDs are `1.20.1-forge`, `1.20.1-fabric`, `1.21.1-neoforge` and
`26.1.2-neoforge`. Omitting `-Target` selects all targets in manual mode;
omitting `-Scenario` selects their full suites. `-Scenario` takes one name,
not a comma-separated list. Use the standard group when you need all core
cases, or separate invocations for individual cases. Addon cases must exist in
the selected target's suite; inspect the plan before launching.

### How the standard checks are split

`standard-ae2` is a host-side group that expands in this order:

| Independent case | Behavior checked |
|---|---|
| `standard-plan-controls` | Plan sorting, tooltip, details, reset, total TTC, layout and item resolution |
| `badge-background` | Native Appearance save and Plan/Status badge On, Off, and restored captures; a focused direct run also proves Off after a distinct Java relaunch, Cancel, Appearance/All reset drafts, and small/Auto scale |
| `recurrent-plan` | Recurrent plan row and tooltip |
| `stored-variant-plan` | Live stored-variant plan changes and row behavior |
| `standard-status-controls` | Submitted-job status, sorting, tooltip, details, reset, header and layout |
| `waiting-status` | Waiting state, first dispatch and recovery |
| `running-status` | Running state, progress, header and layout |
| `delayed-status` | Delayed row, tooltip, world highlight, recovery, completion, output and profiling |
| `craft-lifecycle` | Plan, submission, status, completion, output and profiling |
| `cpu-list-total-ttc` | CPU list totals, selection, sorting, and lifecycle |

Each case owns its setup, assertions and evidence, so it can run directly
without a preceding case. Group execution uses one Minecraft process with a
single loaded disposable world with a pristine fixture reset per case. The raw JVM
scenario property accepts leaf names; `standard-ae2` itself is only a host alias.
The older `craft-plan` scenario is a separate case, not another name for
`standard-plan-controls` or the group.

The authoritative case order, assertions and screenshots are in
[`ui-smoke-groups.json`](../scripts/ui-smoke-groups.json); full target membership
is in `scripts/ui-smoke-*-suite.json`. Flat suites allow up to 64 unique cases.
Adding a case also requires updating its evidence contract and the affected
suite/selection coverage; do not make a new case depend on a previous world.

### Selecting coverage from changes

Preview a change-based plan first:

```powershell
.\scripts\run-ui-smoke.ps1 -Changed -BaseRef origin/master -PlanOnly
```

`-BaseRef` must resolve locally. The planner does not fetch it for you; refresh
the reference separately when needed. It unions committed changes since the
merge base with staged, unstaged and untracked changes. A docs-only latest
commit can still select full smoke when earlier commits on the branch changed
runtime code. Ignored build artifacts are not inputs to change selection.

[`ui-smoke-impact.json`](../scripts/ui-smoke-impact.json) maps paths to consuming
targets and behavior. A change to only the English `text.ae2craftingtime.ttc_delayed`
value selects `delayed-status`; other runtime changes without a narrow rule
select full consuming suites. Multiple changes are combined, and a full-suite
requirement wins over a narrow selection. Docs/tests-only changes can report
`NOT_REQUIRED`; normal static and unit checks still apply. This is not a smoke
PASS.

`-Changed` cannot be combined with `-Target`, `-Scenario`, `-ProjectId`, `-Latest`
or `-Interactive`. Use a manual command when you explicitly need one target or
case, and report it as manual coverage. Missing refs, conflicts and stale
fingerprints fail before execution. If source or rules change after planning,
replan and rebuild rather than reuse stale evidence.

### Runs, dependency graphs and results

Cases selected for the same target and dependency graph run sequentially in one
client and one loaded world, with fixture, player, profiler and client-cache resets
between cases. Schema-1 world-reload suites are explicit isolation diagnostics.
Separate targets or incompatible dependency graphs
need separate launches. The runner continues with later graphs/targets after a
failure, but stops if it cannot confirm the previous client exited. A failed
case leaves later cases in that client `NOT_RUN`; there are no automatic retries.
An explicit diagnostic rerun gets new evidence and does not erase the failure.

Full plans also list required focused graphs declared in the coverage matrix.
For Forge, NeoEco's two direct cases run against its newest graph separately
from the 36-case compatible suite. After host build, `SmokeAdapterCatalog`
reads the ordered catalogue in the exact packaged artifacts. Each native direct
case must report that newest adapter ID; `latest` alone is not proof. Failure
of a required focused graph fails a compatible campaign, even though that
separate graph uses latest dependencies. Core-focused cases retain the full
compatible graph and do not gain unrelated addon runs. Targeting a case narrows
checks; it does not automatically remove unrelated installed mods.

Campaigns retain `selection.json`, bundle hashes, leaf outcomes and group
results under `build/ui-smoke/campaigns`. All six leaves and their required
screenshots/semantic sidecars from the same run must pass for `standard-ae2` to
pass. Missing or unselected cases stay `NOT_RUN`. A targeted pass proves only
its selected checks; it never satisfies a full-suite or release gate. Preserve
setup failures, crashes and timeouts alongside passing cases. Follow the
[smoke evidence guide](ui-smoke-evidence.md) for review and archival requirements.
