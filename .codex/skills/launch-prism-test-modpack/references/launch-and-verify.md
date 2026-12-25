# Launch And Verify

Read this after an eligible named-modpack instance exists in Prism's **Codex** group.

## Stage The Instance

- Reconfirm **Codex** group membership, `instance.cfg`, and `mmc-pack.json`, then
  inspect enabled mod JAR metadata, including nested archives, for mod ID `ae2`.
- Copy eligible instances to unique local Linux instances for this campaign.

- Keep the staged instance in **Codex** too. Never stage a pack from another group.
- Resolve the staged Minecraft runtime and read its `options.txt` without
  changing the managed source instance. Preserve its encoding, newline style,
  and every unrelated line. Replace the first `guiScale:` line with
  `guiScale:0`, remove later duplicates, or append `guiScale:0` when none
  exists. Write only the staged file, read it back, and require exactly one
  `guiScale:` line whose exact value is `guiScale:0` before a screenshot-bearing
  launch. Stop if the runtime, write target, encoding, or readback is uncertain.
- Set exactly one maxFps:60 line on the staged copy and verify it before and after launch.
- For an automated suite, also set and verify `pauseOnLostFocus:false` in that
  staged file before launch. Prism can take focus during startup; Minecraft's
  default auto-pause would otherwise stop the integrated server and UI driver.
- Archive logs separately and remove only the marked temporary copy after confirmed exit.

## Install The Test JAR

- Match the Minecraft version and loader to `scripts/release-matrix.json`.
- Unless the user supplied an exact artifact, derive the distribution filename
  from that row and the current `modVersion`. Build each required row on the
  host once and reuse its verified artifact across compatible instances. Build
  the matching test-driver JAR on the host when the requested smoke needs it.
- Verify the staged JAR hashes match the exact host build.

- Replace existing enabled `ae2-crafting-time-*.jar` files with the selected
  production JAR and the matching test-driver JAR when needed. Verify one
  production copy and at most one required driver remain. Replace directly;
  do not create backups. Compare SHA-256 hashes of every copied JAR against
  its host artifact before launch.

## Persist Test-Driver Paths Safely

- Resolve every JVM file argument to an absolute Linux path in the staged instance.

- Reject a serialized value containing `?`, carriage return, line feed, or any
  other control character. Do not launch and do not ask the Java driver to
  repair it: after escape processing, missing path characters are unrecoverable.
- After saving Prism's instance JVM arguments, read back that same persisted
  field before launch. Use its quote-aware argument representation, never a
  whitespace split, to find each filesystem-valued `-Dae2craftingtime.test.*`
  property and require an exact match with the forward-slash value prepared
  above. A missing, duplicated, or changed property is a staging failure.

## Launch And Decide

- Select the matching Linux Java version for this disposable instance only.
  Use the private display and renderer in [Ubuntu live checks](../../../../docs/dev-client.md#ubuntu-live-checks).

- Confirm Prism does not already mark the instance as running, then launch its
  selected entry inside Ubuntu.
- Keep Prism's console visible. Verify the newest populated `latest.log` belongs
  to this launch, shows AE2 Crafting Time loaded, and reaches the startup marker.
  Also confirm the title screen in the current guest framebuffer.
- A warning alone is not failure. A fatal exception, crash report, unresolved
  dependency or module error, or exit before startup completion is failure.
- If the process exits or stalls, inspect the newest crash report and current
  log before deciding.

## Finish

- For a smoke test, close the exact Minecraft window after the startup result and
  confirm Prism returns it to a non-running state. Prefer normal close or in-game
  quit; use Prism's selected-instance **Kill** only if that exact client is stuck.
- Apply the same cleanup after failure. Never kill Java processes broadly.
- If testing goes beyond startup, close only after reaching the requested state
  and collecting its evidence.
