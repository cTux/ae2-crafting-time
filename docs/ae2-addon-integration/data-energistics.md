# Data Energistics optional dependency

Status: runtime qualified; implementation PR awaiting merge

Scope: Optional dependency metadata and qualification for NeoForge 1.21.1.

Issue: [#518](https://github.com/cTux/ae2-crafting-time/issues/518).

Planning: [requirements](spec.md#data-energistics-qualification),
[design](technical-design.md#data-energistics-qualification), and
[implementation plan](implementation-plan.md#data-energistics-qualification).

The user authorized implementation and prepared-client qualification on
2026-10-18. Implementation and focused runtime evidence are in
[PR #741](https://github.com/cTux/ae2-crafting-time/pull/741).

Ordinary crafting passed with the addon absent and present, the adaptive-provider
fixture passed, Status controls survived a client restart, and Crafting Tree
1.21.1-1.1.1 passed its screen checks. The largest compatible Data graph
(21 selected addon projects) passed all 12 lifecycle checks. Separate Lightning
Tech and ExtendedAE-Plus/JEI/Data controls also passed. The eight required
scenario runs passed 78 assertions; all 98 captures received individual manual
review. Automatic screenshot gates remain `REVIEW_REQUIRED` without qualified
baselines; manual review does not change those gates.

Runtime evidence was captured on 2026-10-18/19 with NeoForge 21.1.251 and
Java 21, in English. Final combined campaign `20261018T212013397Z` tested
commit `cd6aa649dfcda303a205adaed67a9245516fcb6b`. The test-driver SHA-256 was
`587bc8b5cd07f567805de033e95f613af6e4e9403d2a6d1027b2453a8c61d711`; production
classes/resources match the earlier focused runs, with only build-manifest
provenance changed. Shared driver tests passed 89 checks, optional/release metadata
and resolver/selection checks passed, and both GitHub workflows passed on that
runtime commit. These are selected scenario results, not full-suite qualification.

## Coexistence with Lightning Tech

Lightning Tech 2.1.0-beta.5 and Thunderbolt Core 2.0.0-beta.4 rejected
Data Energistics at startup. Both newer pairs dropped that exclusion.
The following NeoForge 1.21.1 clients passed [#742](https://github.com/cTux/ae2-crafting-time/issues/742)
with the original loader metadata.

| NeoForge | AE2 | Data Energistics | Lightning Tech | Thunderbolt Core |
| --- | --- | --- | --- | --- |
| 21.1.251 | 19.2.18 | 3.3.5 | 2.1.3 | 2.0.4 |
| 21.1.269 | 19.2.20 | 3.4.7 | 3.0.0-pre-alpha.1 | 2.1.0 |

Each client ran the Lightning Tech CPU, Adaptive Pattern Provider, Trinity
glass and Trinity book crafts in one disposable world. All four returned
the requested items and showed learned Plan estimates. Trinity also showed
active and completed Status. Both worlds saved on exit. Keep the primary
native lifecycle check free of Data so it still covers the absent case.
These focused runs don't establish compatibility with every other addon.

## Other exclusions

OmniSequence 1.3.9-hotfix also fails its removed `CPUSelectionList.formatStorage`
injection with AE2 19.2.18. It is excluded from the NeoForge compatible graph;
its replacement prerequisite stack remains deferred in
[#459](https://github.com/cTux/ae2-crafting-time/issues/459). Forge is unchanged.

## Known guide-page limitation

In the archived English Minecraft 1.21.1 / NeoForge 21.1.251 run, GuideME
21.1.19 reported parse errors for nine pages supplied by Data Energistics 3.3.5:

- `data_energistics:items-blocks-machines/1_data_meteorite.md`
- `data_energistics:items-blocks-machines/5.7_time_core.md`
- `data_energistics:items-blocks-machines/5.8_residual_data_ore.md`
- `data_energistics:items-blocks-machines/6.12_data_integrated_charger.md`
- `data_energistics:items-blocks-machines/6.13_data_asynchronous_processing_factory.md`
- `data_energistics:items-blocks-machines/6.15_data_energy_cell.md`
- `data_energistics:items-blocks-machines/6.3_data_reassembler.md`
- `data_energistics:items-blocks-machines/6.4_data_charger.md`
- `data_energistics:items-blocks-machines/8.1_trinity_data_core.md`

These pages contain 27 line-final bare `<br>` tags. A comparison using the pinned
GuideME parser and `PageCompiler` options reproduced failures for all nine original
pages. In-memory copies parsed after only those 27 tags were changed to `<br/>`.
The original addon resources were left untouched. GuideME's error handler builds
a `PARSING ERROR` fallback page, but neither the archived run nor this parser
comparison visually checked the GuideME UI. Page content, line breaks and
navigation still need an in-game check with a corrected upstream addon.

The pages belong to Data Energistics. This documentation does not change its
resources, GuideME, dependency versions or Crafting Time's guide. The finding
does not change the qualified ordinary AE2 CPU and Adaptive Pattern Provider
crafting results above, and the parser errors have not been shown to cause the
archived restart-fixture failure. Other versions, loaders and locales have not
been checked for this guide issue. See [#753](https://github.com/cTux/ae2-crafting-time/issues/753)
for the archived log and pinned artifact identities.

## Requested support

List Data Energistics as optional for the 1.21.1 NeoForge release, and document
the supported combination in [the dependency inventory](../dependencies.md).
The issue identifies this target only; do not advertise other loaders or versions.

Optional means Crafting Time must continue to start and provide its normal
crafting-time behavior without the addon. An installed dependency is not proof
of compatible profiling, UI, or crafting behavior.

## Qualification work

1. Resolve the exact addon artifact and official mod ID, supported loader,
   required dependencies, and version constraints before editing metadata.
   Use the existing release-matrix and optional-dependency conventions.
2. Compare ordinary AE2 crafts on the same target with the addon absent and
   present. Record versions, launch logs, profile samples, Plan estimates,
   Status updates, and completion behavior.
3. Exercise the Adaptive Pattern Provider and any other feature that changes
   pattern dispatch or output returns. Trace the existing shared profiler and
   integration selection before proposing a compatibility hook.
4. Add a hook only for a demonstrated gap. If needed, document its API contract,
   failure isolation, and tests before implementation; otherwise retain the
   existing integration path.
5. Update applicable loader/publishing metadata and dependency documentation
   together, retaining required AE2 dependencies and absent-addon startup.

## Completion evidence and boundaries

Record exact source/artifact identities, with/without results, logs, and reviewed
UI captures. Run the existing optional-integration metadata checks and applicable
CI after the implementation PR exists. A passing metadata check cannot replace
runtime qualification.

[#534](https://github.com/cTux/ae2-crafting-time/issues/534) separately investigates
missing UI in Applied Journey. Its report does not establish Data Energistics as
the culprit or prove this optional dependency supported. The qualified scope is
ordinary AE2 CPUs and the Adaptive Pattern Provider's native-provider mode with
vanilla processing.

## Trinity workers

The [Trinity adapter](../data-energistics-trinity/spec.md) targets the
3.3.5 worker logic on NeoForge 1.21.1. The ordinary CPU fixture alone cannot
verify this path. Core checks the worker selected by the server menu before
returning learned times to Time. The coordinator never records a second
sample. The dedicated Trinity option and global profiling both apply.
Other provider modes and the Trinity API in later releases remain unverified.
