# Player Controls And Integrations Spec

Status: finished

Scope: Shipped controls, common configuration and optional UI baseline.

Verification: [prepared-client coverage](../automated-ui-testing/prepared-clients-2026-09-08.md)
and [feature inventory](../feature-coverage.md).
The implemented configuration screen and later addon updates have separate verification scopes.

## Goal

Put TTC information where players already inspect AE2 crafts, make the learned
data understandable, and keep optional-mod support invisible when those mods are
absent.

## Presentation

- Show eligible plan and status row estimates using the current millisecond,
  confidence and Instant rules. Badge backgrounds, shadows and fast-to-slow
  colors are independent options and default Off.
- Keep red warnings distinct from optional relative-duration colors.
- Show the plan total below CPU details. A known Status total replaces the
  native elapsed-time title; without a known total, show the CPU name. Disabling
  the Status-total option restores AE2's original title and storage warnings remain.
- Initialize each screen from its configured sort mode (longest first by default).
  Toolbar changes last for that open screen. Plan missing rows stay first in
  every mode; known estimates precede unknown estimates within each group.
  Status applies its mode to item rows and the complete CPU list.
- Tooltips may explain throughput, retained completion intervals, confidence,
  accuracy, delay evidence, and controls. They must not expose server internals
  beyond aggregate statistics.

## Details And Reset

- Ctrl-click an eligible row or Crafting Tree node to publish a compact TTC
  summary and sample details to server chat. Timed details show the full per-second
  rate; rate-only fallback shows full per-millisecond and per-second rates.
- Ctrl-Alt-click the same target to clear retained stats for that output on the
  player's current AE2 network.
- The configurable mouse binding defaults to the left button. Ctrl and Alt are
  modifiers, not separate configurable actions.
- Reset works even when chat messages are hidden. In that mode no reset notice
  is published.
- Ignore clicks outside an eligible crafted row or node.
- The server must resolve the network, validate the structured action, apply a
  per-player two-second message cooldown, and refuse a reset when no retained
  sample exists.

## Configuration

The original common file was `ae2craftingtime-common.toml`. Current world-owned
server options use `serverconfig/ae2craftingtime-server.toml`; the common file is
a legacy migration source. See the [configuration file guidance](../configuration-screen/config-file-comments/spec.md)
for current ownership, paths and migration precedence.

| Key | Default | Range | Behavior |
| --- | --- | --- | --- |
| `enabled` | `true` | boolean | Enables profiling and server-owned stats. |
| `showInTree` | `true` | boolean | Enables AE2: Crafting Tree badges, tooltips, spacing, and clicks on pre-26 targets. |
| `showChatMessages` | `true` | boolean | Enables public Ctrl-click details and the private reset notice. Reset still happens when false. |
| `maxSamples` | `10` | 1-100 | Sets the retained throughput and runtime accuracy window per output. |
| `outlierMultiplier` | `4.0` | 1.0-1000.0 | Sets the median-relative throughput outlier boundary. |

The original common-config adapters keep their loader-specific parsing rules.
Current server options use the shared validated configuration model.
Valid changes saved with Server Options **Done** apply live after the server
successfully saves them, including sample-window and outlier settings. External
file edits load at world/server startup. The
[configuration specification](../configuration-screen/spec.md) defines current
independent display switches and defaults; the original presentation baseline
here does not require enabling disabled colors, shadows, or badge backgrounds.

## Optional Integrations

### AE2: Crafting Tree

- Available on the 1.20.1 and 1.21.1 targets, not the 26.1.2 target.
- Show each node's recursive known TTC below the node and add vertical spacing
  so badges do not cover nodes or connectors.
- Color nodes relative to the current tree and append TTC plus details/reset
  hints to the node tooltip.
- Support the two Crafting Tree widget layouts currently listed in the mixin
  configuration.

### ME Requester

- On NeoForge 26.1.2 use ME Requester 1.5.1 or a compatible newer build.
  The rules below also apply to 1.20.1 and 1.21.1. On older Forge builds,
  [configured amounts and enabled rows](../dependencies.md#forge-1192) apply instead.
- Estimate only the current network shortfall:

```text
max(0, requested amount - stored network amount)
```

- Show no badge when the requested amount is already stored. Show `No data yet`
  when a shortfall exists but throughput history is missing.
- Color visible row badges relative to one another and sum known visible rows
  into the header total.

## Compatibility And Failure Rules

- Core AE2 screens work on every supported target.
- Missing optional mods must not stop startup or change core behavior.
- A missing optional mod leaves its string-target mixin inactive. A missing
  reflected field or method omits that optional UI result.
- English and Ukrainian keys and placeholders stay matched.
- UI additions must not cover AE2 buttons, titles, item icons, table cells, or
  optional-mod content at supported GUI scales.

## Acceptance Checks

- Both screens use their configured initial mode (longest-first by default) and cycle all three modes.
- Badges, totals, tooltips, colors, and delayed text stay inside their owned
  screen areas.
- Details and reset select the same row the player sees after sorting and
  scrolling.
- The server ignores malformed, excessive, cooldown-blocked, and context-free
  requests.
- Compare defaults and ranges across the four targets with settings windows.
- Each optional integration disappears cleanly when its mod is absent, and
  26.1.2 contains no pre-26 optional UI mixins.

See [technical-design.md](technical-design.md) for the screen and packet paths.
