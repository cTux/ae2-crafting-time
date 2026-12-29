# Optional Debug module

`ae2craftingdebug` 1.0.0 owns only diagnostic lifecycle, settings, optional
context transport and local JSONL writing. Core owns the typed lazy event
boundary and the native profiling data. The separate
`ae2craftingdebugdriver` requires Core's test driver, so it remains loadable
when Debug production is removed. No feature module requires Debug.

On Minecraft 1.20.1 and newer, the four loader adapters register an optional `context_v1` S2C capability.
It sends a bounded opaque token only for an already authorized Time request
and only to peers advertising the Debug channel. The writer is local to a
logical side and session; `logs/ae2-crafting` contains no automatic uploads.

The native `debug-engine` driver waits at a real active incident. A marked
control directory carries a held-job marker and client acknowledgements for
the accepted Time reply, rendered Time decision, Monitor menu, and received
private highlight packet. The server checks its own warning and highlight
transitions before releasing the same job to recover. These control files are
test-driver evidence only; production Debug uses no control directory.

## Reading a failure

Search the Minecraft crash report’s System Details for `AE2 Crafting Debug`.
The likely origin is the first non-JDK frame of the underlying exception.
Debug checks loader ownership, then known packages. “Ours” covers Core, Time,
Monitor, Guide and Debug. An external frame can still result from bad input
from another mod. Unknown means the evidence was insufficient.

The client and server each show up to 24 recent actions, oldest first.
`-350ms` means the action happened 350 milliseconds before the crash or
unexpected event. Repeated stats polls, consecutive identical confirmations
and feature checks on the same screen are grouped in the summary. The
JSONL file keeps the individual events. A leading `...` means only the newest steps fit in that log line.

On the client, look for terminal, amount, confirmation and status screens
opening and closing. Other screens use a generic label. Debug records the
selected registry ID and the quantity sent to AE2. A submit or cancel
request shows intent. Check the server job events for the outcome.
Feature entries show which Time options returned enabled while the plan or
status screen was open, once per option per screen. They can help narrow
down a rendering problem even if the frame never finished drawing.

These are session events and can include unrelated jobs. Use the correlation
tokens in `logs/ae2-crafting/` to follow a specific job. Unexpected events
include `recentActions` and `likelyOrigin` in the same JSONL line. The
`module` field names the reporter. Without a usable stack, the origin stays
unknown. A hard process exit without a Minecraft crash report can leave only
the events already written to disk.
