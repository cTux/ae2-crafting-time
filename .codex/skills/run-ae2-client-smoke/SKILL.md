---
name: run-ae2-client-smoke
description: Run prepared AE2 Crafting Time repository clients or automated UI smoke tests for supported targets. Use for requests such as smoke UI test 1.20.1-forge; do not use Prism or named modpack instances.
---

# Smoke-Test Prepared AE2 Clients

Follow [Ubuntu live checks](../../../docs/dev-client.md#ubuntu-live-checks) for every launch and screenshot.

Treat the GitHub issue list as the source of truth. Find the matching issue
before starting a smoke-test task, or create one when none exists. Remove
secrets, personal data, private paths, and private server details before
creating or updating an issue.
Follow the [issue-label policy](../../../AGENTS.md#issue-labels).

## Route

- Run every UI smoke assertion and screenshot in English (`en_us`). Adding or
  changing localizations does not add smoke runs in Ukrainian or any other
  language; use non-smoke checks for translated text.
- Build on the host. Use the private Ubuntu desktop with the viewer closed. Never fall back to Windows or VMware.

- Use the prepared clients and launchers in this repository. Never open Prism
  unless the user explicitly asks to test a modpack; that request uses
  `launch-prism-test-modpack` instead.
- Copy the host-built JARs into the exact Linux-local prepared client, then
  launch its installed loader directly. Preserve the requested target, profile,
  and scenario. Use the single-launch suite for the full compatible graph,
  with one loaded disposable world, pristine fixture resets and screenshots per
  case. Use schema-1 world reloads only for explicit isolation diagnostics. Run
  clients sequentially.
- Run `scripts/run-ui-smoke.ps1` on the host for all four compatible suites.
  Use `run-ui-smoke-matrix.ps1 -Target <id>` for one target or `-Latest` for
  diagnostics. These commands build on the host and dispatch only packaged
  artifacts to Ubuntu. Prepare the exact native loader as described in docs/dev-client.md. Never substitute Prism or Gradle.

- Read current status, evidence, and launcher logs from `build/ui-smoke`.
  Record the exact client PID and stop only that process when needed; do not
  reuse a PID from a previous run.
- Maximize the exact Minecraft window before visual inspection. Test-driver
  scenarios may maximize themselves, but verify the captured result. Confirm
  the exact client stopped before continuing; never kill Java processes broadly.
- The shared runner writes `guiScale:0` before launch. Review every captured
  sidecar's effective scale, scaled dimensions, and contained GUI bounds.

Run 1.20.1 clients on Java 17, 1.21.1 on Java 21, and 26.1.2 on Java 25.
Resolve the launch machine's `JAVA_HOME_17`, `JAVA_HOME_21`, or `JAVA_HOME_25`
with `scripts/get-java-home.ps1`; never use a path copied from the other machine.
These are Ubuntu runtime versions; Gradle and all JAR builds stay on the host.

## Dependency audits

Treat `scripts/run-client-versions.json` as the candidate inventory and known
issues list. Verify newest releases from official loader or project metadata,
then choose the audit scope below. Keep an incompatible project in the latest set;
exclude it only from `compatible` with a concrete `reason` and any `issue_url`
or `upstream_issue_url`.

For a maximum-version-only audit, follow the development skill's
[dependency audit workflow](../ae2-crafting-time-dev/references/dependency-audits.md).
Keep other versions fixed and run only the changed addon's explicit
`-Target <id> -ProjectId <id> -Scenario <case>`; a loader-only update uses
`-BaseOnly` and a native AE2 UI case. Promote only after that focused run and
visual review pass, and label the result focused rather than full-graph qualified.
Do not demand a full suite or change code to make a research candidate pass.

For an explicitly requested full dependency-graph audit, run the latest profile
and promote the graph only after it starts and its requested checks pass.
Find or create a local issue for each reproduced problem and include the
evidence. Link existing upstream reports when relevant and comment on them
only at the user's request. Never file issues in
third-party mod repositories. Apply the [issue rules](../../../AGENTS.md#issue-labels)
to close completed work or mark the local issue `blocked`.

Rebase only when the user explicitly requests it. A rebase alone does not
require a full smoke run or invalidate completed smoke evidence. Choose any
additional verification from the actual changes and the requested task scope.

## Campaign discipline

Keep source, coverage rules and dependency inputs unchanged while a selected
campaign runs. Do documentation and review preparation outside tracked inputs
until the last required graph finishes. A `STALE_PLAN` rejection requires a new
plan and build; never bypass its fingerprint or reuse the rejected campaign.
Report timings as each target completes; do not delay the next client for
reporting or review.
Use the existing timestamped receipts; the
[timing and provenance rules](../../../docs/ui-smoke-evidence.md#timing-and-provenance)
explain overlapping costs, unique captures and verification of later changes.

## Automatic evidence review

Read the current campaign's `gate.json` and archive report. Only checkpoints
with PASS from a qualified automatic visual contract can skip individual image
interpretation. Inspect every REVIEW_REQUIRED checkpoint and mismatch after
execution; never pause known scenarios for agent screenshot decisions. Keep
full PNGs and raw failures. An empty or missing baseline is not a visual pass.
The host accepts `-ArchiveRoot` and returns exit 2 when visual review is needed.
## Timing Report

For every UI smoke run, read and follow
[the screenshot archive contract](../../../docs/ui-smoke-evidence.md). Archive
evidence before the runner overwrites its scenario folder on a later attempt.

Start a wall-clock timer before the first smoke-test action. Record actual phase
start and end timestamps from the host, status file, and logs. End every
smoke-test report with this table and a total row:

| Part of the smoke UI testing task | Time | Why it took that long |
|---|---:|---|

Include each material phase: Ubuntu setup, client staging or dependency resolution,
build, Minecraft/mod loading, world and UI assertions, evidence review, cleanup,
and every failed attempt or retry. Use concrete observed causes rather than a
generic explanation. Keep the successful run's runtime separate from total task
time. Mark an unavailable duration as `not measured`; do not estimate it.

## Boundaries

- Keep the live runtime on the Linux filesystem and return logs and evidence to the host.

- Do not install a modpack, select an account, join a world or server, or perform
  gameplay unless the request authorizes it.
- Never substitute a loader, target, scenario, or profile. Do not reinterpret a
  build or dependency request as permission to launch Minecraft.

For authorized change-focused verification after the PR exists, use
`scripts/run-ui-smoke.ps1 -Changed -BaseRef origin/master`. Add `-PlanOnly`
to review scope without builds or Ubuntu access. Keep no-argument full mode for
full/release requests. `standard-ae2` expands to the [standard cases](../../../docs/dev-client.md#how-the-standard-checks-are-split)
with status option persistence in a separate graph. Raw JVM launches must
use a leaf or an expanded suite. A focused pass
never replaces full-suite or newest-adapter proof. Archive selection.json.
