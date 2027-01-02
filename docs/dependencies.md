# Dependencies

## Minecraft 1.16.5 development builds

Use Java 8. Install the same loader and distributions on the client and server.

| Loader | Required | Optional mods used in compatibility runs |
| --- | --- | --- |
| Forge 36.2.39 or newer in 36.x | AE2 8.4.7 | JEI 7.8.1.1019, AEInfinityBooster 2.1.2, Advanced Peripherals 0.7.10r with CC:Tweaked 1.101.3 |
| Fabric Loader 0.16.14 | Fabric API 0.42.0+1.16 and AE2 8.4.0-alpha.3 | AE2 Wireless Terminals (Modrinth sf1mHLqO) with Cloth Config 4.17.101 |

Install Core and add Time, Guide, Issues Monitor or Debug as needed.
Time Standalone bundles Core, Time and Guide. Keep Monitor and Debug
separate. The monitor recipe consumes the Guide book. The book uses the
Minecraft book screen and lists chapters for installed modules.

AE2 8 uses a cycling CPU selector. The active CPU shows its remaining
time next to its name when space permits. The CPU button changes the
order in which the selector visits busy CPUs. Estimates use learned
throughput and can be optimistic when two CPUs share an assembler.

The [1.16.5 checks](1.16.5-live-checks.md) explain how to build and test
these JARs. Compatibility runs include ATM6 1.9.2 on Forge. Optional mod
presence checks verify that the named versions load together and that
AE2 crafting still works. They do not establish hooks in other mods’ screens.

## Fabric 1.18.2

