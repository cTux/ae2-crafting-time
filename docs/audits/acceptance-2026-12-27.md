# September audit acceptance evidence on 27 December 2026

[Issue #619](https://github.com/cTux/ae2-crafting-time/issues/619) compares the September baseline
[09268a42](https://github.com/cTux/ae2-crafting-time/commit/09268a42fa1d41f5cfedea8e0d9aed9c9f1e125c)
with [28a2d867](https://github.com/cTux/ae2-crafting-time/commit/28a2d867bb688f38c8327c4c3730dbc9de853f15).
The [feature index](../feature-coverage.md) owns the detailed requirements.
Each row below groups the acceptance checks of the linked section. This is a
dated evidence record. It does not change the support policy.

## How to read the results

All means Forge and Fabric 1.20.1, NeoForge 1.21.1 and NeoForge 26.1.2,
in that order. Core and Time refer to the respective modules under
`src/main/java`. Game code lives under `mcCommon`, `mc1201` and `mc2612`
with loader entry points under `versions`. Tests named below use the same
class name plus `Test` unless a separate name is given.

The candidate has the same Java tree as [cfb0876d](https://github.com/cTux/ae2-crafting-time/commit/cfb0876dece4fb2fb2b1bf759ba055b569de4386).
[Tests](https://github.com/cTux/ae2-crafting-time/actions/runs/52129576606) and [all four builds](https://github.com/cTux/ae2-crafting-time/actions/runs/52129576643)
passed. The [shared gate](../../build.gradle) enforces 100% lines and branches
on its measured classes. It excludes the Minecraft-facing mc1201 package.
Packet, save and loader tests establish the cases they exercise. They give no
100% adapter claim. The [coverage audit](https://github.com/cTux/ae2-crafting-time/issues/378#issuecomment-8080688168)
lists uncovered decisions separately, including Monitor. CI also runs the
smoke output, optional integration and release announcement checks. No new
script or loader coverage percentage was measured here.

## Implementation and verification

| Requirement group | Production and regression checks | Target, environment and result |
| --- | --- | --- |
| [Throughput, confidence, outliers and reset](../profiling-and-diagnostics/spec.md#learned-throughput) | Core CraftProfiler, CraftProfilerTest and ProfileStatsCacheTest | All, server. Completion intervals combine same-tick returns. Tests cover cache invalidation, recency and extreme values. [#618](https://github.com/cTux/ae2-crafting-time/pull/653) measured allocation on 735532d4 only. |
| [Plan, rows and dependency path](../time-to-craft-plan.md#estimate-formula) | Core TimeEstimate, TtcEstimate and CraftingJobEstimate. Time TtcText with TtcComponentsTest | All automated. [#616](https://github.com/cTux/ae2-crafting-time/issues/616#issuecomment-8123822405) exercised normal and capped totals on 1.21.1 integrated. The footer shrank from 155 to 93 GUI pixels. No new extreme-value screenshots on the other three. |
| [CPU cards and current row identity](../feature-coverage.md#shipped-features) | Time CpuTtcResolver, CpuTtcCache and ClientStatsCache. RowStatsSessionTest, RowStatsJobTest and CpuTtcPacketTest | All, [#615](https://github.com/cTux/ae2-crafting-time/issues/615#issuecomment-8103239202) at a64233a4. Six stale replies injected on Forge only. No changes to RowStats classes, StatsNetwork, StatsRequestQueue or GridNetworkIds since that run. |
| [Accuracy](../profiling-and-diagnostics/spec.md#prediction-accuracy) | Core TtcAccuracyTracker and TtcAccuracyTrackerTest | All automated for frozen predictions, coverage, completion and cancellation. No dedicated timing benchmark inferred from UI results. |
| [Warnings, status priority and provider location](../provider-locate/spec.md) | Core CraftProfiler, Time DelayedNotificationServer and ProviderPlateState. DelayedNotificationTest, ProviderPlatesTest and ProviderPlateStateTest | All integrated [#617](https://github.com/cTux/ae2-crafting-time/issues/617#issuecomment-8123590739). Two owners, restart and offline change on 1.21.1 dedicated. Unloaded scopes tested in memory. [Status requirements](../feature-coverage.md#shipped-features) include waiting, input, recurrence and variants. Chance diagnostics remain experimental on Forge. |
| [Saved samples and status lifecycle](../world-save-persistence.md) | Core SavedSampleHistory, PersistedSamplesTag and SavedData adapters. ChangedHistoryPersistenceTest, ManaPersistenceTest, StatusPersistenceTest and ProviderPersistenceChangesTest | All server builds. [#614](https://github.com/cTux/ae2-crafting-time/pull/653) exercised restart and reconnect. SavedSampleHistory still has blob a0393402d8c7252ae1008e39fcecce7a2614fcac. The new maximum-pair case covers the mc1201 NBT boundary. |
| [Requests, privacy and reconnect](../player-controls-and-integrations/spec.md#details-and-reset) | Time StatsRequestQueue, Core RowStatsCollection, PlayerRequestRateLimitTest, ConnectionEpochTest and StatsPacketTest | All. [#613](https://github.com/cTux/ae2-crafting-time/pull/653) introduced batching. Queue code changed since 735532d4. Use candidate tests for bounds and [#615](https://github.com/cTux/ae2-crafting-time/issues/615#issuecomment-8103239202) for both installed, server only, client only and neither. Sixteen dedicated runs passed. Only both installed exchanged row packets. |
| [Sort, colors, badges, tooltip and controls](../player-controls-and-integrations/spec.md#acceptance-checks) | Time table and screen mixins, TtcSortTest, TtcColorTest and TtcComponentsTest | All integrated. [Row containment](../player-controls-and-integrations/long-ttc-containment/spec.md), [Unicode](https://github.com/cTux/ae2-crafting-time/issues/704), [scale](https://github.com/cTux/ae2-crafting-time/issues/689) and #616 have separate source identities. Dedicated servers have no UI. |
| [Configuration, defaults and independent switches](../configuration-screen/spec.md) | OptionFeature, OptionsScreen, SplitSettingsBoundaryTest, SplitSettingsConcurrencyTest and SwitchPersistenceTest | All. [#511](https://github.com/cTux/ae2-crafting-time/issues/511#issuecomment-8107754558) at bd18eaff checked 456 saved states and 48 observer snapshots per target. Local choices preserved the other player and server revision. The 57 switch persistence cases ran on 8b2394b6. The section reset and tooltip extensions retain their own R1–R4 and T-series checks. |
| [Authority and synchronization](../configuration-screen/server-options-verification.md) | ServerOptionsRuntime and CoreSettingsWire, split settings boundary tests | All [#512](https://github.com/cTux/ae2-crafting-time/issues/512#issuecomment-8104262450) at ddd8fa42. Integrated owner and dedicated operator edits, non-op reads, permission loss, stale and malformed writes, broadcast and restart passed. Since then the runtime gained two post-acceptance presentation callbacks covered by #617. |
| [Private warning mute](../configuration-screen/warning-mute-verification.md) | DelayedNotificationServer and per-player preferences, DelayedNotificationTest | [#513](https://github.com/cTux/ae2-crafting-time/issues/513#issuecomment-8103984621) at ddd8fa42. Two non-ops on 1.21.1 dedicated, both mute directions, reconnect and global overrides. The fixture supplied observations. Other targets have switch checks only for this matrix. #617 tested natural delay and owner isolation separately. |
| [Addon selection and optional gameplay](../ae2-addon-integration/spec.md) | IntegrationCatalogTest, IntegrationSelectionTest, IntegrationBoundaryTest and IntegrationDiagnosticsTest | See per-project dispositions below. [#971](https://github.com/cTux/ae2-crafting-time/issues/971#issuecomment-8121856529), [#742](https://github.com/cTux/ae2-crafting-time/issues/742) and [#672](https://github.com/cTux/ae2-crafting-time/issues/672) cover distinct 1.21.1 graphs. A loaded mod alone does not qualify a custom CPU. |

## Optional scope and visual evidence

[Per-project coverage](../../scripts/ui-smoke-coverage.json) records the reason
and scenario for each target. Counts are catalogue entries, not passes.

| Target | Direct behavior | Direct UI | Focused behavior | Coexistence | Tooling |
| --- | ---: | ---: | ---: | ---: | ---: |
| Forge | 18 | 7 | 3 | 2 | 4 |
| Fabric | 4 | 2 | 0 | 0 | 1 |
| NeoForge 1.21.1 | 14 | 7 | 2 | 3 | 3 |
| NeoForge 26.1.2 | 8 | 4 | 1 | 1 | 2 |

The [switch rows](https://github.com/cTux/ae2-crafting-time/issues/511#issuecomment-8107754558) mark unsupported
gameplay adapters explicitly. Tree, NeoEco, Lightning Tech and Applied
Mekanistics apply to Forge and 1.21.1. AdvancedAE also applies to 26.1.2.
ME Requester covers the first three. Suspension applies only to Forge and
Trinity only to 1.21.1. A saved option on a missing adapter proves persistence
only. Native 26.1.2 Requester support is a separate [extension](https://github.com/cTux/ae2-crafting-time/issues/454).

[The four-client campaign](../automated-ui-testing/prepared-clients-2026-09-08.md)
and [Fabric qualification](../automated-ui-testing/fabric-qualification.md)
answer different parts of [#351](https://github.com/cTux/ae2-crafting-time/issues/351). The [visual catalogue](../../scripts/ui-smoke-visuals.json)
qualifies three Fabric warning crops and one default-scale status checkpoint
only for their matching render identities. Its other 23 entries retain
REVIEW_REQUIRED. The #511 gameplay run reviewed 1,276 captures across
157 cases. Manual inspection does not qualify a reference automatically.

The open visual gate is [WCWT Auto](https://github.com/cTux/ae2-crafting-time/issues/468). Its 1.21.1 tooltip
worked while the terminal was cut off. The gate needs a contained terminal
on the supported graph or an isolated upstream result with a documented
scope. [Applied Journey caption](https://github.com/cTux/ae2-crafting-time/issues/668#issuecomment-8122970338)
also clips without Time. That upstream title does not establish a TTC defect.
Keep the two findings separate. [Documentation](https://github.com/cTux/ae2-crafting-time/issues/372) and
[coverage](https://github.com/cTux/ae2-crafting-time/issues/378) remain recurring audits.

## Artifact identities

The following SHA-256 pairs identify the production Core and Time jars in
the #617 and #616 Ubuntu runs. The extreme driver changed only the seed
durations. Earlier campaigns above retain their original revisions and
verdicts. No historical capture is relabeled as a candidate run.

| Head | Target | Core | Time |
| --- | --- | --- | --- |
| bdcf2c39 | 1.20.1-fabric | `884e5a99747972da058092eeaaa5bf5aaf40ec4964082fb85c910700da478a23` | `7204d0a60ed37a7c8e7068f29b0cbedda65a9d9dbce7aed80b61014fb940cd02` |
| bdcf2c39 | 1.20.1-forge | `a0b53cef95a478701cbf48bc05e8db12c224c7c97e91ff06e5e8db4e9aa0d974` | `cc324b885dc4b6cf8f109b49e0ef32dbf7d8f8f21a9855080a4287c62ef6165f` |
| bdcf2c39 | 1.21.1-neoforge | `1ca16749f5a679e4a940e01c44a236e4740c695fb4a2e33c5a0b3c45f04499e4` | `73a46fd6cb54f2b3872b279a8c9e2a2e36b54253d94ae732c63ecce2e7c5dbe2` |
| bdcf2c39 | 26.1.2-neoforge | `a517cf9b7ceb9e42db06119a086daf1260b44ee601b19aba63b4ab5782bd86d7` | `2a4dfd2f21044e33dc0800a66ba68be23dc3b43fd35597ac53435041c440b919` |
| cfb0876d | 1.21.1-neoforge | `09c561265067c8ccc27e25dfcae30c4581255002b8243c582dd87b9eb57b75af` | `c30e502eb4f26b3dcc0b24c00f9f29755eb6263172fb8dd5870b6d7035395532` |
