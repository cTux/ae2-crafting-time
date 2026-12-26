"""Exercise version-only changes without editing production artifacts."""
import io
import runpy
import zipfile
from pathlib import Path

payload = runpy.run_path(str(Path(__file__).with_name("compare-split-jars.py")))["payload"]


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
