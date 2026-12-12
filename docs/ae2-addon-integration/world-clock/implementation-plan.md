# Implement optional CPU world timestamps

[Scope and status](spec.md) · [Technical design](technical-design.md)

## Changes

1. Trace both clock helpers and their submission, dispatch, output, capacity,
   delayed and terminal callers. Reuse captured grid/world context and the
   existing restore lifecycle. Replace process-clock reads without adding a
   general clock framework or speculative addon reflection. Handle detached
   cleanup explicitly. Covers WC1 and WC4.
2. Add focused deterministic regression coverage for a saved world far ahead of
   the process counter, elapsed output samples, waiting/remaining inputs, delayed
   threshold boundaries and new progress. Cover save/restore with process-counter
   reset and existing recovery guards. Add wiring checks for both adapters,
   including restoration and terminal paths. Covers WC1-WC4.
3. Reuse existing addon scenarios and their live profiling hook observations.
   Keep each addon result independent. Offset and restart checks stay in the
   deterministic tests; add no native offset fixture or dual-clock
   instrumentation. Covers WC5.
4. Review, commit and let the repository hook create the implementation PR before
   running local checks. Follow the development and smoke skills. Run focused
   deterministic checks and compile/package both affected targets; inspect
   packaged mixin targets and optional adapter selection. Fix failures before
   starting native clients.

## Native preflight and checks

Use the prepared compatible Forge 1.20.1 profile with legacy NeoEco and Lightning
Tech in separate focused graphs. Resolve exact pins from
`scripts/run-client-versions.json` and the prepared manifests; do not accidentally
substitute the newest NeoEco external-CPU graph. Cached investigation artifacts
are listed in the design. Keep NeoForge NeoEco's renderer quarantine in place;
compile and adapter checks cover its shared production path without launching
that incompatible client graph. Do not expand this into the full release matrix.

Before launch, inspect plan-only selection and verify host build tools, Java 17
guest runtime, configured CodexVM access, the exact native `launch.json`, addon
and prerequisite identities, worktree share and disposable fixture marker.
Investigation confirmed a configured VMX and host Java 21. Parent preflight
verified guest SSH, the Forge 47.4.23 launch manifest and Java 17 installation.
Recheck exact artifact identities and disposable markers before execution.
Resolve any missing setup through the existing provisioning path.

Run `neoeco-long-batch-cpu` first for the compatible 20.4.2 legacy adapter, then
`lightningtech-cpu`, on the committed head. Keep `neoeco-cpu` for the newest
external-CPU graph. Retain submission, dispatch, accepted output, capacity,
finish, and existing timing/status assertions from each graph. Do not force a world-clock
offset or manipulate a saved world for these runs. The deterministic tests own
offset and restart coverage; one addon's native result cannot stand for the other.

Budget two native client launches, about 15 minutes total initially; record
actual start times and duration, and revise the budget after preflight. Build,
staging and diagnosis are separate. Run in English with the documented heap and
window settings. Review required screenshots and shut down only the configured
CodexVM afterward, verifying its absence from `vmrun -T ws list`.

## Completion evidence

| Criteria | Required evidence |
| --- | --- |
| WC1, WC4 | Both adapter wiring checks, affected-target compilation/package inspection, detached and terminal boundary checks. |
| WC2 | Deterministic offset elapsed/waiting/remaining and delayed-threshold checks, with fresh-progress assertions. |
| WC3 | Deterministic saved-world/process-reset and recovery-lifecycle checks; explicitly no native addon restart claim. |
| WC5 | Two independent existing focused native Forge scenarios with exact artifacts and observed event hooks. |

Bind results to the reviewed implementation head. Report GitHub CI and review
separately from local checks. Update the canonical spec status only after these
gates pass and implementation merges; link retained evidence and state the native
restart limitation. No issue-body change is required for these clarifications.
