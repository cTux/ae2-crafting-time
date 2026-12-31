# Screenshot gallery

These screenshots show AE2 Crafting Time 2.3.2 in
[Project Infinity 0.0.53.3](https://www.curseforge.com/minecraft/modpacks/project-infinity-0-1/files/10248230)
on Minecraft 1.20.1 with Forge 47.4.29 and AE2 15.4.12.
The two Chance output examples come from a separate Forge client.

## Crafting plan

Before you craft either recipe, both rows show **No data yet**.

![Stone and smooth stone with no timing history](crafting-plan-no-data.jpg)

With history for stone alone, the total covers only the five seconds of known work.

![Stone has an estimate and smooth stone has no data](crafting-plan-partial-estimate.jpg)

Once both recipes have history, the plan estimates seven seconds in total.

![Five seconds for stone and two for smooth stone](crafting-plan-estimate.jpg)

**Recurrent** means a recipe depends on its own output. Hover over the
missing ingredient to see why the plan can't finish.

![Smooth stone depends on itself, directly or through another recipe](crafting-plan-recurrent.jpg)

## Live crafting status

Stone is in the furnace. Smooth stone has to wait for it.

![Stone is crafting and smooth stone is waiting](crafting-status-waiting.jpg)

Once the stone is ready, only the smooth stone recipe remains active.

![The final recipe has an estimated two seconds left](crafting-status-running.jpg)

In a different job, two processing steps have taken longer than expected.

![Stone and glass are delayed while smooth stone waits](crafting-status-delayed.jpg)

Hover over a delayed recipe to compare elapsed time with its usual duration.

![Stone has taken 11 seconds against a typical five seconds](crafting-status-ttc-bottleneck-diagnostics.jpg)

### Storage and power

**No space** means the CPU can't return an item to the ME network.

![Free up space in storage cells or add storage](crafting-status-no-space.jpg)

**No power** means the network can't supply enough energy to start the next batch.

![Increase power generation or stored energy](crafting-status-no-power.jpg)

### Pattern Providers

**No provider** appears when no connected Pattern Provider offers the pattern.

![Restore the connection or put the pattern back](crafting-status-no-provider.jpg)

**No channel** means the providers for this pattern lack a channel.

![Free a channel or fix the route to the providers](crafting-status-no-channel.jpg)

**No target** means the provider can't find a compatible destination.

![Connect a machine or inventory on an enabled side](crafting-status-no-target.jpg)

**Input blocked** means the destination is there but won't accept the inputs.

![Check blocking mode, space, filters and machine sides](crafting-status-input-blocked.jpg)

**Locked** means a crafting lock is holding up the next batch.

![Check the provider's lock conditions or return the expected item](crafting-status-locked.jpg)

### Chance output

In this controlled Mekanism sawmill example, the pattern promised 100 sawdust
and only 60 came back. The job is still waiting for 40.

![Chance output warning with 40 sawdust outstanding](crafting-status-chance-output-row.jpg)

The tooltip explains that each operation has a 50% chance to produce sawdust.

![Chance output diagnosis and recovery advice](crafting-status-chance-output.jpg)

## Timing details

Hover over a recipe to see throughput and sample times. A single sample
gives a low-confidence estimate.

![Stone throughput based on one five-second sample](ttc-low-confidence.jpg)

Here, ten samples of 250 milliseconds each give four furnaces per second.

![Furnace production history and throughput](ttc-production-sample-details.jpg)

Ctrl-click for details in chat. The first report covers one of two recipes,
so the job doesn't count as fully covered.

![Partial job report with 50% coverage](ttc-job-accuracy-partial.jpg)

With both recipes covered, you can compare the estimate with the actual duration.

![Full job report with prediction error and actual-to-estimated duration ratio](ttc-job-accuracy.jpg)

## Sorting

Use the button to the left of the plan to switch between AE2 order,
shortest estimate first and longest estimate first.

![AE2 order](ttc-sort-ae2.jpg)

![Shortest TTC first](ttc-sort-shortest.jpg)

![Longest TTC first](ttc-sort-longest.jpg)

## Other windows

The crafting tree shows estimates below each recipe. Hover over a step for details.

![Crafting tree with estimates for smooth stone, stone and glass](crafting-tree-estimate.jpg)

![Stone crafting time in the tree tooltip](crafting-tree-tooltip.jpg)

ME Requester shows the total at the top and the estimate for a diamond
request below the amount fields.

![ME Requester with a request for 64 diamonds](me-requester-estimate.jpg)

## Capture notes

The [capture manifest](sources.json) records each original PNG, SHA-256 and
crop rectangle in physical pixels. Individual entries override the default
pack, release, run and commit. The gallery uses native-size JPEGs at quality 90.

The [gallery refresh](https://github.com/cTux/ae2-crafting-time/issues/1173)
used a disposable world and seeded timing history for repeatable examples.
The chat reports come from completed jobs. The status screenshots use AE2
Lattice's Grid view. The sawmill showed Input blocked in this pack, so the
two Chance output images retain their earlier 1.20.1 Forge captures.
