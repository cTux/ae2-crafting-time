"""Compare the payload of each split JAR, independent of ZIP packing and release version."""
import hashlib
import io
import json
import sys
import zipfile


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
            if product == "standalone" and name.endswith(".jar") and "/ae2-crafting-" in name:
                # Nested ZIP timestamps can change on every build.
                entries[name] = payload(io.BytesIO(data), "nested", version.decode())
                continue
            if product == "standalone":
                if name == "META-INF/ae2-crafting-time-standalone.properties":
                    data = data.replace(b"version=" + version + b"\n", b"version=\n")
                # Core owns the outer metadata. Its version is independent of the bundle.
                entries[name] = hashlib.sha256(data).digest()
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
                    data = data.replace(b"\x01" + len(value).to_bytes(2, "big") + value,
                                        b"\x01" + prefix + b"<version>")
            entries[name] = hashlib.sha256(data).digest()
    return entries


if __name__ == "__main__":
    pairs = json.load(sys.stdin.buffer)
    print(json.dumps([p["file"] for p in pairs
                      if payload(p["local"], p["product"], p["version"]) !=
                      payload(p["published"], p["product"], p["previous"])]))
