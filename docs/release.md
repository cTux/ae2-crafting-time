# Release

Follow [release operations](mod-split/split-release-operations.md) to compare,
preview, stage and verify the enabled products. Check all four loader targets per
product. Release only changed targets by default. Get approval for the exact files and text before publishing.

Use [the product configuration](../scripts/split-release.json) for project IDs
and release notes, [the loader matrix](../scripts/release-matrix.json) for
targets and [mod versions](../gradle/mod-versions.properties) for filenames.

The offline check requires PowerShell 7.3+ (`pwsh`). Windows PowerShell 5.1
counts the four targets as one array. After building the JARs with
`./gradlew splitArtifacts`, run `pwsh ./scripts/test-split-release.ps1`
to exercise upload failures, retries and verification offline.

## CurseForge discovery

Only Crafting Time lists [Just Enough Crafting Tree](ae2-addon-integration/ject-release-relation.md)
as an optional suggestion on targets with a matching file. This helps players
find the viewer. It adds no install requirement, bundled code or integration claim.

Both PowerShell and Bash users run `pwsh ./scripts/split-release.ps1 -Mode Preview`.
Check the file IDs in `curseDiscovery` before extending the loader matrix.

## Cleanup after deployment

Before making previews, run `$scratch = ./scripts/smoke-output.ps1 -Mode Prepare`.
Use that disposable directory for temporary notes, screenshot crops and
verification downloads. Keep permanent release assets and receipts outside
it. The directory is scoped to the checkout and source commit.

A successful deploy clears the completed smoke runs recorded by this clone,
including linked worktrees and custom archive destinations. To finish the deployment,
[verify the published files](mod-split/split-release-operations.md). Staging alone keeps the evidence for GitHub and Discord.

The runner records the campaign, archived copy, live reports and sealed
bundles. Cleanup removes their screenshots, logs and other generated files.
It leaves changed directories, active runs, reusable server fixtures, release
JARs and receipts alone. Keep anything needed beyond publication outside the
smoke directories. If another campaign holds the lock, the last campaign performs the queued cleanup when it exits. To retry cleanup alone after verification, run
`pwsh -NoProfile -File scripts/smoke-output.ps1 -Mode Clean -ReleaseCommit <source-sha>`.

## Release notes and names

- Read [the project writing skill](../.codex/skills/ae2-crafting-time-writing/SKILL.md)
  before writing anything that will appear on GitHub, Modrinth, or CurseForge.
- Write changelogs for players, not as raw commit logs. Use natural sentences
  grouped under `ADDED`, `FIXED`, `IMPROVED`, `DELETED`, or `CHANGED`; skip empty
  categories.
- End every GitHub and Discord release-note item with its linked source GitHub
  issue, for example `- Something was fixed ([#111](https://github.com/cTux/ae2-crafting-time/issues/111))`.
  Use a manual changelog when automatic commit conversion does not produce those links.
- Include one image when reviewed smoke evidence exists for a player-visible
  change; otherwise include none. Choose the
  release's highest-effort player-visible feature or fix and crop its reviewed
  smoke-test evidence to the relevant area instead of using a full screenshot.
  Inspect the crop before publishing and exclude account data, tokens, chat,
  server addresses, coordinates, and unrelated worlds. The exact image is part
  of the release-body approval preview. Discord must upload it as an inline
  attachment in the release's single message, not leave it as a remote image
  link or send it separately.
- Conventional commit subjects are converted into those categories and stripped
  of commit types, scopes, and hashes. A manual `-Changelog` must already use the
  same `### CATEGORY` Markdown headings.
- Use `-Changelog` only when every affected matrix row has the same notes. If any
  note applies to only some rows, pass `-ChangelogPath` with a JSON object whose
  `all` value contains common Markdown and whose matrix-row keys contain only
  their specific Markdown. The dry run prints each JAR's final platform
  changelog and keeps row-specific notes out of unrelated uploads.
- Read the relevant commit subjects before the dry run. If automatic conversion
  would still sound like a commit log, prepare a manual `-Changelog` in the
  project voice.
- Keep platform descriptions casual and useful. Explain what the mod helps with,
  mention compatibility that matters, and leave out hype or generic AI wording.
- Omit the Availability section and any sentence about skipped platforms for
  every mod, including manually prepared releases. For Time releases without
  Modrinth, follow the [Discord link rules](discord-release-announcements.md).
- Name the GitHub Release with only the mod version, for example `1.0.5`. Put
  loader, Minecraft version, artifact, and categorized changelog details in the
  release body. Use the deterministic `release-<mod-version>` tag so a repeated
  deploy cannot publish the same version twice.

After it succeeds:

1. Verify the GitHub Release contains one loader-explicit JAR for every approved target and no other JARs.
2. If uploading to Modrinth, verify each new version is listed with the expected loader and game version.
3. Confirm CurseForge accepted every upload. Public visibility can lag, and the author upload token may not be authorized for the public files read endpoint.
4. Merge the hook-created release PR and verify `origin/master` contains the next patch `modVersion`.

To mirror each published GitHub Release into Discord, include its same full
release description, GitHub link, and direct links to every JAR. Follow
[Discord release announcements](discord-release-announcements.md), including
the one-message and attached-image requirements; a link-only post is
insufficient. If the complete announcement exceeds Discord's content limit,
revise and reapprove the release body before publishing it instead of splitting
or truncating the Discord copy.
