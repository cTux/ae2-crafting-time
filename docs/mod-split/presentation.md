# Settings, screens and guide content

[Split specification and status](spec.md) · [Current configuration behavior](../configuration-screen/spec.md)

## One settings session

[M5's settings plan](m5-settings.md) defines the concrete key ownership,
migration, transport and verification gates for this boundary.

Core supplies the Configure entry point, internal registry, persistence,
permission checks, synchronization and shared controls. Each installed mod
owns its keys, defaults, validation, translations and behavior. Keep client
preferences local and server settings per world. Store each mod's settings
separately by scope, creating files only where settings exist. Preserve legacy
values through the [upgrade procedure](migration.md).

Keep Client and Server as text tabs above the settings panel.
Treat categories as functions. Time can supply most rows without forcing a
player through a mod picker. Our addons can add a row or section to a shared
category or register a new tab. Use stable namespaced identifiers and explicit
ordering. Hide empty groups. If an optional contributor is absent, opening or
saving settings must preserve its stored values.

| Example | Owner | Scope |
| --- | --- | --- |
| Profiling, detection and issue retention switches | Core | Server |
| Shared appearance options used by multiple screens | Core | Client |
| Plan and status display options, sort controls and personal warnings | Time | Client |
| Delivery of shared TTC notifications | Time | Server |
| Monitor-only preferences, when defined | Monitor | Client |

Do not add settings solely to populate a tab. The registry is internal.
The client may show that a feature depends on a disabled server option
without changing the player's saved preference.

Keep edits in one working session across tabs. Cancel discards pending edits.
Reset group affects only the selected group. Done validates changes and
reports their outcome. Respect the existing owner and operator rules. Keep
server controls read-only for unauthorized viewers and unavailable without
a server. Recheck permission and revision on the server. On conflict or
timeout, show which changes were accepted and allow refresh. Never silently
overwrite another operator's changes.

## Screen ownership

The [M8 Monitor plan](m8-monitor.md) defines the guide book recipe,
preserved grid storage and two-player highlight checks.

Every window we own uses Core's `UiPrimitives`. Draw the translucent dark
`WINDOW_OVERLAY` over the current scene. Draw text tabs after the panel.
The selected cyan tab opens into the panel. Inactive tabs keep their bottom
edge and use the shared muted border, which brightens on hover.
Keep tabs and actions fixed. Use `Scroll` for each overflowing list with
wheel input and a draggable thumb. Hide the track when all rows fit. Keep
client classes off the dedicated server. Core renders Configure with the same panel and text tabs. Addons register
settings through Core's contribution API. The category list and settings rows
scroll independently by wheel or draggable thumb. Keep the scope tabs and
actions fixed, remember positions during the session and omit the visible
screen heading. Preserve the screen title for narration.

Time integrates with existing AE2 and third-party screens, including controls
that call Core suspension operations. Monitor owns its block interaction,
menu and filter selection. Preserve the [monitor behavior](../../ae2-crafting-issues-monitor/README.md)
including the latest 100 incidents, active and resolved views, and highlights
visible only to the requesting player.

## One book for the installation

The [M7 Guide plan](m7-guide.md) defines stack preservation, capability-based
content and the upstream framework limits for this extraction.

Guide owns the book, discovery hooks, recipes, translations and navigation.
Our modules can contribute chapters through an internal content contract.
Guide resolves installed capabilities before building the index and cross-links.
Contributing content must never force an addon to load Guide classes.

With only Core and Guide, explain data collection and Configure. Add Time
chapters for estimates and suspension, Monitor chapters for crafting and
reading the block, and Debug chapters for collecting and sharing a sanitized
trace when those addons are present. Check English and Ukrainian navigation,
search, recipes and links with and without each contributor.

Use AE2's native guide on Fabric and GuideME on Forge and NeoForge. Keep
GuideME out of the monitor's minimal dependency set. Verify the guide book recipe and check that existing
monitors work without Guide before release.
