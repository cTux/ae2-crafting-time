# Building It

The project uses Java 17 for Minecraft 1.18.2 through 1.20.1, Java 21 for Minecraft 1.21.1
NeoForge, and Java 25 for Minecraft 26.1.2 NeoForge. Gradle handles the declared
toolchains.

## Check a change locally

Run [Spotless on changed Java files](java-and-modding-conventions.md#format-changed-java-files)
before pushing updates to a pull request.

Use four spaces for Java and Gradle indentation. CI checks added lines for
indentation tabs and trailing whitespace, including extra blank lines at the
end of a file. To check your edits against the last commit, run
`git -c core.whitespace=trailing-space,tab-in-indent,cr-at-eol diff --check HEAD -- '*.java' '*.gradle'`.

Run `./gradlew fastCheck` for portable Core and Time changes or guide edits.
It runs the shared tests, enforces 100% line and branch coverage and checks
the guide sources. Gradle still configures the loader projects.

To focus on one test class, run `./gradlew :shared:test --tests '*CraftProfilerTest'`.
Run `fastCheck` again before relying on the coverage report.

For loader changes, run `./gradlew test jacocoTestReport`. For packaging
changes, run `./gradlew checkAllSplitArtifacts`. Use the
[client checks](dev-client.md) for runtime behavior.

## Build all targets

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
against Core. Both compilers allow only the JDK's `java.base` module and reject
extra classpath entries. Keep loader and GUI library calls in the adapters.
Both products feed the same JVM tests and coverage check. Cross-mod
tests and integration fixtures stay in `shared/src`.

The Tests workflow runs `checkGuideSources` through `test`. It checks Guide's
pages, Time's status translations, recipes and release metadata. The Build
workflow runs `checkSplitArtifacts` on each target to compare packaged assets
and data with the product sources, including both Fabric guide paths.
Run `checkGuideResources` to do both checks locally. The files in
`versions/<target>/compatibility` describe optional integration pins for
the compatibility audit. The loader reads the metadata in the built JARs.
