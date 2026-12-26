# Core engine boundary

Split Core packages the existing server profiler, SavedData adapters, server
settings, incident history, and required native AE2 CPU hooks. The four
`Bootstrap` classes register those services with their loader. They keep the
legacy `ae2-crafting-time` SavedData name and `ae2craftingtime-common.toml`
settings path, so a disposable copy can read historical samples without
rewriting the original archive.

`CoreReadApi` is a server-side read surface. It accepts native AE2 `IGrid`,
`ICraftingCPU`, and `AEKey` values. Calls must run on the logical server thread
with the viewer's current AE2 menu still attached to that grid in the same
dimension. A stale or unauthorized request returns an empty result. Profiles
retain AE2 key units; durations are game ticks. `remaining` returns an
`Optional` because an unknown estimate is not a zero-tick estimate. Incident
pages contain at most ten immutable rows and do not expose the mutable
`IssueHistory` store. This surface has no binary compatibility promise before
the first split release.
`CoreMenuAccess` uses the still-valid AE2 menu as its native permission context,
checks the server thread, and binds the current grid and selected CPU. The
server-owned locate and Forge suspension operations repeat those checks;
legacy packet handlers only deliver the result. Forge's `ExternalCpuProfiling`
signatures remain a compatibility exception to the read-only API.

The isolated Core driver looks for `.ae2-crafting-core-fixture.json` in a
marked disposable world. It requires `sourceFixtureId` of `ae2-crafting-core`,
a unique `disposableWorldId`, terminal block coordinates `x`, `y`, `z`, and
`outputId` of `minecraft:smooth_stone`. The marked location must be clear.
The driver builds its own native AE2 CPU, storage cell, provider, energy source,
and furnace there. It submits a real craft, checks one normalized sample, then
holds a second craft until Core records an active incident. It splits and
rejoins the real grid while that incident exists, checks the old incident was
closed, then cancels the job without adding a sample. It logs `CORE_DRIVER`
checkpoints for the connected dedicated runner.
Optional `expectedSamples` and `expectedResolvedIncidents` fields make a clean
stop and restart assert the previous SavedData and grid incident history before
the next craft. The incident count is a lower bound because a later grid may
retain other resolved entries.
The runner also requires the stopped-world marker and exact source/bundle
dependency hashes before copying the world to its disposable server.
`CoreFilterPolicyTest` checks excluded optional key and CPU class policies as
pure server-option decisions. The Core-only native graph cannot instantiate
Mekanism keys or optional addon CPUs; their real integration behavior belongs
to M4. Native collection-disabled and history-disabled crafts are exercised
with the Core driver instead.

When no reviewed native-only world is available, run
`scripts/run-connected-dedicated-ui-smoke.ps1 -Scenario core-engine
-ObservationMode -CoreSeedOnly -InstallationMode neither
-CoreSeedWorldDirectory <fresh-path> -AcceptMinecraftEula` against a sealed
prepared dedicated source and exact Core bundle. Its existing server lifecycle
starts a new server copy with the AE2 dependency graph, no Crafting Time or
test-driver JAR, and no client; a clean RCON stop produces a hash-attested
native seed. Keep its report and check the mod inventory before using the
seed. Then use `scripts/prepare-core-native-world.ps1` with that
stopped marked base world,
fresh destination, target, and M1 archive directory for phase A. It checks the
M1 `SHA256SUMS` entries before copying only SavedData and server options. On
26.1.2 it copies both the namespaced SavedData file and the legacy root file,
preserving both byte sequences. The runner archives the cleanly stopped phase A
world at `ReportDirectory/runtime/server-<target>/ae2ct-cpu-list-connected`.
Pass that archived world back as the source, omit `-M1ArchiveDirectory`, and
choose a fresh destination for phase B. The preparation script preserves
expected sample and incident assertions while changing `-Mode` between
`native`, `profiling-disabled`, and `history-disabled`. Neither phase changes
the M1 archive or the preceding source world.

Legacy Time installs the optional notification, options-packet, and integration
diagnostic sinks. Split Core leaves those sinks empty, so its native hooks do
not deliver player notifications or register screens.