Install Java 17, Fabric Loader 0.16.14 or newer, [Fabric API 0.77.0](https://modrinth.com/mod/fabric-api/version/qk28POfr)
and [AE2 11.7.6](https://modrinth.com/mod/ae2/version/l3tOwBzj). Use Standalone
or Core and Time on both sides for learned job totals, countdowns and terminal
tooltips. Standalone includes Guide, which opens in Minecraft’s book screen.
Issues Monitor and Debug are separate. [ME Requester 1.1.2](https://modrinth.com/mod/merequester/version/lZ70idk9)
is optional and shows estimates for requests.

## Forge 1.18.2

Use Java 17, Forge 40.2.17 or newer and AE2 11.7.6 or a later 11.x build.
Forge 40.3.12 passed the crafting, countdown and saved history checks with
AE2 11.7.6. Install
Standalone or Core with Crafting Time on both sides. Standalone includes
Guide. It uses Minecraft’s book screen and only shows chapters for installed
mods. GuideME isn’t required. Issues Monitor and Debug are separate downloads.
For job history, Requester amounts and monitor limits, see the shared behavior
under [Forge 1.19.2](#forge-1192). The monitor flags whole jobs after 30 seconds without progress.

All the Mods 7 1.0.4 includes Applied Botanics, Applied Mekanistics, MEGA
Cells, AEInfinityBooster, Advanced Peripherals and AE2 Things. Check ME
Requester 1.1.2 in a separate instance. It declares Lazier AE2 incompatible.
Wireless Terminals 11.6.3 and Import Export Card 1.0.0 are optional too.
AEInfinityBooster 1.1.0+9 and [2.1.2](https://modrinth.com/mod/VQhDBNs8/version/lqjqLrgv)
support per-item times and remote crafting with the Infinity Card in the
wireless access point.
Applied Botanics 1.0.3 and [1.0.4](https://modrinth.com/mod/545hUrw9/version/K0A8XbCg)
track mana separately from items. Both passed with Botania 435.
Applied Mekanistics 1.2.2 reports a generic ID for gas keys. Core uses the
Forge registry name so hydrogen and oxygen learn separate times.

[JEI 10.2.1.1002](audits/addons-2026-12-30.md#legacy-forge-companions)
and [10.81.0.1029 beta](https://www.curseforge.com/minecraft/mc-mods/jei/files/8829822)
passed the crafting and repeat estimate checks in separate instances.
With the beta, the second 64-plank job showed an eight-second estimate.
Both jobs finished with 128 planks in storage and an idle CPU.

## Fabric 1.19.2

Use Java 17, Fabric Loader 0.16.14 or newer, [Fabric API 0.77.0](https://modrinth.com/mod/fabric-api/versions?g=1.19.2)
and [AE2 12.9.9](https://modrinth.com/mod/ae2/version/VI3B0aKr). Install Standalone
or Core and Time on both sides. Standalone includes the native AE2 guide.
Issues Monitor and Debug are separate. You get learned whole-job times in
Crafting Plan and Crafting Status and estimates in terminal tooltips.
[ME Requester 1.1.4](https://modrinth.com/mod/merequester/version/GogaQgNr) is optional.
The Forge addon list below doesn't apply to Fabric.

## Forge 1.19.2

Install Standalone or the separate Core and Crafting Time files on the client
and server. Standalone includes Guide and uses AE2’s built-in reader without GuideME. Issues Monitor and Debug stay separate. The minimum
versions are Forge 43.2.14, AE2 12.9.8 and Java 17. Both installation options also support
[AE2 12.9.12](https://modrinth.com/mod/XxWD5pD3/version/U8JDlAX0) on Forge
43.2.14. Forge 43.5.2 also passed the crafting, countdown and saved history
checks with AE2 12.9.8. The live test uses All the
Mods 8 1.1.0 in Prism. The optional integration table and graph below cover the
four prepared clients. The table here lists the Forge 1.19.2 files separately.
All ten are optional. The first eight use the versions bundled with ATM8.
Install the last two together with AE2 on a separate Forge instance.

[AEInfinityBooster 2.1.2](https://modrinth.com/mod/VQhDBNs8/version/FgN3WA1m)
also supports wireless crafting and per-item times on Forge 43.2.14 with AE2
12.9.8. Install the Infinity Card in the wireless access point.

The ME Bridge also works with [Advanced Peripherals 0.7.37r](https://modrinth.com/mod/SOw6jD6x/version/tyq5TAqM).
That release requires Forge 43.3.8 or newer and CC:Tweaked 1.101.3 or newer.
The bridge and terminal checks passed on Forge 43.5.2 with AE2 12.9.8.

[Separate checks](audits/addons-2026-12-30.md#legacy-forge-companions)
covered CC:Tweaked 1.101.4 with the ME Bridge, Botania 440.2 with Applied
Botanics and JEI 11.81.0.1103 with MezzConfig 0.7.6.

| Addon | Forge file | Check |
| --- | --- | --- |
| Applied Botanics | [Applied-Botanics-forge-1.4.6.jar](https://www.curseforge.com/minecraft/mc-mods/applied-botanics-addon/files/4856395) | Mana processing |
| Applied Mekanistics | [Applied-Mekanistics-1.3.5.jar](https://www.curseforge.com/minecraft/mc-mods/applied-mekanistics/files/4734608) | Hydrogen processing |
| ME Requester | [merequester-forge-1.19.2-1.1.4.jar](https://www.curseforge.com/minecraft/mc-mods/merequester/files/4720764) | Request amount and CPU |
| MEGA Cells | [megacells-forge-2.0.4-1.19.2.jar](https://www.curseforge.com/minecraft/mc-mods/mega-cells/files/4780808) | 1M crafting storage |
| AE2 Wireless Terminals | [AE2WTLib-12.9.7.jar](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2-wireless-terminals/files/4655495) | Terminal tooltip |
| AEInfinityBooster | [AEInfinityBooster-1.19.2-1.2.0+11.jar](https://www.curseforge.com/minecraft/mc-mods/aeinfinitybooster/files/3940200) | Infinity card |
| Advanced Peripherals | [AdvancedPeripherals-1.19.2-0.7.29r.jar](https://www.curseforge.com/minecraft/mc-mods/advanced-peripherals/files/4617721) | ME Bridge craftItem |
| AE2 Things | [AE2-Things-1.1.1.jar](https://www.curseforge.com/minecraft/mc-mods/ae2-things-forge/files/4367610) | DISK storage |
| ExtendedAE | [ExtendedAE-1.19-0.2.2-forge.jar](https://www.curseforge.com/minecraft/mc-mods/ex-pattern-provider/files/5250574) | Extended provider |
| AE2 Import Export Card | [ae2insertexportcard-1.19.2-1.0.0.jar](https://www.curseforge.com/minecraft/mc-mods/ae2-import-export-card/files/7377392) | Export card |

Terminal tooltips show the time for one unit. ME Requester rows use the
configured amount. The header sums enabled rows. Both read up to 512
learned craftable outputs from the
open network and refresh every five seconds.

The remaining integration rows below had no matching Forge 1.19.2 file in
the CurseForge and Modrinth listings checked for [#1008](https://github.com/cTux/ae2-crafting-time/issues/1008).
These include the Applied Botanics fork and the original Fabric AE2 Things.
JEI, Botania, Mekanism and CC:Tweaked can supply the UI or resources used by
the pack. They do not need separate crafting time hooks.

Core keeps the last 32 successful jobs for each network and output in
`data/ae2craftingcore_jobs.dat`. Time uses their average throughput to show
a total in Crafting Plan and a countdown in Crafting Status. The first job
shows “No data yet”. After the estimate runs out, AE2 keeps showing its own
progress. Per-row diagnostics, settings windows and suspension are unavailable on this target.

Issues Monitor reports a delay after 600 game ticks (30 seconds at 20 TPS)
without progress on a whole job. This can include a working but slow machine.
The marker points to providers advertising the requested output on the same
network and in the same dimension. It cannot identify a blocked ingredient.
The monitor requires crafting permission. Crafting it consumes the Guide book.

Debug writes separate client and server JSONL files in `logs/ae2-crafting`.
Core samples jobs once per second, so a shorter job can finish between samples.
The book shows chapters for installed mods in English or Ukrainian.

## Prepared clients for Minecraft 1.20.1 and newer

Open [the 3D graph](3d-dependencies-graph/index.html) from a local checkout in your browser.
Switch between the integration matrix and the split mods to see what each one needs.
After editing the table or split versions, run `node docs/3d-dependencies-graph/generate.mjs`
from the repository root and commit the refreshed `matrix.js`.

For the five split mods, start with [the download and upgrade table](mod-split/upgrade.md).
All four addons require AE2 and Core. The current builds use these Core ranges
in [the loader metadata](../scripts/split-artifacts.gradle).

| Split addon | Required Core |
| --- | --- |
| Time, Guide and Debug | `[1.0.0,2)` |
| Issues Monitor | `[1.0.1,2)` |

On Fabric, Guide, Monitor and Debug also require Fabric API. On Forge and
NeoForge, Guide requires GuideME.

Issues Monitor requires AE2 and split Core directly, with
Fabric API on Fabric. It does not require the split Time or Guide addon. You need
AE2 Crafting Guide to craft a new Monitor. Compatible AE2 pins may still require GuideME
as an upstream dependency. The split Monitor test driver requires the exact
Monitor version and is only for marked disposable development worlds. See
[split Monitor ownership](../ae2-crafting-issues-monitor/README.md).

The split Core bootstrap has a separate development driver on all four targets.
It builds a native AE2 CPU, drive, provider and furnace in a marked disposable
world, then checks a real smooth-stone craft and cancellation without the
legacy Time JAR. The split driver has no optional addon dependency. This is M3
engine coverage; the legacy addon UI driver and compatibility matrix below
still describe the monolithic installation.
Core's required native mixins carry MixinExtras 0.5.5 in the production JAR on
Forge 1.20.1 (Forge JarJar metadata) and Fabric 1.20.1 (Fabric nested JAR
metadata). These are the exact libraries already used by the legacy builds;
the Forge 47.1.3 and Fabric Loader 0.14.21 floors remain supported. The split
artifact check rejects unexpected nested files.
Core rejects same-side legacy Time below 2.0.0 and legacy Monitor below 1.1.0
at the loader boundary. Fabric declares `breaks`; Forge and NeoForge declare
optional version constraints with no ordering edge. Matching split releases
remain independently optional. The artifact check verifies these exact ranges;
M10 runs old binaries to verify loader rejection.

On Minecraft 1.20.1 and 1.21.1, Crafting Plan and Crafting Status handle
TTC clicks through AE2's base screen. This lets Expanded AE keep its own
search controls on both screens. Clicks that Crafting Time doesn't use
continue through AE2 as usual.

### JEI++

[JEI++ 1.1.2](ae2-addon-integration/jei-plus.md) is optional client tooling for
Forge and Fabric 1.20.1 and NeoForge 1.21.1 and 26.1.2. Select CurseForge project
`1645653` to include JEI in a focused client. Its recipe tree and crafting
assistant plan ingredients and pattern encoding. They have no running AE2
job to time. Crafting Time continues to show estimates in AE2 Plan and Status.

On Forge 1.20.1, the compatible suite keeps WCWT and JEI together and checks
JEI++ separately. WCWT 1.20.1.10, JEI 15.59.0.212 and JEI++ 1.1.2
[failed at startup](https://github.com/cTux/ae2-crafting-time/issues/1036)
when WCWT tried to modify JEI's bookmark handler. The latest profile
[passed all 43 checks](https://github.com/cTux/ae2-crafting-time/issues/1175)
with WCWT 1.20.1.12, JEI 15.75.0.244 and JEI++ 1.1.2 together.

### AE2 Crafting Optimizer

Use [isolated ACO profiles](ae2-addon-integration/crafting-optimizer.md).
Forge 3.0.6 completed native jobs with missing timing samples. NeoForge
3.0.0 failed when creating a grid with AE2 19.2.18, even with Crafting Time
and Core removed. The ACO 2.0.5 diagnostics use separate version pins.

### AE2 Crafting Priority

[Crafting Priority 1.0.0](ae2-addon-integration/crafting-priority.md) passed
native dispatch, profiling and CPU selection checks on Forge and Fabric 1.20.1
and NeoForge 1.21.1. Its extra confirmation step needs a separate client
profile. On 1.20.1 the Next button overlaps the end of the English hint.
No 26.1.2 file was available.

### Applied Extended Crafting research

[Applied Extended Crafting 1.2.0](https://github.com/GaLicn/Applied-Extended-Crafting)
is an optional research candidate ([#455](https://github.com/cTux/ae2-crafting-time/issues/455)).
Use BlakeBr0's Extended Crafting and Cucumber. The similarly named project
linked by the addon's Modrinth dependency metadata only publishes Fabric files.

| Target | Applied Extended Crafting | Extended Crafting | Cucumber |
| --- | --- | --- | --- |
| Forge 1.20.1 | [1.2.0](https://modrinth.com/mod/applied-extended-crafting/version/EENWJykl) | [6.0.11](https://www.curseforge.com/minecraft/mc-mods/extended-crafting/files/7713530) | [7.0.16](https://www.curseforge.com/minecraft/mc-mods/cucumber/files/7180783) |
| NeoForge 1.21.1 | [1.2.0](https://modrinth.com/mod/applied-extended-crafting/version/KZVgzjkn) | [7.0.9](https://www.curseforge.com/minecraft/mc-mods/extended-crafting/files/8796905) | [8.0.16](https://www.curseforge.com/minecraft/mc-mods/cucumber/files/8035802) |
| NeoForge 26.1.2 | [1.2.0](https://modrinth.com/mod/applied-extended-crafting/version/ht8TPGAM) | [8.0.3](https://www.curseforge.com/minecraft/mc-mods/extended-crafting/files/9042099) | [9.0.8](https://www.curseforge.com/minecraft/mc-mods/cucumber/files/9459215) |

The [virtual provider](https://github.com/GaLicn/Applied-Extended-Crafting/blob/c324bc4920894d0e975f077da5687631d15fe00d/src/main/java/com/gali/applied_extended_crafting/blockentity/AbstractPatternProvider.java)
handles pattern pushes itself and returns queued outputs through AE2 network
storage. The shared CPU hooks observe dispatch and insertion. The virtual
provider skips the ordinary adjacent-machine checks, so those checks cannot
identify missing alternators or insufficient energy.

### Lightning Tech

The [Lightning Tech maintainers](https://github.com/AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn)
link to [CurseForge project 1527395][ae2lt-cf]. Check their
[release assets](https://github.com/AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn/releases)
when a file is missing from the listing. Match the loader and Minecraft
version in the JAR and verify its SHA-256 against the release.
The [Forge 1.20.1](https://github.com/AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn/releases/tag/1.20.1-3.0.0-pre-alpha.1),
[NeoForge 1.21.1](https://github.com/AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn/releases/tag/3.0.0-pre-alpha.1)
and [NeoForge 26.1.2](https://github.com/AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn/releases/tag/3.0.0-pre-alpha.1%2B26.1.2)
builds of 3.0.0-pre-alpha.1 require Thunderbolt 2.1.0 for the same target.

On Forge 1.20.1 and NeoForge 1.21.1, Lightning Tech can replace the AE2
plan table. Its table uses the same row estimates, tooltips and sorting
as AE2. The total appears in the header to leave the CPU controls clear.

BM Addon 1.0.5 passed the Blood Assembler check with Neo Vitae 1.1.64 on
NeoForge [1.21.1](https://modrinth.com/mod/rvaW4C93/version/IqHISnPI) and
[26.1.2](https://modrinth.com/mod/rvaW4C93/version/V55viP7d).
Each job finished and the next plan showed the learned estimate.
The fixture uses up the ingredients on the first craft.

The [December 30 audit](audits/dependencies-2026-12-30.md) records the
focused checks behind the client pins and links each remaining candidate
to its support issue. The minimum requirements stay unchanged. Both 1.20.1
clients use AE2 15.4.12. NeoForge uses 19.2.20 on 1.21.1 and [26.1.16-beta](https://modrinth.com/mod/XxWD5pD3/version/7Si4j5q4)
on 26.1.2. The packaged 26.1.2 client loads the Modrinth file. Gradle
compiles the driver against 26.1.15-beta while the newer artifact is
[missing from Maven Central](https://github.com/cTux/ae2-crafting-time/issues/1089).
Lightning Tech 3.0.0-pre-alpha.1 requires Thunderbolt 2.1.0
on all three of its targets. The [December 25 audit](https://github.com/cTux/ae2-crafting-time/issues/780)
documents the earlier combinations.

Run the unfiltered latest suite first. On Forge 1.20.1 and NeoForge 1.21.1,
add `-SplitConflicts` to `scripts/run-ui-smoke-matrix.ps1 -Latest -Target <id>`
for a separate diagnostic. It checks Lightning Tech apart from Crafting Tree
Refreshed on both loaders. On NeoForge, it checks Data Energistics apart
from JEI. A split run leaves the full installation unverified.

On December 30, the Forge 1.20.1 CPU and AELIS checks passed with
[OmniSequence 2.1.3](https://www.curseforge.com/minecraft/mc-mods/omnisequence-transfinite/files/10251769),
[ExtendedAE 1.4.22](https://www.curseforge.com/minecraft/mc-mods/extendedae/files/9304849)
and Applied Enhancements 1.2.4, both with and without NeoEco 20.5.13.
OmniSequence needs a formed core on the terminal grid for AELIS planning.
The [previous fixture](https://github.com/cTux/ae2-crafting-time/blob/19c7d0d7/scripts/run-client-versions.json)
also passed the CPU check with OmniSequence 1.3.9, ExtendedAE 1.4.18 and
Applied Enhancements 1.1.4. These focused checks leave full-pack coexistence open.

On Forge, the split run checks OmniSequence and NeoEco AE separately, then
runs both CPU tests and NeoEco FastPath together in `neoeco-omni`.
[OmniSequence 2.1.2 looked in the old package](https://github.com/cTux/ae2-crafting-time/issues/795)
for NeoEco's processing pattern class. OmniSequence 2.1.3 uses the
`grid.crafting.pattern` package that NeoEco 20.5.12 ships.
The `forge-neoeco-lightning` graph also runs Lightning Tech's CPU test with
both NeoEco CPU cases on the latest NeoEco, Lightning Tech and Thunderbolt
files. The separate NeoEco and Lightning Tech graphs remain controls. This
checks the [Forge startup conflict](https://github.com/cTux/ae2-crafting-time/issues/800).
The conflicting NeoEco 20.5.11 mixin is absent from the 20.5.12 JAR.

For [AE2 19.2.18 on NeoForge 1.21.1](https://github.com/cTux/ae2-crafting-time/issues/900),
the previous client used [Lightning Tech 2.1.3](https://www.curseforge.com/minecraft/mc-mods/ae2-lightning-tech/files/9374836)
and [Thunderbolt 2.0.4](https://www.curseforge.com/minecraft/mc-mods/thunderbolt-core/files/10133368).
Thunderbolt 2.0.0-beta.4 expects a CPU storage formatter that AE2 no longer has.
The newer release skips that hook when the method is missing. Update both mods
together because Lightning Tech 2.1.0-beta.5 requires a pre-release of Thunderbolt.

On NeoForge 1.21.1, Thunderbolt can dispatch AppliedE crafts outside AE2's
normal CPU loop. Core tracks the outputs Thunderbolt registers for the active
AE2 job. The split latest check runs AppliedE alongside ProjectCell, then
repeats the furnace craft with Thunderbolt to check both paths ([#796](https://github.com/cTux/ae2-crafting-time/issues/796)).

On NeoForge 1.21.1, [NeoEco 21.3.3](https://modrinth.com/mod/neoecoae/version/CJH2mG5B)
needs AE2 19.2.17+ and LDLib2 2.2.40+. Its exact dispatch method returns
`PlannerAmount`. Both 21.3.3 and 21.3.2 passed separate C9, FastPath and
AE2 Crafting Status checks with AE2 19.2.20 and LDLib2 2.2.53.
The FastPath check warms the worker first so all 64 planks arrive in one
completion interval. A cold worker can return the first four separately.
These checks leave full-client coexistence open.

For [NeoEco 21.3.2 on NeoForge 1.21.1](https://github.com/cTux/ae2-crafting-time/issues/893),
use [Lightning Tech 2.2.0-alpha](https://www.curseforge.com/minecraft/mc-mods/ae2-lightning-tech/files/10358663)
and [Thunderbolt 2.1.0-alpha](https://www.curseforge.com/minecraft/mc-mods/thunderbolt-core/files/10358614).
With this pair and AE2 19.2.20, each CPU returned one item and NeoEco
FastPath returned all 64 items in a batch.

The latest [Lightning Tech](https://www.curseforge.com/minecraft/mc-mods/ae2-lightning-tech/files/10649592) and [Thunderbolt](https://www.curseforge.com/minecraft/mc-mods/thunderbolt-core/files/10649494) pins passed the [focused Data checks](ae2-addon-integration/data-energistics.md#coexistence-with-lightning-tech).
The earlier Lightning Tech 2.2.0-alpha.3 and Thunderbolt 2.1.0-alpha.3 pair
worked without NeoEco. With NeoEco 21.3.2 installed, that combination failed
before the CPU tests. Thunderbolt 2.1.0-alpha.2 moved `createSession` to
the parent class, but NeoEco's mixin still looks for it directly on
`ThunderboltV2PlanningEngine`.

Run `-SplitConflicts` to check both CPUs and FastPath with the working
pair in the `neoeco-lightning` group. The separate Lightning Tech group
and the full latest client still use the latest files.

NeoEco CPU timing on NeoForge 26.1.2 needs a separate client. Both
[26.3.2](https://modrinth.com/mod/neoecoae/version/hhueomSg) and
[26.2.17](https://www.curseforge.com/minecraft/mc-mods/neo-eco-ae-extension/files/9623651)
require NeoForge 26.1.2.110+, AE2 26.1.13-beta+ and LDLib2 26.1.2.45+.
NeoEco remains a separate client. The December 30 check used 26.3.3 with AE2 26.1.15-beta.
Both files expose the CPU and output delivery classes under `crafting.execution`,
and Core checks the same `execution-lifecycle` contract as on 1.21.1.
The earlier focused client used NeoForge 26.1.2.130, AE2 26.1.16-beta,
GuideME 26.1.17-beta and LDLib2 26.1.2.53. Run `neoeco-cpu` for one furnace
and `neoeco-fastpath-cpu` for 64 birch planks on an ECO C9.
The driver compares the recorded amounts and durations after reopening the world.
See
[#783](https://github.com/cTux/ae2-crafting-time/issues/783) for the file checks
and [#960](https://github.com/cTux/ae2-crafting-time/issues/960) for the
26.1.2 adapter and in-game checks.

On NeoEco 26.3.2, LDLib2 can log `Expected field 'inventory' to contain value
of type COMPOUND, but got LIST` when you reopen a C9 world. NeoEco checks
the computation interface's `managed.fuzzyPlanningInventory.inventory` as a
compound before AE2 reads it as a list. Leave the saved list intact.
In the [#964 reload check](https://github.com/cTux/ae2-crafting-time/issues/964),
the warning appeared with and without Core and Time. Both copies kept the
same cell contents and provider patterns. The fuzzy planning inventory was empty.

The [December 30 addon checks](audits/addons-2026-12-30.md) cover the latest
files individually. Use `compatible_curseforge` for the checked JAR and
`latest_curseforge` for the latest client. Both override the Modrinth file.
The resolver still reads Modrinth for dependencies. Check both sources when
refreshing ExtendedAE, Applied Flux, BM Addon and Expanded AE. The Forge
Crafting Tree fork on Modrinth uses the newer tree layout API despite its
lower version number. The original CurseForge build uses the helper API.
On Forge, Time points Thunderbolt's two recipe lookups at the fork when it
finds the fork's summary and recipe methods. Thunderbolt still builds the
plan and Crafting Tree still writes its own packet ([#789](https://github.com/cTux/ae2-crafting-time/issues/789)).
OmniSequence 2.1.3 on Forge and 21.3.1.3 on NeoForge 1.21.1 both need
Applied Enhancements 1.2.0 or newer. The Forge client uses 1.2.4.

Crafting Time is optional on either side of a compatible AE2 connection. Both
sides need the mod for client-facing estimates, warnings and controls. A
server-only install still profiles crafts and keeps its saved history, but
clients without the mod see native AE2. A client-only install connects without
sending Crafting Time packets and shows native AE2 until it joins a supported
server. In singleplayer, the installed client and integrated server provide the
full feature set. Minecraft, loader, AE2 and other mod requirements still apply.

Chance output detection is experimental. It currently supports only one machine:
the Mekanism Precision Sawmill on Minecraft 1.20.1 Forge. Support may expand to
other machines later once their live recipe chances can be verified. Mekanism is
not required to load Crafting Time. The detector needs one direct Pattern
Provider target, one matching live recipe,
and an encoded secondary output with a verified probability. Other machines,
loaders, ambiguous recipes, and mixed producers keep the normal delayed
diagnostic; Crafting Time does not infer chance from missing output alone.
The Forge TestDriver has a focused `chance-output-status` case with the pinned
Mekanism graph; it exercises a real provider dispatch and controlled partial
return, then one powered native sawmill operation without an exact random-yield
assertion.

On Fabric 1.20.1, Mod Menu 7.2.2 or newer can open AE2 Crafting Time's
options screen from the mod list. Mod Menu is optional: the game and the local
client options file still load when it is absent. Forge and NeoForge use their
loader's Configure button instead.

Native Crafting Plan recurrence diagnostics use required AE2 planner, summary,
menu and renderer hooks on all four supported targets. They do not select or
extend optional Tree or requester screens. Forge and NeoForge append a
versioned server-to-client packet; Fabric sends it only when the recipient
advertises the recurrence channel. The native AE2 plan packet remains unchanged.
Qualification requires integrated `recurrent-plan` and `standard-plan-controls`
plus connected `recurrent-plan` with one client per target, all clients running
sequentially. NeoForge 1.21.1 also covers a greater-than-256-row plan. Recipient
boundary tests and dedicated replan/reconnect checks verify stale-plan isolation;
no simultaneous-player proof or recurrence runtime pass is recorded here yet.

Native Crafting Plan stored-variant diagnostics use the same required AE2 menu
and renderer paths, plus AE2's storage watcher, on all four targets. They add no
optional dependency and do not change separate Tree, requester, or running-job
screens. The TestDriver's `stored-variant-plan` leaf covers real damaged-item
exact/near keys and live storage transitions; qualification also requires
`standard-plan-controls`, `recurrent-plan`, and a marked loopback connected run
per target. This documents coverage requirements, not a recorded runtime pass.

Applied Enhancements 1.0.7 clears the native plan before starting long-range
calculation, including ordinary small orders. Recurrence reset accepts that
absent plan on all targets. AELIS may bypass native recurrence observation, so
its missing rows are not yet qualified for recurrence labels. Project Infinity
0.0.52 testing with OmniSequence 1.3.9 and 2.0.3-fix tracks these separately.

## ExtendedAE-Plus on 26.1.2 ([#784](https://github.com/cTux/ae2-crafting-time/issues/784))

[CurseForge 9006822](https://www.curseforge.com/minecraft/mc-mods/extendedae-plus/files/9006822)
and [Modrinth W9WXH7F7](https://modrinth.com/mod/xr109llC/version/W9WXH7F7)
ship the same 1.6.3 JAR (SHA-256 `4d507a80fb6c31bf8b42eba8e56127c206695d4211039704a397339b63dbc884`).
It requires Minecraft 26.1.2+, NeoForge 26.1.2.0+ and ExtendedAE on both sides.
It sets no ExtendedAE minimum. The focused test uses NeoForge 26.1.2.109,
AE2 26.1.10-beta and ExtendedAE 26.1-1.0.3-neoforge. Only the mirror connects
to the network. Its offline master holds the furnace pattern.

On 2026-12-27, the native AE2 `CraftingCPUCluster` dispatched and returned
one furnace through that mirror. The job finished once. The Crafting Plan
showed `500ms?` on the furnace row and total. The base-only run passed the
plan, tooltip and sort checks without Plus or ExtendedAE. This checks the
shared AE2 hooks in isolation. It doesn't qualify the full addon set.

| Focused dependency | SHA-256 |
| --- | --- |
| ExtendedAE | `736213242eaacecc481e3dc7d972317a6d1cd3c4e82a715dff3ec41537b22c1f` |
| AE2 | `8412a2208e56989b90e783e0a594c91a955ab8785d7d020fa4d8f342346110f2` |

## Applied Enhancements

The Forge 1.20.1 client pins Applied Enhancements 1.2.4-forge from
[CurseForge file 10441564](https://www.curseforge.com/minecraft/mc-mods/applied-enhancements/files/10441564),
checked December 30, 2026. The downloaded JAR declares
Forge 47.4.10+ and AE2 15.4.10 through 15.x, which includes the current Forge 47.4.32 and
AE2 15.4.12 pins. No production dependency is added.

The focused AELIS plan passed on 1.2.4 and 1.1.4 on December 30. I checked the
rows, totals, tooltip, badge backgrounds, filters and native fallback in
[#1098](https://github.com/cTux/ae2-crafting-time/issues/1098).

Focused `standard-plan-controls` and `running-status` passed on October 24 with
the 1.1.4 beta installed; all nine screenshots were manually reviewed. The
[verification record](applied-enhancements-ttc/verification.md) retains the source,
artifacts, timing and limits for [#754](https://github.com/cTux/ae2-crafting-time/issues/754).
Automatic AELIS planning was disabled for that initial baseline. The later
[enabled-AELIS verification](applied-enhancements-ttc/implementation-verification.md)
qualifies the custom table on 1.1.4 and addon-absent native controls. It does not
qualify real cyclic execution, every planner mode, the older AppliedE issue #420,
or coexistence with the complete addon graph. See the
[TTC column research](applied-enhancements-ttc/research.md) and
[#756](https://github.com/cTux/ae2-crafting-time/issues/756).

## Delayed resource icon qualification (planned)

[Connected resource fixtures #482](test-driver/connected-resource-fixtures/spec.md)
merged in [#484](https://github.com/cTux/ae2-crafting-time/pull/484).
Fixture-only PASS means real jobs, bounded
control and lifecycle evidence; production icon acceptance remains NOT_RUN.
Its approved expansion also requires sealed-source provisioning and cold/cache-hit
prewarm qualification for four native and two AppMek connected graphs. Exact
Java, loader and graph identities are defined in the
[fixture design](test-driver/connected-resource-fixtures/technical-design.md#provisioning-evidence-and-ownership).
The prerequisite PR records its fixture qualification; it does not establish
production icon coverage or change dependency minimums.

[Issue #376](https://github.com/cTux/ae2-crafting-time/issues/376) requires
`delayed-resource-icons` on all four native targets and `appmek-resource-icons`
on Forge 1.20.1 / NeoForge 1.21.1. These scenarios support ordinary production
acceptance mode and explicit `-ResourceFixtureOnly` prerequisite runs. The
[mode and evidence contract](provider-locate/resource-icons/technical-design.md#production-acceptance-on-the-existing-fixtures)
keeps fixture success separate from production and visual qualification; mode
availability does not establish a passing production campaign.
Existing `appmek-cpu` mounts oxygen storage and a native CPU;
it does not prove a delayed chemical output or a visible provider icon.

Use the [resource-icon matrix](provider-locate/resource-icons/implementation-plan.md#runtime-acceptance-matrix)
and [driver contract](test-driver/spec.md#delayed-resource-icon-scenarios-planned):
water/lava and item controls on all four compatible profiles, oxygen/hydrogen on
both integration profiles, Forge's driver-only bucketless
`ae2craftingtime_test_driver:resource_fixture_fluid`, base-only
absent-integration controls, and matching connected send/reconnect cases.
AppMek remains optional and gains no Fabric or 26.1.2 dependency. A driver-only
bucketless fixture adds no production resource, metadata requirement or mod.

Compile/API qualification covers AE2 15.0.10, 19.0.24 and 26.1.10-beta minimums.
At the documented research baseline the compatible runtime AE2 pins are 15.4.10
(Forge), 15.1.0 (Fabric), 19.2.18 (NeoForge 1.21.1) and 26.1.10-beta; AppMek pins
are 1.4.3 and 1.6.3 respectively. Re-read `scripts/run-client-versions.json` and
record exact artifacts before running. Verify the native typed serialization
and world renderer on each applicable API boundary, including AppMek 1.6.3 and
26.1.2 geometry submission. Source signatures and successful compilation do not
qualify texture, tint or resource-reload behavior. Keep results bound to the
tested artifact hashes and reviewed world captures; no runtime pass is claimed
by this prerequisite documentation and no dependency minimum changes here.

## Startup adapter selection

Optional hooks use one fixed startup choice per dependency. The first matching
API contract wins; older contracts stay packaged. Required AE2 hooks and all
loader dependency ranges are unchanged. A selected adapter is eligible for
application, not proof that its hooks have run. The immutable selection snapshot
is available through `IntegrationMixinPlugin.snapshot()`.

| Dependency | Adapter priority and target boundary |
| --- | --- |
| Applied Enhancements | Forge 1.20.1 uses `aelis-plan-114`. NeoForge 1.21.1 uses `aelis-plan-121` for the two tooltip sites in 1.2.1 or the shared material tooltip in 1.2.4. The plan switches control the TTC column and total. Unknown layouts keep the original table. See the [Forge verification](applied-enhancements-ttc/implementation-verification.md) and [NeoForge checks](https://github.com/cTux/ae2-crafting-time/issues/786). |
| Crafting Tree | `tree-layout`, then `tree-helper`; client only, pre-26 targets. Fabric retains its declaration but has no verified published Tree artifact. |
| NeoEco | Forge uses `external-cpu` for the 20.5 stable caller. Core checks the external binding on 20.5.9 through [20.5.13](https://modrinth.com/mod/neoecoae/version/LZNJlf3y). NeoEco 20.5.9 and 20.5.10 also support per-item TTC in the native Status grid and hover card. The older Forge contracts are `batched-long` on 20.4.2 and `pending-accounting` on 20.3.0. When NeoEco pages the CPU list, it controls CPU order and selection. Crafting Time requests estimates for the visible page. NeoForge 1.21.1 selects `grid-planner` for 21.3.3, `grid-long` for 21.3.2, `grid-lifecycle` for 21.3.1, `execution-lifecycle` for [21.2.0-beta4](https://modrinth.com/mod/neoecoae/version/c1xX1P0i) and `batched-int` for 21.1.1. Only 21.3.1 uses the separate exact output hook. [Forge 20.5 scope and verification](ae2-addon-integration/neoeco-forge-20-5/spec.md) · [Per-item Status TTC](ae2-addon-integration/neoeco-forge-20-5/status-item-ttc/spec.md). |
| AdvancedAE | `advanced-cpu-1201`, `advanced-cpu-1211`, or `advanced-cpu-26` by target; each bundles execution and saved-job hooks on both physical sides. |
| Lightning Tech | `time-wheel`; Forge and NeoForge 1.21.1, both physical sides. Its 26.1.2 native coverage does not imply a custom adapter. |
| ME Requester | `requester-screen` on all four prepared clients. The smoke scenario is `merequester-screen`. |

Raw class metadata is inspected before optional mixin application, without
initializing addon or Minecraft classes. Expected missing contracts skip the
whole family; unexpected read or bootstrap errors propagate. Selection is never
changed by later world, setting, or hook failures.

The retained [contract fixtures](../shared/src/test/resources/integration-contracts)
record released artifact URLs, SHA-512 hashes, and inspected member descriptors.
See [verification evidence](mod-automation-coverage.md#versioned-adapter-verification)
for the runtime acceptance state.

Pick the JAR that matches your Minecraft version and loader. Required versions,
optional integrations, development-client pins, and TestDriver coverage live here.
[Client and modpack coverage](mod-automation-coverage.md) records actual smoke
campaigns, client setup, exclusions, and the limits of those results.

The automated cross-target suite records every selected project in `coverage.json`:
direct UI, direct behavior, coexistence, tooling, or excluded with a reason.
Declared driver coverage is separate from each run's PASS/FAIL/NOT_RUN result.
`standard-ae2` adds plan/status input, real smelting, row states and output checks
to all four drivers. Its compact-hover leaf checks five server-owned item rates,
both native screens, full chat and option restoration on all four targets.
Declared suite sizes are 43 Forge, 26 Fabric, 46 NeoForge 1.21.1 and 32 NeoForge
26.1.2 leaves. Tree chat also verifies both full-rate fields and selected amount;
runtime results remain separate from these contracts. See [the suite specification](automated-ui-testing/spec.md).
Its CPU-list leaf additionally cycles both-list TTC sorting, binds input to
actual rendered CPU identities, and captures bounded full-list request coverage.

## Required dependencies

The table below describes the legacy Time 1.x JARs. For Time 2.0.0 and the
other split mods, see [the split requirements](mod-split/spec.md#what-players-install).

| Target jar | Required dependencies |
| --- | --- |
| `1.20.1 Forge` | Minecraft `[1.20.1,1.21)`, Forge `[47.1.3,)`, Applied Energistics 2 `[15.0.10,16.0.0)`; GuideME `[20.1.13,)` is required by split Guide and optional for legacy Time |
| `1.20.1 Fabric` | Minecraft `1.20.1`, Fabric Loader `>=0.14.21`, Fabric API `>=0.83.1`, Java `>=17`, Applied Energistics 2 `>=15.0.10 <16.0.0` |
| `1.21.1 NeoForge` | Minecraft `[1.21.1]`, NeoForge `[21.1.1,)`, Applied Energistics 2 `[19.0.24,20.0.0)`; GuideME `[21.1.0,)` is optional for the in-game guide |
| `26.1.2 NeoForge` | Minecraft `[26.1.2]`, NeoForge `[26.1.2.71,)`, Java `>=25`, Applied Energistics 2 `[26.1.10-beta,27.0.0)`; GuideME `[26.1.10-alpha,)` is optional for the in-game guide |

### Bundled MixinExtras

The Fabric and Forge 1.20.1 JARs and the NeoForge 1.21.1 JAR embed MixinExtras
`0.5.5`; NeoForge 26.1.2 uses its bundled `0.5.4` copy. Fabric keeps its own copy because
the supported Fabric Loader minimum, `0.14.21`, predates Loader's built-in
MixinExtras. Version `0.5.5` also prevents world-entry crashes when newer
Fabric Mixin versions compile `Redirect.at` as an array. Forge uses the
library's recommended Jar-in-Jar setup. NeoForge 1.21.1 also embeds the
NeoForge flavor through Jar-in-Jar because its `21.1.1` loader floor bundles
MixinExtras `0.3.5`, which lacks the `WrapMethod` API used by Plan and Status
renderers. The loader floor stays unchanged.

MixinExtras is intentionally not a separate player-installed dependency.
Externalizing it would mostly move the same bytes into another JAR and add a
missing-dependency failure point. The Fabric copy could be removed by raising
the minimum Fabric Loader version to `0.15.0`, but Forge 1.20.1 and NeoForge
1.21.1 would still bundle it. See the [MixinExtras setup instructions][mixinextras-setup].

## Dependency and integration matrix

Optional addons are not required to run AE2 Crafting Time. Declared optional
ranges have a minimum and no upper cap. Development-client pins make tests
repeatable; they do not freeze modpacks or guarantee future addon compatibility.

The four version columns record compatible development-client pins, with
focused-only and unpinned exceptions marked.
They are not minimum versions or a claim about the latest upstream release.
**Declared targets** and **Minimum version** describe loader metadata; `—` in
those columns means no separate optional dependency declaration is recorded.
It does not erase the native integration or development coverage in the row.
Required versions are listed above.

The prepared Fabric client disables Fabric's development-only mod shuffle so
initialization order matches a normal installed client. With random dev order,
ExtendedAE `1.20-1.0.2-fabric` can call AE2WTLib `15.2.1` before its universal
terminal item exists and crash in `WUTHandler.addTerminal`. This is a development
profile setting, not an upstream addon fix; all pinned addons remain installed.

`Yes (base)` means the Forge driver exercises the dependency in its base AE2
scenario; `Yes (scenario)` or a scenario name means a dedicated driver exists.
`No` means no driver for that target; `Not pinned` means declared support without
a compatible-client artifact; `—` in a target column means it is not part of that
target's recorded inventory. Driver availability is not a passing smoke result:
see the [campaign evidence and known visual failure](mod-automation-coverage.md).
AdvancedAE's Forge fixture verifies an enclosed Quantum Computer with an
Accelerator and Data Entangler, exact CPU submission, a fresh sample, and plan TTC.
It is development coverage, not a declared Forge dependency. Crafting Tree now has
a Forge `crafting-tree-screen` scenario for node badges, spacing, one copy of each
tooltip hint, and real details/reset input. The declared catalogue counts above
include the later native leaves; actual selected graphs and results are recorded
by each campaign.

Focused read-recovery scenarios cover Crafting Tree on Forge 1.20.1 and NeoForge
1.21.1, and ME Requester on all four targets. They require isolated addon
fixtures with a renamed read member, verify that the original screen remains
usable without TTC additions, and run `craft-lifecycle` afterward in the same
client process. These negative fixtures are not part of the compatible suite. The NeoEco fixture
mounts a native item cell and supplies its ingredients, but on NeoForge 1.21.1 it
is intended for explicit latest-graph diagnostics. NeoEco 21.1.1 is excluded
from that target's compatible client because its renderer can crash during an
asynchronous section rebuild ([#627](https://github.com/cTux/ae2-crafting-time/issues/627)).
For focused NeoEco 21.1.1 and 21.2.0-beta4 checks, use [LDLib2 2.2.8](https://modrinth.com/mod/B1CBVXHX/version/xmPYPfWU).
On 2.2.52, the beta's AsyncThreadDataMixin can't find the call it redirects.
Both older versions use the CPU's last crafting link to identify the job.
The compatible graph installs LDLib2 2.2.53 directly for Data Energistics
after removing NeoEco. OmniSequence 1.3.9-hotfix is excluded on NeoForge because
its CPUSelectionList.formatStorage injection fails under AE2 19.2.18.

For the isolated [OmniSequence 2.0.4 checks](https://github.com/cTux/ae2-crafting-time/issues/459),
use the compatible base with ExtendedAE and these exact files. Leave
Expanded AE and AppliedE out of both clients.

| Target | OmniSequence | Applied Enhancements | ExtendedAE | Library |
| --- | --- | --- | --- | --- |
| Forge 1.20.1 | [2.0.4](https://www.curseforge.com/minecraft/mc-mods/omnisequence-transfinite/files/8897660) | [1.0.8](https://www.curseforge.com/minecraft/mc-mods/applied-enhancements/files/8897651) | [1.4.18](https://modrinth.com/mod/JiOqfoFM/version/uq3lO4ER) | [LDLib 1.0.52](https://modrinth.com/mod/B1CBVXHX/version/NzNZILgs) |
| NeoForge 1.21.1 | [2.0.4](https://www.curseforge.com/minecraft/mc-mods/omnisequence-transfinite/files/8897655) | [1.0.8](https://www.curseforge.com/minecraft/mc-mods/applied-enhancements/files/8897671) | [2.2.35](https://modrinth.com/mod/JiOqfoFM/version/bC302UUP) | [LDLib2 2.2.40](https://modrinth.com/mod/B1CBVXHX/version/A8dTTrXo) |

Forge 2.0.4 requires Applied Enhancements below 1.1. Keep this pair
separate from the compatible client, which uses 1.2.4.

The NeoForge 1.21.1 client pairs JEI 19.76.1.484
with MezzConfig 0.7.6 and meets the Data Energistics minimum. Crafting Tree uses its CurseForge
1.21.1-1.1.1 artifact because Modrinth has only 1.0.1 for this target.
The [upstream origin-copy fix](https://github.com/DancingSnow0517/NeoECOAEExtension/commit/e9c4031eee32ea1d3a0dcedd431e7f80ff60418f)
is in a later lineage; the diagnostic fixture does not qualify its newer CPU API.
The [original failure](https://github.com/cTux/ae2-crafting-time/issues/627) and
[second failed campaign](https://github.com/cTux/ae2-crafting-time/issues/627#issuecomment-6128845981)
remain historical failures, not passing smoke evidence.
Fabric Crafting Tree has no available runtime artifact and is excluded from
issue #193's runtime acceptance by explicit user decision.

`no-channel-status` uses a real controller and normal-cable bottleneck on every
native target. It checks the provider node's power, boot and channel predicates,
then frees a physical channel and requires the real job to continue. The same
scenario directly selects an AdvancedAE CPU on Forge 1.20.1 and both NeoForge
targets when AdvancedAE status mode is enabled. Other provider overrides are
covered only when they execute AE2's observed provider activity guard.

`no-provider-status` is a focused native AE2 scenario on all four targets.
Its historical Forge 1.20.1 smoke checks real pattern/provider removal, bilingual
tooltips, recovery, redundant providers, and cancellation. New campaigns use
English only. The other target
drivers compile; this result does not claim their runtime smoke or a full
optional-mod graph run.

| Mod Name | 1.20.1-forge | 1.20.1-forge TestDriver | 1.20.1-fabric | 1.20.1-fabric TestDriver | 1.21.1-neoforge | 1.21.1-neoforge TestDriver | 26.1.2-neoforge | 26.1.2-neoforge TestDriver | Declared targets | Minimum version | Integration / limits | Project links / tracking issue |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Minecraft (required) | `1.20.1` | Yes (base) | `1.20.1` | Yes (base suite) | `1.21.1` | Yes (base suite) | `26.1.2` | Yes (base suite) | — | See required dependencies | Required runtime / base AE2 crafting. | — |
| Java (required) | `17` | Yes (base) | `17` | Yes (base suite) | `21` | Yes (base suite) | `25` | Yes (base suite) | — | See required dependencies | Required runtime / base AE2 crafting. | — |
| Forge (required) | `47.4.32` | Yes (base) | — | — | — | — | — | — | — | See required dependencies | Required runtime / base AE2 crafting. | — |
| Fabric Loader (required) | — | — | `0.20.1` | Yes (base suite) | — | — | — | — | — | See required dependencies | Required runtime / base AE2 crafting. | — |
| Fabric API (required) | — | — | `0.92.13+1.20.1` | Yes (base suite) | — | — | — | — | — | See required dependencies | Required runtime / base AE2 crafting. | — |
| NeoForge (required) | — | — | — | — | `21.1.269` | Yes (base suite) | `26.1.2.130` | Yes (base suite) | — | See required dependencies | Required runtime / base AE2 crafting. | — |
| Applied Energistics 2 (required) | `15.4.12` | Yes (`craft-plan`, `no-space-status`, `no-provider-status`) | `15.4.12` | Yes (`craft-plan`, `no-space-status`, `no-provider-status`) | `19.2.20` | Yes (`craft-plan`, `no-space-status`, `no-provider-status`) | `26.1.16-beta` | Yes (`craft-plan`, `no-space-status`, `no-provider-status`) | — | See required dependencies | Required runtime / base AE2 crafting. | — |
| GuideME (`guideme`; optional) | `20.1.15` | Yes (guide book) | AE2 bundled guide | Yes (guide book) | `21.1.22` | Yes (guide book) | `26.1.17-beta` | Yes (guide book) | `1.20.1 Forge`, `1.21.1 NeoForge`, `26.1.2 NeoForge` | Forge: `>=20.1.13`; 1.21.1: `>=21.1.0`; 26.1.2: `>=26.1.10-alpha` | Every target has the same craftable bilingual guide. On Forge and NeoForge, split Guide requires GuideME. Legacy Time uses it optionally; Fabric uses AE2 15.x's bundled guide renderer and declares no GuideME dependency. Without GuideME, legacy Time loads without the guide recipe. | [MR](https://modrinth.com/mod/guideme) / [#144](https://github.com/cTux/ae2-crafting-time/issues/144) / [#265](https://github.com/cTux/ae2-crafting-time/issues/265) / [#266](https://github.com/cTux/ae2-crafting-time/issues/266) |
| Applied Enhancements (`appliedenhancements`; optional UI adapter) | `1.2.4-forge` | Yes (`aelis-plan`) | — | — | `1.2.5` (latest) | Yes (`aelis-plan`) | — | — | — | — | Contract-selected client table TTC, partial totals, and native-view fallback. No loader requirement is added; old and unknown APIs keep upstream behavior. | [#756](https://github.com/cTux/ae2-crafting-time/issues/756) |
| ae2ct (Crafting Tree) (`ae2ct`; optional) | `1.20.1-1.1.1` | Yes (`crafting-tree-screen`) | Not pinned | No | `1.21.1-1.1.1` | Yes (`crafting-tree-screen`) | — | — | `1.20.1 Forge`, `1.20.1 Fabric`, `1.21.1 NeoForge` | `>=1.0.1` | TTC lines and details in AE2: Crafting Tree UI. Forge and NeoForge use the 1.1.1 helper. Forge also passed the 1.0.1 layout check ([#1091](https://github.com/cTux/ae2-crafting-time/issues/1091)). | [CF][ae2ct-cf] / [#69](https://github.com/cTux/ae2-crafting-time/issues/69) |
| Data Energistics (`data_energistics`; optional) | — | — | — | — | `3.4.7` | Yes (`data-energistics-trinity` and separate reload) | — | — | `1.21.1 NeoForge` | `>=3.3.5` | Native AE2 CPU profiling and Plan TTC through an installed Adaptive Pattern Provider and vanilla furnace. Requires AE2 19.2.18+, LDLib2 2.2.40+ and embedded Configuration 3.1.1-neoforge below 4; if installed, JEI needs 19.56.0.438+ and Crafting Tree needs 1.21.1-1.1.1+. The [Trinity worker adapter](data-energistics-trinity/spec.md) checks separate 3.3.5 and 3.4.7 worker contracts. See [#971](https://github.com/cTux/ae2-crafting-time/issues/971) for the focused 3.4.7 client. Other provider modes remain outside this check. Focused and 21-project combined Data lifecycle checks passed, with separate Lightning Tech and Plus/JEI controls. The older Lightning Tech and Thunderbolt betas rejected Data. Data 3.3.5 passed with Lightning Tech 2.1.3 and Thunderbolt 2.0.4. Data 3.4.7 passed with Lightning Tech 3.0.0-pre-alpha.1 and Thunderbolt 2.1.0 ([#742](https://github.com/cTux/ae2-crafting-time/issues/742)). The updated JEI client uses MezzConfig 0.7.6. With GuideME 21.1.19, nine English guide pages from Data 3.3.5 fail parsing. This is an addon resource limitation, and their in-game appearance has not been checked ([details](ae2-addon-integration/data-energistics.md#known-guide-page-limitation)). | [CF](https://www.curseforge.com/minecraft/mc-mods/data-energistics/files/9095664) / [#518](https://github.com/cTux/ae2-crafting-time/issues/518) |
| Applied Mekanistics (`appmek`; optional) | `1.4.3` | Yes (`appmek-cpu`) | — | — | `1.6.3` | Yes (`appmek-cpu`) | — | — | `1.20.1 Forge`, `1.21.1 NeoForge` | Forge: `>=1.4.3`; NeoForge: `>=1.6.2` | TTC profiling and Crafting Plan display for chemicals stored in the ME network through Applied Mekanistics' native AE2 key. | [CF][appmek-cf] / [MR][appmek-mr] / [#68](https://github.com/cTux/ae2-crafting-time/issues/68) |
| AdvancedAE (`advanced_ae`; optional) | `1.3.6-1.20.1` | Yes (scenario) | — | — | `1.6.12-1.21.1` | Yes (`advancedae-cpu`) | `26.1.7` | Yes (`advancedae-cpu`) | `1.21.1 NeoForge`, `26.1.2 NeoForge` | 1.21.1: `>=1.6.11`; 26.1.2: `>=26.1.7` | TTC profiling for AdvancedAE crafting CPUs, including the Quantum Computer. | [CF][advancedae-cf] / [MR][advancedae-mr] / [#67](https://github.com/cTux/ae2-crafting-time/issues/67) |
| ME Requester (`merequester`; optional) | `1.20.1-1.2.1+forge` | Yes (`merequester-screen`) | `1.20.1-1.1.4+fabric` | Yes (`merequester-screen`) | `1.21.1-1.5.1+neoforge` | Yes (`merequester-screen`) | `26.1.2-1.5.2+neoforge` | Yes (`merequester-screen`) | `1.20.1 Forge`, `1.20.1 Fabric`, `1.21.1 NeoForge`, `26.1.2 NeoForge` | Forge/Fabric: `>=1.20.1`; 1.21.1: `>=1.21.1`; 26.1.2: `>=26.1.2-1.5.1` | TTC row labels below the amount fields, beside a shortened status bar, plus header total hints. The Forge layout check includes item-slot bounds. A focused Forge smoke and the refreshed diamond-request screenshot confirm the icon overlap is fixed. | [CF][merequester-cf] / [MR][merequester-mr] / [#70](https://github.com/cTux/ae2-crafting-time/issues/70) / [#197](https://github.com/cTux/ae2-crafting-time/issues/197) |
| NeoEco AE (`neoecoae`; optional) | `20.5.13` | Yes (scenario) | — | — | `21.3.3` | Focused C9 and FastPath checks ([#1125](https://github.com/cTux/ae2-crafting-time/issues/1125)) | `26.3.3` | Focused C9 and FastPath scenarios ([#960](https://github.com/cTux/ae2-crafting-time/issues/960)) | `1.20.1 Forge`, `1.21.1 NeoForge` | Forge: `>=20.3.0`; NeoForge: `>=21.1.1` | TTC profiling for C-series ECO crafting CPUs, including normal and FastPath dispatch. Legacy custom CPU timing uses the saved world's game time for events and delayed checks ([#752](https://github.com/cTux/ae2-crafting-time/issues/752)). Version 20.4.2 passed the Project Infinity update graph's CPU smoke with LightningTech and Thunderbolt installed; results for other dependency graphs can differ. NeoForge 1.21.1 checks 21.3.3 separately from the full client after the renderer crash in 21.1.1. The focused run checks the grid execution API under [#457](https://github.com/cTux/ae2-crafting-time/issues/457). | [CF][neoecoae-cf] / [MR][neoecoae-mr] / [#66](https://github.com/cTux/ae2-crafting-time/issues/66) / [#627](https://github.com/cTux/ae2-crafting-time/issues/627) |
| AE2 Lightning Tech (`ae2lt`; optional) | `3.0.0-pre-alpha.1` | Yes (scenario) | — | — | `3.0.0-pre-alpha.1` | Yes (`lightningtech-cpu`) | `3.0.0-pre-alpha.1+26.1.2` | Yes (`lightningtech-cpu`) | `1.20.1 Forge`, `1.21.1 NeoForge` | `>=2.1.0-beta.2` | TTC profiling for Tianshu time-wheel crafting CPUs on 1.20.1/1.21.1 uses the saved world's game time for events and delayed checks ([#752](https://github.com/cTux/ae2-crafting-time/issues/752)). Runtime smoke pins use CurseForge because the former Modrinth project is no longer available. The earlier 26.1.2 alpha had no Tianshu CPU. Its smoke case verified real crafting through its overloaded pattern provider and a native AE2 CPU. | [CF][ae2lt-cf] / [#72](https://github.com/cTux/ae2-crafting-time/issues/72) |
| OmniSequence: Transfinite (`molecularmanipulator`; optional) | `2.1.3-forge` | Yes (scenario) | — | — | `21.3.1.3` | Excluded; latest diagnostic only (`omnisequence-cpu`) | — | — | `1.20.1 Forge`, `1.21.1 NeoForge` | Forge: `>=1.3.8-hotfix-forge`; NeoForge: `>=1.3.9-hotfix` | TTC profiling for Omni-Computation Core crafting CPUs through AE2's native execution path. NeoForge 1.3.9-hotfix fails its UI injection with AE2 19.2.18; 21.3.1.3 passed separately with Applied Enhancements 1.2.5. Coexistence with Expanded AE remains open ([#459](https://github.com/cTux/ae2-crafting-time/issues/459)). Forge 2.1.3 passed alone and with NeoEco 20.5.13 ([#1099](https://github.com/cTux/ae2-crafting-time/issues/1099)). | [CF][omnisequence-cf] / [#71](https://github.com/cTux/ae2-crafting-time/issues/71) |
| ExtendedAE (optional) | `1.20-1.4.22-forge` | Yes (scenario) | `1.20-1.0.2-fabric` | Yes (`extendedae-cpu`) | `1.21-2.2.44-neoforge` | Yes (`extendedae-cpu`) | `26.1-1.1.3-neoforge` | Yes (`extendedae-cpu`) | — | — | Assembler/provider integration through AE2 UI and execution paths; Forge and Fabric drivers available. | [CF][extendedae-cf] / [#73](https://github.com/cTux/ae2-crafting-time/issues/73) |
| ExtendedAE-Plus (`extendedae_plus`; optional) | `1.6.4` | Yes (scenario) | — | — | `1.6.4.2` | Yes (`extendedae-plus-cpu`) | `1.6.3` | Yes (`extendedae-plus-cpu`, [#784](https://github.com/cTux/ae2-crafting-time/issues/784)) | `1.20.1 Forge`, `1.21.1 NeoForge`, `26.1.2 NeoForge` | Forge: `>=1.5.5`; 1.21.1: `>=1.6.2`; 26.1.2: `>=1.6.3` | TTC profiling and UI coexistence with ExtendedAE-Plus crafting changes. The earlier 1.21.1 NeoForge client used 1.6.3 with JEI 19.56. | [CF][extendedaeplus-cf] / [MR][extendedaeplus-mr] / [#74](https://github.com/cTux/ae2-crafting-time/issues/74) |
| BM Addon (`bmaddon`; optional) | `1.0.5` | Yes (`bmaddon-cpu`) | — | — | `1.0.5` | Yes (`bmaddon-cpu`) | `1.0.5` | Yes (`bmaddon-cpu`) | `1.20.1 Forge`, `1.21.1 NeoForge`, `26.1.2 NeoForge` | Forge: `>=1.0.4`; 1.21.1: `>=1.21.1-beta1`; 26.1.2: `>=1.0.2` | TTC profiling and Crafting Plan display for crafts handled by the Blood Assembler. | [CF][bmaddon-cf] / [MR][bmaddon-mr] / [#75](https://github.com/cTux/ae2-crafting-time/issues/75) |
| Crazy AE2 Addons (`crazyae2addons`; optional) | `3.2.5` | Yes (`crazyae2addons-cpu`) | — | — | — | — | — | — | `1.20.1 Forge` | `>=2.6.2` | The focused 3.2.5 client includes LDLib and AE2 Wireless Terminals. TTC profiling and Crafting Plan display with Crazy AE2 Addons CPU priorities. Provider dispatch uses a composable wrapper so Crazy AE2 Addons keeps its CPU bookkeeping. The CPU list correction now uses Crafting Time's shared AE2 render/input seam instead of an addon-specific mixin; exact-pack verification remains tracked in #421. | [CF][crazyae2-cf] / [MR][crazyae2-mr] / [#76](https://github.com/cTux/ae2-crafting-time/issues/76) / [#316](https://github.com/cTux/ae2-crafting-time/issues/316) / [#421](https://github.com/cTux/ae2-crafting-time/issues/421) |
| AE2 WCWT (`wcwt`; optional) | `1.20.1.12` | Yes (`ae2wcwt-terminal`) | — | — | `1.4.1` | Yes (`ae2wcwt-terminal`) | `26.1.2-0.0.2` | Latest only ([#1165](https://github.com/cTux/ae2-crafting-time/issues/1165)). WCWT reads a missing Curios field on player tick with AE2 26.1.15-beta and 26.1.16-beta. | `1.20.1 Forge`, `1.21.1 NeoForge`, `26.1.2 NeoForge` | Forge: `>=1.20.1.7-hotfix`; 1.21.1: `>=1.3.8`; 26.1.2: `>=26.1.2-0.0.2` | One-item TTC in craftable entries of the wireless comprehensive work terminal. Crafting still uses AE2's normal CPU detection and Crafting Plan. | [CF][ae2wcwt-cf] / [MR][ae2wcwt-mr] / [#77](https://github.com/cTux/ae2-crafting-time/issues/77) |
| AE2 Wireless Terminals (`ae2wtlib`; optional) | `15.3.3-forge` | Yes (`ae2wtlib-terminal`) | `15.2.1-fabric` | Yes (`ae2wtlib-terminal`) | `19.6.1` | Yes (`ae2wtlib-terminal`) | `26.1.4-beta` | Yes (`ae2wtlib-terminal`) | All supported targets | 1.20.1 Forge: `>=15.3.3`; Fabric: `>=15.2.1`; 1.21.1: `>=19.5.1`; 26.1.2: `>=26.1.1-beta` | One-item TTC in craftable entries of its wireless crafting terminal. Crafting still uses AE2's normal CPU detection and Crafting Plan. | [CF][wireless-cf] / [MR][wireless-mr] / [#78](https://github.com/cTux/ae2-crafting-time/issues/78) |
| MEGA Cells (`megacells`; optional) | `forge-2.4.6` | Yes (`megacells-cpu`) | `fabric-2.4.6` | Yes (`megacells-cpu`) | `4.11.0` | Yes (`megacells-cpu`) | — | — | `1.20.1 Forge`, `1.20.1 Fabric`, `1.21.1 NeoForge` | Forge/Fabric: `>=2.4.6`; NeoForge: `>=4.11.0` | TTC profiling and Crafting Plan display for MEGA crafting CPUs through AE2's native execution path. | [CF][megacells-cf] / [MR][megacells-mr] / [#79](https://github.com/cTux/ae2-crafting-time/issues/79) |
| OMNI Cells (`ae2omnicells`; optional) | `1.1.8-1.20.1-forge` | Yes (`omnicells-cpu`) | — | — | `1.1.8-1.21.1-neoforge` | Yes (`omnicells-cpu`) | `1.1.8-26.1.2-neoforge` | Yes (`omnicells-cpu`) | `1.20.1 Forge`, `1.21.1 NeoForge`, `26.1.2 NeoForge` | 1.20.1/1.21.1: `>=1.1.6`; 26.1.2: `>=1.1.7` | TTC profiling and Crafting Plan display for OMNI crafting CPUs through AE2's native execution path. | [CF][omnicells-cf] / [#80](https://github.com/cTux/ae2-crafting-time/issues/80) |
| ProjectCell (`projectcell`; optional) | `1.0.1` | Yes (`projectcell-cpu`) | — | — | `1.0.3` | Yes (`projectcell-cpu`) | — | — | `1.20.1 Forge`, `1.21.1 NeoForge` | `>=1.0.0` | TTC profiling and Crafting Plan display when ProjectCell supplies ingredients from ProjectE EMC through AE2's native storage and crafting paths. | [CF][projectcell-cf] / [MR][projectcell-mr] / [#81](https://github.com/cTux/ae2-crafting-time/issues/81) |
| AppliedE / AppliedE TPS Fix (`appliede`; optional) | `0.14.3-fix3` | Yes (`appliede-cpu`) | — | — | `1.0.8-beta` | Yes (`appliede-cpu`) | — | — | `1.20.1 Forge`, `1.21.1 NeoForge` | Forge: `>=0.14.0`; NeoForge: `>=1.0.0-beta` | TTC profiling and Crafting Plan display when AppliedE supplies ingredients from ProjectE EMC through AE2's native key and crafting paths. Install either AppliedE or its TPS Fix fork, not both. | [CF][appliede-cf] / [MR][appliede-mr] / [#82](https://github.com/cTux/ae2-crafting-time/issues/82) |
| Applied Flux (`appflux`; optional) | `1.20-1.4.1-forge` | Yes (`appflux-cpu`) | — | — | `1.21-2.2.1-neoforge` | Yes (`appflux-cpu`) | `26.1-1.1.2-neoforge` | Yes (`appflux-cpu`) | `1.20.1 Forge`, `1.21.1 NeoForge`, `26.1.2 NeoForge` | 1.20.1: `>=1.20-1.3.7-forge`; 1.21.1: `>=1.21-2.1.4-neoforge`; 26.1.2: `>=26.1-1.0.1-neoforge` | TTC profiling and Crafting Plan display for FE stored in the ME network through Applied Flux's native AE2 energy key. | [CF][appliedflux-cf] / [MR][appliedflux-mr] / [#83](https://github.com/cTux/ae2-crafting-time/issues/83) |
| Modern AE2 Additions (`mae2`; optional) | `2.1.0` | Yes (`modern-ae2-additions-cpu`) | — | — | — | — | — | — | `1.20.1 Forge` | `>=1.1.0` | TTC profiling and Crafting Plan display for CPUs using Modern AE2 Additions dense co-processors through AE2's native crafting path. | [CF][modernae2-cf] / [MR][modernae2-mr] / [#84](https://github.com/cTux/ae2-crafting-time/issues/84) |
| AE2 Import Export Card (`ae2insertexportcard` / `ae2importexportcard`; optional) | `1.20.1-1.3.0` | Yes (`ae2importexportcard-terminal`) | — | — | `1.21.1-1.9.1` | Yes (`ae2importexportcard-terminal`) | `26.1.2-2.3.1` | Yes (`ae2importexportcard-terminal`) | — | — | Terminal/card integration with direct one-item TTC tooltips; Forge driver available. | [CF][ae2iec-cf] / [MR][ae2iec-mr] / [#85](https://github.com/cTux/ae2-crafting-time/issues/85) |
| AE2 Network Analyser (`ae2netanalyser`; optional) | `1.20-1.0.6-forge` | Yes (`ae2networkanalyser-screen`) | `1.20-1.0.1-fabric` | Yes (`ae2networkanalyser-screen`) | `1.21-2.1.6-neoforge` | Yes (`ae2networkanalyser-screen`) | `26.1-1.0.1-neoforge` | Yes (`ae2networkanalyser-screen`) | — | — | The analyser screen uses its own network data and needs no TTC hook. | [CF][ae2na-cf] / [#86](https://github.com/cTux/ae2-crafting-time/issues/86) |
| AEInfinityBooster (`aeinfinitybooster`; optional) | `2.1.2+forge-1.20.1` | Yes (`aeinfinitybooster-terminal`) | — | — | `2.1.2+neoforge-1.21.1` | Yes (`aeinfinitybooster-terminal`) | `2.1.2+neoforge-26.1.2` | Yes (`aeinfinitybooster-terminal`) | — | — | Wireless range compatibility through AE2's normal Crafting Plan; no extra TTC hook. | [CF][aeinfinity-cf] / [MR][aeinfinity-mr] / [#87](https://github.com/cTux/ae2-crafting-time/issues/87) |
| Applied Botanics (original) (`appbot`; optional) | `1.5.2` | Yes (`appbot-cpu`: native mana storage + item craft) | `1.5.2` | Yes (`appbot-cpu`) | Not pinned | No | — | — | `1.20.1 Forge`, `1.20.1 Fabric`, `1.21.1 NeoForge` | 1.20.1: `>=1.5.0`; 1.21.1: `>=1.6.0-alpha.3` | Raw mana amounts and mana unit labels through its native AE2 key. Existing milli-pool histories are converted on load. NeoForge alpha is not runtime-pinned or smoke-verified. | [MR](https://modrinth.com/mod/applied-botanics) |
| Applied Botanics (Fork; alternative `appbot`) | `1.5.2` | Yes (`appbot-fork-cpu`: native mana storage + item craft) | — | — | — | — | — | — | — | — | Alternative `appbot` artifact using the same native mana integration; install either the original or fork. | [CF][appliedbotanics-cf] / [#88](https://github.com/cTux/ae2-crafting-time/issues/88) |
| Advanced Peripherals (`advancedperipherals`; optional) | `1.20.1-0.7.48r` | Yes (`advancedperipherals-cpu`: real ME Bridge API) | — | — | `1.21.1-0.8.3a` | Yes (`advancedperipherals-cpu`) | — | — | — | — | ME Bridge submits through AE2's native crafting service; Forge driver uses a real attached CC:Tweaked computer. No ComputerCraft TTC API or display. | [CF][advancedperipherals-cf] / [MR][advancedperipherals-mr] / [#89](https://github.com/cTux/ae2-crafting-time/issues/89) |
| AE2 Things (`ae2things`; original Fabric / Forge port; optional) | `1.2.1` | Yes (`ae2things-cpu`: real DISK storage craft) | `1.3.2` | Yes (`ae2things-cpu`) | `1.4.2-beta` | Yes (`ae2things-cpu`) | — | — | — | — | Both 1.20.1 clients and NeoForge 1.21.1 craft with ingredients from a real DISK. No TTC overlays for Fabric-only machine UIs. | [MR][ae2things-mr] / [Forge port](https://www.curseforge.com/minecraft/mc-mods/ae2-things-forge) |
| Expanded AE (`expandedae`; optional) | `1.4.3` (focused only) | Plan controls | — | — | `2.1.4` (focused only) | Plan controls | — | — | — | — | Crafting Plan sorting, tooltip, details and reset. Keep separate from OmniSequence. The checks did not exercise the addon accelerator. | [CF][expandedae-cf] / [MR][expandedae-mr] |

## Compatibility boundaries

### Known conflicts

- **Crazy AE2 Addons `2.6.2` overrides Crafting Time's CPU-list TTC order on
  Forge 1.20.1.** Its client mixin sorts the list again by priority, name, and
  serial immediately before slicing visible cards, then supplies the same raw
  order from a cancellable hit-test hook. Project Infinity 0.0.52.0 reproduced
  the mismatch with AE2 15.4.10. Profiling and Crafting Plan integration remain
  available. A shared AE2-method correction replaces the failed addon-specific
  checkpoint adapter, but CPU-list ordering and input compatibility remain
  pending exact-pack verification in
  [#421](https://github.com/cTux/ae2-crafting-time/issues/421).

- **AE Crafting Tracker `0.2.2` conflicts with AE2 Crafting Time `1.2.2`
  on NeoForge 1.21.1.** Both mods redirect the same provider `isBusy()` and
  `pushPattern()` calls in standard AE2 and AdvancedAE crafting logic. When
  installed together, mixin application can fail and crash the server. Do not
  install these versions together until [#295](https://github.com/cTux/ae2-crafting-time/issues/295)
  is resolved.

The AdvancedAE hook also ships on Forge 1.20.1. Its table entry lists only
loader-declared dependencies; Forge currently has no optional AdvancedAE
dependency declaration. Runtime diagnostics report the packaged hook separately.

- `NO PROVIDER` observes the standard AE2 dispatch lookup on all four targets
  and AdvancedAE's equivalent lookup on Forge 1.20.1 and both NeoForge targets.
  The verified AdvancedAE artifacts are `1.3.6-1.20.1`, CurseForge file `7849217`,
  and `26.1.7`. Other custom dispatch engines are not claimed by this diagnostic.
  This source/bytecode verification does not add a live UI-smoke result.

- Lightning Tech `1.0.1alpha-26.1.2neoforge` uses `@OnlyIn`, which triggers a
  NeoForge development warning screen. The 26.1.2 client runs use NeoForge's
  `neoforge.warnings.onlyin.hide` option to skip that screen while keeping the
  diagnostics in the log. This does not fix Lightning Tech's annotations or
  change the server run; the reported client log ended with a normal shutdown.
- Applied Mekanistics has Forge/NeoForge releases for these targets. Applied
  Flux has no stable Fabric 1.20.1 release. Neither is declared for Fabric.
- Applied Botanics original and fork share `appbot`, its version, and mana key;
  install one, not both. Both use raw mana and Botania 455 on Forge 1.20.1.
  The fork has no recorded Fabric, NeoForge 1.21.1, or 26.1.2 artifact.
  Original 1.21.1 support starts at `1.6.0-alpha.3` and requires Botania
  `454-SNAPSHOT` (`vazkii.botania:botania-neoforge-1.21.1:454-20260621.181850-47`),
  with no matching published Modrinth release. No original 26.1.2 artifact is
  recorded. The Forge driver covers native mana storage plus normal item
  crafting, not a mana-generation recipe.
- AppliedE and AppliedE TPS Fix are alternative artifacts: install one, not both.
  The NeoForge 1.21.1 client pins AppliedE [1.0.8-beta](https://modrinth.com/mod/SyKS54UY/version/R5MXisky): ExtendedAE
  `1.21-2.2.35-neoforge` expects `LEARNING_CARD` to be a `DeferredItem`, while
  AppliedE `1.0.0-beta` exposes a `Supplier` and crashes during common setup.
  `1.0.1-beta` is the first release with the matching field type. This client
  constraint does not raise AE2 Crafting Time's standalone AppliedE minimum.
  For a focused `appliede-cpu` run, pass `-ProjectId @('SyKS54UY', '226410')`
  to `run-ui-smoke-matrix.ps1` from PowerShell. This includes ProjectE
  1.21.1-PE1.1.0 even though the AppliedE listing omits it. The published JAR
  requires ProjectE. Keep the [coexistence check](https://github.com/cTux/ae2-crafting-time/issues/420) separate.
- ExtendedAE-Plus needs ExtendedAE. Focused Forge 1.20.1 and NeoForge 1.21.1
  compatible development runs install the pinned ExtendedAE prerequisite even when the
  addon's Modrinth version omits that dependency. Forge ExtendedAE-Plus now uses 1.6.4. The isolated Forge 1.6.2 focused CPU run also passed after
  the test fixture supplied a native CPU; this does not promote that version or
  qualify the full addon graph. See [#461](https://github.com/cTux/ae2-crafting-time/issues/461).
- AEInfinityBooster uses AE2's normal Crafting Plan. The [Fabric 1.20.1 release
  (2.1.2)](https://www.curseforge.com/minecraft/mc-mods/aeinfinitybooster/files/9483357)
  requires AE2 15.4.0 or newer and Cloth Config 11.1.0 or newer. The booster remains a separate CurseForge check on Fabric.
  A focused run with AE2 15.4.12 and Cloth Config 11.1.136 passed the extended
  range and Crafting Status checks. The booster uses AE2's own screens, so
  startup reports `no_owned_adapter`. See [#785](https://github.com/cTux/ae2-crafting-time/issues/785).
- Advanced Peripherals has no recorded Fabric
  1.20.1 or NeoForge 26.1.2 release; NeoForge 1.21.1 uses an alpha.
- AE2 Things uses the original Fabric release and a separate Forge/NeoForge
  port. The latter has no old Inscriber or Crystal Growth Chamber. NeoForge
  [1.4.2-beta](https://www.curseforge.com/minecraft/mc-mods/ae2-things-forge/files/5637783) passed the DISK craft on December 30 ([#1094](https://github.com/cTux/ae2-crafting-time/issues/1094)). No 26.1.2 artifact is recorded.
- Expanded AE has no recorded Fabric 1.20.1 or NeoForge 26.1.2 artifact. Its
  Applied Flux/OmniSequence conflict excludes it from the full compatible set;
  the [focused checks](audits/addons-2026-12-30.md) list the extra prerequisites.
- WCWT, AE2 Wireless Terminals, and Import Export Card label one-item estimates
  `TTC: ~1s` or `TTC: No data yet`, after AE2's amount, craftability, and advanced
  details. Other mods may append content afterward. Compact row badges retain
  their existing text.

## Integration approach

Start with AE2's CPU, key, and UI contracts. Add addon-specific code only when
source inspection proves that an addon bypasses them. Reuse `ClientStats`,
`TimeEstimate`, and `AeKeyAmounts`; add a compile-time dependency only when AE2
APIs or an optional string-target mixin cannot reach the screen or key type.

| Path | What it covers | Boundary |
| --- | --- | --- |
| Native CPU execution | `CraftingCpuLogicMixin`, including OmniSequence and other addons inheriting its methods | An override bypasses only the method it replaces. Provider observation uses the selected iterator, so it doesn't compete with OmniSequence's provider lookup wrapper. AdvancedAE uses the same observation point. Forge suspension runs at priority 2100, before NeoEco's priority-2000 native CPU FastPath dispatch. |
| Custom CPU adapter | AdvancedAE, NeoEco, and LightningTech call `ProfilerBridge` at dispatch, insertion, finish, and capacity points | Use a small optional `@Pseudo` mixin for custom execution. NeoEco uses `cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic` on older versions and the grid CPU, lifecycle events and output delivery hooks on 21.3.1. LightningTech uses `com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic`. |
| Native resource key | `AeKeyAmounts` normalizes `AEKey` through `getAmountPerUnit()` | Verify each key type; use `AEKeyType`, not addon class checks. Preserve raw-mana precision. |
| Existing AE2 UI hooks | Craft-confirm and crafting-status renderers and screens inheriting their hooked methods | `AbstractTableRendererMixin` only decorates TTC lines; inheritance alone does not prove every screen path is covered. |
| Bespoke UI hook | Crafting Tree, ME Requester, WCWT, Wireless Terminals, and Import Export Card | Add an optional screen-specific mixin only where the shared UI path does not reach. Advanced Peripherals uses native submission and needs no extra TTC API. |
| Planned service observation | A proof-of-coverage spike may observe `CraftingService.submitJob`, `getCpus`, and busy-state changes | Only covers exposed CPUs and job lifecycle; cannot produce output-throughput samples. A shared `AEBaseScreen` hook also remains conditional on one usable common method. |

Automatic `ICraftingCPU` discovery and a Mixin plugin do not replace execution
adapters: the interface exposes status, capacity, and cancellation, not dispatch
and accepted-output events. `getGrid()` and `getLevel()` are concrete CPU methods;
check the supplying addon class before using them in an adapter.

The [addon integration spec](ae2-addon-integration/spec.md),
[technical design](ae2-addon-integration/technical-design.md), and
[implementation plan](ae2-addon-integration/implementation-plan.md) retain the
full requirements and rollout. Tracking issues in the matrix identify that work;
they do not claim a current issue state.

## Build tools and sources

Build the 1.20.1 modules with Java 17, 1.21.1 NeoForge with Java 21, and
26.1.2 NeoForge with Java 25.

Declared support comes from [the release matrix](../scripts/release-matrix.json)
and loader metadata. Client pins come from
[run-client-versions.json](../scripts/run-client-versions.json); scenarios live in
[the Forge test driver](../ae2-crafting-time/1.20.1-forge/src/testDriver).

[advancedae-cf]: https://www.curseforge.com/minecraft/mc-mods/advancedae
[advancedae-mr]: https://modrinth.com/mod/advancedae
[neoecoae-cf]: https://www.curseforge.com/minecraft/mc-mods/neo-eco-ae-extension
[neoecoae-mr]: https://modrinth.com/mod/neoecoae
[omnisequence-cf]: https://www.curseforge.com/minecraft/mc-mods/omnisequence-transfinite
[ae2lt-cf]: https://www.curseforge.com/minecraft/mc-mods/ae2-lightning-tech
[ae2lt-mr]: https://modrinth.com/mod/ae2-lightning-tech
[extendedae-cf]: https://www.curseforge.com/minecraft/mc-mods/ex-pattern-provider
[extendedaeplus-cf]: https://www.curseforge.com/minecraft/mc-mods/extendedae-plus
[extendedaeplus-mr]: https://modrinth.com/mod/extendedae-plus
[bmaddon-cf]: https://www.curseforge.com/minecraft/mc-mods/bmaddon
[bmaddon-mr]: https://modrinth.com/mod/bmaddon
[crazyae2-cf]: https://www.curseforge.com/minecraft/mc-mods/crazy-ae2-addons
[crazyae2-mr]: https://modrinth.com/mod/crazy-ae2-addons
[ae2wcwt-cf]: https://www.curseforge.com/minecraft/mc-mods/ae2-wcwt
[ae2wcwt-mr]: https://modrinth.com/mod/ae2-wcwt
[wireless-cf]: https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2-wireless-terminals
[wireless-mr]: https://modrinth.com/mod/applied-energistics-2-wireless-terminals
[megacells-cf]: https://www.curseforge.com/minecraft/mc-mods/mega-cells
[megacells-mr]: https://modrinth.com/mod/mega
[omnicells-cf]: https://www.curseforge.com/minecraft/mc-mods/omni-cells
[projectcell-cf]: https://www.curseforge.com/minecraft/mc-mods/projectcell
[projectcell-mr]: https://modrinth.com/mod/projectcell
[appliede-cf]: https://www.curseforge.com/minecraft/mc-mods/appliede-tps-fix
[appliede-mr]: https://modrinth.com/mod/appliede
[appliedflux-cf]: https://www.curseforge.com/minecraft/mc-mods/applied-flux
[appliedflux-mr]: https://modrinth.com/mod/applied-flux
[modernae2-cf]: https://www.curseforge.com/minecraft/mc-mods/modern-ae2-additions
[modernae2-mr]: https://modrinth.com/mod/modern-ae2-additions
[appmek-cf]: https://www.curseforge.com/minecraft/mc-mods/applied-mekanistics
[appmek-mr]: https://modrinth.com/mod/applied-mekanistics
[ae2ct-cf]: https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-tree
[merequester-cf]: https://www.curseforge.com/minecraft/mc-mods/merequester
[merequester-mr]: https://modrinth.com/mod/merequester
[ae2iec-cf]: https://www.curseforge.com/minecraft/mc-mods/ae2-import-export-card
[ae2iec-mr]: https://modrinth.com/mod/ae2-import-export-card
[ae2na-cf]: https://www.curseforge.com/minecraft/mc-mods/ae2-network-analyser
[aeinfinity-cf]: https://www.curseforge.com/minecraft/mc-mods/aeinfinitybooster
[aeinfinity-mr]: https://modrinth.com/mod/aeinfinitybooster
[appliedbotanics-cf]: https://www.curseforge.com/minecraft/mc-mods/applied-botanics-fork
[advancedperipherals-cf]: https://www.curseforge.com/minecraft/mc-mods/advancedperipherals
[advancedperipherals-mr]: https://modrinth.com/mod/advancedperipherals
[ae2things-mr]: https://modrinth.com/mod/ae2things
[expandedae-cf]: https://www.curseforge.com/minecraft/mc-mods/expanded-ae
[expandedae-mr]: https://modrinth.com/mod/expanded-ae
[mixinextras-setup]: https://github.com/LlamaLad7/MixinExtras/blob/master/README.MD#setup

The native AE2 and supported AdvancedAE dispatch hooks now share the NO PROVIDER /
NO POWER status transport. NO POWER observes only the real simulated AE network
energy extraction. All four prepared compatible suites include both native
status scenarios; their results apply only to the actual tested artifacts.

## Running-job TTC after restart

Native AE2 CPUs on all four prepared clients and the supported AdvancedAE CPU on
Forge 1.20.1 and NeoForge 1.21.1/26.1.2 carry a bounded, optional remaining-job
graph in their saved job. NeoEco and AE2 Lightning Tech time-wheel CPUs use
their custom saved-job paths on Forge 1.20.1 and NeoForge 1.21.1. The 26.1.2
Lightning Tech pattern-provider smoke still runs on a native AE2 CPU; it does
not test a time-wheel adapter. Jobs saved by older versions, jobs whose graph
exceeds the storage limits, and malformed optional data continue crafting
without a restored total. Current learned samples remain independent of the
saved graph. The [restart plan](cpu-list-total-ttc/restart/implementation-plan.md)
sets out the native two-process verification and the narrower addon boundary
and live-scenario checks; a passing addon scenario alone does not establish
addon process-restart behavior.

Standard AE2 coverage now expands into six independent leaves before full-suite
execution. Use the declared catalogue counts above and the generated selection
for the exact requested profile. A focused leaf pass does not certify a dependency's full
standard group. Optional integrations keep their existing scenario names and
newest-adapter obligations; change selection does not alter dependency pins.

## Runtime integration diagnostics

Startup logs include actual installed versions, target/side skips, pending
capabilities, and a compact integration summary. Confirmations come from the
named operation returning successfully. Shared-hook confirmations explicitly
leave addon-specific crafting unverified; compatibility-only entries make no
health claim. The [diagnostics design](startup-integration-diagnostics/technical-design.md)
defines the reporting scope.

ExtendedAE is one reporting row with metadata aliases: Forge's inspected
1.20-1.4.22-forge uses expatternprovider; inspected NeoForge
1.21-2.2.35-neoforge and 26.1-1.0.3-neoforge use extendedae.
Tree package variants use the existing selector's choice. A failed read disables
only the selected Tree variant's TTC additions, the Requester TTC overlay, or
AdvancedAE selected-CPU lookup. Host behavior and server samples remain intact.
This is not recovery from an incompatible CPU adapter or a failed transformation.

## Forge 1.20.1 crafting suspension verification

Issue [#631](https://github.com/cTux/ae2-crafting-time/issues/631) uses the
prepared Forge 47.4.23 / AE2 15.4.10 base client and matching schema-2
dedicated source. Forge-only standard CPU mixins are compiled against the
minimum AE2 15.0.10 API. The `crafting-suspension` driver case uses two real
fueled vanilla furnaces and, for connected proof, distinct Alpha/Beta clients
with two clean server phases on one disposable world. Fabric and NeoForge
retain their existing native crafting paths; the new Forge mixin configuration
must not appear in their artifacts.

For [#647](https://github.com/cTux/ae2-crafting-time/issues/647), Forge Core
checks the installed JAR's SHA-512 and required bytecode before applying the
[replacement CPU hooks](crafting-suspension/addon-evidence.md). AdvancedAE
1.3.6-1.20.1 stores the player pause on its job. NeoEco AE 20.3.0 and 20.4.2
and Lightning Tech 2.1.0-beta.4 reuse their player flags. NeoEco's internal
suspension remains independent. Unlisted builds, including Lightning Tech
beta.2 and beta.3, keep their existing profiling eligibility. No dependency
minimum changes. The beta.4 pin identifies the tested artifact only.
