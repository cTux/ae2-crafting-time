"""Exercise version-only changes without editing production artifacts."""
import io
import json
import runpy
import subprocess
import tempfile
import zipfile
from pathlib import Path

comparison = runpy.run_path(str(Path(__file__).with_name("compare-split-jars.py")))
payload = comparison["payload"]


with tempfile.TemporaryDirectory() as directory:
    source = Path(directory) / "Example.java"

    def compile_example(value, padding):
        source.write_text("\n" * padding + "class Example { int value() { return %d; } }" % value)
        subprocess.run(["javac", "-g", str(source)], check=True)
        return source.with_suffix(".class").read_bytes()

    original = compile_example(1, 0)
    moved = compile_example(1, 3)
    edited = compile_example(2, 3)
    assert original != moved

    def standalone(data):
        nested = io.BytesIO()
        with zipfile.ZipFile(nested, "w") as jar:
            jar.writestr("Example.class", data)
        bundle = io.BytesIO()
        with zipfile.ZipFile(bundle, "w") as jar:
            jar.writestr("META-INF/jars/ae2-crafting-time-1.0.0.jar", nested.getvalue())
        return bundle

    pairs = [{"file": name, "product": "standalone", "local": standalone(data),
              "published": standalone(original), "version": "1.0.0", "previous": "1.0.0"}
             for name, data in [("moved.jar", moved), ("edited.jar", edited)]]
    assert comparison["changed_files"](pairs) == ["edited.jar"]


def sample(version, dependency="1.0", resource=b"guide"):
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w", compression=zipfile.ZIP_DEFLATED) as jar:
        jar.writestr("fabric.mod.json", f'{{"version":"{version}","depends":{{"core":"{dependency}"}}}}')
        jar.writestr("META-INF/mods.toml", f'version="{version}"\nversionRange="{dependency}"')
        jar.writestr("guide.md", resource)
        for name, prefix in (("CoreVersion", ""), ("Bootstrap", "AE2 split bootstrap: ae2craftingcore ")):
            value = (prefix + version).encode()
            jar.writestr(f"com/ctux/split/core/{name}.class", b"\x01" + len(value).to_bytes(2, "big") + value)
    return payload(buffer, "core", version)


before = sample("1.0.9")
assert before == sample("1.0.10")
assert before != sample("1.0.10", dependency="1.1")
assert before != sample("1.0.10", resource=b"changed")


def bundle(day, content, version="1.0.0", guide="1.0.1"):
    nested = io.BytesIO()
    with zipfile.ZipFile(nested, "w") as mod:
        mod.writestr(zipfile.ZipInfo("guide.md", (2026, 1, day, 0, 0, 0)), content)
    outer = io.BytesIO()
    with zipfile.ZipFile(outer, "w") as jar:
        jar.writestr("fabric.mod.json", json.dumps({
            "version": "1.0.2", "depends": {"ae2craftingguide": "=" + guide},
            "jars": [{"file": f"META-INF/jars/ae2-crafting-guide-{guide}.jar"}]}))
        jar.writestr("META-INF/ae2-crafting-time-standalone.properties", f"version={version}\n")
        path = f"META-INF/jars/ae2-crafting-guide-{guide}.jar"
        jar.writestr(path, nested.getvalue())
    return payload(outer, "standalone", version)


assert bundle(1, "book") == bundle(2, "book", "1.0.1", "1.0.2")
assert bundle(1, "book") != bundle(1, "different")


# Inspect the actual loader declarations independently of the packaging code.
root = Path(__file__).resolve().parents[1]
products = {p["id"]: p for p in json.loads((root / "scripts/split-release.json").read_bytes())["products"]}
versions = dict(line.split("=") for line in (root / "gradle/mod-versions.properties").read_text().splitlines())
for row in json.loads((root / "scripts/release-matrix.json").read_bytes()):
    assert "standalone" in row.get("products", products)
    folder = root / "build/split-artifacts" / row["id"]
    suffix = f'-{row["loader"]}-{row["minecraftVersion"]}.jar'
    for key, product in products.items():
        product["version"] = versions.get(key + "Version." + row["id"], versions[key + "Version"])
    names = {k: f'{p["stem"]}-{p["version"]}' for k, p in products.items()}
    with zipfile.ZipFile(folder / (names["standalone"] + suffix)) as archive:
        assert archive.read("META-INF/ae2-crafting-time-standalone.properties") == (
            f'version={products["standalone"]["version"]}\n'.encode())
        if row["id"] == "1.16.5-forge":
            descriptor = archive.read("META-INF/mods.toml").decode()
            assert descriptor.count("[[mods]]") == 3
            for key in ("core", "time", "guide"):
                assert f'modId="{products[key]["modId"]}"' in descriptor
            assert not any(name.endswith(".jar") for name in archive.namelist())
            continue
        fabric = row["loader"] == "fabric"
        meta = json.loads(archive.read("fabric.mod.json" if fabric else "META-INF/jarjar/metadata.json"))
        paths = [j["file" if fabric else "path"] for j in meta["jars"]]
        components = ("time", "guide")
        assert len(paths) == len(components) + (row["minecraftVersion"] == "1.20.1")
        assert sorted(paths) == sorted(name for name in archive.namelist() if name.endswith(".jar"))
        for key in components:
            product = products[key]
            path = next(path for path in paths if path.endswith("/" + names[key] + ".jar"))
            assert archive.read(path) == (folder / (names[key] + suffix)).read_bytes()
            if fabric:
                assert meta["depends"][product["modId"]] == "=" + product["version"]
            else:
                record = next(j for j in meta["jars"] if j["path"] == path)
                assert record["identifier"]["artifact"] == product["stem"]
                assert record["version"]["artifactVersion"] == product["version"]
