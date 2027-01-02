"""Stage a sealed host build and run the shared PowerShell driver in private Ubuntu."""
import base64
from contextlib import contextmanager
import fcntl
import hashlib
import json
import os
from pathlib import Path
import shutil
import signal
import re
import subprocess
import sys
import tempfile

HOME = Path.home() / ".local/share/ae2ct"
ROOT = Path(__file__).resolve().parents[1]
JAVA = {"1.20.1-forge": 17, "1.20.1-fabric": 17, "1.21.1-neoforge": 21, "26.1.2-neoforge": 25}


def prepare(target, loader, directory, install=False):
    import minecraft_launcher_lib as mc
    game, platform = target.split("-")
    major = JAVA[target]
    java = Path(f"/usr/lib/jvm/java-{major}-openjdk-amd64/bin/java")
    native = HOME / "native"
    provider = mc.mod_loader.get_mod_loader(platform)
    version = loader.removeprefix(game + "-")
    identity = provider.get_installed_version(game, version)
    if not re.fullmatch(r"[A-Za-z0-9_.+-]+", version) or version in (".", ".."):
        raise ValueError("Invalid loader version")
    if install:
        if target == "26.1.2-neoforge":
            # Launcher-lib 8.0's supported-version filter omits the new numbering.
            mc.install.install_minecraft_version(game, native)
            provider._base.install(game, str(native), {}, str(java), version)
            mc.install.install_minecraft_version(identity, native)
        else:
            provider.install(game, native, loader_version=version, java=java)
    if not (native / "versions" / identity / (identity + ".json")).is_file():
        raise RuntimeError(f"Prepare {identity} in Ubuntu before running this profile")
    options = {"username": "Player", "uuid": "00000000000000000000000000000001",
               "token": "0", "executablePath": str(java)}
    args = mc.command.get_minecraft_command(identity, str(native), options)[1:]
    config = directory / "config"
    config.mkdir(parents=True)
    (config / "fml.toml").write_text("earlyWindowControl=false\n")
    manifest = directory / "launch.json"
    manifest.write_text(json.dumps(dict(target=target, java=major, guest=str(directory), arguments=args)))
    return manifest


def stage_bundle(source, destination):
    if source.is_symlink() or any(p.is_symlink() for p in source.rglob("*")):
        raise ValueError("Bundle must not contain links")
    shutil.copytree(source, destination)
    for path in source.rglob("*"):
        if path.is_file():
            copy = destination / path.relative_to(source)
            with path.open("rb") as a, copy.open("rb") as b:
                if hashlib.file_digest(a, "sha256").digest() != hashlib.file_digest(b, "sha256").digest():
                    raise ValueError(f"Transfer mismatch for {path.name}")


def stage_fixtures(root, stage, target):
    # Reduced Forge graphs and Fabric both need the dimension-free level.dat.
    fixtures = ("1.20.1-forge", "1.20.1-fabric") if target.startswith("1.20.1-") else (target,)
    for fixture in fixtures:
        saves = Path("test-fixtures/clients") / fixture / "saves/ae2-crafting-time"
        shutil.copytree(root / saves, stage / saves)


def suspension_identity(request, bundle):
    engine = request.get("SuspensionFixture")
    if not engine:
        return None
    target = next(t for t in json.loads((ROOT / "scripts/run-client-versions.json").read_text())
                  if t["id"] == "1.20.1-forge")
    legacy = request.get("VerificationProfile") == "neoeco-20.3"
    fixtures = {f["sha512"]: f for f in target["suspension_fixtures"] if f["engine"] == engine}
    matches = []
    for jar in (bundle / "mods").glob("*.jar"):
        with jar.open("rb") as stream:
            digest = hashlib.file_digest(stream, "sha512").hexdigest()
        if digest in fixtures:
            matches.append(dict(fixtures[digest], filename=jar.name, head=request["HeadSha"]))
    if len(matches) != 1 or (matches[0]["version"] == "20.3.0") != legacy:
        raise ValueError("Expected one exact suspension artifact matching the requested profile")
    return matches[0]


def stage_suspension_server(source, destination):
    # The original provisioned tree is immutable. The tree seal covers both Forge launchers.
    stage_bundle(source, destination)
    marker = destination / ".ae2-crafting-time-dedicated-fixture.json"
    metadata = json.loads(marker.read_text(encoding="utf-8-sig"))
    if metadata["target"] != "1.20.1-forge" or metadata["role"] != "source":
        raise ValueError("Expected a prepared Forge 1.20.1 source")
    launcher = metadata["launcher"]["path"]
    if not re.fullmatch(r"libraries/net/minecraftforge/forge/1\.20\.1-[0-9.]+/(win|unix)_args.txt", launcher):
        raise ValueError("Unexpected Forge launcher")
    relative = launcher.replace("win_args.txt", "unix_args.txt")
    metadata["launcher"] = dict(path=relative, sha256=hashlib.sha256((destination / relative).read_bytes()).hexdigest())
    marker.chmod(0o600)
    marker.write_text(json.dumps(metadata))


