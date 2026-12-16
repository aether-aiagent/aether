import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from verify import summarize, markdown, LIMIT, FAILURE_LIMIT

SCRIPT = Path(__file__).with_name("verify.py").resolve()


class Reports(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.addCleanup(os.chdir, os.getcwd())
        os.chdir(temp.name)
        Path("ok.xml").write_text('<testsuite><testcase/></testsuite>')

    def test_junit(self):
        Path("x.xml").write_text('''<testsuites tests="3"><testsuite>
        <testcase name="abc&#96;&#10;xyz"><failure>PRIVATE</failure></testcase>
        <testcase><error/></testcase><testcase><skipped/></testcase></testsuite></testsuites>''')
        r = summarize(["ok.xml", "x.xml"])
        self.assertEqual(r["exit_code"], 1)
        self.assertEqual(r["tests"], dict(passed=1, skipped=1, failed=1, errors=1))
        self.assertNotIn("PRIVATE", markdown(r))
        self.assertIn(r"\u0060\n", markdown(r))
        self.assertEqual(summarize(["x.xml", "missing.xml"])["exit_code"], 3)

    def test_failure_list_prioritizes_failures_and_limits_global_output(self):
        skips = '<testcase name="skip"><skipped/></testcase>' * 40
        broken = '<testcase classname="Demo" name="broken"><failure>PRIVATE</failure></testcase>'
        Path("a.xml").write_text('<testsuite>' + skips + broken * 11 + '</testsuite>')
        Path("b.xml").write_text('<testsuite>' + broken * 15 + '</testsuite>')
        r = summarize(["a.xml", "b.xml"])
        self.assertEqual(len(r["failures"]), FAILURE_LIMIT)
        self.assertEqual(r["failures_omitted"], 26 - FAILURE_LIMIT)
        self.assertEqual([f["report"] for f in r["failures"]], [1] * 11 + [2] * 9)
        self.assertTrue(all(f["status"] == "failed" for f in r["failures"]))
        self.assertIn("Проваленные тесты и ошибки", markdown(r))
        self.assertNotIn("PRIVATE", markdown(r))

    def test_outcome(self):
        Path("x.xml").write_text('<testsuite><testcase><failure/></testcase></testsuite>')
        Path("skipped.xml").write_text('<testsuite><testcase><skipped/></testcase></testsuite>')
        cases = [(["ok.xml"], "pass", 0), (["x.xml"], "fail", 1),
                 (["skipped.xml"], "partial", 2),
                 (["x.xml", "missing.xml"], "fail_partial", 3)]
        for paths, outcome, code in cases:
            with self.subTest(paths=paths):
                result = summarize(paths)
                self.assertEqual((result["outcome"], result["exit_code"]), (outcome, code))

    def test_counts_only_cli_omits_identifiers(self):
        Path("PRIVATE_FILE.xml").write_text('<testsuite><testcase classname="PRIVATE_CLASS" '
                                           'name="PRIVATE_TEST"><error>PRIVATE_BODY</error></testcase></testsuite>')
        result = subprocess.run([sys.executable, str(SCRIPT), "--counts-only", "--json", "PRIVATE_FILE.xml"],
                                text=True, capture_output=True)
        self.assertEqual(result.returncode, 1)
        self.assertNotIn("PRIVATE", result.stdout)
        parsed = json.loads(result.stdout)
        self.assertEqual(parsed["reports"], [dict(report=1, tests=dict(passed=0, failed=0, errors=1, skipped=0))])
        self.assertNotIn("failures", parsed)
        self.assertNotIn("PRIVATE", markdown(parsed))

    def test_coverage(self):
        Path("a.xml").write_text('''<!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
        <report><counter type="LINE" covered="1" missed="3"/></report>''')
        Path("b.xml").write_text('<coverage lines-valid="3" lines-covered="2"/>')
        r = summarize(["ok.xml", "a.xml", "b.xml"])
        self.assertEqual(r["exit_code"], 0)
        self.assertEqual([x["lines"]["percent"] for x in r["reports"][1:]], [25, 66.67])
        self.assertIsNone(summarize(["a.xml"])["tests"])
        self.assertFalse(summarize(["ok.xml"])["coverage_available"])

    def test_invalid(self):
        for xml in ["<", "<testsuites/>", '<testsuite tests="2"><testcase/></testsuite>',
                    '<testsuite><testcase><skipped/></testcase></testsuite>',
                    '<!DOCTYPE testsuite><testsuite><testcase/></testsuite>', " "*(LIMIT+1)]:
            Path("bad.xml").write_text(xml)
            self.assertEqual(summarize(["bad.xml"])["exit_code"], 2)

    def test_paths(self):
        os.symlink(".", "folder")
        os.symlink("ok.xml", "alias.xml")
        os.mkfifo("pipe.xml")
        for path in ["alias.xml", "folder/ok.xml", "../ok.xml", "pipe.xml", os.path.abspath("ok.xml"), "ok.xml"]:
            self.assertEqual(summarize(["ok.xml", path])["exit_code"], 2)
