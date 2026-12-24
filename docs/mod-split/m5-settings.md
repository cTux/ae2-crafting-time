# M5 shared settings and controls

[Scope and status](spec.md) · [M5 #822](https://github.com/cTux/ae2-crafting-time/issues/822)

Core owns Configure, the internal contribution registry, working sessions,
persistence and authorized synchronization. Preserve the existing Client/Server
screen layout. The [Configure follow-up](https://github.com/cTux/ae2-crafting-time/issues/860)
uses Core text tabs and scrolling within that layout. Monitor extraction remains M8; Time behavior remains M6.

## Exact key ownership

Keep existing key spellings and defaults. Prefix registry identities with the
owner mod ID; client/server are scopes, not mod owners. The current
`OptionFeature.Owner` enum names scopes and must not be mistaken for ownership.

| Owner and scope | Existing keys |
| --- | --- |
| Core server | `enabled`, `saveHistory`, `accuracyRecording`, `waitingTracking`, `delayedDetection`, `recurrentDetection`, `noProviderDetection`, `noPowerDetection`, `noSpaceDetection`, `noChannelDetection`, `noTargetDetection`, `inputBlockedDetection`, `advancedAe`, `neoEco`, `ae2LightningTech`, `appliedMekanistics`, `chanceOutputDetection`, `craftingSuspension`, `issueHistory`, `maxSamples`, `outlierMultiplier`, `minimumNoProgressSeconds`, `typicalDurationMultiplier` |
| Time server | `notifyOnDelayed`, `showChatMessages` |
| Core client | `textShadow`, `showEmoji`, `badgeBackground`, `badgeOpacity`, `badgeColor` |
| Time client displays | `planRows`, `instantStatus`, `planTotal`, `statusRows`, `compactStatusAmounts`, `compactHoverNumbers`, `statusTotal`, `cpuCardTotal`, `showInTree`, `meRequester`, `ttcColors`, `accuracyDetails`, `detailedTooltips`, `controlHints` |
| Time client warnings | `waitingStatus`, `collectingStatus`, `delayedStatus`, `chanceOutputStatus`, `recurrentStatus`, `noProviderStatus`, `noPowerStatus`, `noSpaceStatus`, `noChannelStatus`, `noTargetStatus`, `inputBlockedStatus`, `receiveCraftWarnings` |
| Time client controls | `planSortControl`, `statusSortControl`, `cpuSortControl`, `ttcDetailsClick`, `resetHistoryClick`, `providerLocateClick`, `planSort`, `statusSort` |
| Time client colors | `fastColor`, `middleColor`, `slowColor`, `waitingColor`, `delayedColor`, `collectingColor`, `totalColor`; preserve `waitingColor` despite its lack of current rendering effect |
| Monitor, Guide, Debug | No new keys merely to populate a category; preserve unknown/absent-owner input without inventing preferences |

Use `ClientConfigFile.colorKey(BADGE)` for the Core badge-color key without
renaming it. Shared appearance belongs to Core; TTC-specific colors remain Time.
Add a coverage assertion that every serialized legacy key has exactly one owner,
including retained keys not shown as editable rows. Keep legacy runtime adapters
able to read the existing model while split runtime obtains values from owners.

## Persistence and migration

Use `config/<owner-mod-id>-client.toml` and world
`serverconfig/<owner-mod-id>-server.toml` for split ownership. Time therefore keeps
its existing `ae2craftingtime-client.toml` and `ae2craftingtime-server.toml` names;
those files can contain historical Core keys. Do not destructively rewrite them
during migration. Preserve unowned/unknown fields on later writes as well.

Input precedence is an established destination, then the existing scoped legacy
file, then `config/ae2craftingtime-common.toml`, then defaults. Before importing,
retain a recoverable copy and hash of the original input. Mark migration per
owner/scope only after its validated destination is durably written. Time's
same-path migration needs the same preservation discipline; never use path
existence alone as proof that its old mixed-owner format was migrated.

Create owner files only when that owner registers actual settings. Preserve
absent-owner values and allow later first-time import from retained legacy data.
Do not write defaults over an unreadable source. Validate fields individually,
report failures and preserve recoverable bytes. Use safe replacement for writes;
if a write fails, leave the previous file and migration state recoverable.

Test first import, edit, second startup and contributor removal/reinstallation.
Imported values must not overwrite later edits. Use copied M1 settings, not the
protected worlds. Keep legacy builds in separate installations; do not load
legacy Time alongside split Core or share their active write ownership.

## Registry and session

Register internal contributions with stable namespaced key/category IDs, explicit
order, validation, translations and defaults. Allow existing category rows and
new tabs without adding a mod-picker step. Hide empty groups. Bind the existing
Client/Server navigation to one working session. Cancel discards edits; reset
group changes only that group. No production dummy settings are allowed: test
new-tab/empty-group behavior with development-only contributors.

Reuse the target `OptionsBaseScreen` adapters and the established presentation
of `OptionsScreen` and `ServerOptionsScreen`. Keep the split client settings
runtime independent of `StatsNetwork`, warning packets and Time rendering side effects. Existing `OptionsSession` saves client changes
before the server response; preserve explicit per-scope outcomes so rejection
or timeout never misleadingly reports that all changes were discarded or saved.

The split Core adapter keeps the established 430 GUI-unit Client/Server layout
and the same working-session navigation. The legacy `OptionsScreen` classes
remain in the Time source set because their direct `StatsNetwork`, TTC, warning
and rendering references cannot enter Core's dedicated-safe JAR. Core's
`CoreConfigureScreen` extends the target `OptionsBaseScreen` and applies the same widgets to registered owner rows; the
shared `UiPrimitives` geometry and canvas operations are used by Core and the
existing Monitor adapters. This leaves the legacy screen available to legacy
builds while the split Configure entry has no Time class dependency.

## Core transport and trust

Replace Core's no-op `CoreOptionsDelivery` default with an independent settings
transport. Keep the legacy fixed v3/38-byte `ServerOptionsWire` protocol isolated;
do not silently reinterpret it as namespaced contributions. Use an explicit Core
schema/capability and bounded key counts, identifier lengths and value payloads.
Reject unknown owners/keys, invalid types, invalid ranges and duplicate keys.
Send snapshots only over a negotiated Core settings capability.

An update carries the session's server revision and registered server settings,
never a trusted client permission flag or world identity. Resolve the active
world and authenticated sender on the server thread. Preserve permission level 4
or singleplayer-owner authority using the target's existing permission adapter.
Recheck permission and revision before writing. Reject stale edits and return the
current authorized snapshot; never overwrite another operator's update.
Clear pending edits/snapshots on disconnect or server change. Unauthorized users
see read-only controls; outside a server show them unavailable. Report timeout,
rejection and accepted scopes, with an explicit refresh path.

## Configure and reusable controls

Register Configure for Core through Forge `ConfigScreenHandler`, NeoForge
`IConfigScreenFactory`, and optional Fabric Mod Menu. Keep all client entrypoints
side-isolated and load safely without Mod Menu. Do not import legacy client
bootstrap registration wholesale.

Extract reusable layout, panel, text-tab, row, scrolling, tooltip and hit-test
primitives from `MonitorView` and its legacy/26.1.2 `MonitorScreen` adapters.
Keep menu access, incident filtering and network interaction with Monitor.
Verify the primitives through development fixtures without prematurely shipping
M8's monitor extraction into the settings dependency graph.

## Verification gates

Use focused model/persistence/protocol checks for complete key ownership,
contribution ordering, missing contributors, reset scope, cancel, validation,
partial writes and repeated migration. Check malformed/oversized messages,
revision conflicts and permission rejection without trusting client claims.

On Forge/Fabric 1.20.1, NeoForge 1.21.1 and NeoForge 26.1.2, open actual Core
Configure with no feature addon and inspect Client/Server layout, shared rows,
empty groups and save/cancel/reset. Use driver-only contributors to demonstrate
new tabs and missing-owner preservation. Capture English and Ukrainian labels,
clipping, scrolling and hit testing; this is visual acceptance, not only model
simulation. Fabric without Mod Menu must load; with Mod Menu its real entry
opens Configure. Preserve existing UI exclusions and target-specific behavior.

Reuse M3/M4 prepared clients, version driver adapters and dedicated provisioning.
Adapt the isolated Core driver for settings transport and real screen interaction;
server-engine results alone do not prove UI acceptance. Run connected operator
and nonoperator requests, stale edits and server rejection. Sequential controlled
requests may prove revision conflicts but must not be described as simultaneous
two-player UI evidence. Check no-server state and timeout separately.

Dedicated startup on every target must load settings and transport without
initializing UI classes. Revalidate source markers and sealed graphs; preserve
M1 settings originals. Guest Java remains 17/17/21/25. Use the current VM guard,
bounded phases, exact processes, reviewed screenshots and clean shutdown.
Report tested SHA, hashes, timing and case results separately from GitHub CI.
Record evidence in #822 and #817; M5 completion does not complete M6 or M8.