def run(request, bundle, stage):
    if not re.fullmatch(r"[a-z0-9-]+", request["Scenario"]) or request["Target"] not in JAVA:
        raise ValueError("Invalid smoke target or scenario")
    target = request["Target"]
    profile = "latest" if request["Latest"] else "compatible"
    relative = Path("build/ui-smoke") / target / profile / request["Scenario"]
    report = stage / relative
    connected = request.get("SuspensionServer")
    if connected:
        if target != "1.20.1-forge" or request["Scenario"] != "crafting-suspension" or request["Latest"]:
            raise ValueError("Invalid connected suspension target")
        if request.get("AcceptMinecraftEula") is not True:
            raise ValueError("Connected execution requires explicit Minecraft EULA acceptance")
        relative = relative.with_name("crafting-suspension-connected")
        report = stage / relative
        source = subprocess.check_output(["wslpath", "-au", connected], text=True).strip()
        stage_suspension_server(Path(source), stage / "server")
    else:
        report.mkdir(parents=True)
    local = stage / "bundle"
    stage_bundle(bundle, local)
    identity = suspension_identity(request, local)
    if identity:
        os.environ["AE2CT_SUSPENSION_VERSION"] = identity["version"]
    metadata = json.loads((local / "profile.json").read_text(encoding="utf-8-sig"))
    if (metadata["target"], metadata["profile"], metadata["java"]) != (target, profile, JAVA[target]):
        raise ValueError("Bundle does not match requested target, profile or Java")
    manifest = prepare(target, metadata["loader"], stage / "prepared")
    shutil.copytree(ROOT / "scripts", stage / "scripts")
    (stage / "gradle").mkdir(exist_ok=True)
    shutil.copyfile(ROOT / "gradle/mod-versions.properties", stage / "gradle/mod-versions.properties")
    stage_fixtures(ROOT, stage, target)
    if not request.get("SkipTerrainCache"):
        os.environ["AE2CT_TERRAIN_CACHE"] = str(HOME / "terrain-v1" / target / profile)
    else:
        os.environ.pop("AE2CT_TERRAIN_CACHE", None)
    args = [HOME / "pwsh/pwsh", "-NoProfile", "-File", stage / "scripts/run-ui-smoke.ps1",
            "-BundleDirectory", local, "-PreparedLaunch", manifest, "-ReportDirectory", report]
    for key in ("Target", "Scenario", "HeadSha", "CasesBase64", "StartupTimeoutSeconds"):
        args.extend(["-" + key, str(request[key])])
    if request["ProjectId"] and any(request["ProjectId"]):
        args.extend(["-ProjectId", ",".join(request["ProjectId"])])
    if request.get("FreshWorldPerCase"):
        args.append("-FreshWorldPerCase")
    for key in ("Latest", "Interactive", "ResourceFixtureOnly"):
        if request[key]:
            args.append("-" + key)
    os.environ["JAVA_HOME"] = os.environ["JAVA_HOME_" + str(JAVA[target])]
    if connected:
        args = [HOME / "pwsh/pwsh", "-NoProfile", "-File", stage / "scripts/run-connected-dedicated-ui-smoke.ps1",
                "-BundleDirectory", local, "-PreparedLaunch", manifest, "-ReportDirectory", report,
                "-AcceptMinecraftEula", "-ServerDirectory", stage / "server", "-Target", target, "-Scenario", request["Scenario"],
                "-HeadSha", request["HeadSha"], "-JavaHome", os.environ["JAVA_HOME"]]
    completed = False
    try:
        with subprocess.Popen(args, cwd=stage, start_new_session=True) as proc:
            try:
                if proc.wait(timeout=2700):
                    raise RuntimeError(f"Ubuntu runner failed with exit {proc.returncode}")
                completed = True
            finally:
                if proc.poll() is None:
                    os.killpg(proc.pid, signal.SIGTERM)
                    try:
                        proc.wait(timeout=10)
                    except subprocess.TimeoutExpired:
                        os.killpg(proc.pid, signal.SIGKILL)
                        proc.wait()
    finally:
        # Publish only this run, never merge files from a previous passing report.
        host = ROOT / relative
        if host.exists():
            host.rename(stage_archive(host))
        if not report.exists():
            raise RuntimeError("Ubuntu runner exited before creating a report")
        if identity:
            (report / "suspension-fixture.json").write_text(json.dumps(identity, indent=2))
        if connected:
            shutil.copytree(report, host, ignore=shutil.ignore_patterns("libraries", "mods", "assets", "*.jar", "*.mca"))
        else:
            shutil.copytree(report, host)
        options = report.parent / "runtime/options.txt"
        if not connected and (options.exists() or completed):
            fps = [line for line in options.read_text().splitlines() if line.startswith("maxFps:")]
            (host / "fps.txt").write_text("\n".join(fps))
            if fps != ["maxFps:60"]:
                raise RuntimeError("Minecraft did not retain the 60 FPS limit")
    if not (host / ("suspension-evidence.json" if connected else "status.json")).is_file():
        raise RuntimeError("Ubuntu runner exited without a status")


