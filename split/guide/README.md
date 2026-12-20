# Guide split ownership

Guide 1.0.0 owns the existing `ae2craftingtime:guide` book identity,
`ae2craftingtime:guide_book` recipes, localized pages/images and optional
NeoForge JEI discovery. Legacy sources remain available to legacy builds;
split Time and Core do not package these files.

On 1.21.1 NeoForge, the split Guide's JEI fallback also covers the exact
GuideME 21.1.19 pin: its JAR has no JEI plugin or JEI API references. The
legacy version guard remains unchanged, and other newer versions are not
assumed to need the fallback.

Core's `GuideChapterRegistry` is the independent contribution contract;
contributors register IDs, order, capability and English/Ukrainian page
references without loading Guide. `GuideChapters` renders the selected index
and validates loaded pages and links before they enter navigation or search.
Time marks functional
registration in Core only after required Time hooks finish. Guide filters the
renderer page map before navigation/search indexing. Monitor and Debug
bootstrap IDs do not mark functionality; only development tests exercise
those contribution branches until later milestones implement them.

`ae2craftingguidedriver` has a Core dependency and no Guide dependency.
Its Fabric artifact also requires Fabric API for tick callbacks during removal.
It remains installed while Guide is removed and compares the saved stack to
the exact extracted M1 gzip NBT on every phase. A failed
`guide-result.json` has `safeToSave=false` and halts the isolated process
without saving only when its `.ae2-crafting-guide-fixture.json` source and
disposable ID match `guideWorldId` for the `ae2-crafting-time` world.
