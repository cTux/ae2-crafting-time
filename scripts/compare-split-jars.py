"""Compare the payload of each split JAR, independent of ZIP packing and release version."""
import hashlib
import io
import json
import re
import struct
import subprocess
import sys
from pathlib import Path
import zipfile


NESTED = re.compile(r"(META-INF/(?:jars|jarjar)/ae2-crafting-(time|guide))-(\d+\.\d+\.\d+)\.jar")


def bundle_metadata(data, fabric):
    """Ignore generated references only when they match the bundled file."""
    meta = json.loads(data)
    field = "file" if fabric else "path"
    for item in meta.get("jars", []):
        match = NESTED.fullmatch(item[field])
        if not match:
            continue
        stem, product, version = match.groups()
        item[field] = stem + ".jar"
        if fabric:
            key = "ae2crafting" + product
            if meta["depends"].get(key) == "=" + version:
                meta["depends"][key] = "=<bundled>"
        elif item["version"] == {"artifactVersion": version, "range": f"[{version}]"}:
            item["version"] = "<bundled>"
    return json.dumps(meta, sort_keys=True).encode()


def payload(path, product, version):
    version = version.encode("ascii")
    entries = {}
    with zipfile.ZipFile(path) as jar:
        for entry in jar.infolist():
            name = entry.filename
            if entry.is_dir():
                continue
            if name in entries:
                raise ValueError(f"Duplicate entry {name} in {path}")
            data = jar.read(entry)
            if product == "standalone":
                match = NESTED.fullmatch(name)
                if match:
                    stem, component, nested_version = match.groups()
                    key = stem + ".jar"
                    if key in entries:
                        raise ValueError(f"Duplicate component {component} in {path}")
                    entries[key] = payload(io.BytesIO(data), component, nested_version)
                    continue
                if name in ("fabric.mod.json", "META-INF/jarjar/metadata.json"):
                    data = bundle_metadata(data, name == "fabric.mod.json")
                if name == "META-INF/ae2-crafting-time-standalone.properties":
                    data = data.replace(b"version=" + version + b"\n", b"version=\n")
                # Core owns the outer metadata. Its version is independent of the bundle.
                entries[name] = data if name.endswith(".class") else hashlib.sha256(data).digest()
                continue
            if name == "fabric.mod.json":
                metadata = json.loads(data)
                metadata.pop("version")
                data = json.dumps(metadata, sort_keys=True).encode()
            elif name in ("META-INF/mods.toml", "META-INF/neoforge.mods.toml"):
                data = data.replace(b'version="' + version + b'"', b'version=""', 1)
            elif name in (f"com/ctux/split/{product}/{product.title()}Version.class",
                          f"com/ctux/split/{product}/Bootstrap.class",
                          "com/ctux/monitor/MonitorMod.class"):
                # javac inlines VALUE in the startup log. Include the UTF-8
                # constant's length so that e.g. 1.0.9 -> 1.0.10 is a no-op.
                for prefix in (b"", b"AE2 split bootstrap: ae2craftingcore ",
                               b"AE2 split bootstrap: ae2craftingdebug "):
                    value = prefix + version
                    marker = prefix + b"<version>"
                    data = data.replace(b"\x01" + len(value).to_bytes(2, "big") + value,
                                        b"\x01" + len(marker).to_bytes(2, "big") + marker)
            entries[name] = data if name.endswith(".class") else hashlib.sha256(data).digest()
    return entries


def same_classes(pairs):
    """Batch only differing classes in one JVM. A missing tool must stop the comparison."""
    if not pairs:
        return b""
    source = Path(__file__).with_name("CompareClasses.java")
    tools = source.parent.parent / "build/release-tools/*"
    data = bytearray(struct.pack(">I", len(pairs)))
    for pair in pairs:
        for entry in pair:
            data.extend(struct.pack(">I", len(entry)))
            data.extend(entry)
    result = subprocess.run(["java", "-cp", str(tools), str(source)],
                            input=data, stdout=subprocess.PIPE, check=True).stdout
    if len(result) != len(pairs) or any(value > 1 for value in result):
        raise ValueError("Invalid class comparison result")
    return result


def differences(local, published, classes):
    if local.keys() != published.keys():
        return True
    for name, data in local.items():
        old = published[name]
        if data == old:
            continue
        if isinstance(data, dict):
            if differences(data, old, classes):
                return True
        elif name.endswith(".class"):
            classes.append((data, old))
        else:
            return True
    return False


def changed_files(pairs):
    changed = set()
    owners, classes = [], []
    for pair in pairs:
        local = payload(pair["local"], pair["product"], pair["version"])
        published = payload(pair["published"], pair["product"], pair["previous"])
        pending = []
        if differences(local, published, pending):
            changed.add(pair["file"])
        else:
            classes.extend(pending)
            owners.extend([pair["file"]] * len(pending))
    for name, same in zip(owners, same_classes(classes)):
        if not same:
            changed.add(name)
    return [p["file"] for p in pairs if p["file"] in changed]


if __name__ == "__main__":
    print(json.dumps(changed_files(json.load(sys.stdin.buffer))))
