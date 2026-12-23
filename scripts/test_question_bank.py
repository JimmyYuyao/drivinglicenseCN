"""Negative fixtures live only in temporary folders."""
import json
import tempfile
import subprocess
import unittest
from copy import deepcopy
from pathlib import Path
from zipfile import ZipFile

import question_bank as qb


class CandidateTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.dir = self.root / qb.DATA
        self.dir.mkdir(parents=True)
        self.assets = self.root / qb.ASSETS
        self.assets.mkdir(parents=True)
        self.q = dict(id="T001", category="通行", topic="测试", source="ref", article="测试条",
                      stem='测试 "引号"\n模板 $x 反斜线\\', options=[["正确", None], ["错误", "反例"]],
                      reason="测试理由")
        self.source = {"title": "测试", "url": "https://example.com/a", "version": "1", "from": "2025-01-01"}
        self.bank = {"questions": [self.q], "sources": {"ref": self.source}}
        self.config = {"asOf": "2026-01-01", "version": "20260101.1", "inputs": ["test.json"],
                       "exam": {"licenses": ["C1", "C2"], "subject": 1, "initial": True},
                       "androidCode": 1, "previous": None, "gaps": [], "retire": {}}
        self.rights = qb.read(qb.ROOT / qb.DATA / "rights.json")
        for part in self.rights.values():
            part["from"] = "2025-01-01"
        self.media = {}
        self.write("release", self.config)
        app = self.root / "androidApp"
        app.mkdir()
        self.set_version_code(1)

    def set_version_code(self, number):
        (self.root / qb.ANDROID_BUILD).write_text(f"versionCode = {number}\n", encoding="utf-8")

    def git(self, *args):
        return subprocess.check_output(["git", "-c", "core.autocrlf=false", *args],
                                       cwd=self.root, text=True).strip()

    def commit_fixture(self):
        self.git("add", ".")
        self.git("-c", "user.name=test", "-c", "user.email=test@example.invalid", "commit", "-qm", "snapshot")
        return self.git("rev-parse", "HEAD")

    def initial_release(self):
        self.config["androidCode"] = 3
        self.write("release", self.config)
        self.set_version_code(3)
        self.approve_fixture()
        qb.run(self.root, "build")
        self.git("init", "-q")
        return self.commit_fixture()

    def write(self, name, data):
        (self.dir / (name + ".json")).write_bytes(qb.encode(data))

    def load(self):
        self.write("test", self.bank)
        self.write("rights", self.rights)
        self.write("media", self.media)
        return qb.load_items(self.root, self.config)[0]

    def approve_fixture(self):
        approved = {k: {"status": "accepted", "method": "test", "date": "2026-01-01", "sha256": x["sha256"]}
                    for k, x in self.load().items()}
        self.write("reviews", approved)

    def test_answers_and_content(self):
        original = self.q.copy()
        for patch in [dict(options=[["正确", None], ["错误", None]]),
                      dict(options=[["正确", None], ["错误", ""]]),
                      dict(options=[["错误", None], ["错误", "解释"]]),
                      dict(reason=""), dict(source="unknown"), dict(id="JS001", category="地方"),
                      dict(topic="现场急救"), dict(subject=4), dict(licenses=["C1"])]:
            self.q.clear()
            self.q.update(original, **patch)
            with self.subTest(fields=list(patch)), self.assertRaises(ValueError) as caught:
                self.load()
            self.assertNotIn(self.q["stem"], str(caught.exception))

    def test_duplicate_content_and_id(self):
        for other in [dict(self.q, id="T002"), dict(self.q, stem="其他内容")]:
            self.bank["questions"] = [self.q, other]
            with self.assertRaises(ValueError):
                self.load()

    def test_expiry_and_rights(self):
        for part in [self.q, self.source, *self.rights.values()]:
            for field, value in [("until", "2026-01-01"), ("from", "2026-01-02"), ("from", "2025-02-29")]:
                prev = part.copy()
                part[field] = value
                with self.assertRaises(ValueError):
                    self.load()
                part.clear()
                part.update(prev)
        self.rights["explanation"]["channels"] = ["api"]
        with self.assertRaises(ValueError):
            self.load()

    def test_review_binds_source_answer_and_rights(self):
        self.approve_fixture()
        for part, key in [(self.q, "stem"), (self.source, "version"), (self.rights["stem"], "creator")]:
            original = part[key]
            part[key] += "变更"
            with self.assertRaisesRegex(ValueError, "stale review"):
                qb.publish(self.root, self.config, self.load(), {})
            part[key] = original

    def test_images(self):
        raw = (qb.ROOT / qb.ASSETS / "T001.png").read_bytes()
        photo = dict(name="T001.png", sha256=qb.digest(raw), standard="测试", alt="测试",
                     rights=deepcopy(self.rights["stem"]))
        self.media["T001"] = photo
        with self.assertRaises(ValueError):
            self.load()
        image = self.assets / photo["name"]
        image.write_bytes(raw)
        self.assertEqual(self.load()["T001"]["media"], photo)
        for key, bad in [("name", "../T001.png"), ("sha256", "changed"), ("alt", "")]:
            prev = photo[key]
            photo[key] = bad
            with self.assertRaises(ValueError):
                self.load()
            photo[key] = prev
        photo["rights"]["recall"] = True
        with self.assertRaises(ValueError):
            self.load()
        self.media.clear()
        with self.assertRaisesRegex(ValueError, "asset inventory"):
            self.load()

    def test_generated_code_and_build_reproducibility(self):
        self.approve_fixture()
        qb.run(self.root, "build")
        code = (self.root / qb.GEN).read_bytes()
        self.assertIn(r'测试 \"引号\"\n模板 \$x 反斜线\\', code.decode())
        qb.run(self.root, "build")
        self.assertEqual(code, (self.root / qb.GEN).read_bytes())
        self.q["reason"] = "不同答案"
        self.load()
        with self.assertRaises(ValueError):
            qb.run(self.root, "build")
        self.assertEqual(code, (self.root / qb.GEN).read_bytes())
        self.q["reason"] = "测试理由"
        self.load()
        (self.root / qb.GEN).write_bytes(b"tamper")
        with self.assertRaises(ValueError):
            qb.run(self.root, "check")

    def test_apk_inventory(self):
        apk = self.root / "test.apk"
        with ZipFile(apk, "w") as z:
            z.writestr("assets/bank/a.png", b"fixture")
        qb.verify_apk(apk, {"a.png": qb.digest(b"fixture")})
        for expected in [{}, {"a.png": "other"}, {"b.png": qb.digest(b"fixture")}]:
            with self.assertRaises(ValueError):
                qb.verify_apk(apk, expected)

    def test_revisions_and_rollback(self):
        v1 = dict(revision=1, meaning="answer1", sha256="old")
        v2 = dict(v1, revision=2, sha256="fixed")
        prev = {"items": {"T001": v1}}
        delta, _ = qb.changes(prev, {"T001": v2}, {})
        self.assertEqual(delta["updated"], ["T001"])
        with self.assertRaises(ValueError):
            qb.changes(prev, {"T001": dict(v2, meaning="answer2")}, {})
        with self.assertRaises(ValueError):
            qb.changes({"items": {"T001": v2}}, {"T001": v1}, {})
        delta, retired = qb.changes(prev, {"T002": v2}, {"T001": {"replacement": "T002", "reason": "changed"}})
        self.assertEqual(delta, dict(added=["T002"], updated=[], removed=["T001"]))
        with self.assertRaises(ValueError):
            qb.changes({"retired": retired}, {"T001": v1}, {})

    def test_history_sequence(self):
        self.approve_fixture()
        qb.run(self.root, "build")
        for patch in [dict(version="20260101.2"), dict(version="20260101.2", androidCode=2),
                      dict(version="20250101.1", androidCode=2, previous="20260101.1")]:
            with self.assertRaises(ValueError):
                qb.previous_release(self.dir, dict(self.config, **patch))

    def test_explicit_reordering_and_pinned_wording(self):
        self.approve_fixture()
        old, _ = qb.publish(self.root, self.config, self.load(), {})
        self.q["options"].reverse()
        self.q["revision"] = 2
        self.approve_fixture()
        with self.assertRaisesRegex(ValueError, "option ids"):
            qb.publish(self.root, self.config, self.load(), old)
        self.q["choiceIds"] = "ba"
        self.approve_fixture()
        _, code = qb.publish(self.root, self.config, self.load(), old)
        self.assertIn('BankOption("a", "正确", null)', code.decode())
        self.q["stem"] = "关键条件发生变化"
        self.approve_fixture()
        with self.assertRaisesRegex(ValueError, "changed question"):
            qb.publish(self.root, self.config, self.load(), old)

    def test_forbidden_instruction_in_explanation_and_invalid_date(self):
        self.q["reason"] = "待复核的急救说明"
        with self.assertRaisesRegex(ValueError, "professional review"):
            self.load()
        self.q["reason"] = "测试理由"
        for value in ("", None, "日期原文不得出现在日志"):
            self.q["until"] = value
            with self.assertRaisesRegex(ValueError, "^T001: invalid date$"):
                self.load()
        del self.q["until"], self.source["from"]
        with self.assertRaises(ValueError):
            self.load()

    def test_committed_history_is_append_only(self):
        baseline = self.initial_release()
        path = self.dir / "releases/20260101.1.json"
        path.with_name("20260101.2.json").write_text("{}")
        qb.verify_history(self.root, baseline)
        path.write_text('{"retired":{}}')
        with self.assertRaisesRegex(ValueError, "published history changed"):
            qb.verify_history(self.root, baseline)
        path.unlink()
        with self.assertRaisesRegex(ValueError, "published history changed"):
            qb.verify_history(self.root, baseline)

    def test_application_upgrade_preserves_the_frozen_bank(self):
        baseline = self.initial_release()
        self.set_version_code(4)
        qb.run(self.root, "check")
        qb.run(self.root, "build", base=baseline)
        self.assertEqual(self.git("diff", "--name-only"), qb.ANDROID_BUILD.as_posix())
        upgraded = self.commit_fixture()
        qb.run(self.root, "check", base=upgraded)
        self.set_version_code(3)
        with self.assertRaisesRegex(ValueError, "versionCode regression"):
            qb.run(self.root, "check", base=upgraded)
        self.set_version_code(2)
        with self.assertRaisesRegex(ValueError, "below bank's first build"):
            qb.run(self.root, "check")

    def test_new_bank_needs_its_own_first_build(self):
        self.initial_release()
        self.set_version_code(4)
        baseline = self.commit_fixture()
        self.config.update(previous="20260101.1", version="20260101.2", androidCode=4)
        self.write("release", self.config)
        new_path = self.dir / "releases/20260101.2.json"
        with self.assertRaisesRegex(ValueError, "newer Android versionCode"):
            qb.run(self.root, "build", base=baseline)
        self.set_version_code(5)
        with self.assertRaisesRegex(ValueError, "must match"):
            qb.run(self.root, "build")
        self.assertFalse(new_path.exists())
        self.config.update(androidCode=5)
        self.write("release", self.config)
        qb.run(self.root, "build", base=baseline)
        published = self.commit_fixture()
        qb.run(self.root, "check", base=baseline)
        qb.run(self.root, "check", base=published)
        self.set_version_code(6)
        with self.assertRaisesRegex(ValueError, "must match"):
            qb.run(self.root, "check", base=baseline)
        qb.run(self.root, "check", base=published)
        self.write("release", dict(self.config, version="20260101.1", previous=None, androidCode=3))
        with self.assertRaisesRegex(ValueError, "bank version regression"):
            qb.run(self.root, "check", base=published)

    def test_invalid_or_missing_baseline_rejected(self):
        self.initial_release()
        for invalid in ("", "HEAD", "0" * 40, "f" * 40, self.git("rev-parse", "HEAD^{tree}")):
            with self.subTest(base=invalid), self.assertRaisesRegex(ValueError, "baseline"):
                qb.run(self.root, "check", base=invalid)

    def test_version_code_must_be_unambiguous(self):
        self.assertEqual(qb.version_code("// versionCode = 9\n    versionCode = 4 // current"), 4)
        for value in ("// versionCode = 4", "versionCode = 4\nversionCode=3", "versionCode = 4 - 1",
                      "versionCode=0", "versionCode=-3"):
            with self.subTest(value=value), self.assertRaisesRegex(ValueError, "versionCode"):
                qb.version_code(value)


if __name__ == "__main__":
    unittest.main()
