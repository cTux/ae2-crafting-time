# M9 optional diagnostic logging

[Scope and status](spec.md) · [M9 #826](https://github.com/cTux/ae2-crafting-time/issues/826)

Implement Debug 1.0.0 as an optional local diagnostics consumer. Core owns a
typed internal reporting contract with a no-op default. Debug owns formatting,
bounded asynchronous work, JSONL files and writer lifecycle. Other modules never
depend on Debug classes and diagnostic delivery never changes gameplay outcomes.

## Production event contract

Do not replace `CoreEventSink`'s existing integration callbacks: they have separate
consumers. Add a diagnostics contract with an enabled check and lazy field
suppliers. When absent, suppliers do not execute and no detailed event allocation,
buffer or file is created. Ordinary errors remain available in Minecraft's log.

| Source | Production instrumentation |
| --- | --- |
| Core | Startup versions/capabilities, integration selection and observed hooks, job start/output acceptance/cancel/finish, estimate result, incident transition, suspension decision, accepted/rejected configuration update |
| Time | Bounded request/reply and stale rejection, display decisions, notification delivery and control requests |
| Monitor | Page/filter requests, access denial, unavailable provider and private highlight outcome |
| Guide | Chapter/capability discovery, missing resources and navigation/discovery failures |
| All | Synchronization failures, sanitized exception category/frames and lifecycle counters |

Emit transitions and bounded summaries, not every frame or tick. Preserve the
difference between selected adapter, observed hook and verified addon-specific
job. Never create new profiling samples for logging. The driver must observe
real production events rather than directly calling the event API as acceptance.

Each JSONL record has schema version, timestamp, module, logical side, event,
session token and optional job/request correlation token. Event types define
their permitted typed fields and value limits; reject arbitrary maps or raw
objects at the reporting boundary. Keep ordering interpretable with a local
sequence number rather than assuming client and server clocks match.

## Correlation and privacy

Assign opaque tokens to actual production job/request contexts. Do not derive
them from player UUID/name, network ID, coordinates or addresses. Separate process
and logical-session identities, including integrated-server and client events.
Bound and expire mappings at job/request completion and session shutdown.

For connected correlation, propagate a bounded token through a negotiated optional
diagnostic context/channel only when the peer supports it. A single-side Debug
installation logs available local events without unsupported packets. Validate
received token length/schema and associate it with the authenticated connection
and current request; it never authorizes gameplay. A client cannot select another
job's trusted correlation or direct a log write. Do not require Debug for ordinary
Time/Monitor synchronization. Correlation must come from this production path,
not matching driver labels attached to unrelated records.

Allowlist before serialization. Omit player identifiers, private chat, addresses,
absolute paths, raw packet bodies, secrets and precise locations. Prefer stable
resource IDs and coarse reason codes. Exception messages are unsafe by default;
retain approved exception type and bounded sanitized class/method frames without
raw messages or path-bearing text. Apply the same rules to writer errors and
ordinary fallback diagnostics. Keep logs local; no automatic upload.

## Files, limits and lifecycle

Write under `logs/ae2-crafting/` with unique Debug-owned session filenames and
versioned JSONL. Register validated file-size and retained-file-count settings
through M5 for the applicable client/server scope. Limits apply at next logging
session/start; show restart semantics rather than partially changing a live
writer. Define finite supported ranges and reject invalid configuration. Keep
the queue capacity and maximum record size finite even at maximum user limits.

Use one writer per session and nonblocking enqueue. Overflow increments a bounded
counter; report dropped records once capacity returns without recursively
enqueueing an overflow event. Enforce the size limit before writing the next
record; bound or drop a single oversize record explicitly.

Retention is aggregate across all closed Debug session files in this directory,
not a fresh allowance for every session. Coordinate pruning across concurrent
writers/processes with explicit active-file ownership. Never delete active,
foreign, unrecognized or out-of-directory files. Resolve and validate paths
before deletion. Prune eligible oldest closed files deterministically when
rotating and closing; retain failure evidence when pruning cannot complete.

Write/open/rotation failures disable or back off that writer without blocking
the server tick or changing gameplay. Report a bounded ordinary-log warning
without routing it through the failed sink. Shutdown stops admission and drains
for a bounded deadline, closes handles and reports any discarded count. A second
world/session gets fresh state and no stale handles or correlation mappings.

## Implementation sequence

1. Add the Core typed contract, no-op/lazy boundary and correlation lifecycle.
   Instrument the production seams above without changing data ownership.
2. Implement Debug settings, writer, rotation, aggregate retention and failure
   isolation. Package only Debug ownership; retain optional side combinations.
3. Connect optional cross-side correlation and module instrumentation. Keep
   Guide/Time/Monitor absence harmless and dedicated startup side-safe.
4. Extend one diagnostic driver around existing native job and connected fixture
   machinery. Reuse prepared launches and dedicated provisioning, not a new runner.
5. Verify the focused tests and native scenarios below; retain a manually reviewed
   sanitized example and exact artifact identities in #826/#817.

## Focused verification

Tests cover every event's field allowlist and limits; adversarial exception text;
absent-sink supplier nonexecution; malformed/untrusted correlation; queue overflow;
record/file-size boundaries; rotation; aggregate closed-file retention; concurrent
active sessions; foreign files; denied/unavailable destination; partial write;
pruning failure; bounded shutdown and restart. Assert gameplay callbacks remain
independent. Coverage percentage alone does not satisfy these behavioral gates.

Use actual production paths for unsupported integration-contract and missing
Guide resource cases. Retained contract fixtures and Guide failure fixtures may
trigger them, but a driver log call does not prove instrumentation. Preserve
ordinary failure reporting and unaffected native crafting afterward.

## Native matrix

Run Forge/Fabric 1.20.1, NeoForge 1.21.1 and NeoForge 26.1.2 using Java
17/17/21/25. Reuse M3 native stall/recovery jobs, M6 Time connected scenarios,
M8 Monitor dedicated requests and M7 Guide failure fixtures through the unified
diagnostic driver. Keep one rendered guest client at a time with a dedicated
server. Revalidate source markers, sealed graphs and the current VM guard; use
bounded phases, exact process ownership and clean shutdown.

| Installation/case | Required evidence |
| --- | --- |
| Core+Debug | Actual job starts, stalls, recovers and completes; samples/incidents and Core events without feature addons |
| Full installation, dedicated connection | Same actual stalled/recovered job traced through server Core, Time notification/display and Monitor request/highlight; real client/server logs joined by production correlation |
| Debug removed | Repeat controlled craft; compare outputs, normalized samples, incident transitions and settings, allowing timing variance; no dedicated files/buffering or expensive formatting |
| Server-only / client-only Debug | Safe startup and local evidence with no unsupported diagnostic traffic; distinguish from complete both-side trace |
| Live rotation / write failure | Force bounded rotation and an unavailable/denied destination during native operation; record gameplay continuation and nonrecursive failure handling |
| Guide / integration failure | Actual missing chapter/resource and unsupported adapter path produce sanitized actionable events without disabling unrelated behavior |
| Concurrent sessions / restart | Active-file isolation, aggregate retention of closed files, distinct logical sessions and closed handles after shutdown |

Run real native comparisons on every target; reuse deterministic unit tests for
cross-platform writer edge cases while retaining live rotation/write-failure
evidence. Do not claim exact duration equality between runs. Inspect dedicated
startup for client-class loading, artifacts for bundled engines/drivers, and
trace output for prohibited fields. Retain tested SHA/JAR hashes, scenario timing,
results and limits separately from CI. Review the sanitized example before
attaching it; logs are never automatically uploaded.
