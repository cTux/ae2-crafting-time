# Scheduled interactive test-driver token

Tracking: [#426](https://github.com/cTux/ae2-crafting-time/issues/426).

## Original failure

At the issue's recorded revision, `run-ui-smoke.ps1` generated
`AE2CT_TEST_DRIVER_TOKEN` only in the calling process environment. A scheduled
task launched Java outside that inherited environment. The interactive driver
then rejected initialization with `interactive token must be 256-bit lowercase hex`.

Automated non-interactive suites did not exercise this path. The report used a
prepared Forge 1.20.1 client and is distinct from the shaded Tomcat classloader
problem in [#353](https://github.com/cTux/ae2-crafting-time/issues/353).

## Current launchers

[The original relay change](https://github.com/cTux/ae2-crafting-time/pull/479)
uses a per-run named pipe to transfer the token to a scheduled PowerShell
process. The relay starts the prepared Java executable with the token in its
environment and clears it on exit. Non-interactive scheduled runs start Java
directly. The legacy launcher tracks the Java process and task separately.

[The Ubuntu migration](https://github.com/cTux/ae2-crafting-time/pull/881)
retired live Windows guest runs. Use the [private Ubuntu desktop](../dev-client.md#ubuntu-live-checks)
for interactive clients. The runner generates 32 random bytes for a new
token unless the process already has one. Supplied values must contain
exactly 64 lowercase hexadecimal characters. Validation errors omit the value.

## Verification

Run `scripts/test-ui-smoke-scheduled-java.ps1` for the offline Windows relay,
invalid inputs, task action, process identity and cleanup checks. The relay
test uses a child process and a synthetic token.

On Ubuntu, use an isolated interactive Forge client. Check that unauthenticated
and incorrect bearer requests fail, then initialize a loopback session and
list the tools with the per-run credential. After the scenario completes,
use the quit tool and verify that the endpoint and client have stopped.
Keep credentials out of arguments, evidence and persistent settings.
