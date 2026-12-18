---
navigation:
  title: Saved history
  parent: features/index.md
  position: 7
---

# Saved history

With AE2 Crafting Issues Monitor installed, connect the monitor to an ME
cable and use it to check the last 100 crafting issues on that network.
Each page shows up to ten issues. The tabs show all, active or resolved
issues. Anyone who can use the monitor can see the network's issues.
Click a row marked **+** to highlight related providers for 15 seconds.
Only you see the highlight. Dimmed rows marked **i** have no known
provider location and ignore clicks.

Server owners can switch off **Record network crafting issues** to stop
collecting issues and disable history access.

Completed throughput samples are saved with the world, scoped by AE2 network
and output. Each output retains only the configured number of newest samples.
Restarting therefore does not require learning every recipe from zero.

Pending batches, live no-progress timers, recent parallel capacity and job
accuracy are runtime-only. A separate remembered-status fallback can preserve
Delayed, Waiting and No provider labels until live observations replace them.
No power uses current dispatch checks. Remembered statuses alone do not restore
live warning plates. Missing mod outputs can leave harmless hidden entries.
Reset removes one output's retained history when you choose to relearn it.

![Retained production samples in the TTC tooltip](images/ttc-production-sample-details.png)

*Seeded retained samples show the bounded history that survives a world save.*

[Previous: Details and reset](details-and-reset.md) | [Features](index.md) |
[Next: Configuration](configuration.md) | [Learning throughput](learning-throughput.md)
