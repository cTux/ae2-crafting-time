---
name: ae2-crafting-time-test-driver
description: Extend or maintain the AE2 Crafting Time development-only UI test driver and its scenarios. Use the prepared-client smoke skill to run scenarios.
---

# AE2 Crafting Time Test Driver

Treat the GitHub issue list as the source of truth. Find the matching issue
before starting test-driver work, or create one when none exists. Remove
secrets, personal data, private paths, and private server details before
creating or updating an issue.
Follow the [issue-label policy](../../../AGENTS.md#issue-labels).

Read `docs/test-driver/spec.md`, `docs/test-driver/technical-design.md`, and the
existing fixture closest to the requested scenario.

## Add an optional-mod CPU scenario

- Name it `<mod>-cpu`.
- Extend `AddonCpuFixture` with only the mod-specific placement, formation, and
  CPU lookup. Register its class name in `AddonCpuFixture.FIXTURES` so other
  optional fixture classes are not loaded.
- Add the optional mod to `testDriverCompileOnly` unless the inherited main
  compile classpath already supplies it. Keep production metadata, runtime, and
  artifacts independent of the fixture.
- Reuse the common state machine, check set, result validation, and derived
  `<mod>-profiled-plan.png` name. Do not add a runner scenario allowlist or a
  branch in `CraftPlanScenario`.
- Extend `TestDriverCoreTest` for registry behavior and the smallest relevant
  fixture boundary. Keep driver content out of production JARs and `dist`.
- Update `docs/dependencies.md` in the same change whenever a target
  or mod gains, loses, or changes TestDriver or automation-test coverage.

For a different UI flow, update the spec and design first. Reuse the current
driver artifact and runner unless the new target proves a loader boundary.

## Repeated cases in one world

Follow the [fixture and transition rules](../../../docs/test-driver/technical-design.md#single-world-fixtures-and-transitions)
when extending shared or version-specific drivers. Send each asynchronous UI
action once, poll native readiness within the existing deadline, and preserve
pending server operations until completion. Size inputs and CPU capacity for
the requested job; exercise real partial insertion and redstone transitions.
Validate both affected shared consumers and any separate native implementation.

## Run it

Follow [the screenshot archive contract](../../../docs/ui-smoke-evidence.md)
when running or extending scenarios. Capture each distinct UI checkpoint and
map checks to images without treating screenshots as proof of server-only state.

Shared driver code lives in `ae2-crafting-time/src/testDriver1201`; Forge/NeoForge addon
fixtures share `ae2-crafting-time/src/testDriverAddons`. Loader entrypoints and changed
Minecraft/addon APIs stay in their version modules.

Follow the Ubuntu-only run-ae2-client-smoke skill with an 8 GiB client.
Use scripts/run-ui-smoke-matrix.ps1 -Target <id>. Add -Scenario, -Latest or -Interactive only

when the request needs them. Use `launch-prism-test-modpack` only when the user
explicitly asks to test a named modpack.
