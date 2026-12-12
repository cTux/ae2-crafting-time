# Guide parsing evidence and ownership

Scope and status: [reviewed specification](spec.md). This document records
the evidence and boundaries for the approved documentation plan; it does not
claim the planned parser comparison or UI inspection has run.

## Observed path

The archived Data Energistics resource pack feeds GuideME's
`GuideReloadListener.loadPages`, then `PageCompiler.parse`, then
`MdAst.fromMarkdown`. `MdxMdastExtension.onErrorRightIsTag` rejects the unclosed
`br` tag at the end of a paragraph. Crafting Time is not on this call path.
Pinned `PageCompiler` bytecode catches `ParseException`, constructs an AST headed
`PARSING ERROR`, and returns a `ParsedGuidePage`. This describes the fallback
implementation, not an observed screen.

`BreakCompiler` explicitly accepts `br` and emits `LytFlowBreak`. Use `<br/>`
for the diagnostic comparison because it keeps the existing tag and intended
line break. A resource correction belongs in Data Energistics; this project
documents the limitation without overriding another mod's pages or patching
GuideME's parser.

## Evidence identity

The issue records archive
`build/issue-740/archive/20261021T171842481Z-92d66f6e`. Its primary NeoForge bundle
contains Data Energistics 3.3.5, GuideME 21.1.19 and AE2 19.2.18. The captured
runtime used NeoForge 21.1.251 and Java 21.

| Input | SHA-256 |
| --- | --- |
| Data Energistics JAR | `f17f15068a638c59c1d3600c83a259ab24757e4a271d82112e1f421618bd58d0` |
| GuideME JAR | `2ce254edb931c3c3cf81d69abaf8f4ce5b871bf85e64984f366bf044173bd66a` |
| Archived latest.log | `b136b8fb7dc2bf2314ad29e314745be763bdef4aac26441c7293e2c857ed7037` |

For the parser comparison, mirror PageCompiler's newline normalization and MDX,
YAML-frontmatter, GFM-table and strikethrough syntax/AST extensions. Read originals
directly from the pinned jar. Correct only the 27 line-final bare tags in memory;
report each page's original exception and corrected result. Do not treat parsing
as proof of asset resolution, page layout, navigation or a shipped upstream fix.

## Delivery boundary

Add a short limitation to the Data row in `docs/dependencies.md`, linking the
details in `docs/ae2-addon-integration/data-energistics.md`. The integration note
lists the nine page identifiers from #753 and separates archived observations,
parser evidence and future UI checks. Existing optional metadata, version pins,
crafting qualification and TTC guide resources remain unchanged.

The exact artifacts and host Java 21 are available for isolated parser work.
No client launch is needed for this documentation scope. A future corrected-addon
UI check needs a disposable prepared client, exact artifact manifest, a way to
open each Data page, screenshots and verified client/VM cleanup.
