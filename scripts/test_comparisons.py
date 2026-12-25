"""Regression gates for the reviewed, read-only comparisons."""
import shutil
import tempfile
import unittest
from contextlib import redirect_stdout
from copy import deepcopy
from io import StringIO
from pathlib import Path

import comparisons as pairs
import question_bank as bank


class ComparisonIndexTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = bank.read(bank.ROOT / pairs.SOURCE)
        cls.manifest = bank.read(bank.ROOT / bank.DATA / "releases/20261225.1.json")

    def setUp(self):
        self.catalog = deepcopy(self.source)
        self.groups = self.catalog["groups"]
        self.release = deepcopy(self.manifest)

    def reject(self, error):
        with self.assertRaisesRegex(ValueError, error):
            pairs.select_groups(self.catalog, self.release)

    def test_exact_scope_and_content_without_editorial_hints(self):
        selected = pairs.select_groups(self.catalog, self.release)
        refs = {qid: rev for _, _, refs in selected for qid, rev in refs}
        self.assertEqual(12, len(selected))
        self.assertEqual(24, len(refs))
        self.assertEqual({"JS004": 2}, {key: rev for key, rev in refs.items() if rev != 1})
        self.assertEqual(14, sum(qid + ".png" in self.release["media"] for qid in refs))
        self.assertEqual(["NATIONAL"] * 11 + ["JIANGSU"], [g["scope"] for g in self.groups])
        output = pairs.render(selected).decode("utf8")
        self.assertNotIn("sha256", output)
        for group in self.groups:
            self.assertNotIn(group["basis"], output)
            for qid, _ in group["refs"]:
                self.assertNotIn(self.release["items"][qid]["topic"], output)

    def test_missing_misordered_or_leaking_group(self):
        self.groups.reverse()
        self.reject("group fields")
        self.groups.reverse()
        self.groups[0]["title"] = "红叉禁止临停"
        self.reject("label")
        self.groups.pop()
        self.reject("twelve")

    def test_invalid_identity_and_stale_revision(self):
        for invalid in [["T108", True], ["T108", "1"], ["T108", 0], ["t108", 1], ["T108"]]:
            with self.subTest(ref=invalid):
                self.groups[0]["refs"][0] = invalid
                self.reject("invalid reference")
        self.groups[0]["refs"][0] = ["T108", 1]
        self.groups[-1]["refs"][0][1] = 1
        self.reject("revision for JS004")

    def test_repeated_member_replacement_or_reversal(self):
        self.groups[0]["refs"][1] = ["T108", 1]
        self.reject("duplicate T108")
        self.groups[0]["refs"][1] = ["T132", 1]
        self.groups[1]["refs"][0] = ["T132", 1]
        self.reject("duplicate T132")
        self.groups[1]["refs"][0] = ["T109", 1]
        self.reject("unapproved pair")
        self.groups[0]["refs"].reverse()
        self.reject("unapproved pair")

    def test_stale_missing_or_unaccepted_editorial_review(self):
        for field, value, error in [
            ("status", "pending", "incomplete review"),
            ("basis", " ", "incomplete review"),
            ("basis", "与审核内容不同", "stale comparison"),
            ("sha256", "old", "stale comparison"),
            ("date", "2026-12-24", "review predates"),
            ("date", "2026-12-26", "incomplete review"),
            ("date", "2026-11-31", "invalid date"),
        ]:
            with self.subTest(field=field, value=value):
                self.groups[0] = dict(self.source["groups"][0], **{field: value})
                self.reject(error)
        self.groups[0].pop("status")
        self.reject("group fields")

    def test_wrong_scope_retired_or_different_release(self):
        self.groups[-1]["scope"] = "NATIONAL"
        self.reject("jiangsu: wrong scope")
        self.release["items"]["T108"]["scope"] = "JIANGSU"
        self.reject("scope or revision")
        self.release["retired"]["T108"] = {}
        self.reject("retired")
        self.catalog["version"] = "20261224.2"
        self.reject("wrong comparison bank")

    def test_changed_identity_or_image_inventory(self):
        self.release["items"]["T108"]["sha256"] = "replaced"
        self.reject("stale comparison")
        self.release["media"].pop("T108.png")
        self.reject("image binding for T108")


class ComparisonBuildTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        for directory in [bank.DATA, bank.ASSETS]:
            shutil.copytree(bank.ROOT / directory, self.root / directory)
        for path in [bank.ANDROID_BUILD, bank.GEN, pairs.SOURCE, pairs.GEN]:
            dest = self.root / path
            dest.parent.mkdir(exist_ok=True, parents=True)
            shutil.copyfile(bank.ROOT / path, dest)
        self.dest = self.root / pairs.GEN

    def run_check(self, mode):
        with redirect_stdout(StringIO()):
            pairs.run(self.root, mode)

    def test_check_never_writes_and_build_is_deterministic(self):
        original = self.dest.read_bytes()
        self.dest.write_bytes(b"stale")
        with self.assertRaisesRegex(ValueError, "out of date"):
            self.run_check("check")
        self.assertEqual(b"stale", self.dest.read_bytes())
        self.run_check("build")
        self.run_check("check")
        self.assertEqual(original, self.dest.read_bytes())

    def test_expired_or_withdrawn_rights_wrong_art_and_missing_bank_review_fail_before_writing(self):
        self.dest.write_bytes(b"keep")
        for name, change, error in [
            ("media.json", lambda m: m["T108"]["rights"].update(until="2026-12-25"), "not effective"),
            ("media.json", lambda m: m["T108"]["rights"].update(recall=True), "rights or channel"),
            ("media.json", lambda m: m["T108"]["rights"]["channels"].remove("ios"), "rights or channel"),
            ("media.json", lambda m: m["T108"].update(name="T132.png"), "image path"),
            ("reviews.json", lambda m: m.pop("JS004"), "stale review"),
        ]:
            with self.subTest(name=name, reason=error):
                file = self.root / bank.DATA / name
                value = bank.read(bank.ROOT / bank.DATA / name)
                change(value)
                file.write_bytes(bank.encode(value))
                with self.assertRaisesRegex(ValueError, error):
                    self.run_check("build")
                self.assertEqual(b"keep", self.dest.read_bytes())
                shutil.copyfile(bank.ROOT / bank.DATA / name, file)


if __name__ == "__main__":
    unittest.main()
