# Mod automation coverage

The [dependency matrix](dependencies.md#dependency-and-integration-matrix) owns
required and optional versions, integration details, project links, and per-target
TestDriver availability. This file records client setup, modpack campaigns, and
what their evidence does and does not prove.

## ME Requester on NeoForge 26.1.2

Run `merequester-screen` with project `E6BFl96N` and
[ME Requester 1.5.1](https://modrinth.com/mod/merequester/version/asqYZIpt).
The fixture sets a disabled 64-diamond request and seeds a two-second sample.
It checks the row, header total and layout, then clicks the amount field and
verifies focus. Review `merequester-screen.png` for visible text and a clear
item slot. A recorded draw call alone cannot detect transparent text.
Use `-BaseOnly -Scenario standard-plan-controls` for the absent-addon control.

## Client setup and exclusions

- Forge's compatible pin remains NeoEco `20.3.0`. Its older adapter receives
  contract and packaging checks, so `neoeco-cpu` is excluded from that pinned
  suite. Run that scenario separately with the newest `batched-long` adapter
  (retained fixture `20.4.2`); do not upgrade the compatible pin just to smoke it.
- All prepared smoke scenarios use English (`en_us`). Results record language
  and startup adapter decisions. The driver rejects a direct adapter scenario
  if the selected variant is not the newest one implemented for its target.
- NeoForge 1.21.1 inventories Data Energistics 3.3.5 and its required client graph.
  `data-energistics-cpu` exercises its Adaptive Pattern Provider through a native
  AE2 CPU. The separate `data-energistics-trinity-cpu` fixture reproduced a
  completed native worker craft with no new sample on PR #748 at `bc8a8d48`.
  The compatible Trinity group checks ordinary and counted output, reusable
  inputs, cancellation, both options, provider blocking and admission.
  Reload uses a separate two-process check. The 3.3.5 and 3.4.7 driver
  layouts both passed counted and reload checks in [#971](https://github.com/cTux/ae2-crafting-time/issues/971).
  The native lifecycle control still runs without Data. The earlier
  [provider checks](https://github.com/cTux/ae2-crafting-time/pull/741)
  covered Data separately from the incompatible Lightning Tech betas.
  Both [newer pairs](ae2-addon-integration/data-energistics.md#coexistence-with-lightning-tech)
  passed alongside Data, including real Lightning Tech and Trinity crafts.

NeoForge OmniSequence 1.3.9-hotfix is excluded from compatible runs: its
`CPUSelectionList.formatStorage` injection fails with AE2 19.2.18. The latest
diagnostic entry remains available; the replacement prerequisite stack stays
deferred in [#459](https://github.com/cTux/ae2-crafting-time/issues/459). Forge
coverage is unchanged.

## Versioned adapter verification

Issue [#210](https://github.com/cTux/ae2-crafting-time/issues/210) adds the selector,
separate NeoEco dispatch hooks, and English/newest-adapter smoke enforcement.
The implementation campaign in [PR #211](https://github.com/cTux/ae2-crafting-time/pull/211)
on 2026-09-03 verified core-only client and dedicated-server startup on all four
targets, plus all eight applicable dedicated CPU cases. Each CPU case recorded
the intended implementation, exact dispatch/return amounts, one accepted job,
and one successful finish. Forge NeoEco FastPath recorded 64/64/64 output units
and 15 actual FastPath crafts.

English compatible suites passed on Fabric 1.20.1 (11 cases), NeoForge 1.21.1
(25 cases), and NeoForge 26.1.2 (14 cases). Focused Forge evidence covers Tree
details/reset and the newest NeoEco normal/FastPath adapters; AdvancedAE and
Lightning Tech also passed in the full newest-addon graph. Fabric Tree has no
positive runtime claim.

The final focused NeoForge 1.21.1 ME Bridge rerun also passed with its named
native CPU, exact output counts, a fresh sample, and reopened TTC.

At the September 3 #211 baseline, the full Forge suite was blocked: attempts passed 14 of 29 cases
before ProjectCell timed out, first during dispatch and then while opening its
initial plan. Earlier attempts also recorded intermittent AdvancedAE stalls.
These failures remain part of the evidence; successful focused cases do not
constitute a full Forge-suite pass. Dependency pins and ProjectCell behavior
were not changed to hide the failure. That campaign did not complete runtime acceptance. Later [millisecond-display
verification](ttc-milliseconds-instant/verification.md) records successful Forge,
Fabric and 26.1.2 catalogues and a separate NeoForge 1.21.1 addon blocker. Neither
record establishes a new all-target pass for this audit.

Retained class-contract snapshots are in
`shared/src/test/resources/integration-contracts`. They cover original Tree
1.1.1 and Refreshed Tree 1.0.1 on Forge and NeoForge 1.21.1, NeoEco Forge
20.3.0/20.4.0/20.4.2, and NeoEco NeoForge 21.1.1. Each snapshot identifies its
download page and SHA-512 hash. These are bytecode contracts, not runtime proof.

NeoEco 20.4.0 and 20.4.2 expose a three-argument long overload that delegates to
the four-argument long/boolean method. Normal dispatch enters the delegate;
FastPath can enter the four-argument method directly. Only the latter owns the
expected-output insertion hook. The accounting-object and integer-batch hooks
remain separate and mutually exclusive. Driver results count accepted jobs,
expected-output amounts, returned-output amounts, and successful completion to
detect duplicate hooks; a fresh sample and reopened TTC remain required.

The platform bridges use early loader metadata: Fabric's loader API, Forge
47.1.3 and NeoForge FML 4.0.24 static loading lists, and FML 11.0.15's
`FMLLoader.getCurrent()` instance API. They do not use runtime `ModList`.

## Existing client exclusions

- Forge compatible/latest full clients select Applied Botanics Fork `1.5.2`.
  The original shares its mod ID and filename, so they cannot coexist. Focused
  `-ProjectId 545hUrw9` selects original Applied Botanics; `-ProjectId 1605404`
  selects the fork. Fabric and focused Forge runs pin the original `1.5.2`.
  Both Forge artifacts use Botania 455 and the same raw-mana integration.
- Original Applied Botanics 1.21.1 requires an unavailable published Botania
  snapshot; it is not runtime-pinned or smoke-verified. See the exact coordinate
  and support boundary in [dependencies](dependencies.md#compatibility-boundaries).
- AE2 Things NeoForge `1.4.2-beta` remains compile-checked without a compatible
  runtime pin until a NeoForge smoke run promotes it.
- Expanded AE is excluded from the full compatible graph because of its
  Applied Flux/OmniSequence conflict. Forge tests use the latest focused profile;
  no coexistence with OmniSequence is claimed. The Forge client explicitly
  resolves AdvancedAE (required by an unguarded released mixin), ExtendedAE, and
  AE2 Wireless Terminals (declared under malformed upstream TOML dependency
  tables). Modrinth does not list these prerequisites.

## Modpack and prepared-client evidence

ATM10 8.1's Applied Flux `1.21-2.1.5-neoforge` has identical energy-key classes
and dependency requirements to `1.21-2.1.4-neoforge`. Corrected loader ranges
accept its full declared version. This verifies the dependency-loading fix;
full ATM10 client/server smoke testing has not been run.

Project Infinity 0.1 (`0.0.51.3 HOTFIX`) also uses Crazy AE2 Addons `2.6.2`,
WCWT `1.20.1.7-hotfix`, NeoEco `20.4.0`, and OmniSequence
`1.3.8-hotfix-forge`. Forge metadata admits these pack versions; the existing
scenario fixtures remain applicable. NeoEco's expected-output hook accepts
both the 20.3 accounting object and the 20.4 batched-dispatch signature.
The prepared-client pins in [the dependency matrix](dependencies.md#dependency-and-integration-matrix)
are unchanged. CodexVM passed dependency
validation but Minecraft's square texture probe lowered its detected limit to
`8192`, preventing the pack's `16384x8192` atlas. A guest GL allocation probe later
confirmed that SVGA3D supports that rectangular atlas; the opt-in test-driver
workaround is documented in the test-driver design. A user-approved host-GPU rerun in a disposable
copy passed the dedicated scenarios for all four exact versions above, including
fresh CPU profiling samples and visible TTC for the three CPU integrations and
terminal tooltip/plan TTC for WCWT. The original pack's mods were not upgraded
or removed. These scenario results do not imply full modpack gameplay coverage.

The subsequent CodexVM campaign `20260902T084023Z-suite` passed all 23 installed
integration scenarios in one Minecraft process, with a fresh disposable world
per case, 31 visually inspected checkpoint screenshots, and exit code 0. It used
the exact pack above with Forge `47.4.20` and the opt-in rectangular atlas probe.
All 358 third-party JAR hashes and the original source instance were unchanged.
The earlier failed VM attempt is retained separately; the successful retry
includes fixes for capture-before-render and double initialization of AE2 nodes.
Per-mod results, screenshots, shared logs, and checkpoint mappings are archived
under the campaign ID using the [smoke evidence layout](ui-smoke-evidence.md).

The proposed pack update passed CodexVM campaign `20260902T100314Z-suite`:
NeoEco `20.4.2`, OmniSequence `1.3.9-forge`, WCWT `1.20.1.10`, and LightningTech
`2.1.0-beta.2`, with its required Thunderbolt `2.0.0-beta.2`. All four scenarios
passed in one Minecraft process with five visually inspected screenshots.
The three CPU cases produced fresh profiling samples and post-craft TTC;
WCWT covered its terminal tooltip and Crafting Plan. The earlier attempt
`20260902T095012Z-suite` is retained as failed: the driver missed the estimate
appended after the new tooltip label. The corrected observer traverses appended
text without treating missing-data text as a resolved estimate.
Only those requested dependencies changed in the disposable pack copy; the
prepared-client pins in [the dependency matrix](dependencies.md#dependency-and-integration-matrix)
are unchanged. This baseline smoke does not reproduce
the separately reported LightningTech Crimson Ingot job or verify its controller
layout, and it does not imply full modpack gameplay coverage.

The author's `Project Infinity-TEST 0.0.52.0 TEST.zip` includes LightningTech
`2.1.0-beta.2` and Thunderbolt `2.0.0-beta.2`. The time-wheel integration records
completed waiting demand, including standalone final outputs sent to ME storage.
Those outputs return zero from the CPU's storage-insertion API, so using that
return value missed their samples. The Forge driver now checks that the Tianshu
pool actually receives its smooth-stone smelting job before waiting for a fresh
sample and visible TTC. A real furnace and hopper return the output through an
ME interface. This covers ordinary final-output accounting; it does not claim
coverage of every Botanical Extra Machinery recipe or the controller's layout.

The prepared Forge campaign `20260902T110131Z-suite` completed all 25 scenarios
in one JVM with 47 loaded mods, 33 inspected screenshots, and launcher exit 0.
All automated checks passed, but the visual audit found ME Requester's row TTC
partly covered by its configured item icon; its header total remained readable.
Treat this as 24 visual scenario passes and one visual failure, not a clean full
UI pass. The source is the badge/item render order in `MERequesterScreenMixin`;
the current draw-call and rectangle checks do not detect that occlusion.
The earlier campaign `20260902T104212Z-suite` is retained after its blank
AEInfinityBooster captures were rejected. The rerun's corrected terminal/plan
captures show their contents. Production classes and every third-party JAR were
unchanged between attempts; only the driver changed. The complete dependency
inventory, hashes, images, shared logs, and timing reports use the archive layout
in [UI smoke evidence](ui-smoke-evidence.md). That campaign predates the dedicated
Crafting Tree scenario; the known compatible-profile exclusions remain in effect.

The prepared Forge suite also waits for rendered item tooltips in range-only
wireless terminals and rendered plan TTC before capture; populated menu data
alone is not screenshot readiness.

## AdvancedAE and Crafting Tree verification

Commit `94b105f` passed all 26 automated cases in prepared Forge campaign
`20260902T152335Z-advancedae-tree`, attempt 4, with AE2 `15.4.10`, Forge `47.4.10`,
AdvancedAE `1.3.6-1.20.1`, and Crafting Tree Refreshed `1.0.1`. All 35 checkpoint
images were inspected. The existing ME Requester row overlap remains a visual
failure; AdvancedAE and Crafting Tree passed both their assertions and visual
review. Three earlier driver failures are retained in the archive.

Project Infinity 0.1 (`0.0.51.3 HOTFIX`, CurseForge project `1266680`, file `8664964`)
also passed both scenarios in CodexVM campaign `20260902T155211Z-advancedae-tree`.
This used the pack's original Crafting Tree `1.1.1`, AdvancedAE `1.3.6-1.20.1`,
AE2 `15.4.10`, and Forge `47.4.20`. Its three screenshots show post-craft plan TTC,
the populated tree with a node badge, and the TTC/details/reset tooltip. The
pack's third-party mods were preserved. Only the production test artifact and
development driver were installed in a disposable copy, with the documented
VM rectangular-atlas probe enabled. Both clients exited after their suites.

The AdvancedAE fixture forms a 45-block enclosure containing a Quantum Core,
Quantum Accelerator, and Data Entangler. It checks the added processing threads
and multiplied storage, submits the real menu plan through that cluster's public
API, and requires an active job in the same cluster, a fresh profiling sample,
and rendered TTC afterward. AdvancedAE `1.3.6` can reselect a different cluster
when its service receives a CPU wrapper, so this tests execution and profiling;
it does not claim to test the addon's menu-routing behavior.

Crafting Tree opens through its real toolbar button. The driver verifies the
rendered target node, TTC badge geometry, and final tooltip components in both
the original and Refreshed screen packages. The old Forge craft-start crash in
#96 did not recur in either tested graph. This verifies the current artifacts,
not every historical development mapping or Fabric/NeoForge UI behavior.
