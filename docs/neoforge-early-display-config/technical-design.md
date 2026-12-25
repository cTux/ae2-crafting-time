# NeoForge Early-Display Config Smoke Technical Design

Lifecycle: see the [scope status and evidence](spec.md).

## Evidence and root cause

Campaign `20260908T132513130Z` ran NeoForge 1.21.1 with loader `21.1.238`
and FML `4.0.43`. Its primary graph failed in `DisplayWindow.initRender` before
world loading. Bytecode line mapping identifies the null Boolean as FML's
`EARLY_WINDOW_SQUIR` entry, serialized as `earlyWindowSquir` in `fml.toml`.
The immutable archive keeps the original launcher log, but not the loader config
as it existed before the failed launch.

The prepared runner uses one persistent
`build/ui-smoke/<target>/<profile>/runtime` per worktree. It replaces JARs and
worlds but leaves `runtime/config/fml.toml` in place. The failed primary launch
was followed by an AdvancedAE launch in that same runtime, and the latter
passed early display. This makes the result depend on loader config written by
an earlier process and prevents an attributable first-start/subsequent-start
comparison.

## Fix

`prepare-ui-smoke-launch.ps1` owns native-runtime staging. For NeoForge targets,
it will snapshot any existing `config/fml.toml` into the current graph's
evidence directory, remove only that disposable runtime file, and record an
explicit absence marker when no file exists. It then copies `config/fml.toml`
from the exact prepared installation named by the validated launch manifest.
After the process exits, `run-ui-smoke.ps1` copies the resulting file into the
same evidence directory or records that it is absent.

The runner does not parse, patch, or supply `earlyWindowSquir`. FML generated
the prepared installation's template, so it remains the source of defaults and
future loader keys need no runner change. The prepared launcher and other
config files remain untouched. A missing template is a setup failure instead of
falling back to invented values.

## Data flow

```text
existing disposable runtime/config/fml.toml
  -> prelaunch evidence copy or absent marker
  -> remove runtime fml.toml
  -> copy exact prepared installation fml.toml
  -> launch exact prepared NeoForge loader
  -> postlaunch evidence copy or absent marker
  -> existing semantic, visual, archive and exit gates
```

## Failure handling

- A snapshot, removal, missing-template, or staging failure stops before launch.
- The post-launch capture runs for both success and failure and does not replace
  the original launcher log.
- Evidence filenames are fixed and graph-local, so later graphs cannot overwrite
  another graph's state.
- Forge and Fabric skip this NeoForge-only path.

## Coverage

The existing PowerShell contract-test pattern will exercise absent and present
`fml.toml` inputs, verify exact byte preservation in the pre-launch copy, verify
that only the runtime file is removed, and verify post-launch presence/absence
capture. The real gate is a fresh complete NeoForge 1.21.1 primary smoke.

## NeoForge 21.1.251 and FML 4.0.44

For [#836](https://github.com/cTux/ae2-crafting-time/issues/836), keep the
[Ubuntu runner](../../scripts/ubuntu-smoke.py)'s disposable template with
`earlyWindowControl=false`. This skips the early display worker. Leave the
prepared installation and player configs alone. The older template isolation
above still matters for evidence, but a complete file can't prevent this race.

In failed run `9bdd42693f`, both main-thread loads logged
`earlyWindowSquir is false`. The render worker logged GL info between them,
just as it did in passing run `0a0a30461f`. The timestamps don't show the
exact read. The exception surfaced at `setupMinecraftWindow:535` when FML
collected the worker result. In the 4.0.44 earlydisplay JAR, `javap -c -l -p`
maps `DisplayWindow.initRender:238` to offset 308, which selects
`EARLY_WINDOW_SQUIR`. The call at 311 unboxes the value in
`FMLConfig.getBoolConfigValue:215`.

### Reproduce the timing window

Use Java 21 and the 4.0.44 loader with a disposable copy of a generated
`fml.toml` containing `earlyWindowSquir = false`. No mod code is needed.

1. Load the file once and read `EARLY_WINDOW_SQUIR` through
   `FMLConfig.getBoolConfigValue`. Expect false.
2. On a second load, pause just the loading thread in `FMLConfig.loadFrom`
   after it assigns the new empty `configData` (offset 12) and before parsing.
3. Make the same Boolean read on another thread. It sees the empty config
   and throws when unboxing null. Resume loading and repeat the read.
   It returns false again.

For a live comparison, start each client in a fresh directory. Compare AE2
and its dependencies alone with the full Core consumer set. Keep the template,
prelaunch absence marker or file, final config, logs, crash reports and exit
codes per attempt. With early display disabled, check that the worker is
absent and the client joins the dedicated world and exits cleanly.
