"""Package Core with Time and Guide as native nested mods."""
import json
import sys
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED


def forge1165(core, time, guide):
    # Forge 36 discovers multiple @Mod entries in one archive but predates JarJar.
    entries = {}
    descriptors = []
    for jar in (core, time, guide):
        with ZipFile(jar) as source:
            descriptor = source.read("META-INF/mods.toml").decode()
            descriptors.append(descriptor[descriptor.index("[[mods]]"):] if descriptors else descriptor)
            for item in source.infolist():
                name = item.filename
                if item.is_dir() or name in ("META-INF/mods.toml", "META-INF/MANIFEST.MF"):
                    continue
                data = source.read(item)
                if name == "pack.mcmeta" and name in entries:
                    continue
                if entries.setdefault(name, data) != data:
                    raise ValueError(f"Conflicting Standalone entry: {name}")
    entries["META-INF/mods.toml"] = "\n".join(descriptors).encode()
    entries["META-INF/MANIFEST.MF"] = (
        b"Manifest-Version: 1.0\r\nMixinConfigs: ae2craftingcore.mixins.json,ae2craftingtime.mixins.json\r\n\r\n"
    )
    version = time.name.removeprefix("ae2-crafting-time-").split("-")[0]
    entries["META-INF/ae2-crafting-time-standalone.properties"] = f"version={version}\n".encode()
    return entries


def contents(target, core, time, guide):
    if target == "1.16.5-forge":
        return forge1165(core, time, guide)
    fabric = target.endswith("-fabric")
    folder = "META-INF/jars" if fabric else "META-INF/jarjar"
    metadata = "fabric.mod.json" if fabric else folder + "/metadata.json"
    with ZipFile(core) as source:
        entries = {item.filename: source.read(item) for item in source.infolist() if not item.is_dir()}
    # Preserve Core's MixinExtras declaration on both 1.20.1 loaders.
    descriptor = json.loads(entries.get(metadata, b'{"jars":[]}'))
    for key, jar in (("time", time), ("guide", guide)):
        stem = "ae2-crafting-" + key
        version = jar.name.removeprefix(stem + "-").split("-")[0]
        if key == "time":
            entries["META-INF/ae2-crafting-time-standalone.properties"] = f"version={version}\n".encode()
        path = f"{folder}/{stem}-{version}.jar"
        entries[path] = jar.read_bytes()
        if fabric:
            descriptor["jars"].append({"file": path})
            # Fabric treats nested mods as optional unless a root requires them.
            descriptor["depends"]["ae2crafting" + key] = "=" + version
        else:
            descriptor["jars"].append({
                "identifier": {"group": "com.ctux", "artifact": stem},
                "version": {"range": f"[{version}]", "artifactVersion": version},
                "path": path, "isObfuscated": False,
            })
    entries[metadata] = json.dumps(descriptor, sort_keys=True).encode()
    return entries


def main(mode, target, output, core, time, guide):
    entries = contents(target, core, time, guide)
    if mode == "build":
        from zipfile import ZipInfo
        with ZipFile(output, "w") as jar:
            for name, data in entries.items():
                jar.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED)
    with ZipFile(output) as jar:
        if sorted(jar.namelist()) != sorted(entries):
            raise ValueError(f"Unexpected Standalone files in {output}")
        for name, data in entries.items():
            if jar.read(name) != data:
                raise ValueError(f"Standalone component mismatch in {output}: {name}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], *map(Path, sys.argv[3:]))
