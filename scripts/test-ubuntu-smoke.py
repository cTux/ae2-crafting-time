"""Run under Ubuntu with python3 scripts/test-ubuntu-smoke.py."""
import base64
import runpy
import tempfile
import unittest
from pathlib import Path
from unittest.mock import call, patch

runner = runpy.run_path(str(Path(__file__).with_name("ubuntu-smoke.py")))


class StagingTest(unittest.TestCase):
    def test_suspension_profile_rejects_unknown_mismatched_and_duplicate_jars(self):
        import json
        versions = json.loads(Path(__file__).with_name("run-client-versions.json").read_text())
        fixtures = next(t["suspension_fixtures"] for t in versions if t["id"] == "1.20.1-forge")
        legacy = next(f for f in fixtures if f["version"] == "20.3.0")
        request = {"SuspensionFixture": "neoeco-cpu", "HeadSha": "a" * 40}
        identify = runner["suspension_identity"]
        with tempfile.TemporaryDirectory() as tmp:
            bundle = Path(tmp)
            mods = bundle / "mods"
            mods.mkdir()
            (mods / "neoecoae-20.3.0.jar").touch()
            with self.assertRaises(ValueError):
                identify(request, bundle)
            with patch("hashlib.file_digest") as digest:
                digest.return_value.hexdigest.return_value = legacy["sha512"]
                with self.assertRaises(ValueError):
                    identify(request, bundle)
                request["VerificationProfile"] = "neoeco-20.3"
                self.assertEqual(identify(request, bundle)["version"], "20.3.0")
                (mods / "duplicate.jar").touch()
                with self.assertRaises(ValueError):
                    identify(request, bundle)

    def test_forge_copy_uses_linux_launcher_without_changing_source(self):
        import json
        import hashlib
        with tempfile.TemporaryDirectory() as tmp:
            source = Path(tmp) / "original"
            local = Path(tmp) / "local"
            folder = "libraries/net/minecraftforge/forge/1.20.1-47.4.23/"
            (source / folder).mkdir(parents=True)
            (source / folder / "unix_args.txt").write_bytes(b"linux")
            marker = ".ae2-crafting-time-dedicated-fixture.json"
            data = {"target": "1.20.1-forge", "role": "source", "launcher": {"path": folder + "win_args.txt"}}
            (source / marker).write_text(json.dumps(data))
            runner["stage_suspension_server"](source, local)
            self.assertEqual(json.loads((source / marker).read_text()), data)
            self.assertEqual(json.loads((local / marker).read_text())["launcher"], {
                "path": folder + "unix_args.txt", "sha256": hashlib.sha256(b"linux").hexdigest()})
            data["launcher"]["path"] = "../win_args.txt"
            (source / marker).write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError, "Unexpected Forge launcher"):
                runner["stage_suspension_server"](source, Path(tmp) / "invalid")

    @patch("subprocess.check_call")
    @patch("subprocess.check_output")
    def test_crafting_tree_window_space(self, read, write):
        read.return_value = b'{"custom":"10 16 10 12"}'
        command = ["hyprctl", "keyword", "general:gaps_out"]
        with self.assertRaisesRegex(RuntimeError, "client failed"):
            with runner["smoke_window_space"]():
                write.assert_called_once_with(command + ["8,16,8,12"])
                raise RuntimeError("client failed")
        self.assertEqual(write.call_args_list, [
            call(command + ["8,16,8,12"]), call(command + ["10,16,10,12"])])
        write.reset_mock()
        read.return_value = b'{"custom":"4 16 20 12"}'
        with runner["smoke_window_space"]():
            write.assert_called_once_with(command + ["4,16,8,12"])
        write.assert_called_with(command + ["4,16,20,12"])
        write.reset_mock()
        read.return_value = b'{"custom":"8 20 8 20"}'
        with runner["smoke_window_space"]():
            write.assert_not_called()
        write.assert_not_called()

    @patch("subprocess.check_call")
    @patch("subprocess.check_output")
    def test_trinity_uses_full_height_and_restores_the_desktop(self, read, write):
        read.side_effect = [b'{"int":1}', b'{"custom":"8 20 8 20"}', b'{"custom":"8 20 8 20"}']
        request = {"CasesBase64": base64.b64encode(b'["data-energistics-cpu","data-energistics-trinity-cpu"]')}
        with self.assertRaisesRegex(RuntimeError, "client failed"):
            with runner["scenario_window_space"](request):
                raise RuntimeError("client failed")
        self.assertEqual(write.call_args_list, [
            call(["hyprctl", "keyword", "general:border_size", "0"]),
            call(["hyprctl", "keyword", "general:gaps_out", "0,20,0,20"]),
            call(["hyprctl", "keyword", "general:gaps_out", "8,20,8,20"]),
            call(["hyprctl", "keyword", "general:border_size", "1"])])
        write.reset_mock()
        with runner["scenario_window_space"]({"CasesBase64": base64.b64encode(b'["craft-lifecycle"]')}):
            write.assert_not_called()
        write.assert_not_called()

    @patch("subprocess.check_call")
    @patch("subprocess.check_output")
    def test_wcwt_preserves_auto_and_restores_only_prepared_displays(self, read, write):
        request = {"CasesBase64": base64.b64encode(b'["ae2wcwt-terminal"]'), "Target": "1.21.1-neoforge"}
        for width, height in [(1920, 1080), (1280, 768)]:
            read.side_effect = [
                (f'[{{"width":{width},"height":{height},"name":"Virtual-1","x":0,"y":0,'
                 '"scale":1,"refreshRate":60}]').encode(), b'{"int":1}', b'{"custom":"8 20 8 20"}']
            with self.assertRaisesRegex(RuntimeError, "client failed"):
                with runner["scenario_window_space"](request):
                    raise RuntimeError("client failed")
            command = ["hyprctl", "keyword", "monitor"]
            self.assertEqual(write.call_args_list[0], call(command + ["Virtual-1,2600x1198@60,0x0,1"]))
            self.assertEqual(write.call_args_list[-1], call(command + [f"Virtual-1,{width}x{height}@60,0x0,1"]))
            write.reset_mock()
        read.side_effect = [b'[{"width":2600,"height":1111}]', b'{"custom":"8 20 8 20"}']
        with runner["scenario_window_space"](request):
            write.assert_not_called()
        request["Target"] = "1.20.1-forge"
        read.side_effect = [b'[]', b'{"custom":"8 20 8 20"}']
        with runner["scenario_window_space"](request):
            write.assert_not_called()

    def test_reduced_forge_and_fabric_share_world_metadata(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            targets = ("1.20.1-forge", "1.20.1-fabric")
            for target in targets:
                saves = root / "test-fixtures/clients" / target / "saves/ae2-crafting-time"
                saves.mkdir(parents=True)
                (saves / "level.dat").write_text(target)
            for target in targets:
                stage = root / target
                runner["stage_fixtures"](root, stage, target)
                self.assertEqual({f.read_text() for f in stage.rglob("level.dat")}, set(targets))

    def test_stage(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "source"
            source.mkdir()
            artifact = source / "driver"
            artifact.write_bytes(b"driver")
            runner["stage_bundle"](source, root / "copy")
            self.assertEqual((root / "copy/driver").read_bytes(), b"driver")
            with patch("shutil.copytree", return_value=None):
                (root / "copy/driver").write_bytes(b"changed")
                with self.assertRaisesRegex(ValueError, "Transfer mismatch"):
                    runner["stage_bundle"](source, root / "copy")
            (source / "link").symlink_to(artifact)
            with self.assertRaisesRegex(ValueError, "links"):
                runner["stage_bundle"](source, root / "unsafe")
            self.assertFalse((root / "unsafe").exists())

    def test_reject_path_escape_before_staging(self):
        for target, scenario in [("other", "suite"), ("1.20.1-forge", "../suite")]:
            with self.assertRaisesRegex(ValueError, "Invalid smoke"):
                runner["run"]({"Target": target, "Scenario": scenario}, None, None)


if __name__ == "__main__":
    unittest.main()
