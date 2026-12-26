# Optional CPU clock design

[Scope and status](spec.md) · [Implementation plan](implementation-plan.md)

## Source evidence

Investigation base: `96926a4530d2649bbdbc72c1b664f82c006a872f`.
Paths below are relative to the repository root.

| Component | Current behavior |
| --- | --- |
| `ae2-crafting-core/src/mc1201/java/com/ctux/ae2craftingtime/mc1201/mixin/ECOCraftingCpuLogicMixin.java` | One helper reads `TickHandler.getCurrentTick()` for submission, dispatch, accepted output, finish, capacity and delayed polling. Normal/long/int batch observers converge on `ae2craftingtime$dispatched`. |
| `ae2-crafting-core/src/mc1201/java/com/ctux/ae2craftingtime/mc1201/mixin/Ae2LtTimeWheelCraftingCpuLogicMixin.java` | The same process-clock helper serves submission, expected/completed output, finish, capacity and delayed polling. |
| `ae2-crafting-time/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/StatsRequestHandler.java` | `collect` passes player world game time to delayed notification, block reasons, entries, waiting ticks and remaining estimates. `CpuTtcRequestHandler` also uses world time. |
| `ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/CraftProfiler.java` | Waiting and delayed calculations subtract the supplied event and read timestamps. An origin mismatch can inflate or clamp the result. |

This establishes incompatible source clocks. A false native delayed state in
either addon remains a hypothesis until measured; Trinity evidence is not proof.

## Resolve the world through existing lifecycle state

Both adapters already capture `IGrid` after successful submission. NeoEco
captures it on `onRestoredToGrid`; Lightning obtains it through existing
`Ae2LtGrid.get` when restoring the job. Their server helpers already resolve a
level through the grid pivot. Reuse this established world access, retaining the
owning level while a tracked job is active if needed for terminal cleanup. Avoid
adding reflective addon-field access solely to obtain the same world clock.

Use the level's `getGameTime()` consistently. A missing initial world must not
start timing at zero or at a process tick. A temporary detach must not change
clock domains. Clear terminal tracking even when no new timing sample can be
recorded. Keep context per CPU and refresh it on successful submission/restore;
do not retain a level across server lifecycles. Check the selected read context
against that world-time domain without broad changes to shared UI collection.

`ProfilerBridge.restoreEstimate` delegates to `CraftingJobRecovery.attach` using
server, job, output and network identities. It does not convert a process tick
into world time. Keep that recovery contract and its lifecycle guards. Recovery
must be followed by correctly timestamped new events, not by an offset conversion
of persisted estimates. Keep `System.nanoTime()` for existing accuracy tracking.

## Verified optional API boundary

Cached Forge artifacts inspected with `javap` expose the following APIs:

| Artifact | API | SHA-256 |
| --- | --- | --- |
| `neoecoae-20.4.2.jar` | Logic has final `ECOCraftingCPU cpu`; CPU exposes `getLevel()` and `getGrid()`. | `E6BA909B2BF4CCCE2AB055A7293D487B8DF1AE8239220181E0F9D4BF0CF95571` |
| `ae2lt-forge-1.20.1-2.1.0-beta.4.jar` | Logic has private final `TimeWheelCraftingCPU cpu`; CPU exposes `getLevel()` and `getGrid()`. | `018EA81401926343EB4BF01C6AF04A06C51E3FF706B6DF6B5C458FA5492C295A` |

These observations support the owning-world model, but do not require new
reflection. Recheck packaged descriptors on both affected loader source sets.
Keep `IntegrationCatalog` selection unchanged, including NeoEco external-CPU
selection and the existing legacy dispatch variants.

## Existing verification seams

`CraftProfilerTest` covers waiting ticks and delayed status across saved-state
reload. `CraftingJobRecoveryTest` covers server lifecycle and restored attachment.
Extend those boundaries with an offset world clock and a reset process counter;
add adapter wiring coverage so generic profiler arithmetic alone cannot pass
while either mixin still supplies the wrong clock.

Reuse the native `neoeco-cpu` and `lightningtech-cpu` fixtures. The
[restart plan](../../cpu-list-total-ttc/restart/implementation-plan.md) explicitly
records the absence of addon two-process continuation. Do not quietly add that
infrastructure or count single-launch evidence as a native restart result.
