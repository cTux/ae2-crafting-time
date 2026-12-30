# Dependency checks on 30 December 2026

[Audit [#1075](https://github.com/cTux/ae2-crafting-time/issues/1075)](https://github.com/cTux/ae2-crafting-time/issues/1075) covers the
six release targets. These are candidate loader versions from
[Forge](https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml),
[Fabric](https://meta.fabricmc.net/v2/versions/loader/1.20.1) and
[NeoForge](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml).
The first two rows start from the build minimum. The other four start from
the prepared client pins.

| Target | Starting version | Candidate |
| --- | --- | --- |
| Forge 1.18.2 | 40.2.17 | 40.3.12 |
| Forge 1.19.2 | 43.2.14 | 43.5.2 |
| Forge 1.20.1 | 47.4.23 | 47.4.32 |
| Fabric 1.20.1 | 0.19.5 | 0.20.1 |
| NeoForge 1.21.1 | 21.1.251 | 21.1.269 |
| NeoForge 26.1.2 | 26.1.2.109 | 26.1.2.130 |

## Focused checks

The four prepared clients ran one candidate at a time on private Ubuntu.
Each run used the starting pins except for the candidate, its prerequisites
and the fixture versions described below. The source was `91fb8378c241575f43afaac88bb06caf4c3e9ca3`
with temporary client pins. The driver checked the scenario assertions.
I reviewed the screenshots and checked the GUI bounds. The automatic
visual gate requested manual review. These results cover the listed
scenarios only. They do not establish that all addons work together.

The tables link to the tested release. The hash column identifies the
candidate JAR by the first 12 characters of its SHA-256. For a loader
check it identifies the unchanged AE2 control. The campaign ID locates
the full artifact hashes and screenshots in the local evidence.

### 1.20.1-forge

| Dependency | Previous | Verified | Scenario | Campaign | SHA-256 prefix | Images |
| --- | --- | --- | --- | --- | --- | --- |
| Loader | 1.20.1-47.4.23 | 1.20.1-47.4.32 | `standard-plan-controls` | `20261230T072917247Z` | `fbfee05c6674` | 7 |
| AE2 | 15.4.10 | [15.4.12](https://modrinth.com/mod/XxWD5pD3/version/QRpVsqDI) | `standard-plan-controls` | `20261230T073018011Z` | `b9c5928893a2` | 7 |
| AE2 WCWT | 1.20.1.10 | [1.20.1.12](https://modrinth.com/mod/4inoel9g/version/NnGfVrSs) | `ae2wcwt-terminal` | `20261230T073932387Z` | `3052a327b884` | 2 |
| NeoEco AE | 20.4.2 | [20.5.13](https://modrinth.com/mod/udZtKfzP/version/LZNJlf3y) | `neoeco-cpu` | `20261230T074439260Z` | `547b709cb2d1` | 1 |
| AEInfinityBooster | 1.20.1-1.0.0+20 | [2.1.2+forge-1.20.1](https://modrinth.com/mod/VQhDBNs8/version/vBYlXz92) | `aeinfinitybooster-terminal` | `20261230T074908357Z` | `42edddd6c3dc` | 2 |
| ExtendedAE-Plus | 1.5.5 | [1.6.4](https://modrinth.com/mod/xr109llC/version/auasuDQR) | `extendedae-plus-cpu` | `20261230T074742840Z` | `d917d5c7ed09` | 1 |
| AE2 Lightning Tech | 2.1.0-beta.4-forge.1.20.1 | [3.0.0-pre-alpha.1](https://www.curseforge.com/minecraft/mc-mods/ae2-lightning-tech/files/10652515) | `lightningtech-cpu` | `20261230T075151984Z` | `14e8b95fe91f` | 1 |
| JEI | 15.59.0.212 | [15.75.0.244](https://modrinth.com/mod/u6dRKJwZ/version/8v3RFqan) | `standard-plan-controls` | `20261230T080725931Z` | `55bcbee33cae` | 7 |
| Botania | 1.20.1-455-forge | [1.20.1-457-forge](https://modrinth.com/mod/pfjLUfGv/version/LzFW92ei) | `appbot-cpu` | `20261230T081204515Z` | `920cda0ad6d3` | 1 |
| GeckoLib | 4.8.4 | [4.8.6](https://modrinth.com/mod/8BmcQJ2H/version/l8N3pwg6) | `advancedae-cpu` | `20261230T081349173Z` | `6a7b96faf47f` | 1 |
| Cloth Config | 11.1.136+forge | [11.1.165+forge](https://modrinth.com/mod/9s6osm5g/version/XDxq18VI) | `ae2wtlib-terminal` | `20261230T081603699Z` | `fa3ffb512995` | 2 |
| LDLib | mc1.20.1-1.0.52-forge | [mc1.20.1-1.0.52.a-forge](https://modrinth.com/mod/B1CBVXHX/version/YSOP0G6O) | `neoeco-cpu` | `20261230T083326258Z` | `a9b0827d264e` | 1 |
| CC:Tweaked | 1.120.2 | [1.123.1](https://modrinth.com/mod/gu7yAYhd/version/9ayIB7J2) | `advancedperipherals-cpu` | `20261230T081827688Z` | `5fed65b3d95f` | 1 |
| Fusion | 1.3.12-forge-mc1.20.1 | [1.3.20-forge-mc1.20.1](https://modrinth.com/mod/p19vrgc2/version/J2NXAmqI) | `crazyae2addons-cpu` | `20261230T082644667Z` | `1b43db9db659` | 1 |
| AppliedE TPS Fix | 0.14.7-fix2 | [appliede-0.14.3-fix3.jar](https://www.curseforge.com/minecraft/mc-mods/appliede-tps-fix/files/10408823) | `appliede-cpu` | `20261230T082736124Z` | `cbfc4f48fa1c` | 1 |

### 1.20.1-fabric

| Dependency | Previous | Verified | Scenario | Campaign | SHA-256 prefix | Images |
| --- | --- | --- | --- | --- | --- | --- |
| Loader | 0.19.5 | 0.20.1 | `standard-plan-controls` | `20261230T072409682Z` | `afd0249679d3` | 7 |
| AE2 | 15.1.0 | [15.4.12](https://modrinth.com/mod/XxWD5pD3/version/hRMIJ07u) | `standard-plan-controls` | `20261230T073156539Z` | `52e80515c615` | 7 |
| Fabric API | 0.92.11+1.20.1 | [0.92.13+1.20.1](https://modrinth.com/mod/P7dR8mSH/version/yrEIcolH) | `standard-plan-controls` | `20261230T073555329Z` | `a3800ddf4f17` | 7 |
| JEI | 15.59.0.212 | [15.75.0.244](https://modrinth.com/mod/u6dRKJwZ/version/XgC44Ayp) | `standard-plan-controls` | `20261230T080835016Z` | `ce250df22d48` | 7 |
| Botania | 1.20.1-455-fabric | [1.20.1-457-fabric](https://modrinth.com/mod/pfjLUfGv/version/qckmI1DZ) | `appbot-cpu` | `20261230T081256194Z` | `23ae8d85ee9e` | 1 |
| Cloth Config | 11.1.136+fabric | [11.1.165+fabric](https://modrinth.com/mod/9s6osm5g/version/skiAGc3N) | `ae2wtlib-terminal` | `20261230T081656057Z` | `fc9db9c87aec` | 2 |

### 1.21.1-neoforge

| Dependency | Previous | Verified | Scenario | Campaign | SHA-256 prefix | Images |
| --- | --- | --- | --- | --- | --- | --- |
| Loader | 21.1.251 | 21.1.269 | `standard-plan-controls` | `20261230T072620194Z` | `df15a07f86ca` | 7 |
| AE2 | 19.2.18 | [19.2.20](https://modrinth.com/mod/XxWD5pD3/version/7Ac6mXbf) | `standard-plan-controls` | `20261230T073334055Z` | `219cbf2b3e67` | 7 |
| GuideME | 21.1.19 | [21.1.22](https://modrinth.com/mod/Ck4E7v7R/version/QeYKsstN) | `standard-plan-controls` | `20261230T073720954Z` | `108337ff98c7` | 7 |
| ME Requester | 1.21.1-1.5.0+neoforge | [1.21.1-1.5.1+neoforge](https://modrinth.com/mod/E6BFl96N/version/aDF1ew8Y) | `merequester-screen` | `20261230T075251587Z` | `6175b1b848a8` | 1 |
| AE2 Import Export Card | 1.21.1-1.9.0 | [1.21.1-1.9.1](https://modrinth.com/mod/qelfSMnn/version/CuP91rXX) | `ae2importexportcard-terminal` | `20261230T075427722Z` | `d9fadd200835` | 2 |
| AE2 Wireless Terminals | 19.5.1 | [19.6.1](https://modrinth.com/mod/pNabrMMw/version/2qu7ZbnL) | `ae2wtlib-terminal` | `20261230T075509906Z` | `fbb3f1509b63` | 2 |
| OMNI Cells | 1.1.6-1.21.1-neoforge | [1.1.8-1.21.1-neoforge](https://modrinth.com/mod/RYE1pYyr/version/i77RS3N3) | `omnicells-cpu` | `20261230T075551390Z` | `a45faaf1304f` | 1 |
| AEInfinityBooster | 1.21.1-1.0.0.58 | [2.1.2+neoforge-1.21.1](https://modrinth.com/mod/VQhDBNs8/version/o6wxxkpj) | `aeinfinitybooster-terminal` | `20261230T075633108Z` | `68f9c2fc354b` | 2 |
| ExtendedAE-Plus | 1.6.3 | [1.6.4.2](https://modrinth.com/mod/xr109llC/version/Bm8LwH2q) | `extendedae-plus-cpu` | `20261230T075714254Z` | `b7c58f1f4cd2` | 1 |
| AE2 WCWT | 1.3.8 | [1.4.1](https://modrinth.com/mod/4inoel9g/version/DNMC0umU) | `ae2wcwt-terminal` | `20261230T075758268Z` | `748693e37d83` | 2 |
| NeoEco AE | 21.1.1 | [21.3.2](https://modrinth.com/mod/udZtKfzP/version/aHBiozVI) | `neoeco-cpu` | `20261230T075841498Z` | `8229c22729a3` | 1 |
| AE2 Lightning Tech | 2.1.3 | [3.0.0-pre-alpha.1](https://www.curseforge.com/minecraft/mc-mods/ae2-lightning-tech/files/10649592) | `lightningtech-cpu` | `20261230T080303525Z` | `f45d13195def` | 1 |
| JEI | 19.56.0.441 | [19.76.1.484](https://modrinth.com/mod/u6dRKJwZ/version/Eynzc0hl) | `standard-plan-controls` | `20261230T081011080Z` | `792672a26e6f` | 7 |
| GeckoLib | 4.9.2 | [4.9.6](https://modrinth.com/mod/8BmcQJ2H/version/k7D9pAsm) | `advancedae-cpu` | `20261230T081436567Z` | `f1d8bb6beb73` | 1 |
| Mekanism | 10.7.19.85 | [10.7.20.86](https://modrinth.com/mod/Ce6I4WUE/version/FySlQ9qE) | `appmek-cpu` | `20261230T081917436Z` | `b0d02064d44a` | 1 |
| CC:Tweaked | 1.120.2 | [1.123.1](https://modrinth.com/mod/gu7yAYhd/version/vNI1YrHg) | `advancedperipherals-cpu` | `20261230T082002150Z` | `22e23b94feba` | 1 |
| Advanced Peripherals | 1.21.1-0.8.1a | [1.21.1-0.8.3a](https://modrinth.com/mod/SOw6jD6x/version/u93lRsR3) | `advancedperipherals-cpu` | `20261230T082146998Z` | `8bbcdbf82051` | 1 |
| Neo Vitae | 1.21.1-1.1.16 | [1.21.1-1.1.62](https://modrinth.com/mod/rvaW4C93/version/kTLE1sTQ) | `bmaddon-cpu` | `20261230T082246383Z` | `8a8a91cc4db4` | 1 |
| Modonomicon | 1.21.1-1.120.4 | [1.21.1-1.124.1](https://modrinth.com/mod/692GClaE/version/joDGkXo9) | `bmaddon-cpu` | `20261230T082455918Z` | `024424c6744d` | 1 |
| Data Energistics | 3.3.5 | [3.4.7](https://github.com/ModularMCLib/DataEnergistics/releases/download/v3.4.7-1.21/data_energistics-1.21.1-3.4.7.jar) | `data-energistics-cpu` | `20261230T082823357Z` | `88595ab8ac75` | 1 |
| OmniSequence: Transfinite | Excluded | [21.3.1.3](https://www.curseforge.com/minecraft/mc-mods/omnisequence-transfinite/files/10437731) | `omnisequence-cpu` | `20261230T082936343Z` | `d0e93e824d35` | 1 |
| LDLib2 | mc1.21.1-2.2.40-neoforge | [mc1.21.1-2.2.53-neoforge](https://modrinth.com/mod/B1CBVXHX/version/Wb3n7vF2) | `neoeco-cpu` | `20261230T083529500Z` | `7f5d2dff7ad5` | 1 |

### 26.1.2-neoforge

| Dependency | Previous | Verified | Scenario | Campaign | SHA-256 prefix | Images |
| --- | --- | --- | --- | --- | --- | --- |
| Loader | 26.1.2.109 | 26.1.2.130 | `standard-plan-controls` | `20261230T072754609Z` | `8412a2208e56` | 7 |
| AE2 | 26.1.10-beta | [26.1.15-beta](https://modrinth.com/mod/XxWD5pD3/version/tKmqRaSn) | `standard-plan-controls` | `20261230T073442418Z` | `9da21da0cbaa` | 7 |
| GuideME | 26.1.12-beta | [26.1.17-beta](https://modrinth.com/mod/Ck4E7v7R/version/OTeLaTlN) | `standard-plan-controls` | `20261230T073825879Z` | `613a11017cb8` | 7 |
| ME Requester | 26.1.2-1.5.1+neoforge | [26.1.2-1.5.2+neoforge](https://modrinth.com/mod/E6BFl96N/version/JOuKE4W4) | `merequester-screen` | `20261230T080117670Z` | `88b4c977cf97` | 1 |
| AE2 Import Export Card | 26.1.2-2.3.0 | [26.1.2-2.3.1](https://modrinth.com/mod/qelfSMnn/version/PzoCyPgs) | `ae2importexportcard-terminal` | `20261230T080401254Z` | `4edabdd02315` | 2 |
| AE2 Wireless Terminals | 26.1.1-beta | [26.1.4-beta](https://modrinth.com/mod/pNabrMMw/version/zMscYrVW) | `ae2wtlib-terminal` | `20261230T080443967Z` | `6b766288bb0e` | 2 |
| OMNI Cells | 1.1.7-26.1.2-neoforge | [1.1.8-26.1.2-neoforge](https://modrinth.com/mod/RYE1pYyr/version/sIFuUV8K) | `omnicells-cpu` | `20261230T080546432Z` | `cc3ac3fadd70` | 1 |
| AEInfinityBooster | 26.1.2-1.0.0.57 | [2.1.2+neoforge-26.1.2](https://modrinth.com/mod/VQhDBNs8/version/16RcW9TO) | `aeinfinitybooster-terminal` | `20261230T080643532Z` | `3dcff809222b` | 2 |
| JEI | 29.37.0.100 | [29.54.0.123](https://modrinth.com/mod/u6dRKJwZ/version/dptdI3yM) | `standard-plan-controls` | `20261230T081110271Z` | `dd62c0bfa92d` | 7 |
| GeckoLib | 5.5.2 | [5.5.3](https://modrinth.com/mod/8BmcQJ2H/version/1MNDO4Vd) | `advancedae-cpu` | `20261230T081519570Z` | `89ff84f7c76b` | 1 |
| Neo Vitae | 26.1.2-1.1.26 | [26.1.2-1.1.62](https://modrinth.com/mod/rvaW4C93/version/qysKXLbU) | `standard-plan-controls` | `20261230T082357266Z` | `5f0139ee9833` | 7 |
| Modonomicon | 26.1.2-2.0.0 | [26.1.2-2.27.1](https://modrinth.com/mod/692GClaE/version/GkttSRYw) | `standard-plan-controls` | `20261230T082547173Z` | `91802c3cfe07` | 7 |
| AE2 Lightning Tech | 1.0.1alpha-26.1.2neoforge | [3.0.0-pre-alpha.1+26.1.2](https://www.curseforge.com/minecraft/mc-mods/ae2-lightning-tech/files/10652485) | `lightningtech-cpu` | `20261230T083041399Z` | `a612323d6532` | 1 |
| NeoEco AE | Separate client | [26.3.3](https://modrinth.com/mod/udZtKfzP/version/AG9FG3c0) | `neoeco-cpu` | `20261230T083230529Z` | `1bb337bc58c6` | 2 |

## Prerequisites and scope

- JEI used MezzConfig 0.7.6 on every target. Lightning Tech required
  Thunderbolt 2.1.0 on Forge and NeoForge 1.21.1 and 2.1.0+26.1.2 on
  NeoForge 26.1.2. The 1.21.1 check needed GuideME 21.1.22 after 21.1.19 failed.
- On 1.21.1, Data Energistics used AE2 19.2.20, GuideME 21.1.22,
  LDLib2 2.2.53 and MixinExtras 0.5.5. Advanced Peripherals used
  NeoForge 21.1.269, CC:Tweaked 1.123.1 and AE2 19.2.20.
  WCWT needs Wireless Terminals. OmniSequence passed with Applied
  Enhancements 1.2.5 separately from Expanded AE ([#459](https://github.com/cTux/ae2-crafting-time/issues/459)).
- On 26.1.2, AE2 and Wireless Terminals used GuideME 26.1.17-beta.
  Lightning Tech and NeoEco used that guide with loader 26.1.2.130 and
  AE2 26.1.15-beta. NeoEco used LDLib2 26.1.2.53.
  Both NeoForge NeoEco checks remain separate from the full client.
- LDLib and LDLib2 checks used NeoEco 20.5.13 and 21.3.2 respectively.
  Earlier fixtures did not exercise the required adapter. AppliedE TPS Fix
  file 10408823 supersedes 8432892 by publication date despite its lower
  version number. The newer file passed the CPU check.
- Base controls checked the native plan and its controls. Addon scenarios
  checked their own screens or crafting paths. Each passing campaign
  completed the driver assertions and semantic checks. The recorded
  67 launches took 4448 seconds in total, including retries, controls,
  startup and cleanup. A Forge Maven timeout required a retry with cached
  dependencies. Campaign timestamps include the per-run breakdown.

## Versions left for follow-up

The issues below record release files, prerequisites, implementation options
and regression checks. These gaps do not establish incompatibility.

| Target | Release and next check |
| --- | --- |
| Forge 1.18.2 | Prepare Prism checks for Forge 40.3.12 ([#1082](https://github.com/cTux/ae2-crafting-time/issues/1082)), AEInfinityBooster 2.1.2 ([#1083](https://github.com/cTux/ae2-crafting-time/issues/1083)) and Applied Botanics 1.0.4 ([#1084](https://github.com/cTux/ae2-crafting-time/issues/1084)). AE2 remains at 11.7.6. |
| Forge 1.19.2 | Prepare Prism checks for Forge 43.5.2 ([#1085](https://github.com/cTux/ae2-crafting-time/issues/1085)), AEInfinityBooster 2.1.2 ([#1086](https://github.com/cTux/ae2-crafting-time/issues/1086)), AE2 12.9.12 ([#1087](https://github.com/cTux/ae2-crafting-time/issues/1087)) and Advanced Peripherals 0.7.37r ([#1088](https://github.com/cTux/ae2-crafting-time/issues/1088)). |
| Forge 1.20.1 | Resolve CurseForge files for the BM Addon 1.0.5 ([#1090](https://github.com/cTux/ae2-crafting-time/issues/1090)) and Crafting Tree 1.20.1-1.1.1 ([#1091](https://github.com/cTux/ae2-crafting-time/issues/1091)). Both current and candidate fixtures lacked eight cobblestone for MAE2 2.1.0 ([#1096](https://github.com/cTux/ae2-crafting-time/issues/1096)) and OMNI Cells 1.1.8 ([#1097](https://github.com/cTux/ae2-crafting-time/issues/1097)). Applied Enhancements 1.2.4-forge lacked the AELIS timing display ([#1098](https://github.com/cTux/ae2-crafting-time/issues/1098)). Keep OmniSequence 2.1.3 diagnostic only until that display works with Applied Enhancements 1.2+ and ExtendedAE 1.4.20+ ([#1099](https://github.com/cTux/ae2-crafting-time/issues/1099)). |
| Fabric 1.20.1 | Add Network Analyser 1.20-1.0.1-fabric coverage ([#1079](https://github.com/cTux/ae2-crafting-time/issues/1079)). AEInfinityBooster 2.1.2 remains a separate CurseForge check ([#785](https://github.com/cTux/ae2-crafting-time/issues/785)). |
| NeoForge 1.21.1 | Add Network Analyser 1.21-2.1.6-neoforge ([#1080](https://github.com/cTux/ae2-crafting-time/issues/1080)) and AE2 Things 1.4.2-beta ([#1094](https://github.com/cTux/ae2-crafting-time/issues/1094)) fixtures. Resolve the BM Addon 1.0.5 ([#1092](https://github.com/cTux/ae2-crafting-time/issues/1092)). Applied Botanics 1.6.0-alpha.3 needs the unavailable Botania 454 snapshot ([#1095](https://github.com/cTux/ae2-crafting-time/issues/1095)). |
| NeoForge 26.1.2 | Add Network Analyser 26.1-1.0.1-neoforge coverage ([#1081](https://github.com/cTux/ae2-crafting-time/issues/1081)) and resolve the BM Addon 1.0.5 ([#1093](https://github.com/cTux/ae2-crafting-time/issues/1093)). AE2 26.1.16-beta was listed on Modrinth but the required Maven artifact returned 404 ([#1089](https://github.com/cTux/ae2-crafting-time/issues/1089)). |

The Prism targets have no prepared client pins. Build minimums, runtime
ranges and installed modpacks remain unchanged.

## Smoke timing

The 57 successful runs took 3,714 seconds. The first three rows below
divide that time using the campaign and driver timestamps. The total
sums rounded runner durations and excludes time between commands.

| Part of the smoke UI testing task | Time | Why it took that long |
| --- | ---: | --- |
| Ubuntu setup, resolution, build and mod loading | 1,841 s | Each campaign staged a focused bundle and started its client before the first driver timestamp. Individual phases were not timed separately. |
| World setup and UI assertions | 1,453 s | The driver built fixtures, operated screens and recorded checkpoints. |
| Shutdown, archive and runner overhead | 420 s | The runner returned evidence to the host, checked results and cleaned temporary runtimes. |
| First Forge loader run | 171 s | Repeated with retained evidence for the review. |
| Forge AEInfinityBooster retry overhead | 103 s | Forge Maven timed out before the cached run. |
| NeoForge Lightning Tech retry overhead | 105 s | The first run used GuideME 21.1.19. |
| LDLib and LDLib2 retry overhead | 45 + 47 s | Older NeoEco fixtures missed the required adapter. |
| Modern AE2 Additions and OMNI Cells | 67 + 61 s | Neither candidate had the required cobblestone. |
| Previous-version controls | 48 + 43 s | Both controls reproduced the same fixture failure. |
| Applied Enhancements | 44 s | The AELIS plan lacked timing. |
| Manual screenshot review and initial shell setup | not measured | Review overlapped later launches. The initial shell lacked the required hash command. |
| **Total recorded runner time** | **4,448 s** | **67 runs including controls and retries** |
