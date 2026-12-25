"""Run under Ubuntu with python3 scripts/test-ubuntu-smoke.py."""
import runpy
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

runner = runpy.run_path(str(Path(__file__).with_name("ubuntu-smoke.py")))


class StagingTest(unittest.TestCase):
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
