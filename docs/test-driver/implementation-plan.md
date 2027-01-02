# AE2 Crafting Time Test Driver Implementation Plan

## Suite preparation leaf count (#757)

Scope and status: [spec](spec.md#suite-preparation-leaf-count-757).
Merge these documents before implementation.

1. Change the Fabric standard-alias count assertion and diagnostic in
   `scripts/test-prepare-ui-smoke-suite.ps1` from nine to eleven (SP757-1).
2. After the hook creates the implementation PR, run
   `powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/test-prepare-ui-smoke-suite.ps1`
   to completion (SP757-1/2). Retain the tested SHA and full result. The existing
   test uses disposable temporary directories and validates its cleanup path.
3. Record local results separately from current-head GitHub CI and review.
   Finish only after both acceptance criteria and the PR gates pass.

PowerShell and the required tracked Forge/Fabric/NeoForge fixture files are
available. This assertion-only repair needs no Minecraft launch, VM profile,
Java build or new verification infrastructure. The existing self-test covers
fixture preparation for all four supported targets.

## ExtendedAE-Plus focused graph (#461)

Scope, status and criteria: [spec](spec.md#extendedae-plus-focused-graph-461).

1. Add `modrinth_dependencies: ["JiOqfoFM"]` to both `xr109llC` rows in
   `scripts/run-client-versions.json`; preserve every pin (EP461-1).
2. Extend `scripts/test-run-client.ps1`: isolated focused resolution on both
   targets, no upstream ExtendedAE relationship, exactly one prerequisite,
   no unrelated projects, compatible pin requests and latest traversal.
   Record JAR metadata and update `docs/dependencies.md` (EP461-1/2).
   The first focused Forge 1.5.5 run reproduced no available CPU before
   dispatch. Compose `NativeCpuFixture` into shared `ExtendedAeFixture`,
   retaining active assembler checks; compile both targets and verify the
   affected `extendedae-cpu` sibling alongside Plus.
3. After PR creation, run that self-test and changed-mode `-PlanOnly`. Run
   `scripts/run-ui-smoke-matrix.ps1 -ProjectId xr109llC -Scenario extendedae-plus-cpu`
   once each with `-Target 1.20.1-forge` and `-Target 1.21.1-neoforge` (EP461-3).
4. For EP461-4, copy the matrix under untracked `build/issue-461`, changing
   only Forge Plus to `A3uRgnwT` / `1.6.2`. Record its hash and pin diff.
   Resolve a fresh bundle with `run-client.ps1 -Target 1.20.1-forge
   -VersionMatrix <copy> -ResolveOnly -Packaged -RuntimeDirectory <bundle>
   -ProjectId xr109llC`. Prepare adapters, then seal with
   `use-ui-smoke-bundle-cache.ps1` bound to HEAD and the candidate matrix hash.
   Dispatch `invoke-ui-smoke-codexvm.ps1 -Target 1.20.1-forge
   -BundleDirectory <bundle> -ProjectId xr109llC -Scenario extendedae-plus-cpu`.
   Use existing result/evidence helpers and retain loaded artifact hashes.
   Never use `-Latest`, alter tracked campaign inputs or mutate a sealed bundle.
5. The initial three-launch budget expanded to five sequential launches after
   the pinned Forge run reproduced the missing CPU and the shared ExtendedAE
   fixture needed a sibling regression run. Measured client campaigns took
   282.7 s (original failing Forge 1.5.5), 215.8 s (corrected Forge 1.5.5),
   201.5 s (ExtendedAE-only sibling), 186.8 s (pinned NeoForge 1.6.2), and
   187.2 s (isolated Forge 1.6.2). Preflight confirmed host JDKs,
   source-world markers, SSH, and exact guest Forge `1.20.1-47.4.23` /
   NeoForge `21.1.251` manifests with intact
   classpaths. Recheck guest Java 17/21 and 8 GiB heap. Follow the existing
   [smoke and archive contract](../ui-smoke-evidence.md), including visual
   review, fresh disposable worlds and confirmed client exit between runs.
6. Diagnose any candidate CPU failure against the pinned control before fixture
   edits or addon attribution; return expanded fixes to review. Finish only
   after EP461-1/2/3 pass, EP461-4 has a supported investigation outcome and
   current-head CI/review passes. Link evidence in the spec without promoting
   the candidate. Cleanly stop CodexVM and verify its VMX is absent from `vmrun -T ws list`.

Execution at `4661326c`: all four corrected focused runs passed seven native
CPU checks with one dispatch and one completion each. All four full plan images
passed manual review; each automated visual gate remains `REVIEW_REQUIRED`
without a qualified baseline. Archives were produced by the existing evidence
gate, including the isolated candidate campaign. The exact CodexVM shut down
cleanly with zero running VMs reported. The tracked Forge 1.5.5 pin remains.

Lifecycle: see the [scope status and evidence](spec.md).

Implement this as one feature commit. Let the commit hook create the PR before
running Gradle checks, then report local verification and GitHub CI separately.

## Short connected server paths (#632)

Lifecycle and criteria: [spec](spec.md#short-connected-server-paths-632).
Merge these documents before implementation. Limit this repair to the connected
runner and its existing deterministic self-test; preserve the surrounding
scenario, launcher and wrapper contracts.

1. Implement short temporary workspace allocation and destination-length preflight
   in `scripts/run-connected-dedicated-ui-smoke.ps1` (CP632-1/2). Preserve source
   validation and seals; bind workspace ownership to the report/campaign before
   copy and retain the actual live path in existing manifests.
2. Add one finalization boundary covering setup, PlanOnly and execution. Archive
   the owned server to the existing report runtime location with robocopy after
   process shutdown. Validate ownership/containment before deleting only a
   successfully archived workspace; retain and identify it on failure (CP632-3).
3. Extend `scripts/test-run-connected-dedicated-ui-smoke.ps1` (CP632-1/2/3/4).
   Reproduce the issue's generated report shape and
   `libraries/com/google/errorprone/error_prone_annotations/2.1.3/error_prone_annotations-2.1.3.jar`
   suffix; assert that its former report-owned live path exceeds the legacy limit.
   Compare the retained bytes with a short-report control. Cover sealed-source
   bytes/attributes, unsuitable temp roots, collisions/foreign ownership, linked
   paths, partial-copy/setup failure, PlanOnly, archive failure and cleanup refusal.
   Assert zero server/client launches on setup failure, preserve the first error,
   and prove failed archival leaves recoverable contents. Exercise every new
   branch with deterministic fixtures or narrow command stubs, including process
   shutdown ordering; keep all four existing target launch-layout checks.
4. After the hook-created implementation PR exists, run the connected self-test
   under `powershell.exe -NoProfile -ExecutionPolicy Bypass`. Retain long-path
   failing-control evidence from the original staging operation and passing-fix
   evidence at the current PR head. Windows PowerShell 5.1 and robocopy are present
   on the host; the existing test already creates synthetic server/bundle/Java
   fixtures. No guest provisioning or Minecraft process is required.
5. Retain `scripts/run-ui-smoke.ps1 -Changed -BaseRef origin/master -PlanOnly`
   selection reasons. Broad runner impact rules do not create a native scenario
   requirement for this filesystem-only scope. Record deterministic archive and
   lifecycle results separately from GitHub CI; claim no native gameplay/UI pass.

Completion requires CP632-1 through CP632-4 evidence on the frozen implementation
head, successful report archive readback and current-head CI/review. No production
artifact, dependency, world format or target-specific Java change is in scope.

## Fresh native Status evidence (#671)

Lifecycle and criteria: [spec](spec.md#fresh-native-status-evidence-671).
Merge these document changes before implementation.

1. Extend shared `UiSnapshot` and both shared/native26 `UiObservationStore`
   adapters with status timing, progress, provenance and selected CPU/job fields.
   Preserve existing constructors/callers and null semantics. Extend
   `CaptureEvidenceTest` to prove sidecar serialization alongside CPU-card data
   and unchanged dynamic-time layout readiness (NS671-1).
2. Update shared `StandardAe2Scenario` to reacquire native status after synthetic
   probes and gate the final native-title capture on new native status identity
   or revision, same selected job/CPU and a later frame. Reuse existing native
   actions, deadlines and cleanup. Extend `TestDriverCoreTest` for stale/restored
   and synthetic rejection, missing status/selection, changed job, repeated polls,
   render ordering, zero progress and measured progress (NS671-2/3). Keep pure
   decisions at the existing covered test boundary; change no production ETA.
3. After the hook creates the implementation PR, retain changed-mode
   `scripts/run-ui-smoke.ps1 -Changed -BaseRef origin/master -PlanOnly` selection
   and reasons. Run focused driver/capture tests and compile all four test-driver
   consumers. Run required shared coverage checks and report current-head GitHub
   CI separately. Review broader automatic selection against this test-only scope.
4. Before launching, recheck CodexVM SSH, guest JDK 17/25, disposable fixture
   markers, native libraries/assets, FML template and exact versioned manifests:
   compatible `1.20.1-forge/1.20.1-47.4.23/launch.json` and
   `26.1.2-neoforge/26.1.2.109/launch.json`. The 2026-10-15 read-only preflight
   verified these manifests, guest JDKs, source fixtures and the existing shared
   source root. Use that existing share through `-GuestSourceRoot`; build on the
   host and stage into guest-local storage. Preparation inserts `-Xmx8G`.
   Native26's manifest also names a missing `versions/neoforge-26.1.2.109/`
   `neoforge-26.1.2.109.jar`, while its installed universal library exists.
   Resolve this before launch: inspect the installed loader JSON and classpath to
   establish whether it is an unused installer placeholder. If required, repair
   the same native installation through the official NeoForge installer and
   regenerate its versioned manifest following [prepared-client setup](../dev-client.md#prepared-ui-smoke).
   Do not substitute a loader, silently ignore a required missing file, or build
   a new launcher. An unresolved prerequisite blocks the runtime gate.
5. Run a clean compatible `standard-status-controls` campaign on Forge 1.20.1
   first, then NeoForge 26.1.2, covering shared and native26 observers (NS671-4).
   Preserve each leaf's restart/config continuation: two launches per target,
   four planned launches total. Budget 3–5 minutes cold startup per launch and
   five minutes for scenario work per launch, excluding host builds and review;
   record actual timing. Keep existing bounded lack-of-progress deadlines.
   Diagnose at a validated checkpoint when useful, but require clean final runs
   on the current head. Use English, 8 GiB and a maximized window.
6. Archive fresh native-title and diagnostic PNG/sidecar pairs before retries.
   Compare raw zero/measured-progress inputs, selected identity and native title;
   document any remaining native ETA anomaly and fixture/upstream attribution
   without changing production behavior (NS671-1/2/3). Inspect images manually,
   verify hashes and report visual review separately from semantic results;
   preserve `REVIEW_REQUIRED` where no qualified baseline exists (NS671-4).
   Cleanly shut down the exact CodexVM after review and verify its absence from
   `vmrun list`. Finish only after focused checks, both clean campaigns, review,
   current-head CI and implementation merge. The 2026-10-15
   [runtime evidence](native-status-evidence-2026-10-15.md) records the checks.

## Optional badge backgrounds (#696)

Lifecycle and criteria: [spec](spec.md#optional-badge-backgrounds-696).
Merge these document changes before implementation.

1. Update shared `CpuListTtcScenario` selection and tooltip hover to use observed
   TTC bounds when no badge is drawn (CPU696-1). Make layout validation respect
   the current background option while retaining every containment and overlap
   check (CPU696-2). Run the same layout/background validation on the fresh
   observation after relaunch by calling `validateLayout` from
   `afterRelaunchFreshObservation`; phase two currently resumes without calling
   the initial layout validator (CPU696-3). Leave configuration and continuation
   handling unchanged; all four targets share this scenario.
2. Extend Forge `TestDriverCoreTest` with On/Off interaction and geometry cases:
   serial reordering, missing enabled or unexpected disabled badges, text/card
   containment, text/badge containment, name/info/progress collisions, and
   unknown/idle cards, same-serial/different-job stale-bound rejection, and
   resumed-phase layout/background validation including missing enabled and
   unexpected disabled badges. Cover each changed branch;
   confirm production defaults and existing option restoration remain
   unchanged (CPU696-1/2/3).
3. After the hook-created PR exists, run the focused driver regressions, compile
   all four driver consumers, and retain changed-mode `-PlanOnly` selection and
   reasons. Report GitHub CI separately. No tests run before PR creation.
4. Run two clean compatible `1.21.1-neoforge -BaseOnly -Scenario cpu-list-total-ttc`
   campaigns: one with no saved client config (default Off), one with backgrounds
   On. In the CodexVM staged checkout, first run `scripts/run-ui-smoke.ps1` with
   the same target, scenario, prepared `21.1.251/launch.json`, selected bundle,
   and the immutable implementation SHA via `-HeadSha <40-character-SHA>`, plus
   `-PrepareOnly`. After it returns before Java starts, use SSH to stage a
   test-only `config/ae2craftingtime-client.toml` containing
   `badgeBackground = true` in
   `build/ui-smoke/1.21.1-neoforge/compatible/runtime`. Then run the normal
   campaign against that same staged checkout. Later source mirroring excludes
   `build`, and smoke launch preparation leaves this client config intact;
   verify its value and hash before launch and after both phases. Keep it absent
   in the Off run and restore the On runtime to that absent state afterward.
   Each campaign must finish both native process phases and every existing
   check;
   a resumed diagnostic alone is insufficient (CPU696-3/4). Use the exact prepared
   `21.1.251/launch.json`, guest Java 21, English, 8 GiB and a maximized window.
   Read-only preflight verified the running CodexVM, SSH, this manifest and guest
   JDK. Recheck classpath/native files and the disposable fixture marker before
   launch; reuse existing preparation, host builds and guest-local staging.
5. Archive each run before the next, inspect Off/On captures and sidecar bounds,
   verify unchanged background values through both phases, and retain launch
   receipts and actual timing. Preserve original runtime config around test setup.
   Finish only after the reviewed implementation, focused checks, both clean
   two-phase runs, visual review and current-head CI pass (CPU696-4).

## Readable Status restart captures (#674)

Lifecycle and criteria: [spec](spec.md#readable-status-restart-captures-674).

1. Pass the existing mouse callback into shared `statusRelaunchTick`; park in
   the verified blank margin and gate each OFF/ON capture on subsequent rendering
   (RC674-1). Preserve both outer client adapters and all existing checks (RC674-2).
2. Add the smallest regression check for move-before-render-before-capture ordering
   at the existing driver test boundary. Cover both captures and ensure repeated
   polling cannot postpone capture forever. Let the hook create the PR before
   executing tests. Run the focused check and compile affected driver consumers.
3. Inspect changed-mode `-PlanOnly` selection. Run only the representative compatible
   `1.21.1-neoforge` `standard-status-controls` leaf as a clean two-process campaign.
   Use loader `21.1.251` and its exact prepared `21.1.251/launch.json`, not the older
   generic fallback. The 2026-10-12 preflight verified guest Java 21, all 107
   classpath entries, native libraries and the tracked `SOURCE_ONLY` fixture.
   Recheck prerequisites before launch; build on the host and stage into the
   guest-local disposable runtime. Keep English, 8 GiB and maximized-window rules.
4. Budget two launches, record actual phase timing and retain bounded progress
   timeouts. Preserve all 14 checks, wrapper/config/continuation results, original
   PNGs and schema-2 sidecars. Inspect both complete captions, verify PNG hashes,
   and record manual review separately without overriding `REVIEW_REQUIRED`
   (RC674-1/2/3). Diagnostic resume evidence cannot replace the clean final run.
5. Archive evidence and cleanly shut down the exact CodexVM after visual review;
   verify its VMX is absent from `vmrun list`. Report CI separately. Complete this
   scope only after current-head checks, visual evidence and implementation merge.

## Plan readiness with optional backgrounds (#585)

Merge the spec and design before implementation.

1. Repair shared and native 26.1.2 readiness, plan/requester layout and initial Tree node-TTC evidence. Preserve expected output, total draw, stable-frame, reset and recovery semantics.
2. Validate text geometry and optional drawn fills; add bounded semantic stall diagnostics without changing callback scheduling, progress rules or deadlines.
3. Update `TestDriverCoreTest` for rendered total with fills on/off and failures for null/menu-only/missing-total frames. Add focused Tree-draw, layout and diagnostic checks plus a failing old-predicate control.
4. After the hook creates the PR, run plan-only changed selection, focused driver tests, affected shared/native compilation and artifact isolation. Bind results to the implementation head; report CI separately.
5. Run `craft-plan -BaseOnly` on prepared matching Forge 1.20.1 (AE2 15.4.10, Java 17) and NeoForge 26.1.2 (AE2 26.1.10-beta, Java 25). For Forge addon scenarios and `badge-background`, first confirm matching prepared graphs and leaves; if absent, record the prerequisite and do not provision new graphs.
6. Inspect retained captures and callback/checkpoint evidence, distinguish watchdog failures from UI assertions, and shut down the owned CodexVM after visual review. No runtime pass is claimed here.

Preflight verified the CodexVM, prepared target launch files, guest JDKs and tracked fixture directories; recheck profile/dependency matching, fixture markers and ownership before launch. Original #585 report directories are absent, so use existing preparation only.
## Recurrent fixture option ownership (#602)

See the [repair scope and criteria](spec.md#recurrent-fixture-option-ownership-602).
Merge these documents before implementation. The original feature rollout and
unrelated addon matrices are not this driver repair's verification plan.

1. Implement **RF602-1/2** in `RecurrentPlanFixture`: remember the original switch
   once, enable/synchronize before calculation, and restore/synchronize on close.
   Wire integrated completion and dedicated replacement/success/failure cleanup
   to that lifecycle. Preserve repeated preparation and make unused/repeated
   close harmless. Change no production default, pattern, packet or runner policy.
2. Add the smallest regression for **RF602-2/4** at the existing driver/core test
   boundary: initial false/true, repeated setup, case transitions, unused/repeated
   close and unchanged siblings. Check dedicated replacement/failure cleanup
   wiring. Keep new pure logic under the existing 100% line/branch gate and use
   boundary checks for adapters. Run no tests before the hook-created PR exists.
3. After PR creation, run `scripts/run-ui-smoke.ps1 -Changed -BaseRef origin/master -PlanOnly`
   and retain selection reasons. Run the focused regression, existing option
   default/copy checks and shared coverage. Compile affected shared driver
   consumers on all four targets and verify production/driver artifact isolation.
   Retain failing-control and passing-fix regression evidence with exact identities.
4. For **RF602-3**, first run compatible Forge 1.20.1 (Forge 47.4.23, AE2 15.4.10,
   Java 17): `recurrent-plan`, then `standard-plan-controls` in one schema-2
   disposable world through the existing selected-case suite. Record original,
   enabled and restored options, including the following leaf's value. Keep all
   existing semantic assertions and capture/inspect the English row and tooltip.
5. After the integrated case passes, run the marked dedicated `recurrent-plan`
   path on compatible Fabric 1.20.1 (loader 0.19.5, AE2 15.1.0, Fabric API 0.92.11,
   Java 17). Use `run-connected-dedicated-ui-smoke.ps1` with matching sealed
   dependencies. Verify grid replacement, replan, reconnect and restoration.
   Do not substitute an older server. Review selection for additional materially
   different changed paths; do not default to full four-target suites.
6. Archive semantic results, option-state observations, logs, PNGs/sidecars,
   head/artifact identities and measured timings. Inspect non-PASS visual checks.
   Confirm owned process exit, then cleanly shut down CodexVM after all visual
   follow-up and verify its VMX is absent from `vmrun list`. Report CI separately.

Preflight on 2026-09-28 verified current-compatible native manifests for all four
loaders, guest Java 17/21/25, all 94 Forge 47.4.23 classpath entries, and an existing
sealed Fabric 0.19.5 dedicated source. Older issue320 sources pin older loaders.
Recheck the exact manifest, fixture marker, seal and dependency equality before
launch. The dispatcher can add the session share; the existing dedicated
provisioner covers a missing matching source. Surface unexpected provisioning
work before expanding scope. Preflight launched no Minecraft process.

Budget one integrated client launch at ten minutes and one dedicated server/client
pair at fifteen minutes, excluding builds and visual review. These are planning
budgets, not measured durations. Retain 300-second startup, 20-second callback and
60-second active-checkpoint watchdogs. Diagnose from retained checkpoints; final
proof requires a clean run on the frozen implementation head.

Completion requires **RF602-1/2/4** regression/lifecycle evidence, **RF602-3**
integrated and dedicated results, inspected row/tooltip evidence and current-head
CI. A passing calculation alone is insufficient. Preserve default-off behavior
and the broader feature's separate status.

## Issue #353: Restore embedded context class loading

This focused correction uses the checks below without repeating the original
feature rollout or unrelated scenario matrices. Merge these documents before
implementation; defer checks until the commit hook creates the PR.

1. For **CL1**, bind the context parent immediately after `addContext` in both
   `InteractiveMcpServer` implementations. Add one isolated-loader regression
   exercising the actual configuration and representative shaded superclass
   resolution. Retain failing evidence without the binding and passing evidence
   with it; do not use a source-text assertion as the causal proof.
2. For **CL3**, run that regression and existing endpoint-policy checks, then
   build `:mc_1_20_1_forge:splitDrivers` and
   `:mc_26_1_2_neoforge:splitDrivers` on the host. Check both driver JARs and
   corresponding production JARs against the existing artifact-isolation
   contract. The Forge build covers the shared endpoint; the other covers the
   native implementation. Keep dependency versions unchanged.
3. Before **CL2**, start or reuse CodexVM through the existing VM workflow and
   inspect current client ownership. Recheck the prepared
   `1.20.1-forge/1.20.1-47.4.10/launch.json`, installed Java 17, and disposable
   fixture marker. Prepare a current-head compatible bundle through the existing
   matrix preparation path. This profile does not prove an exact pack pass.
4. For **CL2**, invoke `scripts/run-ui-smoke-codexvm.ps1` from the guest's
   interactive desktop PowerShell session with `-Target 1.20.1-forge
   -Scenario craft-lifecycle -Interactive -HeadSha <head>
   -BundleDirectory <guest-visible-bundle>`, without `-Scheduled`. Use the normal
   report and prepared-launch locations. A controlling guest process generates
   a random 256-bit lowercase-hex `AE2CT_TEST_DRIVER_TOKEN` in memory, starts
   the runner as its child, and retains it for loopback MCP calls. Never print
   the token or put it in scripts, arguments, task definitions, or reports.
   The host dispatcher selects scheduled Java, whose action does not inherit
   this process token; use the existing non-scheduled route, not a new launcher.
5. Wait for this run's `mcp-endpoint.json`. Send authenticated MCP `initialize`,
   the initialized notification, and `tools/list`, preserving the negotiated
   session header. Call `minecraft_get_state`, wait for lifecycle completion,
   call `minecraft_take_screenshot`, then `minecraft_quit`. Verify the PNG,
   recorded client's normal exit, endpoint shutdown, and every current lifecycle
   check/screenshot in `scripts/ui-smoke-groups.json`. Review the images under
   the existing evidence contract. Scan this client's full log for the reported
   EventBus/relocated-Tomcat parent errors; retain other warnings separately.
   Clear the controller's token in a `finally` block.
6. Budget one clean final Minecraft launch, with the existing 300-second startup
   deadline and 30-minute interactive ceiling. Record actual timings and bound
   diagnostic retries by progress. Bind artifacts, logs, protocol outcomes, and
   checks to the exact PR head. Report local checks separately from GitHub CI.

Completion requires **CL1-CL3**, including discriminating regression and real
endpoint-backed smoke evidence. An endpoint URL file or automatic scenario
alone is insufficient. Resolve missing guest access, manifest, fixture, or
interactive desktop control before launch; do not weaken verification or
silently add infrastructure.

## Phase 1: Isolate the driver artifact

1. Add the `testDriver` Java/resources source set to
   `versions/1.20.1-forge/build.gradle`, compiling against but not packaging
   production output.
2. Add driver-only Forge metadata, mixin config, refmap, and bootstrap under
   `ae2-crafting-time/1.20.1-forge/src/testDriver` with mod ID
   `ae2craftingtime_test_driver` and an exact production-version dependency.
3. Add the reobfuscated `splitDrivers` output under the root project's
   `build/split-drivers/<target>` directory. Keep `jar`, `reobfJar`, `splitArtifacts`, the release
   matrix, and production source sets unchanged.
4. Pin the current official MCP Java SDK version that supports Java 17 and
   Streamable HTTP in the driver-only configuration. Package its runtime only
   in the driver JAR and resolve any Forge class collision through driver-only
   relocation.
5. Add an artifact check that opens both JARs and proves the production JAR has
   no driver package, metadata, mixin config, or MCP classes, while the driver
   JAR has no embedded production classes.

Completion gate: the dedicated task produces one correctly named driver, Forge
rejects a mismatched production version, and normalized production artifact
content is unchanged apart from the normal versioned build inputs.

## Phase 2: Install it in Forge development clients

1. Update `scripts/run-client.ps1` and `scripts/run-client.sh` for target
   `1.20.1-forge` to build `splitDrivers` with the selected profile's runtime
   properties before `runClient`.
2. Copy the exact artifact into the selected `run` or `run-latest`
   `resolved-mods` directory and include its filename in the managed manifest.
3. Remove stale Forge 1.20.1 driver versions from that same directory without
   touching unrelated mods. Stop the launch on build, name, cleanup, or copy
   failure.
4. Verify that compatible and latest shared-script commands both inherit
   installation while other targets remain unchanged.
5. Add a shared-script runtime-directory parameter that defaults to the current
   `run` or `run-latest` location and controls both dependency installation and
   Gradle's `runtimeRunDirectory`.
6. Verify an ordinary development launch loads the driver mod but starts no
   scenario, endpoint, fixture access, input, or result writer.

Tests: extend the existing client-script tests for compatible/latest destination
selection, exact managed filename, stale-driver cleanup, failure propagation,
target exclusion, and PowerShell/shell parity.

Completion gate: `scripts/run-client.ps1 -Target 1.20.1-forge` and its `-Latest`
counterpart start only after the matching driver is present in the selected
client, while a normal run remains inert.

## Phase 3: Add the disposable fixture and runner

1. Create the smallest Forge 1.20.1 fixture at
   `test-fixtures/clients/1.20.1-forge/saves/ae2-crafting-time`: player facing a known
   AE2 terminal, one craftable target, retained TTC samples, and the fixed-schema
   fixture marker.
2. Add `scripts/run-ui-smoke.ps1` for the fixed `craft-plan` target, with only
   `-Latest` and `-Interactive` switches.
3. Reuse the Forge 1.20.1 client launch path and
   `scripts/run-client-versions.json`, including its driver installation; do not
   duplicate dependency pins, downloads, or artifact selection.
4. Supply the profile-specific `build/ui-smoke` runtime through the shared
   runtime-directory parameter, copy the fixture there, give the copy a new
   disposable ID, set fixed client options, and enable the driver through an
   explicit system property.
5. Track the exact launched process tree, request normal shutdown, and terminate
   only that tree after a bounded timeout.
6. Validate and collect `result.json`, screenshots, the managed dependency
   manifest, and this client's log; return nonzero for missing/invalid output,
   required-check failure, abnormal exit, or fatal log signatures.

Tests: PowerShell checks for fixture-copy refusal of the source world, profile
output separation, result-schema failures, missing screenshots, fatal-log
detection, and exact-process cleanup selection.

Completion gate: one command can prepare and launch the compatible fixture
without modifying its tracked source, and every setup failure is attributable.

## Phase 4: Observe the real Crafting Plan UI

1. Add the immutable frame snapshot, rectangle, result model, atomic writer,
   layout validator, and bounded scenario state machine to the driver source
   set.
2. Add test-only mixins/accessors that capture the post-sort renderer input,
   final description and tooltip components, actual TTC draw/fill calls, widget
   bounds/state, item-cell bounds, GUI bounds, and scroll position.
3. Keep the snapshot swap at end-of-frame and use translation keys/output IDs
   for assertions. Wait for three identical completed frames before acting.
4. On the client thread, use the fixture's observed UI bounds to open its target
   craft, click the real sort button through all three modes, and hover the
   known row.
5. Check screen identity, TTC row, total, row order in each mode, tooltip,
   containment, and non-overlap. Capture base and tooltip framebuffer images.
6. On every terminal state, write the atomic result; automatic mode then queues
   normal client shutdown.

Tests: pure Java tests cover every state transition and timeout, stable-frame
reset, ascending/descending/unknown sort observations, rectangle boundary and
overlap cases, exact result keys, atomic-write failure, and redaction. Minecraft
tests verify mixin application, final component capture, real widget clicking,
and screenshot creation in the fixture.

Completion gate: the scenario fails if any production mixin stops applying or
if rendered rows, sorting, tooltip targeting, or geometry diverges.

## Phase 5: Add bounded interactive diagnosis

1. Start the official SDK Streamable HTTP server only with `-Interactive`, on an
   ephemeral loopback port with the runner-provided 256-bit bearer token.
2. Enforce one controller, the six-tool allowlist, 64-KiB request and log-tail
   limits, 1-MiB response limit, generated screenshot names, and five-second
   tool/thread deadlines.
3. Implement immutable snapshot responses for state, screen, and UI; queue
   screenshot and quit work to the client thread.
4. On scenario failure or completion, stop scenario mutation and keep only the
   endpoint active until `minecraft_quit` or process exit.
5. Close the endpoint during Minecraft shutdown and never persist its token.

Tests: reject non-loopback requests, missing/wrong auth, concurrent controller,
unknown tools, oversized requests/responses, paths supplied as screenshot
names, queue saturation, timeouts, and post-shutdown calls. Verify every tool
touches live game state only through the owning-thread scheduler.

Completion gate: an MCP client can inspect a paused scenario and quit it, while
no first-slice tool can click, press keys, execute commands, edit the world, or
read an arbitrary file.

## Phase 6: Verify the feature

After the hook-created PR exists:

1. Run the documentation/link checks, `git diff --check`, client-script tests,
   driver unit tests, Forge 1.20.1 module tests, and the artifact-isolation
   check.
2. Run the compatible automatic scenario twice from a fresh fixture copy and
   compare semantic results for deterministic keys/order.
3. Run the latest profile separately and record dependency resolution and
   startup results without weakening the compatible gate.
4. Prove refusal for no launch option, wrong production version, multiplayer,
   source fixture, unmarked copy, and marker mismatch.
5. Force one UI assertion failure, inspect it through MCP, save an additional
   screenshot, and quit through `minecraft_quit`.
6. Inspect production JAR, driver JAR, and `dist`; confirm no test-driver entry
   can be published by the release matrix or deploy scripts.
7. Launch both `scripts/run-client.ps1 -Target 1.20.1-forge` profiles normally;
   confirm the exact driver is installed and loaded but remains inert.
8. Review the full warning/error sweep, fix repository-owned warnings, and
   report proven third-party warnings separately.
9. Read back required GitHub CI after local checks complete.

Done means every acceptance criterion in `spec.md` has a passing automated or
fixture check, the compatible scenario is repeatable, the endpoint boundaries
are exercised, production artifacts remain isolated, and required CI is green.

## Independent standard cases

The shared `StandardAe2Scenario` uses named stages and a leaf ID, with fresh
fixture preparation for every leaf. Both target runtime implementations use
the same dispatch and exact check contracts. The 26.1.2 fixture/observer adapters
retain their native APIs. `ui-smoke-groups.json` owns host alias expansion and
required evidence; Java `DriverResult` enforces the matching check sets.
`SuitePlan` and the host accept 1�64 unique cases/worlds. Group results live in
the campaign report; existing schema-1 leaf and flat-suite reports are preserved.
Runtime acceptance still requires independent, group and full-suite evidence
on all four targets; code or contract tests alone do not establish a UI pass.
