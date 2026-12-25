---
navigation:
  title: Addon support
  parent: features/index.md
  position: 12
---

# Addon support

On Forge 1.20.1, compatible Applied Enhancements 1.1.4 AELIS material tables
have a TTC column and plan total. Plan row TTC and Plan total control them.
Stored-only rows have no remaining work; missing history collects data. Quantities
outside the supported normalized range show unknown. Missing/cyclic or partly
known plans show a partial total. Filters don't change the whole-plan estimate.
The column stays hidden when the window cannot fit it. Craft Tree stays unchanged;
use AE2 view for native plan controls. This display doesn't promise exact timing
for cyclic planner execution.


Applied Mekanistics chemical keys use the same normalized millibucket units as
AE2 fluids, so learned rates and TTC stay meaningful. Compatible crafting CPUs
from AdvancedAE, NeoEco, and AE2 Lightning Tech can also contribute normal
profiling events on their supported targets.

On Forge 1.20.1, NeoEco 20.5.9 and 20.5.10 can also show Crafting Time's
remaining estimate on their own ECO CPU status page. On the server, enable
Profiling and NeoEco CPU profiling. NeoEco falls back to its own status when
there is no learned estimate or the job was already running when the server
started. Exact big orders use NeoEco's own timing.

In NeoEco's Status item grid, **Crafting Status row times** shows per-item TTC
for learned outputs with active or scheduled work. The item card shows the
full estimate when it cannot fit in the grid. The header ETA covers the whole
CPU job.

For example, a supported addon CPU processing a chemical recipe teaches its
network/output history and later shows TTC through the usual AE2 screens. The
integration does not make an addon required: when one is absent or unsupported,
AE2 Crafting Time skips only that adapter and keeps its core behavior. Addon
screens do not automatically gain badges unless a dedicated UI integration is
listed separately. Installed addon versions may require a restart before the
compatible integration is selected.

Data Energistics 3.3.5 on NeoForge 1.21.1 has a separate Trinity CPU option,
**Data Energistics Trinity**, which is on by default. It applies to the real
Trinity worker, not the submission CPU. Global Profiling also controls it.
Turning either switch off stops live Trinity tracking; turning it back on starts
with a fresh job and keeps learned history. The native Trinity Plan can show a
learned TTC in its material row. The normal AE2 Status screen uses the same
worker estimate. The Trinity adapter's counted/reusable, restart and visual
qualification is still in progress under issue #740, so don't assume other Data
Energistics machines or provider modes have this support.

![Optional Crafting Tree integration using shared TTC data](images/crafting-tree-tooltip.png)

*The seeded Crafting Tree tooltip demonstrates an optional addon reading the same server-owned statistics.*

[Previous: ME Requester](me-requester.md) | [Features](index.md) |
[Next: The guide book](guide-book.md) | [AE2: Crafting Tree](crafting-tree.md)
