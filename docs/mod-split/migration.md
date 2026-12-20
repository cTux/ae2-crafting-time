# Upgrade and recovery requirements

[Split specification and status](spec.md) · [Verification milestone #827](https://github.com/cTux/ae2-crafting-time/issues/827)

These are acceptance requirements for the future migration. Existing users
should keep their worlds, configuration, history, items and placed blocks
without manually editing files. The split has no released upgrade procedure yet.

## Capture the baseline before moving code

For each [supported target](../architecture.md#supported-targets), record the
source revision, mod versions, loader, installed addons and expected values.
Use disposable copies of cleanly stopped worlds. Keep an untouched backup of
the world, client configuration, world configuration and original JAR set.

| Boundary | Preserve and compare |
| --- | --- |
| Profiles | `<world>/data/ae2-crafting-time.dat` on the older targets; `<world>/dimensions/minecraft/overworld/data/ae2craftingtime/ae2-crafting-time.dat` on 26.1.2. Preserve versioned fields, network and output identity, normalized units, retained samples and same-tick batching. Do not delete a legacy root file merely because the namespaced file exists |
| Runtime | Pending crafts remain transient. Rebuild live trackers without creating duplicate samples or restoring expired warnings |
| Incidents | Per-grid history, active and resolved filters, restart closure and provider lookup. A continuing blockage can open a new incident |
| Settings | Non-default client values, world `serverconfig/ae2craftingtime-server.toml`, legacy inputs, permissions and disabled options |
| Monitor | `ae2issuesmonitor:monitor` in inventories and in the world, block entity data, network attachment and recipe discovery |
| Book | Existing book stacks and `ae2craftingtime:guide` identifiers, including legacy tags and version-specific components |
| Protocol and API | Existing packet layouts, version checks, public entry points, loader declarations and optional integrations |

Map each old key and identifier to exactly one owner. Keep existing IDs where
possible. Prove any mapping before changing registry ownership. Moving a Java
package does not require changing an item or save ID. Inspect the actual
book stack on each target before choosing a migration strategy.

## Upgrade checks

Use the [M10 execution and evidence plan](m10-upgrade.md) for combinations,
owner preflight, two-start comparisons and actual backup restoration.

1. Stop the instance cleanly. Copy the baseline and install the matching split set for the features already in use. Never test against the only save.
2. Read existing data before writing replacements. Preserve old files, validate converted values and avoid partial writes. Never replace unreadable data with empty defaults. Surface the failure and leave the original recoverable.
3. Start twice. Compare the table above after each start. Edit a migrated setting between starts and verify that importing old data cannot overwrite it.
4. Repeat on fresh copies with optional consumers removed and restored. Keep Core history intact. Require proof that existing content survives the chosen transition. If a missing content owner would discard items or blocks, stop before saving and document a safe recovery path.
5. Exercise legacy Monitor with its old dependency set as an upgrade source. Reject incompatible mixed releases explicitly. Do not assume an old client can understand a new packet layout.
6. Rehearse recovery by stopping the instance and restoring the matching backup and original JARs together. Verify the original values and blocks. Never rely on running old binaries against a converted world.

## Release decision

Block publication on unexplained data loss, duplicate samples, broken IDs,
inaccessible content, permission regressions or missing target evidence.
Compare the release metadata with every loader declaration. Verify a clean
launcher install and a manual install. Document which files a previous Time
user needs for the book and which features remain optional. Keep existing
[release approvals](../release.md) in force.
