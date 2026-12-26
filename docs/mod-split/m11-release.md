# M11 release execution

[Canonical status and specification](spec.md) · [Design](design.md) ·
[Milestone plan](implementation-plan.md) · [#828](https://github.com/cTux/ae2-crafting-time/issues/828)

## Public release

After Core, Guide and Debug received approval, the maintainer listed the
projects and authorized the remaining uploads. See the [verified files and
installation results](https://github.com/cTux/ae2-crafting-time/issues/828#issuecomment-8041794435)
and [player upgrade instructions](upgrade.md). The instructions below describe
the earlier staging phase only.

## Original staging scope

Prepare comparisons for all five products across the four targets in
`scripts/release-matrix.json`: Forge and Fabric 1.20.1, NeoForge 1.21.1 and
26.1.2. Stage only Core 1.0.0, Guide 1.0.0 and Debug 1.0.0 production JARs
on CurseForge, twelve files total. Upload Core before Guide and Debug.

| Product | CurseForge project | Expected slug |
| --- | ---: | --- |
| Core | 1891504 | ae2-crafting-core |
| Guide | 1891508 | ae2-crafting-guide |
| Debug | 1891511 | ae2-crafting-debug |

Verify the author-side project identities, unlisted visibility, MIT license and
enabled third-party distribution before uploading. Preserve those settings.
Pending moderation is not approval or a verified download.

Hold Time and Issues Monitor until all three new projects are deployed and
approved. Do not publish to Modrinth, including the existing Time project.
Unresolved Modrinth destinations remain explicit comparison gaps. This stage
does not authorize public GitHub releases, Discord posts or visibility changes.
Follow the exact text and JAR-set approval gate in [Release](../release.md)
before uploads. Later publication still requires its release approval.

## Design and compatibility

The implementation base is M10 merge
`9bfdc721c29da7d8bf40d68defcce5d63b269da3`. Split artifacts already build through
`scripts/split-artifacts.gradle`, with versions in `gradle/mod-versions.properties`.
The legacy deploy script only distinguishes Time and Monitor, publishes a
GitHub release after uploads, and advances release state and versions. Do not
use that path for unlisted staging.

Prefer a narrow split companion that reuses existing target coordinates and
build tasks. Keep legacy deploy commands, matrices, state files and version
paths working unchanged. Avoid a general publishing framework. Give each split
product its own history and retain per-file receipts separately from completed
release state. A receipt binds product, target, version, source revision,
artifact hash, destination, file ID and moderation state. A partial upload must
not advance another product or imply a complete release. Before retrying an
uncertain upload, inspect the destination and reconcile the receipt.

Compare the production archive's loader declarations with each platform's
manifest. Core requires AE2; every addon requires Core and AE2. Guide also
requires GuideME on Forge and NeoForge, while Fabric uses AE2's native guide.
Preserve target-specific loader and Fabric API requirements. Optional data
integrations belong to Core and remain optional. Do not infer platform metadata
from the old Time manifest. Never upload test drivers or legacy aggregate JARs.

## Implementation and checks

1. Add the smallest split manifest and companion flow needed for independent
   histories, comparison-only planning and the twelve permitted uploads. Keep
   product selection explicit and reject held destinations before any write.
2. Record twenty product/target comparisons, including both platform metadata
   models. Report unknown IDs, missing dependency relations and moderation
   blockers honestly; a skipped service is not a passed comparison.
3. After the hook-created PR, run the release script self-checks and relevant
   artifact checks. Cover selection guards, no publication side effects in dry
   runs, independent state, partial failure and receipt-based retry. Build on
   the host using Java 17, 21 and 25 as required. Check runtime availability
   before starting. No new gameplay smoke campaign is required for unchanged
   runtime code; retain M10's reviewed upgrade evidence.
4. Build and stage exactly twelve production candidates. Record their hashes,
   loader/game requirements and changelogs. Verify exact archive contents and
   manifest agreement. Preview the unchanged candidate set and obtain the
   required release-text approval before any upload.
5. Verify platform access and project settings without exposing tokens. Upload
   Core first, then Guide and Debug. Read back file IDs and statuses; preserve
   receipts after each accepted file and reconcile ambiguous responses before
   retrying. Do not advance completed histories for partial staging.
6. When files are approved and downloadable, verify clean launcher resolution
   and manual installs for each staged target. Record downloaded identities,
   dependencies and production hashes. If moderation prevents this, retain an
   explicit pending gate instead of claiming completion.
7. Link candidate manifests, receipts, comparison results, approval state and
   download checks to #828 and #817. Keep both open while held products or any
   target remain incomplete. Staging twelve files does not finish M11.

Before player release, turn the verified [migration requirements](migration.md)
into concrete upgrade instructions: stop cleanly, preserve untouched world and
configuration backups with the original JAR set, install matching content
owners, and check twice after startup. Preserve both historical save paths.
Explain which optional addon owns the book or monitor; missing owners must not
silently discard existing content. Recover by restoring the backup and original
JAR set together, never by running old binaries against a converted world.
