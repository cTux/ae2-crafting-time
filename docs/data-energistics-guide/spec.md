# Data Energistics guide compatibility

Status: reviewed for documentation planning

Scope: Document the observed guide-content limitation for Data Energistics
3.3.5 with GuideME 21.1.19 on Minecraft 1.21.1 / NeoForge 21.1.251.

Issue: [#753](https://github.com/cTux/ae2-crafting-time/issues/753)

Planning: [Design](technical-design.md), [plan](implementation-plan.md).
The planning review is complete. Parser verification and UI inspection remain
planned checks, not completed results.

## Expected result

Players can distinguish qualified crafting support from the known guide-content
limitation. This follows the issue's existing option to document the supported
compatibility boundary. It does not change its requirements or promise an
upstream resource fix.

The archived run reports parser failures for nine English Data Energistics pages.
Their resources contain 27 line-final bare `<br>` tags. GuideME's MDX parser
requires closed tags. Its error handler constructs a `PARSING ERROR` fallback
page; the actual in-game presentation has not been visually checked.

## Acceptance

| ID | Required result |
| --- | --- |
| G1 | The dependency inventory and Data integration note identify the exact versions, nine affected English pages, external resource ownership, and unverified visual impact. |
| G2 | A pinned-parser comparison reproduces failures for all nine original pages and parses their in-memory corrected copies after exactly 27 `<br>` to `<br/>` replacements, using PageCompiler's parser options. Preserve every other character and leave original artifacts untouched. |
| G3 | Guidance keeps ordinary crafting support separate from guide parsing. It does not blame these errors for the archived restart-fixture failure or extend the finding to untested versions, loaders, or locales. |
| G4 | No dependency pin, supported range, production code, addon resource, or packaged guide changes. No external pages are copied into this repository. |

Live UI acceptance of a corrected addon remains an upstream follow-up: when a
corrected artifact is available, open all nine pages in a disposable client and
check content and navigation. The documentation resolution must explicitly keep
that result unverified; a parser comparison cannot claim it.
