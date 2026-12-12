# Use world time for optional CPU profiling

Status: ready-to-implement

Scope: Legacy NeoEco ECO CPUs and Lightning Tech time-wheel CPU timestamps.

Issue: [#752](https://github.com/cTux/ae2-crafting-time/issues/752)

Planning: [Technical design](technical-design.md) · [Reviewed plan](implementation-plan.md)

## Problem and intended behavior

These adapters timestamp events with AE2's process tick counter, while status
requests use world game time. A saved world's time can be far ahead of a newly
started process. Mixing these values can distort waiting time, delayed status
and remaining estimates. This is confirmed source behavior, not a reproduced
addon failure; no independent native clock delta has been measured.

Use one world-time domain for each tracked CPU's events and subsequent reads.
Preserve elapsed durations through submission, dispatch, output receipt,
capacity updates, completion and restored-job attachment. Restart coverage must
retain the saved world's offset while the simulated process counter resets.

## Scope and compatibility

Change the shared legacy adapters selected on Forge 1.20.1 and NeoForge 1.21.1.
Keep the existing [integration selection](../technical-design.md) and optional
dependency boundaries. NeoEco's newer Forge external-CPU API is a separate path;
this change does not redesign it. Fabric and NeoForge 26.1.2 do not select these
custom adapters. Do not change supported dependency minimums or remove the
[NeoEco renderer quarantine](../../neoeco-renderer-crash/spec.md).

Keep normal and FastPath NeoEco accounting, Lightning output accounting,
cancellation, saved estimates and terminal event ordering intact. Do not change
the wall-time accuracy clock, add a save format, or rewrite existing history.

## Acceptance criteria

| ID | Required result |
| --- | --- |
| WC1 | Both adapters use world time for every profiling event and delayed poll; none of these events falls back to AE2's process counter. |
| WC2 | A large positive world/process offset does not change measured elapsed output time, waiting ticks, remaining-estimate inputs or the delayed threshold. Check before, at and after that threshold, plus fresh progress. |
| WC3 | Deterministic save/restore and server-lifecycle coverage retains the world offset across a process-counter reset and proves subsequent events stay in the world domain. Existing saved-job identity and recovery guards remain effective. |
| WC4 | Submission and restored-grid attachment establish the clock before profiling. Missing or detached world context cannot fabricate timestamps or leak a finished/cancelled job. |
| WC5 | Existing focused native Forge scenarios independently exercise the compatible legacy NeoEco and Lightning adapters, with observed dispatch/output/capacity/finish hooks. Record exact artifacts; distinguish native observations from deterministic offset and restart evidence. |

The native addon fixtures currently lack a two-process continuation contract.
WC3 uses deterministic boundary coverage; WC5 does not claim native addon
process-restart proof. No new general restart framework is included. Missing
native prerequisites are a verification blocker, not permission to mark WC5
passed. This documents how to verify the existing issue; it changes no issue
requirements.
