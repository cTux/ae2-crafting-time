# Adding a Minecraft target

A supported target must be ready to deploy. Only stop at a development build
when the request explicitly limits the work to that scope.

## Source ownership

Keep Gradle configuration and dependency pins in `versions/<game>-<loader>`.
Keep the five mods' sources, translations, metadata, mixins, tests and driver
files under their own `ae2-crafting-*` roots. Standalone uses the resulting
Core, Time and Guide JARs. Never copy those sources into a bundle project.

Start with portable code in `<mod>/src/main/java` and existing shared adapters.
For a loader boundary use `<mod>/<target>/src/main/java`, `src/test/java`
and `src/testDriver/{java,resources}`. Existing split entrypoints and packaged
resources use `<mod>/<target>/{java,resources}`. Keep platform adapters separate
from split entrypoints so each compilation sees just the classes it needs.
Use `gradle/port-sources.gradle` to share compatible roots. In particular,

- Both 1.16.5 loaders use `1.16.5-common`.
- Both 1.18.2 and 1.19.2 use `legacy-forge` and their version’s `-common` root.
  Their Fabric adapters live in `legacy-fabric`. The 1.16.5 builds also reuse
  the monitor screen and selected resources from `legacy-forge`.
- The 1.20.1 loaders share `1.20.1-common`. The two NeoForge targets share
  `neoforge-common`. Check API compatibility before adding another consumer.

Keep read-only world seeds in `test-fixtures/clients/<target>`. Copy them to
a disposable runtime before launch. Never commit a live game directory.

## Completion checklist

1. Compare features with existing ports for Core, Time, Guide, Issues Monitor,
   Debug and Standalone. Document supported loader, Java, AE2, optional mods,
   dependency ranges and any upstream limits. Resolve gaps or report blockers.
2. Register each loader in `scripts/release-matrix.json`. Wire Gradle, CI,
   production JARs, driver JARs, client fixtures and first-release detection.
   Add product and loader metadata, versions, translations, installation docs
   and issue-linked changelogs. Check required and optional dependencies.
3. Run portable and target tests, artifact and driver checks, and CI. Exercise
   split and Standalone installs, feature parity and applicable integrations
   in graphical and dedicated-server checks on private Ubuntu. Record evidence.
4. Follow [release operations](mod-split/split-release-operations.md). Run
   the offline release and announcement tests. Compare against published
   files, prepare versions and rebuild as needed. Inspect Preview for the
   exact intended JARs, hashes, destinations, dependencies, notes, tags and
   partial-release markers. Check author settings and existing files.
5. Report any unverified step as pending. A successful preview and passing
   checks complete support. Stop before upload unless deployment was requested
   and the maintainer approved the exact files and text.
