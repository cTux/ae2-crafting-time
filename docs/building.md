# Building It

The project uses Java 17 for Minecraft 1.20.1, Java 21 for Minecraft 1.21.1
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

Keep `versions/`. Its four Gradle projects supply loader mappings, source
adapters and tests. Each target's `build/` is generated and can be cleaned
with Gradle when no builds are running. Check `run/` and `run-dev/` for
saves and reusable fixtures before removing anything there.
