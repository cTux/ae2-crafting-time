"""Package Core with Time and, where supported, Guide as native nested mods."""
import json
import sys
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED


def contents(target, core, time, guide):
    fabric = target.endswith("-fabric")
    folder = "META-INF/jars" if fabric else "META-INF/jarjar"
    metadata = "fabric.mod.json" if fabric else folder + "/metadata.json"
    with ZipFile(core) as source:
        entries = {item.filename: source.read(item) for item in source.infolist() if not item.is_dir()}
    # Preserve Core's MixinExtras declaration on both 1.20.1 loaders.
    descriptor = json.loads(entries.get(metadata, b'{"jars":[]}'))
    if (guide is None) != (target == "1.19.2-forge"):
        raise ValueError(f"Unexpected Guide selection for {target}")
    components = [("time", time)]
    if guide is not None:
        components.append(("guide", guide))
    for key, jar in components:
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


def main(mode, target, output, core, time, guide=None):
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
