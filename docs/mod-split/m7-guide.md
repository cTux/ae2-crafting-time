# M7 independent ecosystem Guide

[Scope and status](spec.md) · [M7 #824](https://github.com/cTux/ae2-crafting-time/issues/824)

Extract the book, recipes, translations, pages and discovery integrations into
Guide 1.0.0. Guide requires Core and AE2, plus GuideME on Forge/NeoForge. Fabric
uses AE2's native guide. The book must work without Time. Preserve existing
stacks and content identities rather than manufacturing a new item registry ID.

## Existing book identities

M1's archived `m1-before-stop.txt` files under
`build/m1/5d9c58e014709d0b6d2afd49e6fb1c60451326d2/<target>/<fixture>/archive/evidence/`
record these actual representations:

| Target | Captured stack |
| --- | --- |
| Forge 1.20.1 | `guideme:guide` with NBT `guideId:"ae2craftingtime:guide"` |
| Fabric 1.20.1 | `minecraft:book` with boolean `ae2craftingtime:guide` and translated display name `item.ae2craftingtime.guide` |
| NeoForge 1.21.1 and 26.1.2 | `guideme:guide` with component `guideme:guide_id=ae2craftingtime:guide` |

`ae2craftingtime:guide` is a guide identity/marker, not a custom item registration.
Keep it, `ae2craftingtime:guide_book`, the Fabric translation key and Fabric's
`ae2craftingtime:index.md` entry intact. Guide removal does not remove the
underlying vanilla or GuideME item registration while its owner remains present;
prove actual preservation with the runs below rather than relying on that inference.

## Production boundaries

Replace Guide's generated bootstrap with target adapters and explicit resources.
Move the shared guide directory, Ukrainian subtree, images and
`guideme_guides/guide.json` from the legacy resource closure into Guide. Retain
target recipe formats: Forge conditional NBT, NeoForge components and 26.1.2's
ingredient syntax. Audit translation ownership so moving book keys does not
remove strings required by Time or Core.

On Fabric, port `CraftingTimeGuideBook`, its recipe-result mixin and item-use
callback without relying on the legacy Time entrypoint. Preserve ordinary
unmarked-book behavior. These are required book-function hooks, not optional UI
decorations. On NeoForge retain the optional `GuideMeJeiPlugin` discovery path
with safe loading when JEI is absent. Reuse each target's production remapping
pipeline and inspect packaged resources/classes for duplicate ownership.

Use a small internal chapter-contribution contract independent of Guide classes.
Contributors supply stable identity, order, capability requirement and localized
content references; Guide validates and builds its index/cross-links after
resolving actual installed capabilities. Filter search/discovery as well as
visible navigation. No dangling link or hidden feature page should advertise
an unavailable capability through another entry point.

Core owns the registration record; Guide resolves it only while installed.
For each enabled chapter, both the actual loaded English page and the declared
Ukrainian resource must exist. Guide parses the selected localized content
under the stable English page ID, then validates links before indexing. This
permits distinct localized resource paths without dangling navigation.

Core+Guide explains collection and Configure. Functional Time enables its
chapters. Monitor/Debug bootstrap IDs alone do not establish feature availability.
Use development-only capability contributors to test those contract branches;
actual monitor crafting/help and Debug trace instructions are qualified with M8
and M9. Do not publish invented operational instructions for unimplemented features.

## Framework boundary

Pinned Forge and NeoForge AE2 builds require GuideME themselves. Removing it
therefore prevents those AE2 installations from loading, even with Guide absent.
Record the real loader diagnostic and its declaring dependency; do not claim a
successful framework-free Core/Monitor runtime on those pins. Core and Monitor
must gain no additional direct GuideME requirement from this extraction.

Verify Core/Time operate with the Guide addon absent while upstream-required
libraries remain installed. Verify Guide declares its own direct requirement.
Fabric keeps its native AE2 guide path without a GuideME dependency. Actual
Monitor crafting without Guide is an M8 gate, including its independent recipe;
M7 must not claim that future recipe already works.

## Preservation runs

For every target, verify the archived M1 manifest, copy the matching player
inventory or extract the exact serialized book stack from a copied save, and
retain both input hash and decoded identity/count/tags/components. Import those
bytes through the target's actual stack codec into a fresh marked disposable
world. A freshly generated equivalent-looking book alone is not legacy evidence.
The inspected M1 book occupies inventory slot 1. Through 1.21.1 read it from
`level.dat` at `Data.Player.Inventory`; on 26.1.2 read `Inventory` from
`players/data/00000000-0000-0000-0000-000000000000.dat`. Extract the complete item
compound from a copy, remove only its inventory-placement `Slot` field, and
retain it as a standalone gzip NBT root for driver import. Hash both the source
and extracted file and compare all remaining fields after target codec loading.
Preserve the archive and never open/save whole M1 worlds without their Monitor
content owner. Do not mutate the sole original inventory or save.

Start with Core+Guide and required dependencies. Open the imported legacy book,
record its exact representation, stop cleanly, start again and verify identity,
count, custom name, tags/components and opening. On a fresh copy remove Guide
while retaining the underlying item owner, start and inspect the stack, then
stop and restart without Guide to prove persisted preservation. Reinstall Guide,
start and open the same stack, then repeat a clean restart/open check. Retain
each phase's artifact graph, stack comparison, save hashes and process lifecycle.
If an unresolved stack would be discarded, stop before saving and report a failed
preservation gate; restore the matching backup and binaries before retrying.

Missing-framework negatives use separate disposable installations and must not
save book-containing worlds after registry resolution fails. They prove loader
diagnostics, not a successful removal migration.

## Verification matrix

Run on Forge/Fabric 1.20.1, NeoForge 1.21.1 and NeoForge 26.1.2 with Java
17/17/21/25. Reuse prepared native manifests, guide-book fixture behavior and an
isolated Guide driver. Revalidate source markers and sealed dependency hashes.
Use the current VM guard, bounded phases, exact process ownership and clean
shutdown. No new launcher is required.

| Case | Required evidence |
| --- | --- |
| Core+Guide, no Time | Craft/open book; collection and Configure content; no Time-only navigation/search/links |
| Core+Time+Guide | Time chapters, existing plan/status documentation and working cross-links |
| Contribution contract | Development-only Monitor/Debug capability present/absent cases; stable ordering and no dangling references, clearly separate from M8/M9 feature evidence |
| Both languages | Actual English/Ukrainian screenshots of index, navigation, search, recipe and representative chapters; readable layout and functioning links |
| Legacy stack lifecycle | Exact imported M1 stack and every preservation phase above on all four targets |
| Discovery | Optional JEI present/absent on supported adapters, plus native discovery/ordinary-book control on Fabric |
| Missing Guide/framework | Core/Time without Guide; genuine upstream framework diagnostics; no false framework-free claim |
| Dedicated startup | Guide resources/registration load without client-only initialization |
| Packaging | Exact book/recipe identities, production remapping and no Guide content duplicated into Time/Core |

Keep focused static link/resource checks and stack codec tests separate from
native opening and visual evidence. Bind results to tested SHA and JAR hashes;
report local checks separately from CI in #824/#817. M7 completion does not
complete full-world migration, Monitor crafting or Debug operation.

The compatible Fabric AE2 15.1.0 bundled guide has contents navigation but no
search screen or search index UI (also true of the development pin 15.4.12).
Its M7 native gate covers the filtered page set, visible navigation, links and
recipe. Search UI and search-result checks apply to Forge/NeoForge GuideME
targets; do not report a Fabric search screenshot or infer search support.
