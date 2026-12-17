# SPDX-License-Identifier: MPL-2.0

"""Run with py -3 -B src/test/python/test_updater.py. All installations use temporary clients."""
import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[3]
if (ROOT / "deploy" / "update.py").is_file():
    sys.path.insert(0, str(ROOT / "deploy"))
    import update
else:
    update = None


@unittest.skipIf(update is None, "Local updater is not installed")
class UpdaterTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.source = self.root / "dist"
        self.source.mkdir()
        self.mods = self.root / "测试 26.3" / "mods"
        self.mods.mkdir(parents=True)
        self.config = self.root / "instances.txt"
        self.config.write_text("root=.\nsource=dist\nbackup=备份\n"
                               "26.3 | fabric | 测试 26.3/mods\n"
                               "26.1.2 | neoforge | 未构建/mods\n", encoding="utf-8-sig")
        self.output = []

    def package(self, version="0.1.0", mc="26.3", mod_id="sac", payload=b"test"):
        path = self.source / f"screenshot-and-copy-{version}+{mc}-fabric.jar"
        with zipfile.ZipFile(path, "w") as jar:
            jar.writestr("fabric.mod.json", json.dumps({
                "id": mod_id, "version": f"{version}+{mc}", "depends": {"minecraft": mc}}))
            jar.writestr("sac/Test.class", payload)
        return path

    def apply(self, dry=False):
        return update.update(self.config, dry, self.output.append)

    def test_dry_run_and_exact_match(self):
        self.package("0.9.0")
        self.package("0.10.0-rc.1")
        selected = self.package("0.10.0")
        self.package("0.11.0", "26.3.1")
        self.assertEqual(self.apply(True), 0)
        self.assertFalse(any(self.mods.iterdir()))
        self.assertFalse((self.root / "备份").exists())
        self.assertEqual(self.apply(), 0)
        self.assertEqual(list(self.mods.iterdir()), [self.mods / selected.name])
        self.assertFalse((self.root / "未构建").exists())

    def test_backup_same_version_rebuild_and_idempotence(self):
        package = self.package()
        self.assertEqual(self.apply(), 0)
        before = package.read_bytes()
        self.package(payload=b"recompiled")
        disabled = self.mods / "screenshot-and-copy-0.0.1+26.3-fabric.jar.disabled"
        disabled.write_bytes(before)
        other = ["screenshottoclipboard-261~2612-1.0.0.jar", "fabrishot-1.jar",
                 "screenshot-and-copy-extra.jar", "calctool-5.jar"]
        for name in other:
            (self.mods / name).write_bytes(b"keep")
        self.assertEqual(self.apply(), 0)
        self.assertFalse(disabled.exists())
        self.assertEqual((self.mods / package.name).read_bytes(), package.read_bytes())
        self.assertEqual(self.apply(), 0)
        self.assertIn("已是最新 1", self.output[-1])
        self.assertTrue(any("争用" in line for line in self.output))
        for name in other:
            self.assertEqual((self.mods / name).read_bytes(), b"keep")
        saved = list((self.root / "备份").glob("*/*"))
        self.assertEqual(len(saved), 1)
        self.assertEqual((saved[0] / package.name).read_bytes(), before)
        self.assertEqual((saved[0] / disabled.name).read_bytes(), before)

    def test_updates_with_identical_timestamps(self):
        instant = update.datetime.now()
        with patch.object(update, "datetime") as clock:
            clock.now.return_value = instant
            originals = []
            for payload in (b"first", b"second", b"third"):
                package = self.package(payload=payload)
                originals.append(package.read_bytes())
                self.assertEqual(self.apply(), 0, self.output)
            self.output.clear()
            self.assertEqual(self.apply(), 0)
            self.assertIn("已是最新 1", self.output[-1])
            self.assertFalse(any("旧包备份" in line for line in self.output))
            saved = (self.root / "备份").glob("*/*/" + package.name)
            self.assertCountEqual([file.read_bytes() for file in saved], originals[:2])
            self.assertEqual((self.mods / package.name).read_bytes(), originals[2])

    def test_invalid_build_never_removes_working_copy(self):
        path = self.package()
        self.assertEqual(self.apply(), 0)
        before = path.read_bytes()
        bad = self.package("0.2.0", mod_id="unrelated")
        self.assertEqual(self.apply(), 1)
        bad.write_bytes(b"invalid zip")
        self.assertEqual(self.apply(), 1)
        self.assertEqual((self.mods / path.name).read_bytes(), before)
        self.assertFalse((self.root / "备份").exists())

    def test_rollback_after_publish_failure(self):
        path = self.package()
        self.assertEqual(self.apply(), 0)
        before = path.read_bytes()
        self.package("0.2.0")
        rename = Path.rename

        def simulate_lock(src, dst):
            if src.name == "update.tmp":
                raise PermissionError("simulated file lock")
            return rename(src, dst)

        with patch.object(Path, "rename", simulate_lock):
            self.assertEqual(self.apply(), 1)
        self.assertTrue(any("simulated file lock" in line for line in self.output))
        self.assertEqual(list(self.mods.iterdir()), [self.mods / path.name])
        self.assertEqual((self.mods / path.name).read_bytes(), before)

    def test_reject_duplicate_target_before_writing(self):
        self.package()
        with self.config.open("a", encoding="utf-8") as stream:
            stream.write("26.4 | fabric | 测试 26.3/mods\n")
        with self.assertRaises(ValueError):
            self.apply()
        self.assertFalse(any(self.mods.iterdir()))

    def test_local_builds_in_isolated_clients(self):
        dist = ROOT / "dist"
        if not dist.is_dir():
            self.skipTest("Build the mod first")
        packages = update.catalog(dist)
        rows = [f"source={dist}", "root=.", "backup=备份"]
        for mc, loader in packages:
            (self.root / mc / loader / "mods").mkdir(parents=True)
            rows.append(f"{mc} | {loader} | {mc}/{loader}/mods")
        self.config.write_text("\n".join(rows), encoding="utf-8")
        self.assertEqual(self.apply(), 0, self.output)
        for (mc, loader), package in packages.items():
            mods = self.root / mc / loader / "mods"
            self.assertEqual(list(mods.iterdir()), [mods / package.name])
            self.assertEqual((mods / package.name).read_bytes(), package.read_bytes())


if __name__ == "__main__":
    unittest.main(verbosity=2)