def stage_archive(host):
    return Path(tempfile.mkdtemp(prefix="previous-", dir=host.parent)) / host.name


@contextmanager
def smoke_window_space(max_gap=8):
    # Leave 750px for Crafting Tree's 250 rows at scale 3 on the 768px desktop.
    option = "general:gaps_out"
    original = json.loads(subprocess.check_output(["hyprctl", "-j", "getoption", option]))["custom"]
    top, right, bottom, left = map(int, original.split())
    if max(top, bottom) <= max_gap:
        yield
        return
    # getoption prints spaces, but keyword expects comma-separated edges.
    gaps = f"{min(top, max_gap)},{right},{min(bottom, max_gap)},{left}"
    try:
        subprocess.check_call(["hyprctl", "keyword", option, gaps])
        yield
    finally:
        subprocess.check_call(["hyprctl", "keyword", option, ",".join(original.split())])


@contextmanager
def scenario_window_space(request):
    cases = json.loads(base64.b64decode(request["CasesBase64"]))
    trinity = any(case.startswith("data-energistics-trinity-") for case in cases)
    if "ae2wcwt-terminal" not in cases:
        with terminal_gaps(trinity):
            yield
        return
    # WCWT needs 288 GUI rows. Keep Auto and preserve custom comparison viewports.
    monitors = json.loads(subprocess.check_output(["hyprctl", "-j", "monitors"]))
    display = monitors[0] if len(monitors) == 1 else {}
    mode = (display.get("width"), display.get("height"))
    if (mode not in ((1920, 1080), (1280, 768)) or display["name"] != "Virtual-1"
            or (display["x"], display["y"], display["scale"], display["refreshRate"]) != (0, 0, 1, 60)):
        with terminal_gaps(trinity):
            yield
        return
    command = ["hyprctl", "keyword", "monitor"]
    try:
        # With no vertical gaps, 1198 pixels give 300 scaled rows just below Auto 5.
        subprocess.check_call(command + ["Virtual-1,2600x1198@60,0x0,1"])
        with terminal_gaps(True):
            yield
    finally:
        subprocess.check_call(command + [f"Virtual-1,{mode[0]}x{mode[1]}@60,0x0,1"])


@contextmanager
def terminal_gaps(full_height):
    if not full_height:
        with smoke_window_space():
            yield
        return
    # Trinity needs all 768 pixels for its 256-row Plan at scale 3.
    option = "general:border_size"
    original = json.loads(subprocess.check_output(["hyprctl", "-j", "getoption", option]))["int"]
    try:
        subprocess.check_call(["hyprctl", "keyword", option, "0"])
        with smoke_window_space(0):
            yield
    finally:
        subprocess.check_call(["hyprctl", "keyword", option, str(original)])


def main():
    HOME.mkdir(parents=True, exist_ok=True)
    with (HOME / "client.lock").open("a") as lock, tempfile.TemporaryDirectory(dir=HOME) as tmp:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        if sys.argv[1] == "--prepare":
            if set(sys.argv[2:]) - JAVA.keys():
                raise ValueError("Unknown prepared target")
            for row in json.loads((ROOT / "scripts/run-client-versions.json").read_text()):
                if not sys.argv[2:] or row["id"] in sys.argv[2:]:
                    prepare(row["id"], row["compatible"]["loader_version"], Path(tmp) / row["id"], True)
            return
        if (os.environ.get("WSL_DISTRO_NAME") != "Codex-Weaselway"
                or not os.environ.get("HYPRLAND_INSTANCE_SIGNATURE")
                or os.environ.get("WAYLAND_DISPLAY") != "wayland-1"):
            raise RuntimeError("Private Weaselway desktop required")
        if json.loads(subprocess.check_output(["hyprctl", "-j", "clients"])):
            raise RuntimeError("Private desktop is already in use")
        for major in set(JAVA.values()):
            os.environ[f"JAVA_HOME_{major}"] = f"/usr/lib/jvm/java-{major}-openjdk-amd64"
        os.environ.update(LIBGL_ALWAYS_SOFTWARE="1", GALLIUM_DRIVER="llvmpipe", LP_NUM_THREADS="12")
        request = json.loads(base64.b64decode(sys.argv[1]))
        os.environ.pop("AE2CT_SUSPENSION_FIXTURE", None)
        if engine := request.get("SuspensionFixture"):
            if (request["Target"] != "1.20.1-forge" or request["Scenario"] != "crafting-suspension"
                    or engine not in ("advancedae-cpu", "neoeco-cpu", "lightningtech-cpu")):
                raise ValueError("Invalid replacement CPU suspension scenario")
            os.environ["AE2CT_SUSPENSION_FIXTURE"] = engine
        bundle = subprocess.check_output(["wslpath", "-au", sys.argv[2]], text=True).strip()
        with scenario_window_space(request):
            run(request, Path(bundle), Path(tmp))


if __name__ == "__main__":
    main()
