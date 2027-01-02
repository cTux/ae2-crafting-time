# Running a Development Client

After a smoke, the matrix removes the campaign, screenshots, archive and live
reports once the client exits and validation finishes. The sealed bundle for
the current commit can be reused. Add `-KeepEvidence` when you need to inspect
screenshots after the command returns. Verified deployment clears retained
evidence and bundles. Keep reusable server fixtures and saves. Paused runs,
linked directories and unconfirmed client exits are protected.


For a clean release download check, use `scripts/run-client.ps1` with
`-ResolveOnly -Packaged -PublishedOnly`, a new `-RuntimeDirectory`, the
`-Target`, a release `-VersionMatrix` and the selected `-ProjectId` values.
The resolver downloads the pinned files and dependencies, checks their hashes
and writes the profile and mod manifest. It skips the local mod and test
driver builds. This checks installation only. It does not start Minecraft.

See [Ubuntu live checks](#ubuntu-live-checks) for setup and commands.

## Unattended evidence results

Known smoke scenarios run without controller decisions between actions. The
host command now returns an additional evidence gate and archives completed
attempts. Use `-ArchiveRoot <directory>` when the default archive is unavailable.
See [automated evidence](ui-smoke-evidence.md#automated-evidence-gate) for PASS,
FAIL and REVIEW_REQUIRED meanings. Missing visual references require review;
they never become a full automatic pass. Existing full/focused coverage and
native-loader requirements still apply.

## Ubuntu live checks

Build production and driver JARs on the Windows host. Run all live checks
in the Ubuntu WSL 2 distribution named Codex-Weaselway. Leave the Windows
VM alone, even for failures and retries. Report Windows-only checks as
unverified. Do not open the viewer, use the regular WSLg desktop or send
input to Windows.

### Host build and VM staging

The historical heading keeps existing links working. The host now stages
files directly into Ubuntu. Use JAVA_HOME_17, JAVA_HOME_21 and JAVA_HOME_25
for host builds. Use the matching Linux runtime for Minecraft 1.20.1, 1.21.1
and 26.1.2 respectively.

### Prepared UI smoke

Run **scripts/run-ui-smoke.ps1** from the host for all compatible suites.
Use **scripts/run-ui-smoke-matrix.ps1 -Target 1.20.1-fabric** for one
target. Add -Scenario standard-ae2 for a focused group. Use -Latest only
for diagnostics. Run -PlanOnly to inspect scope without starting Ubuntu.

Prepare once in the private distro as codex. Install Ubuntu packages
python3-venv and openjdk-{17,21,25}-jdk. Extract a verified
PowerShell 7 Linux x64 archive to ~/.local/share/ae2ct/pwsh and make pwsh
executable. From the checkout in Ubuntu run

    root="$HOME/.local/share/ae2ct"
    python3 -m venv "$root/py"
    "$root/py/bin/pip" install minecraft-launcher-lib==8.0
    "$root/py/bin/python" scripts/ubuntu-smoke.py --prepare

Append one or more target IDs to prepare only those versions. The native
cache holds libraries and assets. A run requires the exact resolved loader.
A missing version blocks that run. The dispatcher verifies the sealed bundle,
copies it and the fixtures into a fresh Linux directory, checks the copies,
then runs the existing driver with an 8 GiB heap and llvmpipe. It serializes
clients across worktrees. Each prepared launch starts the desktop if needed
and stops its own idle session on exit, including errors and cancellation.
An existing desktop stays open. WSL stops the distribution automatically
once the last client disconnects. The runner never forces a distribution
to terminate. Check with **wsl.exe --list --running** after the idle delay.
The driver records each JVM exit and the host
archives results under build/ui-smoke/campaigns. Review screenshots and
sidecars even when Java exits successfully.

Prepared standard AE2 checks share a clean terrain snapshot across launches.
The first run saves the generated chunks before placing any test machines.
Each later run copies them into its own disposable world. Ubuntu keeps one
snapshot per target and profile under ~/.local/share/ae2ct/terrain-v1.
Changing the sealed bundle, level metadata or world generation settings
triggers a new snapshot. Mixed suites keep their tracked layouts.

Check terrain.json in the evidence for a hit or a new publication. Set
`$env:AE2CT_SKIP_TERRAIN_CACHE = '1'` on the host to measure fresh generation
without reading or replacing the snapshot. Clear it with
`Remove-Item Env:AE2CT_SKIP_TERRAIN_CACHE` to resume reuse.

The prepared runner temporarily caps the top and bottom desktop gaps at
8 pixels each. On the 1280 × 768 desktop, that leaves 750 pixels inside
the window borders. Crafting Tree fits in 250 GUI rows at scale 3, and
AE2's 184-row status panel fits in 188 rows at Unicode scale 4.
The Trinity Plan needs all 768 pixels for 256 rows at scale 3. Runs that
include a Trinity case temporarily remove the vertical gaps and window
borders. The runner restores the original settings when the client exits.

On the prepared 1920 × 1080 and 1280 × 768 private desktops,
campaigns containing WCWT use a temporary 2600 × 1198 display with no
vertical gaps or borders. Auto selects scale 4 and provides 300 rows for
the 288-row terminal. The runner restores the desktop even on failure.
Custom display sizes remain available for [clipping checks](ui-smoke-evidence.md#wcwt-terminal-at-auto).

### Forge 1.18.2

Use Java 17 and the [ATM7 fixture](test-driver/spec.md#forge-1182-atm7-check).
Stage the 1.18.2-forge files from build/split-artifacts and build/split-drivers.
Set maxFps to 60 in options.txt and config/defaultoptions/options.txt.

### Fabric 1.18.2

Use the [Fabric 1.18.2 dependencies](dependencies.md#fabric-1182). Follow the
Fabric 1.19.2 steps below with the `1.18.2-fabric` JAR and driver folders
and a disposable creative world named `ttc-fabric1182`. Check the guide in
Minecraft’s book screen.

### Fabric 1.19.2

Use the [Fabric dependencies](dependencies.md#fabric-1192) and the files under
`build/split-artifacts/1.19.2-fabric`. In a disposable creative singleplayer
world named `ttc-fabric1192`, add the driver from `build/split-drivers/1.19.2-fabric`.
Run `/ttcfixture build` in an open area and `/ttcfixture plan`. Start the job,
open `/ttcfixture status` and repeat the plan after completion to check learning.

### Forge 1.19.2

Use the [ATM8 fixture](test-driver/spec.md#forge-1192-atm8-check) on Java 17.
Stage the production JARs and the separate test driver from the
`1.19.2-forge` folders under `build/split-artifacts` and `build/split-drivers`.
In the disposable copy, match the scale and frame cap in both options.txt
and config/defaultsettings/Default/options.txt before the first launch.

### Private desktop and named packs

Start the existing private desktop with
**wsl.exe -d Codex-Weaselway -u root --exec /usr/local/sbin/qa-start**.
Run desktop commands as codex through **qa run**. Verify the private
Hyprland session with **qa run hyprctl clients**. Never take over another
session. Keep the viewer closed. For manual checks, hold the same
~/.local/share/ae2ct/client.lock with flock for the entire launch and
cleanup. Use only a new Linux-local copy of the requested instance.
Never copy accounts or edit the managed source. Use the installed launcher
through **qa run env QT_QPA_PLATFORM=xcb LIBGL_ALWAYS_SOFTWARE=1
GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=12 prismlauncher -l INSTANCE**.
Set maxFps:60 in the staged options.txt and verify it after startup. Keep the private display at 60 Hz. Verify the instance wrapper preserves llvmpipe. Dedicated checks use
the Linux pwsh, native unix_args.txt, a disposable local server and the
same private display and lock. Keep existing EULA and loopback checks.

Confirm the active Linux window before every input. Use **qa run xdotool
keydown e sleep 0.2 keyup e** for a key and **qa run hyprctl dispatch
movecursor X Y** followed by **qa run xdotool mousemove X Y sleep 0.15
click 1** for a click. Verify each result with **qa shot /absolute/path.png**
and current logs. Confirm the owned process stopped and collect evidence
before removing its copy. Stop only an idle session you started with
**systemctl stop weaselway-session.service** as root inside this distro.
Never shut down other WSL distributions.

## Dependency profiles

Ordinary clients use a complete version lock: loader, AE2, Fabric API where
needed, the maximum mutually compatible addon set, every required library, and
JEI. These are the lowest full-stack versions currently kept as the working
compatibility baseline, not the oldest file from each project.

Latest clients ignore that lock and resolve every project again. A dependency
conflict or startup failure is expected evidence; the launcher does not hide it
or fall back to the compatible version. Latest clients use `run-latest`, so
their mods, configs, and worlds do not touch the ordinary `run-dev` sandbox.
On NeoForge 26.1.2, packaged latest checks compile against the compatible
AE2 API because Modrinth can publish a runtime before Maven Central.
The launcher prints both versions. The client and its profile use the
resolved Modrinth release.

The read-only UI smoke fixtures live in `test-fixtures/clients/<target>`.
Ordinary dev clients run in `run-dev`, so loading a client never dirties git.

Update every client in one place: `scripts/run-client-versions.json`. Change
`projects` when the candidate set changes. Change `compatible` and its exact
`versions` map only after the full target is known to work together. The latest
profile resolves Modrinth and loader releases at launch. CurseForge-only files
have explicit `compatible` and `latest` records because CurseForge has no
anonymous version API; update their file IDs, names, and hashes in the matrix.

Before adding a Modrinth integration, audit the official artifacts for every
prepared client. Check Prism-only targets separately because they don't have
loader and AE2 pins in `run-client-versions.json`.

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
graphs and reasons without building or starting Ubuntu. A dependency graph is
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
| `compact-hover-numbers` | Compact amounts and their expanded hover text |

Each case owns its setup, assertions and evidence, so it can run directly
without a preceding case. The planner moves `standard-status-controls` into
its own graph to check option persistence across two client processes. The
other cases share a disposable world with pristine resets. The CPU list also
checks a client relaunch. The raw JVM scenario property accepts leaf names.
`standard-ae2` itself is only a host alias.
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
results under `build/ui-smoke/campaigns`. All eleven leaves and their required
screenshots/semantic sidecars from the same run must pass for `standard-ae2` to
pass. Missing or unselected cases stay `NOT_RUN`. A targeted pass proves only
its selected checks; it never satisfies a full-suite or release gate. Preserve
setup failures, crashes and timeouts alongside passing cases. Follow the
[smoke evidence guide](ui-smoke-evidence.md) for review and archival requirements.
