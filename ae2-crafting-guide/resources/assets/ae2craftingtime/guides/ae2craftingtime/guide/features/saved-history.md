---
navigation:
  title: Saved history
  parent: features/index.md
  position: 7
---

# Saved history

Core can retain bounded network issue history for future displays. Server
owners can switch off **Record network crafting issues** to stop collecting
new issues. A monitor interface is a separate feature and is documented only
when its functional implementation is available.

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
