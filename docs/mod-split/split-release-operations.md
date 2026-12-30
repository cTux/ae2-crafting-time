# Split release staging

`scripts/split-release.ps1` checks the enabled production JARs in
`build/split-artifacts`. By default it selects only changed mod and loader pairs.
Use PowerShell 7.3+, Python 3 and an authenticated GitHub CLI. Compare lists
the last stable GitHub asset for each pair and marks selected files. It walks
back through partial releases and checks downloaded files against GitHub's
SHA-256 digests. Missing history or a bad download stops the comparison.

ZIP timestamps, compression, entry order and the mod's own generated version
numbers don't trigger a release. Changes to classes, resources or dependencies
do. Check the resulting files before bumping only the selected products in
`gradle/mod-versions.properties` and `scripts/split-release.json`. Update their
notes, rebuild and preview again. When a product adds support for a new
Minecraft version, increase its minor version and reset the patch to zero.
For example, Crafting Time goes from 2.0.4 to 2.1.0. Update the new matrix
row's `initialVersion` to the first Crafting Time release for that target. Stage requires a newer product version.
An empty preview means there's nothing to publish.

To force a specific set, pass e.g. `-IncludeProduct core,time -IncludeTarget 1.20.1-forge`.
Omit either filter to include every value on that axis. Use `-FullRelease` for
all enabled files. Repeat the same options for Compare, Preview and Stage.
Verify reads the approved selection from the Stage receipt directory because
the published baselines will have moved.

For each partial product, include its exact `releaseBodyMarkers` comment from
Preview in the approved GitHub release body. Discord checks the listed targets
against the attached JARs and removes the comment before sending. Without the
comment it requires every target enabled for that product.

Check the Discord embed against that selection. Each loader groups its
Minecraft versions with links to the matching JARs. Standalone has no
separate announcement. Run `bash scripts/test-discord-release-announcement.sh`
to check the message offline.

Forge 1.18.2 and 1.19.2 each build six distributions. For ATM7, use
`mc_1_18_2_forge` and `1.18.2-forge` in the commands below.
For ATM8, follow these steps. Use Java 17 and run
`./gradlew :mc_1_19_2_forge:checkSplitArtifacts :mc_1_19_2_forge:checkSplitDrivers`
for the six production JARs and the separate ATM8 test driver. For a release,
build all targets first, then run
`pwsh ./scripts/split-release.ps1 -Mode Preview -IncludeTarget 1.19.2-forge`.
A missing baseline selects each new file on its first release. Keep the normal
version bump, approval, staging and verification steps.

## Standalone

Run `pwsh ./scripts/build-all-versions.ps1` with Python 3.9+ on PATH as
`python`. Each target builds `ae2-crafting-time-standalone` from the final
Core JAR with Time and Guide nested inside. Forge 1.18.2 and 1.19.2 need only AE2. Each mod keeps its own version.
Standalone uses `timeVersion` for its filename, upload and GitHub tag
`standalone-release-<timeVersion>`. Only change Time's version in the two
release files. If Core or Guide changes after that Standalone version ships,
bump Time before shipping another bundle. The separate Time download still
follows changed-file selection. Publish it to GitHub and CurseForge without a
separate Discord post. Core, Time and Guide keep their usual announcements.

Preview with `./scripts/split-release.ps1 -Mode Preview -IncludeProduct standalone`.
The [Standalone project](https://authors.curseforge.com/#/projects/1906288/files)
has its own CurseForge ID. Ship all enabled targets together the first time
so later comparisons have a baseline. During the initial moderation period,
check that the project is listed in the author settings. Public visibility
follows approval.

## Review and stage

Build on the host with the required Java 17, 21 and 25 installations and run
the Gradle split artifact checks before previewing. Keep a copy of the build
outputs and receipts. The preview source SHA identifies the checked-out source;
the JAR hashes identify the exact host build. Rebuild if the runtime sources
change after the M10 build and preview again.

```powershell
.\scripts\split-release.ps1 -Mode Compare
$scratch = .\scripts\smoke-output.ps1 -Mode Prepare
.\scripts\split-release.ps1 -Mode Preview > "$scratch/split-preview.txt"
```

The comparison records parsed dependency ranges from every archive, proposed
CurseForge and Modrinth required relations, and unresolved optional or unknown
Modrinth mappings. Confirm the loader declarations, game versions,
dependencies and no-driver condition for every archive. Check the live
CurseForge project and file metadata, and resolve unknown Modrinth project IDs
before claiming those comparisons passed. Check the selected CurseForge author
pages for project identity, public visibility, MIT license and enabled
third-party distribution. Keep those settings unchanged.

Review the selected filenames, hashes, dependency relations and changelogs
in the preview. The maintainer must approve that exact text and JAR set. After
approval, load the user-scoped CurseForge token without printing it. Stage sends
the token to curl on standard input, keeping it out of the process arguments. Run Stage
with PowerShell 7.3 or newer from a clean PR branch with the digest printed by
Preview:

```powershell
$env:CURSEFORGE_TOKEN = [Environment]::GetEnvironmentVariable('CURSEFORGE_TOKEN', 'User')
if ([string]::IsNullOrWhiteSpace($env:CURSEFORGE_TOKEN)) { throw 'Missing CurseForge token' }
.\scripts\split-release.ps1 -Mode Stage -ApprovalDigest '<approved digest>' -AuthorSettingsVerified -AuthorFileListVerified
```

Stage uploads selected targets in Core, Time, Guide, Issues Monitor, Debug and Standalone order. It
places a local uncertain receipt before each request and changes it to accepted
only after the author upload response contains a file ID. Keep `.split-release` backed up outside the
instance. If a request or readback fails, inspect CurseForge and reconcile the
file ID and metadata manually. Do not delete or edit an uncertain receipt and
rerun blindly. Read every accepted file ID back in the CurseForge Authors UI;
the author upload token is not a `api.curseforge.com` API key. Before staging or
resuming, confirm the exact author-side file lists and every existing receipt.
A product's `completed.json` is written only after all selected
targets have accepted receipts; this is **staging completion**, not moderator
approval, downloadable files or public release. Stop if an already uploaded
file has no receipt. Any changed JAR, metadata, note or source revision needs a
new preview and approval.

As soon as all selected uploads have accepted receipts and the file IDs match
in CurseForge Authors, publish the approved GitHub releases. Check the Discord
workflow then. Standalone skips the announcement. CurseForge moderation and
public download availability do not gate publication or announcements.

After moderation, verify each download against its preview hash. Record the
file IDs, GitHub releases and Discord workflow results in the release issue. Follow the
[release approval and announcement rules](../release.md) for each mod.

Finish every split deployment on the approved source revision after verifying
moderation, downloads and Discord. Use the same receipt directory as Stage.
Verification checks the accepted receipts and the published GitHub JAR hashes.
It automatically clears temporary smoke output, including screenshots, only
after every product passes. Never repeat Stage to retry verification.

```powershell
.\scripts\split-release.ps1 -Mode Verify -ApprovalDigest '<approved digest>'
```
