# AE2 Crafting Time Test Driver Spec

## Forge 1.18.2 ATM7 check

For a Forge update, follow the [loader comparison](#legacy-forge-comparison)
with AE2 11.7.6 in separate ttc-atm7 worlds. Keep the managed pack intact.

Use a disposable creative world named ttc-atm7. Follow the plan and status
steps below. ATM7 has Lazier AE2, so test ME Requester separately. Run the
bridge, mana and gas checks on the pack network. After returning hydrogen,
check that /ttcfixture oxygen has no estimate. Start it, run /ttcfixture
returnoxygen and repeat. Verify separate hydrogen and oxygen IDs in Debug.

For the separate Requester check, install ME Requester, Wireless Terminals
and the export card with their dependencies. Run /ttcfixture addons and
/ttcfixture requester. Wait for a learned time, then run /ttcfixture wireless.
With Wireless Terminals installed, select the linked terminal and right-click
to open it. Hover over oak planks and check the time per item.

For an isolated Infinity Card check, use /ttcfixture addons and complete
a plank job. Run /ttcfixture bare before installing the card. Check the
tooltip and craft 64 more planks from the nearby wireless terminal.
Move 48 blocks away and verify the terminal reports that it is out of range.
Run /ttcfixture wireless there to install the card and open a linked terminal.
Compare the tooltip and repeat the craft. Use /ttcfixture planks to check
for 192 planks and an idle CPU.

## Forge 1.19.2 ATM8 check

In a fresh creative singleplayer world named ttc-atm8, run /ttcfixture build, then /ttcfixture plan. Start the 64-plank job. Once it finishes, repeat the plan and check for a learned time. Start it and run /ttcfixture status to inspect the active CPU.

Run /ttcfixture addons instead of build for the addon check. In ATM8 run /ttcfixture seed after the network comes online. Use plan and status as above, then wireless for the upgraded terminal. In ATM8 use bridge before requester. Wait for the requester to finish. Run mana and gas last because their chest also accepts logs. Start each plan, close the terminal and use returnmana or returngas. Verify the CPU is idle and repeat the plan to check the estimate. Keep ExtendedAE and the export card on a separate clean Forge install.

For AE2 compatibility checks, use a fresh world for each combination of the
current minimum and latest AE2 with either Core and Time or Standalone.
Keep Forge fixed. Use /ttcfixture planks after the first job to confirm 64
stored planks and an idle CPU. Record the next estimate. Start the second job,
open /ttcfixture status and cancel it while active. Check the CPU is idle and
the output count is below 128. Save and quit to the title, rejoin the same
world and open /ttcfixture plan again to verify the learned time survived.

## Legacy Forge comparison

For a Forge update, keep AE2 and all mod files fixed and compare the minimum
and newest loader in separate copies. Let the second craft finish after
checking the countdown. Verify 128 stored planks and an idle CPU before
rejoining, then compare the restored estimate with the first one.

## M8 isolated Monitor preservation and privacy

The development-only `ae2issuesmonitordriver` has an exact Monitor dependency
and loads without Time, Guide or Debug. Set
`ae2craftingtime.test.scenario=monitor-engine`,
`ae2craftingtime.test.world=monitor-<12 lowercase hex>`,
`ae2craftingtime.test.output=<server or integrated evidence directory>`, and
`ae2issuesmonitor.test.case=minimal|guide|migration-first|migration-restart|privacy`.
The copied world must contain `.monitor-disposable` with its exact world name.
Connected privacy clients also set `ae2issuesmonitor.test.serverOutput` and
`ae2craftingtime.test.control` to the shared evidence/control directories.
Alpha and Beta use distinct offline identities and connect sequentially to
one persistent dedicated server; only one graphical client runs at a time.

The guide case crafts the Monitor with the actual guide book. Other fresh cases
start with an existing Monitor item. The server builds a real AE2 grid and job for the fresh cases, and
distinguishes the real incident from 99 bounded seeded rows. It checks positive
menu access and moved, detached, removed and stale denials. Migration inspects
the complete copied M1 grid, block, item, guide stack and 100 incidents before
allowing save, then verifies the expected old active incident resolution after
restart. The server writes `monitor-server-<player UUID>.json` or a failure
receipt. The client clicks the actual Monitor filters, pages and locate rows,
checks that Current opens first, captures latest/oldest/active/resolved/unavailable/highlight PNGs, and writes
`monitor-client.json`. With Guide installed it opens the book and navigates to
the Monitor chapter; supported GuideME targets also check search.

Privacy Alpha waits at its authorized locate click for a driver-only second
`ServerPlayer`, `ServerGamePacketListenerImpl` and Netty `EmbeddedChannel`
registered in the same server PlayerList and level. The fixture inherits
Alpha's negotiated Monitor channel and uses the production sender to prove
that its play connection accepts the exact target payload. After the probe is
cleared and both outbound queues settle, observers require Alpha's authorized
highlight with its expected network, dimension, output and positions, and
zero highlights to the fixture, including stale/denied controls.
`monitor-privacy-boundary.json` records both recipients and payload details.
The fixture is removed before genuine Beta connects; Beta verifies no replay,
then requests and sees its own highlight. A failed integrated migration receipt
halts only the verified disposable world before saving; ordinary worlds are
not affected.

## M7 isolated Guide preservation

The development-only `ae2craftingguidedriver` depends on Core but not Guide,
so the same driver remains installed in Guide removal phases. An integrated
singleplayer launch uses `ae2craftingtime.test.scenario=guide-engine`,
`ae2craftingtime.test.world=ae2-crafting-time`,
`ae2craftingtime.test.output=<directory>`,
`ae2craftingtime.test.guideBook=<absolute extracted M1 gzip NBT stack>`,
`ae2craftingtime.test.guidePhase=<phase>`, and
`ae2craftingtime.test.guideLocale=en_us|uk_ua`, and
`ae2craftingtime.test.guideWorldId=<32 lowercase hex>`. The disposable copy
contains `.ae2-crafting-guide-fixture.json` with
`sourceFixtureId=ae2-crafting-guide` and the matching `disposableWorldId`.
The source stack path is
required on every launch. Phases are `import`, `restart`, `removed`,
`removed-restart`, `reinstall`, `reinstall-restart`, and `time`.
The two removed phases require Time without Guide; the time phase requires
both Guide and Time. Other phases require Guide without Time.

Server receipt `guide-result.json` records actual stack codec comparison to
the complete extracted M1 tag, source hash, item ID, count, guide identity,
recipe assembly and `safeToSave`. The client waits for that receipt, uses
inventory slot 1 through the real book interaction, checks capability page
presence, navigates collection/Configure/recipe and Time pages, and writes
`guide-client.json` plus PNGs. GuideME targets exercise its search index and
search screen. The pinned Fabric AE2 native guide has no search screen; its
capability page set, a real click on the collection link, the resulting page
ID, and an unmarked vanilla book control remain required. All targets record
the resulting page ID for every navigation and reject missing localized pages
or links before indexing. A failed server receipt is forced to disk before
the verified disposable process halts without saving; a passing client closes
Minecraft normally.

## M5 Core settings connected acceptance

The isolated `ae2craftingcoredriver` runs a `core-settings` observation against
a hash-verified disposable native world. The runner requires an exact settings
case in the world's `.ae2-crafting-core-fixture.json`, rejects a mismatch before
launch, and uses the sealed Core-only dependency graph. It retains the stopped
world and client configuration for a second launch. The client driver opens
the actual loader Configure entry, records screenshot checkpoints and asserts
the rendered Client/Server controls and their hit targets. The connected driver scenarios
exercise authorized, denied, stale, malformed and simulated timeout paths through
Core's production settings protocol. Receipts distinguish client-only saves
from accepted server edits and record revision and file hashes.

The ordered cases are `migration-first`, `migration-repeat`, `configure-base`,
`configure-contributor`, `configure-missing`, `operator`, `nonoperator`,
`stale`, `rejected`, `timeout`, and `no-server`. Fabric has separate launches
without and with optional Mod Menu; only the latter asserts its real entry.
Each case starts from a marked world copy and declared client config copy.
No case may write the source fixture or install the legacy Time mod.

## Monitor item discovery (#814)

Search for `crafting issues monitor` in English. Require the ME Crafting Issues
Monitor in creative search on all four targets and in the focused Forge 1.20.1
JEI run. Direct placement alone cannot prove that players can find the item.

## Suite preparation leaf count (#757)

Status: ready-to-implement

Scope: Restore the suite preparation self-test's current standard AE2 contract.

Issue: [#757](https://github.com/cTux/ae2-crafting-time/issues/757).

Planning: [Reviewed plan](implementation-plan.md#suite-preparation-leaf-count-757).

The Fabric `standard-ae2` alias contains eleven leaves. The preparation self-test
still expects nine and stops before its remaining fixture and rejection checks.
Update that expectation and its diagnostic; keep the catalogue, suite preparation,
fixtures and Minecraft behavior unchanged. This does not test AELIS compatibility.

Acceptance:

- SP757-1: The self-test requires eleven cases for Fabric `standard-ae2`.
- SP757-2: The full existing self-test passes, including shared and separate worlds,
  Fabric metadata, both NeoForge fixtures, chunk exclusion and invalid inputs.

## AELIS plan TTC (#756)

The focused `aelis-plan` case on Forge 1.20.1 and NeoForge 1.21.1 opens a real enabled-AELIS plan with
server-owned history, then checks the custom TTC column, total and tooltip.
Explicit client display fixtures cover exact oversized amounts, missing history,
cyclic rows, filters and scrolling; they are not planner execution proof.
Option-off, tree, a 381-pixel Screen.resize layout and AE2 view are separate
captures. Restore feature/config values and pristine samples before success.
See [scope and acceptance](../applied-enhancements-ttc/spec.md).

## ExtendedAE-Plus focused graph (#461)

Status: finished

Scope: Restore focused prerequisites on both supported targets and investigate
the reported Forge 1.6.2 CPU failure with a controlled candidate graph.

Issue: [#461](https://github.com/cTux/ae2-crafting-time/issues/461).
Planning: [design](technical-design.md#extendedae-plus-focused-graph-461)
and [plan](implementation-plan.md#extendedae-plus-focused-graph-461).

Implementation: [PR #738](https://github.com/cTux/ae2-crafting-time/pull/738),
merged as [`17a8901`](https://github.com/cTux/ae2-crafting-time/commit/17a89013884b3f144f83f4d267dc0dfba79bbbf2).
Reviewed and tested source:
[`4661326`](https://github.com/cTux/ae2-crafting-time/commit/4661326ccf5ad7494e6cfb39f0a05fc28c779ec4).

Verification: The focused resolver self-test passed in 7.8 seconds; both test
drivers compiled and 89 tests passed in 51 seconds. [Gradle tests](https://github.com/cTux/ae2-crafting-time/actions/runs/39157288414)
and [Build all mod JARs](https://github.com/cTux/ae2-crafting-time/actions/runs/39157288416)
passed on the reviewed source. Four corrected focused CPU runs passed seven
native checks each, and all four plan images passed manual review. Automated
visual gates remain `REVIEW_REQUIRED` because no qualified baseline exists.

The focused resolver self-test passed at `d1a7218e`. A clean Forge 1.5.5
focused run at that revision reproduced the unavailable-CPU screen: the plan
and TTC rendered, but no CPU appeared and dispatch never started. The fixture
created no CPU of its own. At `4661326c`, the corrected shared fixture supplies
a native CPU. Forge 1.5.5 Plus, Forge ExtendedAE without Plus, NeoForge 1.6.2
Plus, and isolated Forge 1.6.2 Plus all passed native CPU selection, dispatch,
completion, profiling, and TTC checks. Each retained plan image was reviewed;
the automatic visual gates remain `REVIEW_REQUIRED` because no qualified
baseline exists. Both PR CI workflows passed at that source revision.

The controlled Forge 1.6.2 matrix changed only the Plus pin from
`1.5.5`/`pN9pMjiW` to `1.6.2`/`A3uRgnwT`; its matrix SHA-256 is
`0767BE67A1C666BB98B7B285924B0432811F3C52C41BFC126042040F076808AB`.
The sealed bundle SHA-256 is
`75554B5D20FAD1F3EE933A120C97F2338EFB93EAD46ED49E1D914A60395E8DA7`.
The historical failure was reproduced on pinned 1.5.5 before the fixture fix,
then absent on both Forge versions after it. That evidence supports a missing
fixture CPU, not a version-specific Plus failure. Forge 1.5.5 remains pinned;
the candidate result qualifies only this focused graph.

| Focused run | UTC window, 2026-10-18 | Result | Retained archive ID |
| --- | --- | --- | --- |
| Original Forge 1.5.5 Plus | 18:59:01–19:03:44 | No CPU; no dispatch | `20261018T190344502Z-ea30b2f9` |
| Corrected Forge 1.5.5 Plus | 19:07:36–19:11:11 | Native CPU PASS | `20261018T191112332Z-2fa92cc9` |
| Forge ExtendedAE only | 19:11:43–19:15:05 | Native CPU PASS | `20261018T191505493Z-cb9914a4` |
| Pinned NeoForge 1.6.2 Plus | 19:15:24–19:18:31 | Native CPU PASS | `20261018T191831779Z-82ef912f` |
| Isolated Forge 1.6.2 Plus | 19:18:53–19:22:00 | Native CPU PASS | `20261018T192234890Z-e67c8106` |

- **EP461-1:** Selecting only `xr109llC` includes ExtendedAE (`JiOqfoFM`)
  and its required dependencies on Forge 1.20.1 and NeoForge 1.21.1, even when
  upstream metadata omits that relationship. Compatible resolution keeps the
  existing pins and excludes unrelated catalogue projects.
- **EP461-2:** Deterministic focused resolver checks cover both target rows,
  absent upstream dependency metadata, compatible pin selection and latest
  traversal. Verify the relationship against the official addon JAR metadata.
- **EP461-3:** Clean `extendedae-plus-cpu` runs pass on both current compatible
  targets. Retain native CPU selection, dispatch, completion, profiling and UI
  evidence; visible TTC labels alone do not establish success.
- **EP461-4:** Run Forge 1.6.2 (`A3uRgnwT`) in a separate focused graph with
  every other compatible pin fixed. Compare its CPU result with the Forge 1.5.5
  control, retain exact artifact identities and diagnose any reproduced failure
  before claiming qualification. A candidate failure is unresolved until its
  fixture-versus-addon cause and remaining follow-up are supported by evidence.

Keep all tracked version pins unchanged, including Forge 1.5.5. This scope
does not promote Forge 1.6.2 or qualify the full addon graph. Fix fixture code
only for a reproduced, attributable defect; do not infer one from the historical
timeout. Completion requires the dependency repair and recorded candidate
investigation, not just a passing current-version control.

## Unchanged-job restart recovery (#636)

Scope/status: [restart recovery](../cpu-list-total-ttc/restart/spec.md).

For that extension, `cpu-list-total-ttc` must prove fresh totals for the same
saved crafting-link UUIDs after process restart. Keep the held-response empty
cache proof, but remove recovery by cancellation/resubmission or positional
test-only graph rebind. Check every expected known job and an unknown control;
real output progress must reduce a recovered estimate. Use saved physical
connections and attach to the existing jobs without rebuilding the fixture.
The [focused plan](../cpu-list-total-ttc/restart/implementation-plan.md) defines
the three native API-family runs and explicitly limited addon coverage.

## Short connected server paths (#632)

Status: finished

Scope: Restore connected server staging under generated long report paths.

Issue: [#632](https://github.com/cTux/ae2-crafting-time/issues/632).
Planning: [design](technical-design.md#short-connected-server-paths-632)
and [plan](implementation-plan.md#short-connected-server-paths-632).

Implementation: [PR #729](https://github.com/cTux/ae2-crafting-time/pull/729),
merged as [commit `387cfb88`](https://github.com/cTux/ae2-crafting-time/commit/387cfb8810d62967037695d3d287a880b9a1261f).

Verification: Tested head [`a1b7c031`](https://github.com/cTux/ae2-crafting-time/commit/a1b7c03114da13e87b340e767a72721ae7225e52) passed [Gradle tests](https://github.com/cTux/ae2-crafting-time/actions/runs/39130345700) and [Build all mod JARs](https://github.com/cTux/ae2-crafting-time/actions/runs/39130345806). The Windows PowerShell 5.1 connected-runner self-test and four-target PlanOnly selection passed on that head. Minecraft scenarios were not launched for this filesystem-only repair.

Deep loader libraries can exceed Windows PowerShell 5.1's path limit when
copied below the generated report directory. Keep the live disposable server
in a unique short temporary workspace, owned by the report, and retain its
contents below the report when setup or execution ends.

- **CP632-1:** Stage the same source successfully with the reported long report
  shape and a short report control. Validate every source-relative destination
  against the supported path limit before copying. Refuse an unsuitable temp
  path before any server or client launch; no global Windows setting is required.
- **CP632-2:** Preserve source bytes, attributes, marker and seal. Keep target,
  dependency, launcher and artifact checks. Bind the separate workspace to this
  report/campaign, refuse existing or linked workspaces, and mutate only its copy.
- **CP632-3:** Retain server contents under `runtime/server-<target>` in the report
  on success, setup/execution failure and `-PlanOnly`. Archive only after owned
  processes exit. Delete the verified owned temporary workspace only after a
  successful archive. On archival failure, retain it and report its location
  alongside the original failure; never report a successful run or lose evidence.
- **CP632-4:** Cover long/short paths, source integrity, zero launches on setup
  failure and every new ownership/archive/cleanup branch with deterministic
  Windows PowerShell 5.1 checks. Existing four-target launch contracts remain
  intact. This filesystem-only repair requires no Minecraft launch or UI claim.

## Fresh native Status evidence (#671)

Status: finished

Scope: Fresh status observations and native ETA diagnostics in `standard-status-controls`.

Issue: [#671](https://github.com/cTux/ae2-crafting-time/issues/671).
Planning: [design](technical-design.md#fresh-native-status-evidence-671)
and [plan](implementation-plan.md#fresh-native-status-evidence-671).
Implementation: [PR #713](https://github.com/cTux/ae2-crafting-time/pull/713).
Verification: [2026-10-15 runtime evidence](native-status-evidence-2026-10-15.md).

The retained native 26.1.2 capture shows an enormous native ETA, but its sidecar
omits the screen status's timing and progress. The scenario restores an older
status after synthetic quantity cases, so the separately observed CPU-card time
cannot explain that title on its own.

- **NS671-1:** Capture status elapsed nanoseconds, start and remaining counts,
  completed count and progress together with the selected CPU serial, job identity
  and CPU-card elapsed time in the same frame's sidecar. Distinguish absent status
  or selection from zero values, and synthetic observations from fresh native ones.
- **NS671-2:** Reacquire native status after synthetic cases and before the final
  native-title checkpoint. Prove a new native status observation after refresh,
  on the same selected CPU and job, in a later rendered frame. A restored object,
  a new frame alone, or newer CPU-card elapsed time cannot satisfy freshness.
- **NS671-3:** Add focused zero-progress and measured-progress fixture assertions.
  Capture the native title with the addon's total title disabled, retaining its
  raw inputs and existing learned TTC/row checks separately. An implausible fresh
  native ETA requires fixture-versus-AE2 attribution before any production change;
  do not present that estimate as elapsed time or force it to pass as plausible.
- **NS671-4:** Preserve existing quantity, font, options, wrapper, sorting, reset
  and restart checks. Verify both shared and native26 observation paths with clean
  compatible Forge 1.20.1 and NeoForge 26.1.2 `standard-status-controls` runs.
  Retain PNGs, sidecars, hashes and source identity; report semantic assertions
  separately from visual review. No qualified baseline image exists.

This scope changes development-only evidence and fixture behavior. It preserves
the [initial Status ETA contract](../initial-status-eta/spec.md), including AE2's
native title when Status total is off, measured-progress estimates and learned
TTC presentation. It does not change production estimators, packets or saves.

## GUI scale 1 readability proof (#695)

The native CPU-list leaf captures two settled scale-1 frames, verifies the
full-size TTC preview and its card/badge separation from the lower job row,
then hovers its actual badge or TTC glyph, according to the background option,
and captures the matching full tooltip.
The existing Status leaf covers effective scale 1, 2, and Auto with the native
default font and a wider-amount fixture that keeps default ASCII glyphs. A
separate Force Unicode check requests scale 1, records the native effective
scale 2, and captures Auto with the actual option enabled. Use scale 2 to check
the full CPU selector, toolbar and header. Keep Auto for the minimum-height
panel check even when the native sidebar extends off screen. It saves and restores
the font option, resource packs, and requested GUI scale. The old forced-uniform
scale-1 screenshots remain failed evidence. The compact-off case captures four
native lines at scale 1 using a seeded status entry; the stored-variant Plan
leaf captures five native lines
at scale 1 with compact amounts off in the local fixture using a controlled
client-only summary entry after the real stored-variant lifecycle passes. Both
require observed glyphs inside the native cell.
The Status leaf also pins background and shadow for the scale-1 reference,
captures the enabled pair and disabled TTC fallback, then uses four controlled
native status entries to check real hover and Ctrl-click identity on the last
scroll page and after a 1-to-2-to-1 scale change. A reliable sub-5ms client sample
must render an actual Instant line inside the native scale-1 row. These
presentation fixtures are restored before the ordinary options checks.
The issue's [acceptance plan](../gui-scale-one-readability/implementation-plan.md)
also requires manual interaction, contemporaneous framebuffer/VNC comparison,
and qualified foreground-pixel review on the two native adapters. A semantic
leaf result alone cannot pass those visual and interaction gates.

## Millisecond TTC coverage (#692)

The `compact-hover-numbers` leaf also captures reliable `🥇Instant`, unreliable
`5ms?`, and numeric `5ms` with Instant disabled in native plan/status views.
The reliable case seeds three identical server observations. Keep the existing
throughput/chat assertions and restore Compact hover numbers, Instant status,
and Show emoji after success, failure, or cancellation. Evidence remains under
the leaf's existing plan, legacy, status, and chat captures.

Status: finished

Scope: Shipped driver baseline, excluding separately tracked extensions.

Implementation: [PR #128](https://github.com/cTux/ae2-crafting-time/pull/128), [PR #208](https://github.com/cTux/ae2-crafting-time/pull/208).
Verification: [prepared-client results](../automated-ui-testing/prepared-clients-2026-09-08.md).
Stored-variant and resource-icon sections inherit their linked feature status.

## Readable Status restart captures (#674)

Status: finished

Implementation: [PR #685](https://github.com/cTux/ae2-crafting-time/pull/685), merged as [commit `de0b111`](https://github.com/cTux/ae2-crafting-time/commit/de0b1118370bdfc62695879cf134ab134ba99f00).

Verification: [Run and visual evidence](https://github.com/cTux/ae2-crafting-time/issues/674#issuecomment-6122195768). Tested head [`09acaeec`](https://github.com/cTux/ae2-crafting-time/commit/09acaeec11fec95b2f215f825ffdb75835de9853) passed the focused regression check, all four test-driver compiles, and both CI workflows. A clean `standard-status-controls` run on NeoForge 1.21.1 with loader `21.1.251` passed all 14 Status checks, including the wrapper probe, with config and continuation validation. Manual OFF/ON review and sidecar hash checks passed; the automatic visual gate remains `REVIEW_REQUIRED`.

Scope: Restore readable native Options evidence in `standard-status-controls`.

Issue: [#674](https://github.com/cTux/ae2-crafting-time/issues/674).
Planning: [design](technical-design.md#readable-status-restart-captures-674)
and [plan](implementation-plan.md#readable-status-restart-captures-674).

The restart assertions pass while a hover tooltip can hide the compact-amount
caption. This repair changes only test-driver capture timing and cursor placement.

- **RC674-1:** Before each OFF/ON restart capture, park the actual game cursor
  in a verified blank area after the target control exists, then wait for a
  rendered frame. Both original PNGs must show the complete readable
  **Compact crafting amounts: OFF** and **Compact crafting amounts: ON** captions.
- **RC674-2:** Preserve all 14 Status checks, including the wrapper probe, saved
  config/hash and continuation validation, native toggle/save actions and real
  process restart. Do not change production behavior or evidence schemas.
- **RC674-3:** A clean compatible 1.21.1 NeoForge run with loader `21.1.251`
  retains native `status-relaunch-off.png` and `status-relaunch-on.png`, their
  SHA-256 hashes and schema-2 sidecars. Record manual visual review separately;
  keep the automatic verdict `REVIEW_REQUIRED`. Expand runtime coverage only
  for an observed target-specific difference in this shared capture path.

## Plan readiness with optional backgrounds (#585)

Status: planned; implementation and runtime verification pending.

Issue: [#585](https://github.com/cTux/ae2-crafting-time/issues/585). See the [design](technical-design.md#plan-readiness-with-optional-backgrounds-585) and [plan](implementation-plan.md#plan-readiness-with-optional-backgrounds-585).

Restore visible Crafting Plan smoke completion with Badge background off. This driver fix changes no production option, renderer, recipe, result schema or timeout policy.

- **PS585-1/2:** Plan readiness uses rendered total TTC and the expected output row, independent of background fills. Preserve fresh-frame deduplication, three stable ordered rows, row TTC, sorting, tooltip, Tree node draw, requester assertions, reset/details and optional-read recovery. Missing frames, target, total or drawn Tree TTC must fail.
- **PS585-3:** Validate required text geometry and any fills actually drawn. Empty fills are valid with the option off; invalid geometry or missing TTC fails in either mode.
- **PS585-4:** Report screen, target and unmet rendered-content/stability condition through existing diagnostics. Deadlines and truthful checkpoint progress remain unchanged.
- **PS585-5:** Cover shared and native 26.1.2 code with regression, compile and focused smoke checks; retain results and captures, separating watchdog failures from UI assertions.
## Recurrent fixture option ownership (#602)

Status: in-progress

Scope: Restore deterministic `recurrent-plan` setup after detection became opt-in.

Issue: [#602](https://github.com/cTux/ae2-crafting-time/issues/602).

Planning: [design](technical-design.md#recurrent-fixture-option-ownership-602)
and [implementation plan](implementation-plan.md#recurrent-fixture-option-ownership-602).

The reported Forge 1.20.1 `two` case expects stone recurrence but gets an empty
diagnosis before rendering. Fresh servers now correctly default detection off.
This repair makes the fixture own its temporary opt-in; it changes no production
default, recurrence rule, pattern, packet or saved configuration.

- **RF602-1:** Before calculating a recurrence case, the shared fixture enables
  `RECURRENT_DETECTION` on the logical server and synchronizes the client through
  the existing server-options snapshot. Integrated and marked dedicated callers
  use the same setup and retain real calculations and all negative controls.
- **RF602-2:** Save the original switch once per fixture lifetime. Repeated
  preparation and case changes must not overwrite it. Restore either original
  value on close and synchronize connected clients. Close before dedicated grid
  replacement and on success/failure finalization. Unused and repeated close are
  harmless. Do not persist the override or change sibling settings. An aborted
  integrated run stops its disposable server instead of advancing the suite.
- **RF602-3:** The current-head Forge 1.20.1 compatible scenario passes existing
  semantic cases and retains an inspected Recurrent row and tooltip. Following
  `standard-plan-controls` in the same world sees the restored option. A compatible
  Fabric 1.20.1 dedicated recurrence run covers grid replacement, replan and
  reconnect through the other shared caller. The row's badge background follows
  the client's Badge background switch, which defaults off.
- **RF602-4:** Regression checks cover initial false/true, repeated setup, case
  transitions, restoration and unchanged siblings. Keep all four target adapters
  compatible and production artifacts independent of the test driver.

These checks qualify this fixture repair, not the broader recurrence feature or
addon matrices. Implementation review, current-head checks, and integrated and
dedicated runtime verification remain pending.

## Optional connection observation extension

Issue [#537](https://github.com/cTux/ae2-crafting-time/issues/537) adds an
opt-in `ae2craftingtime.test.observeConnection` mode. It records outbound wrapper
attempts and loader send invocations for six payloads in each direction, per
connection. Unsupported peers receive bounded probes; the required result is six
attempts and zero loader sends on the installed side. Both-installed control
traffic must yield a nonzero loader send. The absent side loads neither the mod
nor its test driver. Manual plan/status screenshots and a real craft complete the
native UI evidence. See the [connection plan](../optional-connection/implementation-plan.md)
for the sixteen-cell acceptance contract. This extension is pending runtime
qualification and does not alter the shipped scenario result.

The saved Forge fixture starts within reach of its marked terminal and contains
no retained CPU jobs. Optional scenarios keep its grid, patterns, and samples.
Native CPU setup waits for the formed cluster to become active before selection.

## Compact status amounts extension

Lifecycle and acceptance: [compact status amounts](../crafting-status-amounts/spec.md).
This planned extension is outside the shipped driver baseline. Extend
`standard-status-controls` with the eight quantity combinations, item/fluid
boundaries, native tooltip comparison, independent compact/TTC controls,
Done/Cancel/resets and saved-option relaunch checks. Exercise default and wider
amount-width fixtures at scales 1, 2 and Auto on all four targets. The real
Unicode-font control records requested and effective scales separately.
Existing status leaves retain
their real waiting, running and warning checks and also inspect the new badge.
The [feature plan](../crafting-status-amounts/implementation-plan.md#verification-prerequisites)
defines fixture ownership, synthetic-row limits, capture requirements and
environment gates; none of these new checkpoints is claimed as implemented.

## CPU-list total TTC scenario

### Optional badge backgrounds (#696)

Status: finished

Scope: Restore isolated CPU-list smoke with optional badge backgrounds.

Issue: [#696](https://github.com/cTux/ae2-crafting-time/issues/696).

Planning: [design](technical-design.md#optional-badge-backgrounds-696)
and [plan](implementation-plan.md#optional-badge-backgrounds-696).

Implementation: [PR #698](https://github.com/cTux/ae2-crafting-time/pull/698), merged in [`6e82579`](https://github.com/cTux/ae2-crafting-time/commit/6e82579eadfc200ed64fd851ba295105c0f10529).

Verification: Tested source revision [`c9fb0705`](https://github.com/cTux/ae2-crafting-time/commit/c9fb0705acdf566a168ab31cd58f585a0939972f) passed the focused Forge driver tests and all four driver-consumer compiles. Separate NeoForge 1.21.1 BaseOnly Off and On runs each passed both client processes; all 56 captures were reviewed. The automatic visual gate reported `REVIEW_REQUIRED` because no qualified baselines exist. Archived runs: `20261013T081920148Z-7b0246ab` (Off, no config) and `20261013T082822272Z-a8977e0f` (On, test-only config). The On config was removed afterward and the VM was shut down.

The final PR head [`68d39890`](https://github.com/cTux/ae2-crafting-time/commit/68d39890dcce1084b9acf812b21fcf3472dfe10a) passed `Build all mod JARs` and `Gradle tests`.

Issue: [#696](https://github.com/cTux/ae2-crafting-time/issues/696) is closed.

The isolated leaf must work with Badge background Off, including a missing client
config, and with backgrounds On as in the compatible suite.

- **CPU696-1:** Use the observed TTC text for selection and tooltip hover when
  backgrounds are Off; use the observed badge when On. Keep selection tied to
  the CPU serial and current job. If the same serial is observed with a
  different job, do not use the stale job's interaction bounds.
- **CPU696-2:** Always require TTC text inside its card and clear of the name,
  info area and progress area. When On, also require a badge inside the card,
  containing the text and clear of those areas. Missing enabled badges fail;
  unexpected backgrounds while Off fail. Preserve viewport and name checks.
- **CPU696-3:** Do not change client options, production defaults, continuation
  data or existing restoration behavior. Run the same layout and background
  presence checks on fresh observations in both initial and resumed phases;
  cover missing enabled and unexpected disabled badges after relaunch. Suite
  ordering is not a prerequisite.
- **CPU696-4:** Retain focused geometry/interaction regressions and clean
  two-process `cpu-list-total-ttc` evidence with backgrounds Off and On. Preserve
  every existing scenario check and review the captures in both modes. Include
  a same-serial/different-job interaction regression. Use no client config for
  Off; for On, stage a test-only client config with `badgeBackground = true` in
  the isolated runtime before phase one, then verify the same config remains in
  place through phase two.

### Existing CPU-list coverage

`cpu-list-total-ttc` opens the real Crafting Status screen on eight native CPUs:
five busy jobs include distinct totals, an equal-total tie, one unknown total,
and an off-screen shortest job; three CPUs are idle. Actual rendered-card
observations retain raw AE2 serial order separately. The driver captures the
initial mode and full button cycle, verifies stable CPU groups and item sorting,
then compares selection, the native TTC title, tooltip, cancellation, and badges by serial.

A focused second fixture creates 33 server-known busy CPUs. Without selecting
or scrolling first, captured outgoing request batches must cover every raw
serial, contain no duplicates, and stay at or below 32 entries. Deterministic
cache tests cover 0, 1, 25, 26, 32, 33, 100, and 1,000 busy rows, fairness,
timeouts, and adaptive expiry without inflating the runtime fixture further.

The scenario scrolls both directions, uses long English and Cyrillic fixture
names for static layout checks, and exercises reorder, removal, completion,
cancellation through the native button, and same-output replacement. It also
checks hit suppression before the first draw and for a removed prior-frame row,
wheel input before the next draw, server-selected identity, channel fallback,
late replies after mode switches, and AE2-mode expiry. It closes and reopens the menu,
switches to a second grid with overlapping names and serials, expires a delayed
reply, and reconnects without accepting stale totals. Runtime screenshots stay
English (`en_us`) and cover selected/unselected cards at the smallest and
largest GUI scales where the screen fits. Every card keeps its icon, amount,
progress bar, click area, tooltip, and scrollbar clear.

Run the same checks against integrated and connected disposable dedicated
servers on all four compatible targets. Record production/driver artifacts,
dependencies, selected adapters, server estimates, and matching client card
snapshots. Retained checkpoints include raw and displayed serial order, draw
scroll, server state, and timestamped outgoing request batches. A headless
server check is not UI evidence.

`recurrent-plan` is the bounded native Crafting Plan recurrence case. It uses
real self, two-key and three-key loops; ordinary, seeded, eligible-alternative,
successful-alternative, mixed, exact-variant, fuzzy-substitute and emitter
controls; concurrent and cancelled calculations; and CRAFT_LESS retries.
Large item quantities and fluid units exercise native amount formatting. Every
integrated case traverses all three TTC sorts without profiling samples, checks
the native quantity and cell bounds, and captures its row and tooltip. The
NeoForge 1.21.1 case also creates a real plan with more than 256 entries.
Client-thread observations record native setPlan before diagnostic chunks and
reject malformed/stale diagnostics without changing the plan. Its dedicated
counterpart is restricted to the marked loopback fixture; this does not enable
general multiplayer or arbitrary-server automation.
Every target runs one 8 GiB client with the fixed offline fixture identity.
The client visits grids with opposite results, swaps patterns/replans, and
reconnects without retaining an old diagnosis. Server acknowledgements bind
the observed player UUID, menu and revision to the captured client frame.
Unit/packet-boundary tests cover different recipients and reject wrong or stale
identity. Separate identity sessions, if used, run only after the prior client
exits. No simultaneous-player proof is required or claimed. Keep PID/start-time
and scheduled-task cleanup for the single client. Run this leaf plus
`standard-plan-controls` on all four targets in English; check Ukrainian
resources/components statically. These are required checks, not recorded passes.

All Minecraft smoke clients run sequentially, including connected scenarios;
confirm the previous client exited before launching another. A disposable
dedicated server may remain running for the client's reconnect. Remove obsolete
dual-client scheduling and resource requirements before running the revised gate.

The connected path is `scripts/run-connected-dedicated-ui-smoke.ps1`. It takes
one prepared server and the matching prepared client launch, stages only the
matching production and driver artifacts into the server, and retains separate
server/client logs, hashes, authoritative estimates, and semantic screenshots.
The prepared server is an immutable source marked by
`.ae2-crafting-time-dedicated-fixture.json`; the runner validates its target,
launch files, profile, and exactly one production/driver artifact pair before
creating a separately marked disposable copy owned by the report. The
[#632 scope](#short-connected-server-paths-632) separates its short live path
from the archived copy below the report directory.

The [#482 provisioning expansion](connected-resource-fixtures/spec.md) adds a
bounded preparer for the four compatible connected targets and their supported
AppMek graphs. It seals new sources and requires explicit EULA consent for
disposable execution. Resource-only prewarm proves readiness before fixture
activation, not scenario success; older connected leaves keep their contracts.

## Stored-variant plan scenario (planned)

Lifecycle: see [stored-variant implementation and remaining verification](../exact-ingredient-mismatch/spec.md).
The heading retains its historical link anchor; the scenario is implemented.

`stored-variant-plan` verifies [#327](../exact-ingredient-mismatch/spec.md) using
real processing patterns and two damaged stacks of one item with different
exact NBT/components. Keep one native confirmation menu and summary open while
storage moves through none, near-match, none, near-match plus exact key, and
near-match again. Require automatic warning appearance, clearing and recovery
at the next ordinary synchronization after AE2's notification, with unchanged
native quantities, summary revision and Start behavior. Never seed diagnostics.

Capture each transition and the neutral normal-weight row and unchanged tooltip in English.
Cover ordinary, exact-only, different-item, fluid and successful controls,
multiple variants, unrelated rows, all TTC sorts without samples, narrow layout
and coexistence with recurrence. Record server storage facts and notification,
refresh, send and receive ordering; screenshots alone do not prove those facts.
Check English/Ukrainian resources and components statically.

Run the leaf and native plan/recurrence regressions on all four compatible
targets. Its connected counterpart adds only this named leaf to the marked
loopback exception, retaining one 8 GiB client at a time. Verify live changes,
replan, network switch, cancellation, reconnect and watcher cleanup through
server UUID/menu/revision acknowledgements. Pure and packet tests cover other
recipients, reordered/duplicate updates and zero-mask clearing; no simultaneous
player claim is made. Matching immutable dedicated sources and prepared clients
must be verified before execution; missing provisioning remains a prerequisite.
This is required future coverage, not an existing runnable leaf or a pass.

## Delayed resource icon scenarios (planned)

Lifecycle: [fixture scope](connected-resource-fixtures/spec.md);
[production icon scope](../provider-locate/resource-icons/spec.md).

The fixture prerequisite [#482](connected-resource-fixtures/spec.md) merged in
[#484](https://github.com/cTux/ae2-crafting-time/pull/484).
Its explicit fixture-only runs qualify real jobs and control/lifecycle evidence;
they report production icon acceptance as NOT_RUN and cannot satisfy #376.
The following remains the final production-icon acceptance contract.

For [#376](https://github.com/cTux/ae2-crafting-time/issues/376), implement the
[resource-icon acceptance matrix](../provider-locate/resource-icons/implementation-plan.md#runtime-acceptance-matrix)
through these existing bounded cases. Ordinary production acceptance mode is
implemented, but its full runtime qualification remains outstanding. Explicit
fixture-only mode is not an icon pass; production-mode success still requires
the documented evidence and visual review.

| Scenario | Targets and real fixture outputs |
| --- | --- |
| `delayed-resource-icons` | Forge/Fabric 1.20.1, NeoForge 1.21.1 and 26.1.2: item, water, lava and overlap; Forge also has the bucketless test fluid |
| `appmek-resource-icons` | Forge 1.20.1 and NeoForge 1.21.1 with Applied Mekanistics: oxygen, hydrogen and overlap |

Submit real processing jobs, observe provider dispatch, withhold outputs until
DELAYED, then return them through normal ME crafting insertion. Include a named
bucketless fluid on Forge as specified in the linked plan. Do not seed
production delayed state, client highlights or renderer results. Existing
`appmek-cpu` oxygen storage setup is not a chemical-output rendering check.

Capture the recognizable resource texture and tint on visible provider faces
with chat disabled and the terminal closed. Cover shared-provider winner
promotion, manual rainbow expiry independent of red, recovery, immediate
completion, cancellation, provider removal/unload and resource reload. Base-only
profiles prove items/fluids work without AppMek. Observe retained and selected
plate keys alongside screenshots; key equality alone is not visual proof.

Run fluid send/reconnect on all four connected dedicated targets and chemical
send/reconnect on both AppMek targets. The same single client reconnects to the
still-running marked disposable server; require server-approved typed plate
restoration and no restored rainbow. This adds only these two named scenarios
to the bounded connected exception below. Retain normal safety checks, sequential
8 GiB clients and exact-process cleanup; do not enable arbitrary multiplayer.

Ordinary runs of these leaves must check production acceptance; explicit
`-ResourceFixtureOnly` preserves the prerequisite contract. Keep fixture evidence
at NOT_RUN and require additional `resource-icon-evidence.json` schema 1 for
ordinary runs, as defined in the
[production design](../provider-locate/resource-icons/technical-design.md#production-acceptance-on-the-existing-fixtures).
Missing or mismatched evidence fails. Typed-key assertions cannot replace world
capture review; visual acceptance remains REVIEW_REQUIRED until reviewed.

For #488, the item case places an opaque stone roof over its real provider.
The row double-click must leave beam state empty. A chat locate with a record
owned by another player must also leave it empty; the owner's command must
create a beam over the roof with the rainbow. The integrated case releases the
output while that pair is live, captures `item-recovery-pair.png` after the
plate clears, and then observes the pair's shared expiry. The connected case
captures the live beam before reconnect and
then confirms neither temporary effect returns. The capture sidecar records
the live beam positions and each rainbow's chat provenance.

Record resource key/type, authoritative job state, target/profile, dependency
and production/driver hashes, and unique English PNG/sidecar checkpoints for
each observed transition. Require all scenario checks, clean client exit and
reviewed world captures. Missing fixtures, unsupported APIs or absent required
integrations fail the required case rather than silently reducing its scope.

## Optional screen read recovery

`crafting-tree-read-recovery` and `merequester-read-recovery` use isolated addon
JARs with renamed read contracts. They require visible host content and no TTC
overlay. Tree also retains its original tooltip and ignores TTC SHOW/RESET
modifier clicks. Each negative case must be followed by `craft-lifecycle` in
the same process, with one original-cause WARN across both worlds. Positive
screen scenarios retain their normal TTC assertions.

## Optional selected-CPU read recovery

`advancedae-read-recovery` runs on an isolated dedicated server with a deliberately
renamed AdvancedAE menu field. It constructs a real transformed AE2 crafting
status menu on the fixture grid, reads the normal server stats context twice,
and requires the grid to survive with no selected CPU. It then submits a real
native AE2 job and requires fresh samples and successful completion. The runner
must retain exactly one WARN and the original missing-field cause. Altered addon
JARs remain disposable test inputs and never enter production artifacts.

All future smoke follows the [shared policy](../automated-ui-testing/spec.md#smoke-policy):
newest adapter per dependency/target and English (`en_us`) only. The English-only
scenario requirements below are the required next state; removing existing
bilingual driver states is follow-up implementation work. Keep Ukrainian
product translations and static resource checks.

## Chance-output status scenario

`chance-output-status` is a focused Forge 1.20.1 leaf requiring the compatible
Mekanism graph. Its isolated native AE2 CPU dispatches a processing pattern for
100 sawdust from acacia hanging signs into one directionally targeted Precision
Sawmill. The pattern also promises the recipe's guaranteed two planks. The pinned
Mekanism recipe declares a 50% secondary sawdust chance. The fixture clears
accepted inputs in the unpowered sawmill until all 100 operations dispatch.
The fixture leaves the machine unpowered for a controlled return: zero output,
then 200 planks and 60 sawdust through the provider return inventory, with
40 sawdust still promised.
It must observe the real CPU job, authoritative recipe evidence, red Chance
output label, 50% tooltip, contained badge, and cancellation clearing in
English. Retain screenshots for zero, partial, tooltip, and cancellation.
After cancellation, leave one previously dispatched sign in the sawmill, power
the machine, and observe one actual recipe operation. Require two planks and
record whether zero or one sawdust appeared; do not require either random
outcome. The controlled return proves status arithmetic separately.

## No-provider status scenario

`no-provider-status` submits a real 64-output processing job to an isolated
native AE2 CPU. Blocking mode and a chest hold the first batch active while
later batches remain scheduled. Removing its pattern must show NO PROVIDER in
that combined row. Check the rendered badge and both tooltip sentences in
English (`en_us`). Restore the pattern and require recovery without
reopening the menu. Install an equivalent pattern in a second provider, remove
the first pattern, and require no warning for two refresh cycles. Remove that
second provider block, observe the warning again, then replace/reconnect it and
require recovery. Cancel the job and confirm its diagnostic clears.

The scenario uses real provider inventories, grid lookups, job submission,
menu synchronization, and final frame observations. It never seeds the warning
or invokes a production reporting hook to make a UI assertion pass. Capture
before, mixed-row warning, English tooltips, both recoveries, redundant
provider, provider removal, and cancellation checkpoints. Keep the scenario
available across the shared 1.20.1/1.21.1 driver and the 26.1.2 API counterpart;
a passing smoke result applies only to the target actually launched.

## Provider-dispatch status scenarios

`no-target-status`, `input-blocked-status`, and `locked-status` reuse the same
real 64-output processing job. NO TARGET removes and restores the provider's
adjacent inventory. INPUT BLOCKED exercises both blocking mode and a completely
full target, then proves recovery through disabled blocking and partial target
capacity. LOCKED exercises while-low, while-high, until-pulse, and until-result
provider modes through redstone changes and an item returned through the
provider return inventory. Every warning is observed in a mixed active/scheduled
row with its English label, explanation, suggestion, qualifier, and contained
badge; every recovery happens in the open screen.

All four native targets run the three leaves. The Forge 1.20.1, NeoForge 1.21.1,
and NeoForge 26.1.2 AdvancedAE graphs repeat them with a job submitted directly
to an AdvancedAE CPU. Driver code detects that graph from the loaded addon and
does not link AdvancedAE classes in native or Fabric runs.

## No-space status scenario

`no-space-status` uses an isolated native AE2 CPU and a full item cell in the
disposable world. A full external furnace first leaves the warning absent.
The fixture seeds retained CPU contents through AE2's inventory API; AE2's
normal tick and menu synchronization must report rejected storage. Observe the
rendered warning, badge, and tooltip in English (`en_us`). Replace the full
cell with writable capacity and require the warning to clear in the same screen.
Keep before, English tooltip, and recovered screenshots. Pure row tests
cover active and scheduled exclusions; the fixture does not simulate a craft.

## Standard AE2 acceptance scenario

`standard-ae2` is a host-expanded group of eleven independently runnable leaves:
`standard-plan-controls`, `badge-background`, `recurrent-plan`,
`stored-variant-plan`, `standard-status-controls`, `waiting-status`,
`running-status`, `delayed-status`, `craft-lifecycle`, `cpu-list-total-ttc`, and
`compact-hover-numbers`. Each has a fresh
native grid and its own seeded estimates; no case depends on an earlier reset,
world, job, or cached observation. Standalone standard leaves copy only world metadata and
the marker (including separate native world-generation settings when present),
then generate chunks or copy clean terrain from a matching prepared run.
The integrated server flushes and copies the overworld region before the
first standard case changes the world. Only a successful run can publish it.
Never use a completed test save as a seed. It could restore incompatible
CPU jobs before the driver starts. Other scenarios keep their
tracked layouts. Shared-world suites restore pristine fixture state between
leaves instead of copying a world per leaf. The host keeps one process for the group.

Plan controls also checks highlight item resolution against the loaded registry:
known stone resolves correctly; null, malformed, and unknown IDs return empty stacks.
Before checking plan sort order, wait for both seeded row estimates to render;
a partial stats reply must restart the stable-frame gate.
Its plan intentionally lacks one input and checks that the missing row stays ahead
of the two craftable rows in AE2 order and both TTC directions.

The [leaf contracts](../automated-ui-testing/technical-design.md#groups-and-independent-standard-flow)
retain every original assertion. Waiting and running require real dependency
progress. Delayed checks the active row, normal-weight red label, diagnostic tooltip and
recovery after actual output. Its two intermediate outputs wait on the same
provider, where it requires one stable first-retained render icon. A real row
double-click adds a rainbow edge; releasing that selected output must reveal the
surviving icon while red and rainbow remain. It then withholds the final output
until its own delayed plate arrives and imports that output with all menus closed.
Require CPU completion, fresh samples, stored output, and client plate
clearing without an intermediate progressing craft. Capture held-output status,
overlap, winner recovery, final highlight, world completion, and reopened idle
status. The world camera
shows an AE2 terminal directly in front of the final provider to review red
background and item-icon occlusion. Client plate state proves packet lifecycle;
inspect world screenshots to verify rendering. Lifecycle follows terminal, amount, plan, Start,
status, real furnace output and new samples, then reopens the idle CPU screen.
The raw JVM property accepts leaf IDs or `suite`; use the host alias for the group.

## Goal

Provide a development-only companion mod that drives and observes a real
Minecraft client for repeatable AE2 Crafting Time UI smoke tests. It runs beside
the production mod and never replaces or ships inside it.

The driver covers the standard AE2 Crafting Plan screen and add-on crafting CPU
scenarios on Minecraft 1.20.1 Forge/Fabric and 1.21.1 NeoForge. New optional-mod scenarios must plug into
the shared add-on fixture flow without adding another branch to the UI state
machine.

Wireless-terminal addons are the exception because they add terminals, not
crafting CPUs. Their scenarios open the real wireless terminal, check the
craftable-entry TTC tooltip, and follow the normal AE2 Crafting Plan flow.

ME Requester has its own screen scenario. It places and configures a real
requester on the disposable grid, opens that screen normally, and checks its
rendered TTC row, header total, badge layout, and screenshot.

This covers [issue #126](https://github.com/cTux/ae2-crafting-time/issues/126).

## Fabric full-client suite

Run `scripts/invoke-ui-smoke-codexvm.ps1 -Target 1.20.1-fabric -Scenario suite`.
The full pinned compatible graph runs in one maximized 8 GiB client. The expanded
suite manifest owns the case list, including Crafting Plan, ExtendedAE, Applied Botanics, AE2 Things DISK storage,
MEGA Cells, AE2 Wireless Terminals, ME Requester, and NO SPACE. Each case gets a
pristine fixture reset in the shared world, screenshots, and checked semantic results.
JEI and transitive libraries load with the graph but have no dedicated assertions.
Crafting Tree and Network Analyser are not pinned in this Fabric graph.

The same `-Target` works for single scenarios, latest profiles, and interactive
runs. Full suites also run as separate latest diagnostics. Fabric uses its own version-matched
`ae2-crafting-time-<mod-version>-fabric-1.20.1-test-driver.jar`, remapped by Loom,
installed into `run/mods` or `run-latest/mods`. Player JARs stay independent.

## NeoForge 1.21.1 full-client suite

Run `scripts/invoke-ui-smoke-codexvm.ps1 -Target 1.21.1-neoforge -Scenario suite`.
Use JDK 21 and the complete pinned compatible graph in one maximized 8 GiB
client. The expanded cases in `scripts/ui-smoke-neoforge-suite.json` cover the base
plan, Crafting Tree, all pinned CPU/provider fixtures, four wireless-terminal
flows, ME Requester, and NO SPACE. Each case uses a pristine fixture reset in the shared native 1.21.1 world and retains
its own semantic results and screenshots. JEI, GuideME, and transitive libraries
load with the graph but have no dedicated UI assertions. Expanded AE remains
excluded from the compatible graph because of its recorded OmniSequence conflict.
Applied Botanics, AE2 Things, and Network Analyser are not pinned in this graph.

Compatible and latest launchers install the exact
`ae2-crafting-time-<mod-version>-neoforge-1.21.1-test-driver.jar` in their managed
`mods` directory. Single scenarios and interactive diagnosis use the same target;
full suites also run as separate latest diagnostics. The companion stays inert without explicit
scenario options and never enters the production JAR or `dist`.

## NeoForge 26.1.2 full-client suite

Run `scripts/invoke-ui-smoke-codexvm.ps1 -Target 26.1.2-neoforge -Scenario suite`.
The pinned compatible graph runs its expanded suite in one maximized 8 GiB client, including
Crafting Plan, AdvancedAE, ExtendedAE, BM Addon, Lightning Tech, OMNI Cells,
Applied Flux, AE2 WCWT, AE2 Wireless Terminals, Import Export Card, Infinity Booster,
and NO SPACE. Neo Vitae supports the BM Addon recipe; GuideME, JEI, and
transitive libraries load with the graph without dedicated assertions.

Each case uses a pristine fixture reset in one disposable native 26.1.2 world. The driver
builds a native AE2 grid in that copy and checks real crafting, new profiling
samples, final UI observations, and checkpoint screenshots. The Gradle launcher
uses JDK 21 and selects the JDK 25 client toolchain. The exact companion JAR
is installed by both compatible and latest launchers and stays out of player
artifacts and `dist`. Full suites also run as separate latest diagnostics.

## Artifact contract

The driver artifact name is derived from the project version:

```text
ae2-crafting-time-<mod-version>-forge-1.20.1-test-driver.jar
```

It tests exactly:

```text
ae2-crafting-time-<mod-version>-forge-1.20.1.jar
```

The driver has its own mod ID, `ae2craftingtime_test_driver`, and refuses to
load with a different AE2 Crafting Time version. It accepts every AE2 version
allowed by the matching production mod so the same driver can run the
compatible and latest development profiles.

The driver artifact is written under `build/split-drivers/<target>`, never `dist`. It does
not embed production AE2 Crafting Time classes. Player JARs and published
artifacts must not contain driver classes, resources, metadata, or dependencies.

### Diagnostic relaunch fast path

`cpu-list-total-ttc` may resume phase 2 from a captured phase-1 bundle only for
diagnosis. The bundle binds the marked disposable world, continuation and
screenshots, campaign/world identity, Git head, exact artifact-tree hash,
dependency mode, and an ordinal JAR-name/hash catalogue. Phase 1 writes that
dependency identity into the disposable world marker. Capture and restore reject
a marker from any other dependency graph before scheduling Java;
any mismatch is rejected. A resume-only result is explicitly non-final. Final
approval still runs both client processes and proves their distinct PID/start
identities. The runner records launch counts and per-phase timings and may fail
early when callbacks stop advancing. While the loader, world, or fixture is
still preparing, the absolute startup deadline remains authoritative; the
60-second no-checkpoint deadline begins only after the driver reports
`state=WORLD_READY phase=ACTIVE`.

Changed selection maps this feature directly to `cpu-list-total-ttc` on all
four required targets, one primary graph each. A sealed bundle is built once per
immutable head/selection fingerprint and hash-verified on every reuse.

## Development client installation

`scripts/run-client.ps1 -Target 1.20.1-forge` builds and installs the matching
driver JAR in its development client's managed mod directory before starting Minecraft:

```text
versions/1.20.1-forge/run/resolved-mods/
  ae2-crafting-time-<mod-version>-forge-1.20.1-test-driver.jar
```

Add `-Latest` to use `run-latest`; the matching `scripts/run-client.sh` command
has the same behavior. Each launch replaces a stale
driver copy and fails before Minecraft starts if the matching driver cannot be
built or installed.

The installed driver remains inert during an ordinary development-client run.
Only the explicit test-driver launch option starts a scenario or MCP endpoint.
Installation in these managed development clients does not copy it to `dist`
or make it a published mod artifact.

See [Automated UI Testing](../automated-ui-testing/spec.md) for the eventual
cross-target and optional-dependency suite.

## Automatic Crafting Plan scenario

The runner copies the tracked Forge 1.20.1 fixture world, starts the client with
the driver explicitly enabled, and runs this sequence:

1. Enter the disposable fixture world.
2. Open its known AE2 terminal.
3. Select its known craftable output.
4. Wait for `CraftConfirmScreen` and stable plan data.
5. Check TTC rows, total TTC, badge geometry, and the sort button.
6. Cycle AE2 order, shortest first, and longest first through the real button.
7. Hover the known row and check its final tooltip.
8. Save base, each sort-mode, and tooltip screenshots and an atomic semantic result.
9. Close the exact client cleanly.

The fixture supplies retained samples so this scenario checks rendered TTC,
not the separate `No data yet` state. A fixed resolution, GUI scale,
language, fixture, and cursor position make the screenshots comparable.

The driver observes the final AE2 screen, renderer, widget, tooltip, and
framebuffer state after normal production hooks have run. A production method
reporting that it executed is not evidence that its output reached the screen.
Translation keys and output IDs are semantic identity; rendered English text is
report evidence, not the assertion key.

The `appbot-cpu` fixture mounts a real Applied Botanics mana cell, verifies
native mana insertion and extraction through the grid, and then runs the shared
craft/sample/TTC flow on a normal AE2 CPU. Separate amount, packet, and saved-data
tests cover raw mana precision and unit migration; the fixture does not claim
to automate a Botania mana-generation recipe.
The `appbot-fork-cpu` scenario reuses that fixture against the separately pinned
fork artifact. Original and fork must never be loaded together.

The `advancedperipherals-cpu` fixture connects a real ME Bridge and CC:Tweaked
computer to the grid. It submits the selected output through the bridge's
`craftItem` API using the attached computer, then observes a new server profile
sample and TTC in the normal AE2 Crafting Plan. This tests the peripheral API,
not an automated Lua editor or a separate ComputerCraft TTC display.

The `ae2things-cpu` fixture mounts the loader's real DISK inventory, removes
pre-existing cobblestone from the disposable grid, and supplies the craft
ingredients through that DISK. A native CPU craft must produce a fresh profile
sample and visible TTC. Removed Forge machines are not part of this scenario.

The `expandedae-cpu` fixture joins Expanded AE's real two-thread accelerator
to native crafting storage, verifies the CPU reports two co-processors, and
requires a new profile sample and TTC after crafting. Run it as a focused
latest-profile scenario: the full compatible graph excludes Expanded AE
because of its existing conflict with OmniSequence.

The `lightningtech-cpu` fixture submits a smooth-stone smelting job to a real
Tianshu pool, using a pattern provider, furnace, hopper, and ME interface.
It checks that the pool receives the job and requires a fresh
profiling sample for the final output and visible TTC on the next Crafting Plan.
This is a regression check for standalone outputs that go directly to ME storage.

## Single-launch suites

A named-pack or prepared-client campaign runs all selected scenarios in one Minecraft process.
The normal suite also keeps one disposable world loaded. Before each case, restore
the pristine fixture, player and profiler state, and clear client observations.
Save each case's screenshots and result before resetting. No case may consume a
previous case's blocks, inventory, job, sample or cached response. Schema-1 world
reload suites remain available for explicit isolation diagnostics.

Use `scenario=suite` with the usual profile, output directory, and first world
properties. The output directory contains `suite-plan.json`: schema 2 and a
`cases` array of `{scenario, world}` entries (1–64 unique scenarios) sharing one
marked disposable world. Schema 1 requires distinct worlds instead. All referenced
worlds must be pre-created, marked disposable copies. Reject unknown schemas and
mixed-world schema-2 plans. Validate the whole plan before acting.
Interactive mode remains single-case only.

Each case writes under `<output>/<scenario>/`. The root `result.json` records
one JVM process ID, ordered case outcomes and timings, and the overall result.
Missing cases never count as passes. Stop on the first failure, retain its
screenshot/result, mark later cases `NOT_RUN`, and close the exact client.
Only a complete suite with every case passing can report `PASS`.

The existing single-case option and result schema remain unchanged. Selecting a
suite does not silently add mods or skip missing integrations.

Prepare a suite with `scripts/prepare-ui-smoke-suite.ps1 -RuntimeDirectory <game>
-OutputDirectory <new-evidence-directory> -Scenarios <ordered-names>`. It returns
the first world and launch properties. Pass `scenario=suite`, that world, profile,
and output through the existing JVM properties, with the first world as Prism's
quick-play world. The helper never changes the pack's mod graph.

For the full prepared Forge compatible graph, run
`scripts/invoke-ui-smoke-codexvm.ps1 -Scenario suite`. The ordered cases live in
`scripts/ui-smoke-forge-suite.json`; each uses a reset fixture in one loaded world.
The wrapper validates every per-case result and screenshot plus the overall
suite result, retains shared logs, and cleans all disposable worlds. The suite
allows 40 minutes including dependency resolution/build; single cases keep their
8-minute limit. Archive the evidence before another invocation.

This suite rejects `-Latest`, `-ProjectId`, and `-Interactive`: its case list
matches the full compatible graph. The graph includes the Applied Botanics fork;
the colliding original and incompatible Expanded AE require separate graphs.
Documentation/recipe viewers and transitive libraries are loaded
but have no dedicated UI assertions. Do not report those as scenario passes.

## Optional add-on CPU fixtures

`advancedae-cpu` builds a valid Quantum Computer enclosure containing its core,
an Accelerator, and a Data Entangler. CPU selection verifies the added threads
and multiplied storage. Submission must create a job in that exact cluster
before a fresh profile sample and the resulting plan TTC can pass.

`data-energistics-cpu` uses a native AE2 CPU and a real Adaptive Pattern
Provider with an installed AE2 provider stack. A processing pattern sends sand
to a fueled vanilla furnace; a hopper and ME Interface return glass.
The shared scenario checks dispatch, accepted output, a fresh sample, and
reopened Plan TTC. This fixture exists only in the NeoForge 1.21.1 driver.

`data-energistics-trinity-cpu` builds the real Trinity main, CPU and crafting
structures, submits through CPU zero, and records the busy worker, native
waiting/output changes, terminal state and network inventory in
`native-cpu-observation.json`. The retained `bc8a8d48` baseline completed the
native glass craft and reported the missing profile sample as expected. The
driver now records selected CPU, fresh native active/completed Status, learned
material-row TTC, and badge-background Off/On screenshots. Post-adapter runtime
qualification remains pending.
The focused `f7328f1f` run completed one genuine native glass craft before the
active Status round trip finished. Furnace leaves therefore power an owned
hopper with a real redstone block before each submission, capture the strict
active Status while glass remains in the furnace, then remove the block on the
server thread. The native sidecar records this fixture hold duration separately;
the learned sample includes the hold and is not an unmodified furnace benchmark.
The two-output cancel and reload leaves wait until the real furnace holds two
glass units before the active Status screenshot. One actual unit moves to the
fixture's owned barrel before the hopper is enabled, so the first returned
output cannot accidentally bring the second with it. Cancellation removes the
owned suffix before the next job. Reload preserves that same physical stack and
verifies it after restart before returning it to the furnace. The sidecar records
the two-glass observation and buffer state; these leaves have a 90-second
submitted-craft deadline for the deliberate two-smelt wait.

`data-energistics-trinity-counted-cpu` mounts vanilla `book_cloning` on the real
crafting child, captures the submitted worker/job immediately, and requires
native terminal state, three blank books consumed, three copies produced, and
the original retained. Its fast completion does not require an active Status
frame or a sampled waiting peak. The
`-cancel-cpu` and `-global-option-cpu` leaves cycle the integration and global
Profiling switches, then cancel a partially completed native job and require a
fresh job in the same logical worker slot with a new native object/UUID and
sample. The `-provider-cpu` leaf
physically blocks a blocking Pattern Provider with a full incompatible furnace
input, checks no committed output or sample, releases it, then finishes. The
`-admission-cpu` leaf calculates an oversized real AE2 plan, requires native
CPU_TOO_SMALL without profiler work, then runs a normal craft. The `-reload-cpu`
leaf saves the same world/job after a real output and sample, verifies
graph/history recovery and a late output without a fabricated sample, then
requires a fresh post-restart craft. These leaves still await a clean
prepared-client run and visual review.
The focused `data-energistics-trinity` group selects exactly the ordinary Data
CPU plus six Trinity leaves in one compatible `1565514` graph. Run reload as
its separate focused two-process continuation and addon-absent `craft-lifecycle`
as a base-only graph. The Trinity group targets Data Energistics 3.3.5.
Latest suites skip those version-specific leaves and retain the ordinary CPU.
On the private Ubuntu desktop the runner temporarily removes window gaps
and borders so the full native Plan fits at the configured scale.

## Crafting Tree scenario

`crafting-tree-screen` opens the real tree toolbar button from a populated
Crafting Plan. It supports the original and Refreshed widget packages. Check
the rendered node badges, their bounds against node icons, and a hovered
crafted node's TTC and details/reset hints. Capture the tree and its tooltip
separately. A missing tree, badge, or tooltip fails the scenario; opening a
normal plan alone cannot pass it. Run against the prepared compatible graph
and the original Crafting Tree artifact in Project Infinity 0.1.

## Optional fixture contract

An add-on CPU scenario uses the same disposable world, UI flow, profiler checks,
result schema, and runner. Its fixture owns add-on-specific placement,
formation, CPU selection, and native lifecycle observations. Scenario names end
in `-cpu`; the runner derives
the standard add-on checks and screenshot name from that convention.

Adding an optional mod requires one fixture implementation, one registry entry,
and a driver-only compile dependency. It must not add a production dependency,
make the optional mod mandatory, or require a new runner branch.

## Wireless terminal scenarios

The `ae2wcwt-terminal` scenario links a charged Wireless Comprehensive Work
Terminal to a real wireless access point on the fixture grid. It opens the
terminal through normal item use, hovers the known craftable output, checks the
TTC tooltip, then clicks the entry and verifies TTC on the standard Crafting
Plan screen. On 26.1.2 it also submits that plan and waits for one successful job with matching dispatch and return amounts. The required checks are `screen`, `ttc-tooltip`, and `plan-ttc`.

The `ae2wtlib-terminal` scenario uses the same flow with AE2 Wireless
Terminals' charged wireless crafting terminal.

The `ae2importexportcard-terminal` scenario links a charged standard AE2
wireless terminal, installs a real export card, and verifies the TTC tooltip
and Crafting Plan on the addon's modified terminal screen using a deterministic
profile sample.

The `aeinfinitybooster-terminal` scenario installs a real Infinity Card in the
linked access point, moves the player beyond its normal range, and opens the
standard wireless terminal. It checks `screen` and `plan-ttc`, with terminal and
plan screenshots. The range-only addon adds no terminal TTC tooltip surface.

## ME Requester scenario

The `merequester-screen` scenario places a real requester on the fixture grid,
configures a deterministic out-of-stock diamond request and profiler sample, opens its
screen through block use, and checks `screen`, `ttc-row`, `total-ttc`, and
`layout`. The layout check includes active menu item slots, so a badge drawn
under an item cannot pass just because its text draw call was observed.
Its screenshot is `merequester-screen.png`.

## AE2 Network Analyser scenario

The `ae2networkanalyser-screen` scenario equips the real network analyser,
opens its configuration screen through normal item use, and verifies the
expected screen/menu identity and that its GUI remains inside the viewport.
It does not assert TTC text because the addon visualizes network topology and
does not expose crafting status.

## Interactive diagnosis

Interactive mode runs the same scenario but pauses at the failed or completed
step and exposes a loopback MCP endpoint. The first artifact provides only:

```text
minecraft_get_state
minecraft_get_screen
minecraft_get_ui_snapshot
minecraft_take_screenshot
minecraft_get_logs
minecraft_quit
```

The first five tools observe the launched client without changing its world.
`minecraft_quit` performs only a normal client shutdown. Synthetic click,
hover, key, command, and world-editing tools are deferred until a later
scenario proves they are needed.

The endpoint:

- listens only on `127.0.0.1` and only in explicit interactive mode;
- requires a fresh per-run secret that is not placed in command-line logs,
  result files, or screenshots;
- accepts one controller at a time;
- uses a fixed tool allowlist and bounded arguments, requests, responses, and
  timeouts;
- stops when Minecraft exits; and
- never exposes arbitrary Java calls, shell execution, Minecraft commands, or
  filesystem access.

Client state is read only on the Minecraft client thread. Integrated-server
state is read only on the server thread. Endpoint work is queued to the owning
thread and fails on a bounded timeout.

## Embedded server class loading (#353)

The interactive endpoint must resolve its shaded server classes through the
test driver's defining classloader. Forge must not report missing parent
classes for relocated Tomcat classes during endpoint startup or requests.
The reported Project Infinity run completed its focused checks despite these
errors; it does not establish a crash or a broken endpoint.

Acceptance criteria for this driver-only correction:

- **CL1:** Both the shared driver and native 26.1.2 implementation bind their
  embedded context to the driver loader before startup. An isolated-loader
  regression fails without the binding and passes with it.
- **CL2:** A prepared Minecraft 1.20.1 Forge compatible client on Java 17 runs
  `craft-lifecycle` interactively without the reported relocated-Tomcat parent
  errors. MCP initialization, tool listing, state inspection, screenshot capture,
  and normal quit succeed. Existing lifecycle checks and required screenshots
  remain complete and visually reviewed.
- **CL3:** Both endpoint implementations compile and package with the existing
  dependencies. Production artifacts remain isolated; authorization, loopback
  binding, limits, and game-thread scheduling remain intact.

Do not suppress errors globally or change dependencies without new evidence.
Prepared Forge verification is not an exact Project Infinity 0.0.52.0 /
Forge 47.4.20 pack pass.

## Fixture safety

The driver may act only when all of these are true:

- the explicit test-driver launch option is present;
- the connection is singleplayer, or an explicitly selected bounded connected
  scenario (`cpu-list-total-ttc`, `recurrent-plan`, or the planned
  `stored-variant-plan`, `delayed-resource-icons` / `appmek-resource-icons`) uses the runner-created
  loopback dedicated server and control directory;
- the opened world is the runner-created disposable copy; and
- the world contains the expected test-fixture marker and scenario data.

It refuses other multiplayer sessions, an unmarked world, the tracked source fixture, or a
world opened without test-driver mode. After a timeout it records failure and
stops taking scenario actions. The runner owns copying and deleting the
disposable world; the driver changes only the running copy.

## Layout checks

Semantic observations include screen-relative rectangles for visible rows,
text, badges, item cells, AE2 buttons, and the test target widget. A required
rectangle fails when it is outside the GUI or overlaps an owned control or item
cell. Screenshots remain the human-readable evidence for clipping, spacing,
color, and unexpected visual changes.

The first slice does not use full-frame golden-image comparison. Add a cropped
golden comparison only after a stable region has a demonstrated regression that
semantic bounds do not catch.

## Result contract

The driver writes `result.json` atomically in the scenario output directory. A
temporary or incomplete file is never a pass.

```json
{
  "schema": 1,
  "complete": true,
  "driver": "ae2-crafting-time-1.1.0-forge-1.20.1-test-driver.jar",
  "target": "1.20.1-forge",
  "profile": "compatible",
  "scenario": "craft-plan",
  "result": "PASS",
  "checks": {
    "screen": true,
    "ttc-row": true,
    "total-ttc": true,
    "sort-cycle": true,
    "tooltip": true,
    "layout": true
  },
  "screenshots": ["craft-plan.png", "craft-plan-sort-1.png", "craft-plan-sort-2.png", "craft-plan-sort-3.png", "craft-plan-tooltip.png"]
}
```

The runner independently checks the schema, completion flag, exact driver name,
target, profile, scenario, required check set, screenshot existence, clean
client exit, and fatal log entries. Missing or invalid output is a failure.

## Compatibility

- First artifact: Minecraft 1.20.1, Forge, Java 17, standard AE2 Crafting Plan.
- Optional add-on CPU fixtures currently cover AdvancedAE, Applied Flux,
  Applied Mekanistics, BM Addon, Crazy AE2 Addons, AppliedE, ExtendedAE,
  ExtendedAE-Plus, MEGA Cells, Modern AE2 Additions, NeoEco AE, OMNI Cells,
  OmniSequence: Transfinite, LightningTech's Tianshu multidimensional CPU pool, and ProjectCell.
  ExtendedAE and ExtendedAE-Plus replace the fixture's molecular assemblers
  with ExtendedAE assemblers. BM Addon installs a real Blood Pattern and its
  inputs. Crazy AE2 Addons places a native AE2 1K crafting storage CPU and
  selects that recorded cluster. Modern AE2 Additions builds a native AE2 CPU
  with its 4x co-processor and selects that recorded cluster. ProjectCell
  replaces the fixture's normal cobblestone supply with a bound EMC Storage
  Cell. AppliedE replaces that
  craft path with a player-owned Transmutation Module, furnace knowledge,
  ProjectE EMC, and a native AE2 CPU. Applied Mekanistics mounts a chemical
  storage cell containing oxygen and places a native AE2 256K CPU. The other
  provider scenarios use an existing idle CPU because those addons do not add
  one.
- AE2 WCWT and AE2 Wireless Terminals have separate Forge 1.20.1 terminal
  scenarios because they add no crafting CPU.
- ME Requester has dedicated Forge and Fabric 1.20.1 screen scenarios.
- Run it against both the compatible and latest AE2 profiles already owned by
  `scripts/run-client-versions.json`.
- Share identical 1.20.1 driver code. Keep loader entrypoints in their modules.
- The driver may compile against production classes but may not alter the
  production packet protocol, saved-data format, runtime behavior, or JAR.

## Not included

- Optional-addon behavior outside the documented scenario contracts.
- General dedicated-server or multiplayer support outside the bounded connected
  scenarios and registered server fixtures.
- General-purpose UI automation, arbitrary world setup, or remote control.
- Pixel-perfect full-frame comparisons.
- Publishing the driver on GitHub, CurseForge, or Modrinth.
- A new production config option, packet, API, or test hook.

## Acceptance criteria

- The dedicated build task creates only the version-matched driver under
  `build/split-drivers/<target>`.
- The Forge 1.20.1 compatible and latest development launchers install that
  exact driver in their selected `resolved-mods` directory, remove stale driver
  versions, and stop if installation fails.
- Both loaders refuse a driver paired with the wrong AE2 Crafting Time version.
- The driver remains inactive without the explicit test option and refuses
  other multiplayer sessions, the tracked fixture, and unmarked worlds. The
  bounded connected exception requires the marked disposable server and explicit
  control-directory launch options described above.
- One command copies the fixture, runs the compatible Crafting Plan scenario,
  validates the result and logs, saves five screenshots, closes the exact
  client, and returns zero only on a complete pass.
- The same command can select the latest profile without weakening a compatible
  profile failure.
- The scenario proves the real screen, TTC row, total, three sort modes,
  tooltip, badge bounds, and non-overlap rules from final UI observations.
- A registered add-on CPU scenario reuses the common setup, selection, sample,
  result, and screenshot flow without changing the runner's scenario allowlist.
- Interactive mode exposes only the six bounded tools above and rejects missing
  authentication, a second controller, oversized input, and unknown tools.
- Client and server access stays on the owning game thread and times out rather
  than blocking indefinitely.
- `dist` and every production JAR remain free of driver artifacts and classes.
- Automated tests cover result validation, state transitions, safety refusals,
  endpoint limits, and artifact isolation.

## No-power status scenario

`no-power-status` reuses the real processing-job fixture with 64 cobblestone
per dispatch and an unfuelled furnace. Verify no warning while network energy
is sufficient. Replace the creative source with a real energy cell and keep
only enough energy for idle demand, below the next dispatch cost. Observe an
active CPU, one active output, and scheduled work, then the rendered NO POWER
badge and complete tooltip in English (`en_us`). Restore energy, require
another real dispatch and warning recovery in the same menu, cancel, and check
that an inactive CPU alone produces no warning. Retain each distinct English checkpoint.
Every full compatible suite includes this scenario and the NO PROVIDER
regression. Driver checks observe final frames and real AE2 state, never seed
production diagnostics. Shared pure tests cover threshold, expiry, priority,
CPU switching and lifecycle; packet tests cover the shared transport boundary.

## Badge background checkpoints (#532)

The `badge-background` standard AE2 leaf uses the native Client → Appearance
screen to save a nondefault badge RGB and opacity, then saves Badge background
Off and On. Capture the Crafting Plan and Crafting Status with the same live rows
in both states, including a tinted Plan row and unchanged text. Supply the
missing Plan input and replan before Start. Retain the saved client option and
selected RGB/opacity through assertions at each capture. A screenshot requires
human review to confirm the rounded fill disappears and returns while AE2's own
background remains. Missing rows, labels, or native controls fail the leaf.

When launched as a focused leaf, retain the six Plan/Status captures, then save
Off and stop the first client with a continuation bound to the campaign, world,
and saved client config hash. The runner must start a distinct second Java
process, verify Off from the saved config and native Appearance control, and
capture Off before restoring On. In that second process, exercise native Cancel,
Reset Appearance, and Reset all controls; Cancel must leave the saved Off state
and custom RGB/opacity intact, while both reset controls must show their default
draft values. Restore On with Done, reopen Appearance, and capture the saved On
control. Include small and Auto scale
status captures while Off, with contained native GUI and unchanged text. The
single-launch suite retains its existing six-check leaf without a continuation.

## Screenshot refresh checkpoints

For issue #343, `craft-lifecycle` also captures an unprofiled two-row plan,
then a plan with only the stone dependency profiled. It seeds both rows before
the first real two-furnace job. After completion it requests the final output's
actual details through Ctrl-click and captures the open chat with full job
coverage. It removes the completed output, clears only smooth-stone history,
and completes a second real job with partial prediction coverage. A second
Ctrl-click captures the resulting partial-coverage chat. Accuracy must come
from normal CPU submission and completion, never seeded accuracy samples.
Keep the original lifecycle checkpoints and add stable PNG/sidecar pairs for
each new context. Chat captures preserve the original response; published crops
exclude the player attribution. Single-case interactive mode may retain this
world for subsequent manual book checks; suites remain non-interactive.

## No-channel status scenario

For [#405](https://github.com/cTux/ae2-crafting-time/issues/405), add
`no-channel-status` with the complete [NO CHANNEL criteria](../provider-dispatch-statuses/no-channel/spec.md).
It submits a real processing job through a powered, booted provider starved by
an actual cable bottleneck. CPU, terminal and storage retain healthy channels.
Require zero learned samples, positive scheduled work, a failed dispatch and a
visible English NO CHANNEL badge/tooltip. Restore the route, observe the badge
clear, return actual output and require job completion. Verify a healthy
same-pattern alternative suppresses the warning and cover the specified
negative-state, mixed-row and lifecycle cases without seeding diagnostic maps.
Keep the same CPU menu open during power loss. Require visible rows, a busy
server job, an unpowered provider and no channel warning before restoring power.

Run direct status/recovery on all four native targets and all three applicable
AdvancedAE targets, retaining actual CPU/adapter identity. Missing AdvancedAE
must fail its required case rather than silently selecting native. Keep older
adapter contract/packaging checks. Record real node predicates, server ticks,
job state, result checks, English screenshots/sidecars and dependency manifest;
review badge/tooltip layout. The screenshot also supplies the canonical book
crop after visual review. No new runner, production dependency or persistent
channel diagnostic is introduced.

## Crafting suspension (#631)

The Forge 1.20.1 `crafting-suspension` leaf uses two standard CPUs, two native
providers in native blocking mode with the same processing pattern, and fueled furnaces. It drives the
real Suspend, Resume, Cancel and Server Options controls. The large 64-output
job pauses three times without changing UUID; a competing two-output job must
finish while the large job remains paused. Exact output and raw-input counts,
in-flight completion after suspension, cancellation refunds, disabled-action
rejection and profiling-off recovery are required checks. Furnace products are
transferred into native AE storage only after real machine ticks.

The connected leaf runs two distinct offline profiles at once. Both must see
matching server job state; Beta sends a retained stale action after changing
CPUs. Phase 1 saves a paused job and stops both clients and server. Phase 2
restarts the same disposable world under a new epoch, verifies the original
UUID, resumes through Alpha's menu, and finishes the native job. The runner
records artifact hashes, phase/PID ledgers, server checkpoints, client
screenshots and sidecars outside the world. Other connected leaves retain their
one-client launch path.

## Compact hover numbers (#677)

The integrated `compact-hover-numbers` leaf seeds five independent server-owned
stone rates before accepting a held-output job. It captures Plan, Status, full
chat and legacy hover for each case. It restores the original in-memory client
option before result finalization, leaf transitions, failure and shutdown on
both shared and 26.1.2 adapters. No production JAR contains the fixture.

See the [approved implementation and manual acceptance matrix](../player-controls-and-integrations/compact-hover-numbers/implementation-plan.md).
Process relaunch, connected broadcast/isolation and sorted/scrolled row identity
remain separate manual gates; automated leaf success does not pass them.

The millisecond TTC follow-up removes per-tick throughput from the compact-hover
fixture. Its hover asserts per-second throughput with nearby ms samples, no
redundant per-ms rate, and chat with normalized ms times plus full per-second
precision. The tree chat observer accepts this timed detail shape and the
rate-only per-ms/per-second fallback.

## Optional Debug native scenario (#826)

`debug-engine` uses the separate `ae2craftingdebugdriver` artifact, Core's native
test driver, and a dedicated world named `debug-<12 lowercase hex>`. The world
must contain `.debug-disposable` with that exact name and a Core fixture marker
whose mode is `debug`. The eight `-DebugCase` values are `debug`, `full`,
`removed`, `client`, `server`, `rotate`, `failed`, and `core`. Both driver JARs
are present in every case; production Debug may be absent. The `debug` graph
contains Core and Debug, `core` contains Core alone, and the other graphs
contain Core, Time, Guide and Monitor with the case-specific Debug side(s).

Core's `debug` mode holds the second native smooth-stone job until a real
incident opens. It pumps the existing machine output only after the marked
client has acknowledged Time's accepted snapshot and rendered display choice,
and the Monitor screen and actual private highlight packet. It requires that same
job to complete with one new sample. The Debug driver opens the actual CPU
menu for Time requests and a connected Monitor block and menu during the held
job. The client requests Time rows through the production request path. In a
both-side Debug graph the diagnostic context channel must correlate the
accepted client snapshot to the server job token; single-side cases receive
no unsupported diagnostic packet. The server writes `debug-held.json` under the
bounded control directory. The client writes `debug-time-ack.json`,
`debug-monitor-screen.json`, and `debug-monitor-ack.json` for the same world.
The held marker also carries the expected provider position and dimension;
the Monitor acknowledgement requires a received private packet containing
that exact native provider target.
In `full` and `rotate`, each acknowledgement carries the server's opaque token
only after the client consumed that token on an accepted Time reply. The server
requires its matching private warning and authorized Monitor highlight events
before releasing the held job. In graphs without Debug on both sides, the
acknowledgements carry an empty token and prove the same UI and packet path.
The driver writes `debug-server.json` and
`debug-client.json` under `ae2craftingtime.test.output`. The client remains
connected until `ae2craftingtime.test.control/debug-finish` contains the world
name, then stops gracefully. A failed case must place a regular-file sentinel
at `logs/ae2-crafting` before launch; its receipts still require the native
job and optional consumers to work. The `rotate` case uses a 4 KiB server
limit and a bounded number of actual Core settings requests.

M10 reuses the same driver and held native job for six additional graph cases:
`time`, `time-guide`, `time-monitor`, `time-debug`, `guide-debug`, and
`monitor-debug`. Pass one name as `-DebugCase` to
`scripts/prepare-ui-smoke-launch.ps1` on the marked dedicated profile. Both
Core and Debug *driver* artifacts remain installed in every graph; the Debug
production artifact is installed only for pair names ending in `-debug`.
The client and server reject any extra or missing Time, Guide, Monitor or Debug
production mod. Time uses its real CPU menu and snapshot path, Monitor its
real block/menu and private provider packet, and Guide its loaded chapter
selection plus a missing-chapter diagnostic projection. The server releases
the held job after acknowledgements from exactly the installed consumers.
Receipts expose `timeAcknowledged`, `monitorAcknowledged`,
`guideAcknowledged`, the matching mod-side flags and `sameJobStalled`.
`time-debug` also requires the same opaque Time reply token on both sides.
`debug-finish` still controls the client exit. Guide's full book UI and search
remain covered by the `guide-engine` scenario; the pair probe checks the
actual chapter availability boundary without requiring another driver mod.

The optional `-DebugContract advanced_ae` input is restricted to `debug` on
1.21.1 NeoForge with real AdvancedAE installed. The driver projects one
missing required member from the installed bytecode through the M4 selector
and Core's sanitized diagnostic translation, records `contractProjection=true`,
then continues the unaffected native AE2 job. The projection is explicitly
diagnostic evidence, not a claim that the shipped AdvancedAE JAR is incompatible.
