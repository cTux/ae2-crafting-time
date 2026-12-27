# Automated UI Testing Spec

Status: finished

Scope: Base automated runner, change selection and failed-evidence retention.

Implementation: [PR #208](https://github.com/cTux/ae2-crafting-time/pull/208), [PR #220](https://github.com/cTux/ae2-crafting-time/pull/220), [PR #430](https://github.com/cTux/ae2-crafting-time/pull/430).
Verification: implementation checks in those PRs and [prepared-client results](prepared-clients-2026-09-08.md).
Unattended visual qualification is tracked separately below.

## Dependency selection cache identity

Status: finished

Scope: Restore correct bundle reuse for effective dependency selections in
[#646](https://github.com/cTux/ae2-crafting-time/issues/646).

Planning: [Design](technical-design.md#dependency-selection-cache-identity) and
[reviewed plan](implementation-plan.md#dependency-selection-cache-identity).

Implementation: [PR #721](https://github.com/cTux/ae2-crafting-time/pull/721),
merged as [`8f7df83a`](https://github.com/cTux/ae2-crafting-time/commit/8f7df83ab9a6252f0673667135f29ae3c480ee10).

Verification: reviewed and tested head
[`cdd1a596`](https://github.com/cTux/ae2-crafting-time/commit/cdd1a596c74d6f4dcb78e829949b288b530eaf0e)
passed [Gradle tests and coverage](https://github.com/cTux/ae2-crafting-time/actions/runs/39120104306)
and [all target builds](https://github.com/cTux/ae2-crafting-time/actions/runs/39120104333).
Cache, matrix, planner, adapter-selection boundary, invocation-contract and
dedicated-preparation self-checks passed under Windows PowerShell 5.1 and
PowerShell 7. The isolated original code failed the focused-then-full resolver
count check; the corrected matrix passed. No Minecraft launch was required.

Before this correction, a focused request and a full catalogue request could
share a cache key. Adapter preflight rejected the wrong bundle, preventing the
campaign from proceeding.
This correction covers the shared scripts, all four targets, compatible/latest
profiles, and Windows PowerShell 5.1/PowerShell 7. It needs no Minecraft launch
and changes no gameplay, world format or dependency resolution policy.

- **DC-01:** The cache path and sealed identity distinguish the effective
  project set for each planned graph. Different focused sets and the full
  catalogue (no project filter) cannot reuse one another at the same source
  fingerprint. Use the planner's graph selection, including implicit selections.
- **DC-02:** Project order and duplicate IDs do not change that identity or cause
  another resolution. Preserve ID spelling and case; normalize only ordering
  and duplicates. Base-only, target and profile remain separate identities.
- **DC-03:** Reuse rejects a different selection or an old seal without the
  selection contract before launching a client. Never upgrade, overwrite or
  delete sealed bundles to make validation pass; resolve into the new key.
- **DC-04:** Preserve source-fingerprint validation, artifact hashes, sealed
  adapter expectations, adapter preflight and immutable failure evidence.
  Connected/prewarm consumers retain the sealed selection when host selectors
  are intentionally absent. Request-aware validation checks the actual request.

## Java runtime metadata

Status: finished

Scope: Correct the Java runtime identity in schema-2 smoke receipts.

Issue: [#638](https://github.com/cTux/ae2-crafting-time/issues/638).

Planning: [Design](technical-design.md#java-runtime-metadata) and
[reviewed plan](implementation-plan.md#java-runtime-metadata).

Implementation: [PR #718](https://github.com/cTux/ae2-crafting-time/pull/718),
merged as [73b756a8](https://github.com/cTux/ae2-crafting-time/commit/73b756a8bda9853f7e445b8b00a056feaeb3fd5e).

Verification: On the tested [implementation head
`abda74493e3030f2ccad36bca72e6091158f1a7f`](https://github.com/cTux/ae2-crafting-time/commit/abda74493e3030f2ccad36bca72e6091158f1a7f), [PR #718's verification record](https://github.com/cTux/ae2-crafting-time/pull/718#user-content-verification) reports `test-run-ui-smoke.ps1` passed in 90.52s and `test-prepare-ui-smoke-launch.ps1` passed in 1.06s; the original-writer regression reproduced the incorrect wrapper Java home. GitHub [Build all mod JARs](https://github.com/cTux/ae2-crafting-time/actions/runs/39117108220) and [Gradle tests](https://github.com/cTux/ae2-crafting-time/actions/runs/39117108218) passed on the same head.

The receipt must identify the Java selected by the validated native launcher.
The wrapper's environment can name a different JDK. This metadata correction
applies to all four targets, compatible/latest profiles, scheduled and direct
launches, and continuation phases. It requires no Minecraft launch.

- **JM-01:** `status.json.javaHome` is the parent of the `bin` directory in the
  validated launch executable. It agrees with the executable passed to the
  native process launcher even when the wrapper's `JAVA_HOME` differs.
- **JM-02:** Before native preparation succeeds, `javaHome` is null. It is also
  null for the legacy wrapper-only path, whose client runtime is not observed
  by this writer. Preparation failures must not substitute the wrapper JDK.
- **JM-03:** Prepare-only receipts may identify the successfully prepared Java
  home without claiming a process started. Later running, validating and final
  receipts retain the selected home, including after process exit. Each
  continuation uses its own prepared executable.
- **JM-04:** `wrapperJavaHome` separately records the wrapper's `JAVA_HOME`.
  Keep schema 2, existing process evidence, launcher selection and target/Java
  validation. Matching wrapper and native homes still report the correct home.

## Failed native evidence retention

[#424](https://github.com/cTux/ae2-crafting-time/issues/424) restores failure
evidence already required by [the archive contract](../ui-smoke-evidence.md).
A guest can retain its failed status, screenshots and logs, then return a
nonzero dispatch exit. The host must copy that invocation into the campaign
before archiving it. A successful archive copy does not make the scenario pass.
See the [design](technical-design.md#failed-native-evidence-retention).

This covers the shared native matrix runner on Windows PowerShell 5.1 and
PowerShell 7, all four release targets, compatible/latest profiles, and single
cases or suites. Production code, guest launch behavior, fixtures, schemas and
archive layout stay unchanged. The separate #405 fixture failure is out of scope.

- **FE-01:** When dispatch fails after writing a current native failure, retain
  its status, full failure PNG/JSON, raw result and logs byte-for-byte in both
  the campaign and immutable archive. Existing campaign evidence is not replaced.
- **FE-02:** Preserve the original runtime failure message and confirmed PID/exit
  code, including exit 0. Compatible rows and failed leaves remain `FAIL`;
  latest rows remain `DIAGNOSTIC_FAILURE`. Keep archive-copy success separate
  from the raw failure and preserve existing diagnostic gate semantics.
- **FE-03:** Attach fallback evidence only when target, profile and scenario
  match exactly and its start is at or after the campaign row start. Reject
  older, missing, malformed or mismatched status. Compare actual instants with
  full timestamp precision on both interpreters, including explicit offsets.
- **FE-04:** Preserve the existing stop behavior after dispatch exceptions.
  A recorded PID without confirmed exit must still prevent another launch and
  fail cleanup; retaining its evidence must not imply a confirmed exit.
- **FE-05:** Deterministic checks exercise the real matrix under both
  interpreters and the real archive finalizer, including current failure,
  stale/invalid status and equal/one-tick-older timestamp boundaries. This host
  correction needs no Minecraft launch or new VM infrastructure.

## Minecraft MCP research

[#382](https://github.com/cTux/ae2-crafting-time/issues/382) adds a short
`minecraft-mcp-research.md` note in this directory. It evaluates whether MCP can
reduce prepared-client smoke coordination; it does not change the smoke pipeline.

- Check every candidate claim against dated primary documentation or source.
  Include Numen, MCP Bridge/MCP Forge, Mineflayer servers and relevant alternatives;
  compare control model, installation, transport, license, maintenance and trust.
- Evaluate 1.20.1 Forge, 1.20.1 Fabric, 1.21.1 NeoForge and 26.1.2 NeoForge
  separately. Distinguish published support, unsupported targets and unverified
  runtime compatibility.
- Check client launch/attachment, fixture loading, screen navigation/input,
  visible state, screenshots, logs/game state and structured results. World or
  companion control alone does not prove interaction with the player's real GUI.
- Give an evidence-backed recommendation that preserves the existing driver's
  scenario, fixture, assertion and evidence ownership. Identify the smallest
  useful integration seam and a conditional proof-of-concept only if justified.
- Install no MCP into prepared clients. This issue performs no runtime experiment
  or benchmark; clearly bound expected savings, state what is unmeasured, and
  identify risks and follow-up work requiring a separate implementation issue.

## Unattended evidence gate

Status: finished

Scope: Unattended execution and automatic visual qualification (#347/#351).

Implementation: [PR #349](https://github.com/cTux/ae2-crafting-time/pull/349)
and [PR #952](https://github.com/cTux/ae2-crafting-time/pull/952).
Verification includes the [measured run](project-infinity-0.0.52.0.md),
[four-target coverage](prepared-clients-2026-09-08.md) and
[Fabric tooltip qualification and matched timings](fabric-qualification.md).

Extension researched 2026-09-08 for
[#347](https://github.com/cTux/ae2-crafting-time/issues/347). See the
[research](automation-research.md) and
[design](technical-design.md#unattended-evidence-gate-design).
The runner, independent standard leaves and change selection already exist at
`7b127be8`; #218's planning sections below are retained historical design.
Implementation is in [PR #349](https://github.com/cTux/ae2-crafting-time/pull/349).
The [Project Infinity one-run measurement](project-infinity-0.0.52.0.md) records
36 passing cases in 15m 6.975s. Current image-review policy still applies to every checkpoint
without a qualified automatic contract.

- **UA-01:** A known selected campaign completes through one host invocation,
  with zero agent/controller decisions between launch and result. Progress
  reporting never blocks driver actions. Unknown scenarios fail preflight.
- **UA-02:** Actions advance on expected rendered/game state with bounded
  deadlines, not agent interpretation or fixed sleeps. Preserve actual UI input,
  server responses, real crafting and production delay thresholds.
- **UA-03:** Validate every required PNG as a decodable image of the expected
  framebuffer dimensions, paired with a matching completed-frame snapshot.
  Preserve required semantic, layout, adapter, language and fatal-log checks.
- **UA-04:** Every checkpoint has an explicit visual disposition. An approved,
  matching visual contract may pass automatically; missing baselines, unknown
  environments and unsupported visual regions require review. Pixel mismatches
  fail. No automatic baseline acceptance, broad masks or weakened assertions.
- **UA-05:** Preserve raw leaf outcomes and add a campaign gate: `PASS`, `FAIL`,
  `REVIEW_REQUIRED`, or `NOT_REQUIRED`. Only fully checked selected coverage can
  PASS. Review-required and failed runs exit nonzero; docs-only selection stays
  NOT_REQUIRED. Latest diagnostics retain their separate classification.
- **UA-06:** Archive immutable attempts automatically before reporting PASS.
  Include selection, artifacts, logs, semantic results, full images, visual
  contracts/diffs, timings and exact-process cleanup. Archive failure prevents
  PASS and preserves local evidence. Never overwrite a prior attempt.
- **UA-07:** Keep all four release targets, newest-adapter proof, English,
  fresh fixture state, exact prepared loaders, sequential clients and one launch per
  graph. A focused pass never certifies a full suite. No production test hooks,
  published driver, automatic retries, or automatic modpack substitutions.
- **UA-08:** Publish measured cold/warm phase durations, controller-decision
  count and before/after coverage. Qualify each automatic visual contract with
  repeat runs and deliberate corrupt/missing/mismatched evidence and visible
  defect checks. No estimated speedup may be reported as an observed result.

Acceptance: one qualified known campaign passes without controller decisions;
a wrong screen, clipped badge, moved tooltip, wrong color, stale/missing image,
wrong adapter, capture failure or unconfirmed client exit cannot pass; a new
appearance requires review. First-time visual review happens after scenario
execution, not between actions. Existing manual review remains mandatory until
implementation, qualification and policy updates ship together.

### One loaded world per graph

The 2026-09-08 update to #347 replaces per-case world reloads with pristine
fixture resets. It supersedes older fresh-world-per-case wording below. Each
selected graph uses one client and one loaded marked disposable world; schema-1
reload suites remain explicit diagnostics. Schema 2 accepts 1–64 unique scenarios
sharing that world. Reset blocks, block entities, jobs, player inventory and pose,
profiler state and client observations before the next case. A failed reset stops
the suite and leaves remaining cases `NOT_RUN`. Retain every assertion and image.

Project Infinity 0.0.52.0 qualification must run all 36 selected cases on its exact
inspected graph without agent actions between launch and result. Report initial
loading, resets, UI execution and collection separately, along with the single
PID and world identity. The exact-pack run is complete in the linked measurement;
broader qualification remains pending, and no controlled speedup ratio is claimed.

Non-goals: arbitrary UI exploration, zero game/render waiting, replacing tests
with images, universal screenshot approval, parallel Minecraft clients, or a
GitHub-to-personal-VM scheduler. Research PR #348 did not implement UA-01 to UA-08.

## Goal

Provide one unattended smoke suite that launches every supported development
client, exercises AE2 Crafting Time on real AE2 screens, records semantic and
visual evidence, and closes only the client it started. Starting Minecraft
successfully is not a UI pass.

The per-target runners and companion test drivers are implemented. See
[AE2 Crafting Time Test Driver](../test-driver/spec.md) for the development-only mod
that observes and controls the client.

Tracking issue: [#124](https://github.com/cTux/ae2-crafting-time/issues/124).

## Planned change-based smoke selection

Change selection and independent standard cases were implemented in
[PR #220](https://github.com/cTux/ae2-crafting-time/pull/220).
CS-01 through CS-09 supersede the monolithic execution details below; the
original behavior, evidence and safety requirements remain. The heading keeps
its historical link anchor.

Tracking issue: [#218](https://github.com/cTux/ae2-crafting-time/issues/218).

### Scope and execution

- **CS-01:** Select affected Minecraft/loader targets and relevant UI cases from
  a Git change set. A change isolated to one target runs only that target.
  Shared code selects every consuming target, not just the folder's apparent
  Minecraft version. Union the requirements of all changed files.
- **CS-02:** Narrow behavior only when a reviewed mapping proves its scope.
  Dedicated delayed-status code or an English delayed-label resource change
  selects `delayed-status` on the affected targets. Mixed status rendering
  selects all status cases. Shared profiling, wire formats, general UI, build,
  or unclassified runtime changes select full affected-target suites. Never
  guess scope from the word `delayed`, an issue title, or an added line alone.
- **CS-03:** Show an inspectable plan before execution: comparison commits,
  local changes, targets, expanded cases, dependency/profile identity, reasons,
  exclusions, fallback decisions, and not-selected coverage. A known docs-only
  or test-only change produces `NOT_REQUIRED`, not a fabricated smoke pass.
- **CS-04:** Automatic selection happens when the host change-based command is
  invoked. The development workflow uses it when UI smoke is required or
  requested, after the hook-created PR exists. A commit does not launch
  Minecraft. GitHub CI keeps builds and non-UI tests; adding a VM scheduler or
  self-hosted CI runner is out of scope. Explicit full runs stay available and
  release-required full coverage cannot be replaced by a focused pass.

### Independently runnable standard cases

- **CS-05:** `standard-ae2` becomes an ordered group of the six cases below.
  Each can run alone on all four release targets, with its own pristine fixture
  state, setup, assertions, screenshots, cleanup, and result. No case consumes
  another case's world, job, cached observation, or profiler sample.
- **CS-06:** Group execution uses one client process per target and dependency
  graph. Preserve the existing full journey through real UI submission and
  real machine output. Splitting the checks must not remove coverage.

| Case | Independently verified behavior |
| --- | --- |
| `standard-plan-controls` | Plan rows and total TTC, badge geometry, all sort modes, tooltip, details response, reset response and server sample removal |
| `standard-status-controls` | A real active job, status rows, header and badge geometry, all sort modes, tooltip, details and reset targeting |
| `waiting-status` | A pending output before first dispatch shows WAITING; actual dependency completion starts it and removes WAITING |
| `running-status` | A dispatched output shows its TTC while another output waits; actual progress updates the status/header without a false blocked label |
| `delayed-status` | Actual stalled dispatch becomes DELAYED after the production threshold; correct row, styling, tooltip and layout; real output recovery clears DELAYED |
| `craft-lifecycle` | Terminal -> amount -> plan -> UI Start -> busy CPU -> actual furnace output and new samples -> idle CPU -> reopened empty status |

`craft-plan`, `no-space-status`, `no-provider-status`, `no-power-status`, and
existing integration cases keep their names and remain independently runnable.
The standard group covers the old standard flow; the three blocked-status
cases remain separate members of the full target suite.

### Overrides, failures, and compatibility

- **CS-07:** Keep explicit target/scenario/profile/mod selections. They are
  manual scopes, not proof that all changed behavior was covered. Change-based
  mode cannot silently discard affected targets or cases through an override.
  Missing refs, invalid mappings, unsupported selected cases, and missing
  required fixtures fail before launching; uncertain runtime scope expands.
- **CS-08:** Keep SP-01 through SP-04, newest-adapter identity checks, `en_us`,
  host builds, guest-local runtimes, sequential clients, exact-process cleanup,
  screenshot review and archive requirements. Named modpacks remain an explicit
  Prism workflow against the exact requested pack graph. A source diff never
  automatically chooses, upgrades, or installs a modpack.
- **CS-09:** Every selected leaf must pass for its group to pass. Missing or
  later unrun cases never count as passes. Keep historical reports unchanged;
  new group evidence identifies its actual leaf results. A focused result does
  not imply a full-suite pass, including in the project coverage ledger.

### Acceptance examples

| ID | Change or request | Required outcome |
| --- | --- | --- |
| CA-01 | Runtime file under `versions/1.20.1-forge` only | Forge alone; relevant mapped cases, otherwise its full suite |
| CA-02 | Shared dedicated delayed diagnostics or only the English `ttc_delayed` value | `delayed-status` on all four targets |
| CA-03 | Shared status renderer or status-priority rules | All status cases on all consuming targets, with the reason visible |
| CA-04 | Common profiler or packet change | Full suites on all consuming targets |
| CA-05 | Changes affecting different targets/features together | Union, ordered and deduplicated; no first-match loss |
| CA-06 | Rename/delete, new runtime file, unknown path, missing merge base | Both path identities considered; conservative full fallback or explicit preflight error, never an empty successful plan |
| CA-07 | Docs/images only, or tests only | Explained `NOT_REQUIRED`; normal static/unit checks still apply |
| CA-08 | Each standard leaf run alone, then `standard-ae2` and full suites | Independent passes, complete old-check coverage, one process per suite graph, no 32-case truncation |
| CA-09 | Selected leaf fails or evidence is missing | Nonzero compatible result; group cannot pass; later cases recorded `NOT_RUN` |
| CA-10 | Explicit manual selection excludes changed behavior | Clearly manual coverage; cannot certify the change-based gate |
| CA-11 | Requested pack reaches an older integration adapter | Preserve pack; follow SP-04 and keep newest-adapter proof separate |
| CA-12 | Worktree changes after a saved plan | Reject stale execution and require replanning |

This is bounded test selection, not general semantic code analysis. A DELAYED
edit inside a method shared by several statuses may correctly run more than
`delayed-status`. Finer narrowing requires a reviewed ownership mapping, not
an assertion by the caller that the rest is unaffected.

## Smoke policy

Requirements updated 2026-09-03. These rules apply to future prepared-client,
focused, full-suite, named-modpack, and release smoke work. They supersede older
plans requiring smoke for every retained adapter or multiple languages;
historical evidence remains unchanged. Runner/driver enforcement is follow-up
implementation work, not a result of this documentation change.

- **SP-01:** Runtime smoke exercises only the newest implemented adapter for
  each applicable dependency and Minecraft/loader target. Older adapters remain
  supported and keep unit, contract, and packaging checks, but need no runtime
  smoke. Do not launch extra old-version campaigns to satisfy a coverage gate.
- **SP-02:** Verify the selected adapter identity, not merely the dependency
  version or profile name. Reuse a compatible pin if it reaches the newest
  adapter; otherwise use a focused dependency fixture that does. A latest
  upstream file with an unknown API is not automatically a supported adapter.
  Failure to exercise the newest adapter remains an unmet smoke gate; a pass
  on an older adapter cannot substitute for it.
- **SP-03:** All smoke UI, assertions, and screenshots use English (`en_us`)
  only. Do not switch to Ukrainian or repeat scenarios by language. Keep the
  product's English/Ukrainian translations and static key/placeholder checks.
- **SP-04:** Preserve the requested target/modpack graph. If that graph only
  reaches an older adapter, record its direct adapter smoke as not required by
  SP-01; do not silently upgrade the pack. The required newest-adapter case runs
  in a separate prepared fixture. Core startup/coexistence checks can still run.

Completion evidence names the target, dependency artifact, selected newest
adapter, and `en_us`. Older variants must not appear as missing required smoke
cases. Core-only startup and dedicated-server absence checks remain applicable.

## Source-of-truth matrices

- `scripts/release-matrix.json` owns the published targets.
- `scripts/run-client-versions.json` owns compatible and latest development
  dependency graphs.
- `docs/dependencies.md` owns integrations the project claims to support.

The suite rejects a release target missing from the run-client matrix. Every
top-level project in the selected profile is reported as direct coverage,
coexistence coverage, tooling, excluded with a reason, or not applicable.
Installing an addon alone is not evidence of supported behavior.

## Clients and profiles

All Minecraft smoke clients run sequentially, never simultaneously, across
targets, scenarios, integrated and connected runs. Confirm the previous client
has exited before starting another; each client keeps its existing 8 GiB heap.
A disposable dedicated server may remain running for its one client's reconnect.
Tests that need different identities use sequential sessions or unit/packet
boundaries and must not claim simultaneous-player proof. This rule supersedes
older plans requiring concurrent clients; historical results remain unchanged.

Run `scripts/run-ui-smoke.ps1` on the host for all four compatible suites.
Add `-Latest` for the diagnostic matrix. To run one target, add `-Target`
with `1.20.1-forge`, `1.20.1-fabric`, `1.21.1-neoforge`, or
`26.1.2-neoforge`. The ordinary `run-*.bat` clients remain interactive
development launchers; starting one does not produce a smoke result.

All four compatible profiles retain release-facing core and applicable newest-
adapter checks under SP-01 through SP-04. An older-adapter case in a compatible
graph is not a required direct smoke; use the focused newest fixture instead.
Latest profiles deliberately resolve current upstream files; a latest-only resolution
or startup failure is a visible diagnostic result, not evidence that the pinned
release is broken.

## Standard AE2 scenario

For every client, the suite:

1. Records the selected profile and every resolved mod file.
2. Copies the target's tracked `ae2-crafting-time` world to a disposable world;
   the checked-in fixture is never opened directly.
3. Launches the client and rejects loader, mixin, resource, and startup errors.
4. Enters the disposable world and opens its known AE2 terminal.
5. Opens Crafting Plan for a known craftable output.
6. Verifies TTC or `No data yet` on eligible rows, total TTC, badge
   geometry, default longest-first order, every sort mode, tooltip content,
   Ctrl-click details, and Ctrl-Alt-click reset.
7. Submits the craft and opens Crafting Status.
8. Verifies row TTC, header total placement, sorting, tooltip and click
   targeting, plus deterministic waiting, running, delayed, and completed
   states.
9. Confirms that the job produces the expected output.
10. Saves results, screenshots, resolved mods, and current logs, then requests
    clean shutdown.

Assertions use the actual screen, renderer, widget, input, or client/server
result. The existence of a translation key or production callback is not proof
that the player saw the expected UI.

## Optional-dependency coverage

- **Direct UI:** exercise the addon's screen, TTC layout, tooltip,
  details/reset targeting, and addon-specific total where present.
- **Direct behavior:** run a real addon CPU or key through standard AE2 plan and
  status screens and verify profiling, TTC, and completion.
- **Coexistence:** verify startup, no mixin errors, and a standard AE2 craft
  while the candidate is installed. This does not claim addon support.
- **Tooling:** required by the development client but not an integration.

The executable project-by-project table is
[`scripts/ui-smoke-coverage.json`](../../scripts/ui-smoke-coverage.json).
The runner checks it against the current client matrix and writes each
project's disposition, required scenario, result and exclusion reason into
`coverage.json`. This avoids a second dependency inventory in this spec.

Fabric Crafting Tree is `NOT_APPLICABLE`: the upstream
[CurseForge files](https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-tree/files/all)
and Modrinth version metadata provide Forge/NeoForge releases and no Fabric
1.20.1 artifact (verified 2026-09-03). The dormant Fabric optional metadata is
not evidence of a runnable integration. If an official compatible Fabric
artifact appears, add it to the matrix and require its direct scenario.
## Evidence

Semantic observations identify translation keys and output IDs and include
screen-space bounds. The suite verifies required components, containment, and
non-overlap with owned buttons and item cells. It clicks real widgets and rows,
then verifies visible ordering and the resulting server response so display and
input indices cannot silently diverge.

Screenshots use the maximized VM window, English (`en_us`), each scenario's fixture,
and cursor position. Snapshots record GUI dimensions and scale. They remain
human evidence for clipping, spacing, and color. Full
frame pixel equality is not required; a cropped golden comparison is added
only for a stable region with a demonstrated regression.

## Results and failures

Each target, profile, and scenario receives its own directory:

```text
build/ui-smoke/1.21.1-neoforge/compatible/standard-ae2/
  status.json
  launcher.stdout.log
  launcher.stderr.log
  evidence/
    result.json
    resolved-mods.json
    latest.log
    plan-default.png
    status-progress.png
    failure.png
```

Every scenario reports one of:

- `PASS`: required behavior was observed.
- `FAIL`: the client ran but behavior was wrong or missing.
- `FAIL_SETUP`: dependency, fixture, or startup failure blocked the scenario.
- `MISSING_FIXTURE`: supported behavior lacks a runnable fixture.
- `NOT_APPLICABLE`: the target intentionally lacks that behavior.
- `DIAGNOSTIC_FAILURE`: a latest-profile graph did not resolve or run.

A failure records the exact step, active screen class, expected and observed
semantic events, screenshot, log, and dependency manifest. The runner requests
normal shutdown, then may terminate only the process tree it launched after a
bounded timeout. It never kills Java processes broadly.

## Non-goals

- Replacing unit, packet, or structural tests.
- Proving an integration from startup alone.
- Pixel-perfect comparison of an animated full screen.
- Running Minecraft clients in parallel.
- Publishing the test-driver mod or including it in a player JAR.
- General-purpose remote control, shell access, world editing, or multiplayer
  automation.

## Acceptance criteria

- **A1:** One command runs all four compatible clients unattended and returns
  non-zero if any required scenario fails or is missing.
- **A2:** Every run uses a disposable copy of a marked fixture and leaves the
  checked-in fixture unchanged.
- **A3:** Every selected matrix project has an explicit coverage disposition;
  the two matrices cannot silently disagree.
- **A4:** The standard scenario proves the Crafting Plan and Crafting Status
  behavior listed above through final UI and server outcomes.
- **A5:** Semantic results, screenshots, resolved mods, and logs are complete
  and attributable to one target, profile, and scenario.
- **A6:** Compatible failures fail the command; latest-only failures remain
  visible but do not reclassify compatible results.
- **A7:** Every started client exits cleanly or only its recorded process tree
  is terminated after timeout.
- **A8:** The test driver is inactive outside explicit test mode and cannot be
  packaged or deployed as a player artifact.

## September audit evidence

The [27 December matrix](../audits/acceptance-2026-12-27.md) links each audited scope to its implementation, tests, runtime targets and visual review limits.
