import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

CLI = Path(__file__).resolve().with_name("release.py")


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.git("init", "-q")
        self.git("commit", "--allow-empty", "-m", "base")
        self.git("tag", "v1")
        (self.root / "test_demo.py").write_text("a\nb\n")
        (self.root / "image.bin").write_bytes(b"\x00abc")
        self.git("add", ".")
        self.git("commit", "-m", "feat(editor): Пример <tag>")
        self.git("commit", "--allow-empty", "-m", "fix!: new API")

    def git(self, *args):
        return subprocess.check_output(["git", "-c", "user.name=Test", "-c",
                                        "user.email=test@example.invalid", "-c", "commit.gpgsign=false",
                                        *args], cwd=self.root)

    def cli(self, *args):
        return subprocess.run([sys.executable, CLI, *args], cwd=self.root,
                              text=True, capture_output=True)

    def test_json(self):
        data = json.loads(self.cli("v1", "--json").stdout)
        self.assertEqual((data["files"], data["binary_files"], data["insertions"],
                          data["test_paths_changed"]), (2, 1, 2, 1))
        self.assertIsNone(data["tests_run"])
        self.assertEqual(data["groups"]["feat"][0]["title"], "editor: Пример <tag>")
        self.assertEqual(data["groups"]["breaking"][0]["title"], "new API")

    def test_markdown(self):
        out = self.cli("v1").stdout
        self.assertIn("Тесты не запускались", out)
        self.assertNotIn("<tag>", out)
        self.assertLess(out.index("Несовместимые"), out.index("Новые возможности"))

    def test_reject_invalid(self):
        for args in [("HEAD", "v1"), ("--", "--all"), ("missing",), ("v1..HEAD",)]:
            self.assertEqual(self.cli(*args).returncode, 2)

    def test_worktree_ignored(self):
        (self.root / "test_demo.py").write_text("local")
        self.assertEqual(json.loads(self.cli("HEAD", "--json").stdout)["files"], 0)
        self.assertEqual((self.root / "test_demo.py").read_text(), "local")


if __name__ == "__main__":
    unittest.main()
