# AE2 Crafting Issues Monitor

For Monitor 1.1.0, install the monitor, AE2 and AE2 Crafting Core on both
sides. Fabric also requires Fabric API. Time and Guide are optional.
See [the upgrade instructions](../docs/mod-split/upgrade.md) for existing worlds.

Connect the monitor to an ME cable. **Current** opens first and shows active
issues. **Resolved** shows issues that have ended. **History** shows the latest
100 issues from both groups, newest first.

The instructions below cover the legacy Monitor 1.0.x with Time 1.4.x. Connect
the block to an ME cable. The hourglass shows the latest 100 issues, the
warning triangle shows active issues and the check mark shows resolved ones.
Each tab lists issues by start time, newest first. Click anywhere on a row
marked **+** to highlight related providers. Only you see the highlight.
Dimmed **i** rows have no known location and ignore clicks. Select a tab
again to refresh its list. A server restart closes open incidents. If the
same job is still blocked, TTC records the new warning as another incident.

## Crafting

Search for **ME Crafting Issues Monitor** or look under **Functional Blocks**
in the creative inventory.

In Monitor 1.1.0, install AE2 Crafting Guide to craft the monitor.
To make one, use AE2's Energy Cell recipe with the guide in place of
the Quartz Glass. Put Certus Quartz in the corners, Fluix Dust along the
edges and the guide in the center. This consumes the guide and makes one
ME Crafting Issues Monitor.

Craft the guide with a book, a Certus Quartz Crystal and a clock. On Forge
and NeoForge, install GuideME to enable both recipes. Fabric uses AE2's
built-in guide support.

## Build

Use the repository's Java 21 Gradle launcher. The following tasks build the
addon and its separate driver against the corresponding TTC module.

```powershell
.\gradlew.bat :monitor_1_20_1_forge:monitorArtifacts :monitor_1_20_1_fabric:monitorArtifacts :monitor_1_21_1_neoforge:monitorArtifacts :monitor_26_1_2_neoforge:monitorArtifacts
```

Install only the matching remapped addon from `build/monitor`. Development
driver JARs go to `build/test-driver`. The TTC module's `distMod` task
builds the required TTC JAR independently.

## Releases

The monitor starts at 1.0.0. Its version lives in `version.properties` here.
TTC and the monitor have independent release histories. The monitor needs TTC
1.4.x. Install the corresponding Minecraft and loader builds on both sides.

Run `scripts/build-all-versions.ps1 -Monitor` to build the four production
JARs in `dist/monitor`. CI uploads them as the separate `monitor-jars` artifact.
The [release guide](../docs/release.md#monitor-releases) covers publishing.

## Driver

Use the repository's prepared CodexVM client and base dependency profile.
Build a fresh bundle with the monitor and its matching driver alongside TTC.
The TTC test driver isn't needed. Copy the standard disposable fixture with
`scripts/copy-ui-smoke-fixture.ps1` and the no-target-status layout. Use a new
world folder named `monitor-` followed by 12 lowercase hex digits. Write that
exact folder name to `.monitor-disposable` in the copied world.

Pass `monitor` as the scenario to `scripts/prepare-ui-smoke-launch.ps1` with
the copied world name and an empty evidence directory. The driver checks the
integrated server's world path and marker before changing blocks. Never mark
the source fixture. Use English, automatic GUI scale and the prepared 8 GiB heap.

For a Forge 1.20.1 JEI search check, add the pinned JEI build to the profile
and pass `-Dae2issuesmonitor.test.jei=true`. Check `search.txt` for both results.

The driver places a cabled network and a separate controllerless monitor,
opens the empty screen, fills the history with resolved test records, and
submits a real processing job without a target. It checks both ends of the list,
checks access without an open menu, filters active and resolved incidents,
checks an unavailable target and requests a location through the screen's button
mapping. Inspect the PNGs, result.json and latest.log. A missing result,
wrong target or failure.txt means the run didn't pass.

After the first client exits, launch the same disposable world with
`-Dae2issuesmonitor.test.reload=true`. This skips setup and seeding and
requires the saved network to restore 100 entries, including an older
printed silicon incident. Inspect reload.json and reloaded.png.
