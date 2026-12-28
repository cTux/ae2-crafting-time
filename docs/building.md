# Building It

The project uses Java 17 for Minecraft 1.18.2 through 1.20.1, Java 21 for Minecraft 1.21.1
NeoForge, and Java 25 for Minecraft 26.1.2 NeoForge. Gradle handles the declared
toolchains.

To build every supported version:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\build-all-versions.ps1
```

Pull requests are tested through GitHub Actions.

The [five mods](mod-split/artifacts.md) build into
`build/split-artifacts/<target>/`. Their test drivers go into
`build/split-drivers/<target>/`.

Keep `versions/`. Gradle registers each project from the [release matrix](../scripts/release-matrix.json).
Each project supplies loader mappings, source adapters and tests. Each target's `build/` is generated and can be cleaned
with Gradle when no builds are running. Check `run/` and `run-dev/` for
saves and reusable fixtures before removing anything there.

## Source ownership

Core and Time each own their portable code in `src/main/java`, their
version adapters in `src/mcCommon`, `src/mc1201`, `src/mc2612` or
`src/neoforge`, and the corresponding tests. In `shared`, `:shared:compileJava`
compiles portable Core on its own. `:shared:compileTimeJava` compiles Time
against Core. Both feed the same JVM tests and coverage check. Cross-mod
tests and integration fixtures stay in `shared/src`.

The Tests workflow runs `checkGuideSources` through `test`. It checks Guide's
pages, Time's status translations, recipes and release metadata. The Build
workflow runs `checkSplitArtifacts` on each target to compare packaged assets
and data with the product sources, including both Fabric guide paths.
Run `checkGuideResources` to do both checks locally. The files in
`versions/<target>/compatibility` describe optional integration pins for
the compatibility audit. The loader reads the metadata in the built JARs.
