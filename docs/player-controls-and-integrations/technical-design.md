# Player Controls And Integrations Technical Design

Lifecycle: see the [scope status and evidence](spec.md).

## Presentation

`CraftConfirmTableRendererMixin` and `CraftingStatusTableRendererMixin` append
translatable TTC components to AE2's existing row descriptions and tooltips.
They do not replace AE2's table renderer.

`AbstractTableRendererMixin` scans the current plan or status list once, builds
a render-scoped `ProfileKey -> RGB` map with `TtcColor`, draws TTC backgrounds
through `TtcBadge`, and applies the independent background, color and shadow options.
It clears the context after the
render. The same path covers normal TTC and `DELAYED` rows without adding a
custom widget tree.

The screen mixins own totals and sort state:

- `CraftConfirmScreenMixin` sums known plan-row estimates and draws the total
  below CPU details.
- `CraftingCPUScreenMixin` renders the server-calculated remaining dependency critical path
  as the title when known; otherwise it uses the CPU name. The native title is
  retained when the Status-total option is off.
- both screens initialize from configured sort modes, default `2`; mode `0` is
  AE2 order, `1` shortest first and `2` longest first. Plan uses
  `TtcSort.copyPrioritizedSorted(...)` to keep missing rows first in every mode;
  Status uses `copySorted(...)` and its separate CPU-list ordering path.

Minecraft 26.1.2 uses the same behavior through `mc2612` screen copies that
adapt the upstream input and rendering API types.

## Details And Reset Flow

The registered `show_ttc_details` mouse key defaults to left-click.
`TtcDetailsKeyMapping` combines it with the current modifier state:

```text
Ctrl + bound mouse button       -> SHOW
Ctrl + Alt + bound mouse button -> RESET
```

The screen finds the entry using its table geometry, scrollbar, and displayed
sort order, with AE2's hovered stack as a fallback. `StatsChatMessages` sends a
`StatsChatC2S(outputId, amount, action)` record; the client never supplies chat
text or a trusted network id.

`StatsChatServer` resolves the player's current grid, derives its network id,
validates the output id, and applies `PlayerMessageRateLimit`. SHOW formats the
server's aggregate throughput and optional accuracy. RESET clears the
authoritative `ProfileKey`, updates persistence through `ProfilerBridge`, and
removes the local cache entry immediately.

Messages use a bound player chat type and are sent to every connected player.
The reset confirmation is the exception: it is sent as a private system message
visible only to the player who triggered the reset.
`showChatMessages = false` suppresses SHOW and reset notices, but it does not
block the reset mutation.

## Configuration

The loader common configs remain legacy migration sources. `ClientOptionsRuntime`
loads client-local `config/ae2craftingtime-client.toml`; `ServerOptionsRuntime`
loads the world's `serverconfig/ae2craftingtime-server.toml`. `OptionsScreen`
keeps separate client/server drafts. Client Done saves locally; server Done sends
a bounded update that validates authority and revision, saves before applying,
and returns effective values. Cancel discards drafts; resets use model defaults.

The server applies profiling, sample-window and outlier changes live after a
successful save. External file edits load at the corresponding startup.
See the [configuration design](../configuration-screen/technical-design.md) for
packets, permission boundaries and failure handling.

## Optional UI Adapters

### AE2: Crafting Tree

The pre-26 mixin list contains two string-target `@Pseudo` adapters for old and
new Crafting Tree widget packages. `CraftingTreeTtc` contains the shared
reflection, recursive estimate, color, and badge helpers. Identity maps prevent
two equal-looking nodes from collapsing into one result, and the traversal
cache prevents repeated recursive calculation.

Both adapters:

- request stats for node outputs;
- add known self plus child estimates recursively;
- compute tree-relative colors;
- increase vertical spacing while `showInTree` is enabled;
- add tooltip/control hints; and
- route details/reset clicks through the common server action.

Missing reflected fields, methods, or failed reflective calls return `null` and
omit the affected optional UI result.

### ME Requester

`MERequesterScreenMixin` has separate string-target `@Pseudo` implementations
in `mc1201` and `mc2612`. The latter draws through `GuiGraphicsExtractor`.
Both use `RequesterTtc` and `RequesterTtcLayout`. Each reads the
request key and wanted amount reflectively, requests both aggregate stats and
current stored network amounts, then estimates only the positive shortfall.
It draws half-scale row badges and a header total using the shared TTC, color,
and badge helpers.
Row badges fit in the seven-pixel strip below the amount fields, starting at
x=46. The `addSubWidget` hook moves only `request_status_*` widgets 64 pixels
right and reduces their width by the same amount. `RequesterTtcLayout` owns
the spacing and text fit; the item slot and status bar stay clear of the badge.

## Other Addon Boundaries

Applied Mekanistics needs no UI-specific class reference. `AeKeyAmounts` uses
the AE key's amount-per-unit contract, so chemical keys follow the same
millibucket normalization as fluids where the addon is supported.

AdvancedAE uses a shared string-target execution mixin on Forge and both NeoForge targets. It mirrors the
standard AE2 CPU dispatch, completion, job-accuracy, finish, and recent-capacity
events into `ProfilerBridge`. `StatsRequestContext` can resolve the selected
AdvancedAE CPU for status diagnostics. Missing AdvancedAE classes leave the
adapter inactive.

AE2 WCWT inherits AE2's `MEStorageScreen` craftable-entry tooltip path. A
client-only mixin filters WCWT and Wireless Crafting Terminal screens plus
Import Export Card menu contracts. It requests the
cached stats for the hovered craftable key, and appends the one-item TTC. The
terminal continues into AE2's normal Crafting Plan and CPU-selection screens.

## Localization

`TtcText` and `StatsChatServer` build Minecraft translatable components instead
of hard-coded player text. English and Ukrainian JSON files live together under
`ae2-crafting-time/resources/assets/ae2craftingtime/lang`, so every loader packages
the same keys. Placeholders and key sets must stay matched.

## Registration Boundaries

- Server execution mixins stay under `mixins`.
- AE2 and optional renderer/input mixins stay under `client`.
- 1.20.1 and 1.21.1 include Crafting Tree and ME Requester adapters.
- 1.20.1 Forge, 1.21.1 NeoForge and 26.1.2 NeoForge include the AE2 WCWT terminal adapter.
- Forge and both NeoForge targets include the AdvancedAE adapter.
- 26.1.2 registers its own ME Requester adapter and omits Crafting Tree.
- loader metadata keeps optional dependencies optional and agrees with
  `docs/dependencies.md`.
