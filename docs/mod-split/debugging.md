# Debug logging for the first release

[Split specification and status](spec.md) · [Debug milestone #826](https://github.com/cTux/ae2-crafting-time/issues/826)

Install `ae2-crafting-debug` alongside AE2 and Core on the side being
investigated. For a multiplayer problem, collect both client and server
evidence. Verify supported side combinations in the compatibility matrix.
No other addon requires Debug.

For current crash reports, follow [Reading a failure](../../ae2-crafting-debug/README.md#reading-a-failure).
Check the likely origin against the recent actions and enabled features.
The first external frame alone cannot establish which mod caused the failure.

## What to record

The [M9 implementation and verification plan](m9-debug.md) defines the event,
correlation, retention and failure contracts for this scope.

Core offers an internal way for our modules to report diagnostic events.
Debug writes them to a dedicated file, separate from Minecraft's main log.
When Debug is absent, skip detailed formatting, file creation and buffering.
Keep ordinary error reporting intact.

| Source | Evidence to include |
| --- | --- |
| Startup | Versions, logical side, enabled modules, integration checks and missing capabilities |
| Core | Job lifecycle, sample acceptance, estimate inputs and results, incidents, suspension decisions and configuration changes |
| Time | Display decisions, notification delivery and control requests |
| Monitor | Page requests, denied access, missing locations and highlight outcomes |
| Guide | Chapter discovery, missing resources and navigation failures |
| All | Failed synchronization, exceptions and relevant sanitized stack traces |

Use timestamps, module, logical side, event and a short correlation ID where
available. Distinguish simultaneous sessions and integrated server events.
Correlate a request with its reply without exposing a player's identity.
Logs serve troubleshooting only. They must never feed new profiling history.

## Operating limits

Debug owns `ae2craftingdebug:maxFileKiB` (4–65536, default 8192) and
`ae2craftingdebug:retainedFiles` (1–20, default 4) on the server. The matching
client controls are `clientMaxFileKiB` and `clientRetainedFiles`. The Core
Configure screen stores these in the Debug owner's server/client files. A
change takes effect when that side starts its next logging session. The JSONL
name contains a random process token, side, random logical-session token and
segment number; each line includes a local sequence. Closed files are pruned
oldest first across Debug sessions while active and foreign files are retained.

The optional `ae2craftingdebug:context_v1` channel carries only a validated
opaque job token and Time request session/sequence. It is sent after Time's
native player, menu and job checks and only when the peer advertises Debug.
The client binds it to that play connection and consumes it only for the
matching accepted Time snapshot. Removing Debug leaves Time's normal packet
schema and crafting behavior intact.

Rotate files under a dedicated directory such as `logs/ae2-crafting/`.
Bound file size, retained files and queued work. Expose size and retention
limits through configuration. Avoid blocking the server tick. Report dropped
records and write failures without recursively logging them. Close files at
shutdown and keep gameplay running if the destination is unavailable.

Allowlist event fields. Omit secrets, private chat, addresses, player identifiers,
absolute paths, raw packet contents and precise locations by default. Apply
the same filtering to exceptions. Keep files local and review them before
sharing. No automatic uploads.

## Reproduction check

Run a job that starts, stalls, recovers and completes. Follow the same job
through Core, the Time warning and Monitor. Diagnose a missing guide chapter
separately. Repeat with Core and Debug alone, then without Debug. Compare
the resulting samples and incidents. Force rotation and a failed write.
For an installed-addon incompatible ABI negative, use the separately gated
AdvancedAE projection in the native Debug driver; it reports a projected
missing contract without changing the real addon or the subsequent craft.
Attach a sanitized trace and the tested versions to the milestone.
