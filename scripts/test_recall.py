"""Check both approved layouts and fail closed on edited or stale content."""
import shutil
import tempfile
import unittest
from contextlib import redirect_stdout
from copy import deepcopy
from io import StringIO
from pathlib import Path

import question_bank as bank
import recall


class RecallTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.catalog = bank.read(bank.ROOT / recall.SOURCE)
        cls.original = bank.read(bank.ROOT / bank.DATA / "releases/20261223.2.json")

    def setUp(self):
        self.topics = deepcopy(self.catalog)
        self.manifest = deepcopy(self.original)

    def reject(self, message):
        with self.assertRaisesRegex(ValueError, message):
            recall.select_topics(self.topics, self.manifest)

    def test_original_bank_preserves_69_references_and_pins_revisions(self):
        groups = recall.select_topics(self.topics, self.original)
        self.assertEqual([22, 4, 8, 16, 8, 11], [len(refs) for _, _, refs in groups])
        pairs = [pair for _, _, refs in groups for pair in refs]
        self.assertEqual(69, len(dict(pairs)))
        self.assertEqual({"T003", "T004", "T005"}, {q for q, r in pairs if r == 2})
        for qid, revision in pairs:
            self.assertEqual(self.original["items"][qid]["revision"], revision)

    def test_expansion_requires_every_new_question_and_keeps_contrasts_together(self):
        # Synthetic manifest only. Real release verification goes through bank.run.
        self.manifest["version"] = "20261223.3"
        self.reject("points: unknown P057")
        for prefix, last in [("P", 60), ("T", 64)]:
            for number in range(57, last + 1):
                self.manifest["items"][f"{prefix}{number:03d}"] = {"revision": 1}
        groups = recall.select_topics(self.topics, self.manifest)
        self.assertEqual([26, 4, 16, 16, 8, 11], [len(refs) for _, _, refs in groups])
        pairs = [qid for _, _, refs in groups for qid, _ in refs]
        self.assertEqual(81, len(set(pairs)))
        for first, second in [("P001", "P057"), ("P012", "P060"), ("T008", "T057"),
                              ("T010", "T059"), ("T063", "T064")]:
            self.assertEqual(second, pairs[pairs.index(first) + 1])
        self.manifest["items"]["P060"]["revision"] += 1
        self.reject("points: stale revision for P060")

    def test_missing_empty_duplicate_or_reordered_group(self):
        for field in ["id", "title"]:
            with self.subTest(field=field):
                self.topics = deepcopy(self.catalog)
                self.topics[1][field] = self.topics[0][field]
                self.reject("alcohol: topic")
        self.topics = list(reversed(self.catalog))
        self.reject("points: topic")
        self.topics = deepcopy(self.catalog)
        self.topics[2]["refs"].clear()
        self.reject("speed: empty")
        self.topics.pop(2)
        self.reject("six recall topics")

    def test_malformed_reference_including_boolean_revision(self):
        for bad in [["P001", 0], ["P001", True], ["P001", "1"], ["P001"], ["p001", 1], "P001"]:
            with self.subTest(ref=bad):
                self.topics[0]["refs"][0] = bad
                self.reject("points: invalid")

    def test_duplicate_in_group_or_across_groups(self):
        self.topics[0]["refs"].append(["P001", 1])
        self.reject("points: duplicate P001")
        self.topics[0]["refs"].pop()
        self.topics[1]["refs"].append(["P001", 1])
        self.reject("alcohol: duplicate P001")

    def test_unknown_retired_or_new_revision(self):
        self.topics[0]["refs"][0] = ["P999", 1]
        self.reject("points: unknown P999")
        self.topics[0]["refs"][0] = ["P001", 2]
        self.reject("points: stale revision for P001")
        self.manifest["retired"]["P001"] = {"reason": "synthetic"}
        del self.manifest["items"]["P001"]
        self.reject("points: retired P001")

    def test_same_count_with_wrong_member_and_incomplete_expansion(self):
        self.topics[0]["refs"][0] = ["P005", 1]
        self.reject("points: unexpected or missing members")
        self.topics[0]["refs"][0] = ["P001", 1]
        self.topics[0]["refs"].remove(["P057", 1])
        self.reject("incomplete recall expansion")


class GeneratedRecallTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        for folder in [bank.DATA, bank.ASSETS]:
            shutil.copytree(bank.ROOT / folder, self.root / folder)
        for file in [bank.ANDROID_BUILD, bank.GEN, recall.SOURCE, recall.GEN]:
            dest = self.root / file
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(bank.ROOT / file, dest)
        self.dest = self.root / recall.GEN
        self.original = self.dest.read_bytes()
        self.source = self.root / recall.SOURCE
        self.topics = bank.read(self.source)

    def check(self, mode):
        with redirect_stdout(StringIO()):
            recall.run(self.root, mode)

    def test_generated_index_matches_reviewed_order_byte_for_byte(self):
        self.check("check")
        self.check("build")
        self.assertEqual(self.original, self.dest.read_bytes())
        self.topics[-1]["refs"].reverse()
        self.source.write_bytes(bank.encode(self.topics))
        with self.assertRaisesRegex(ValueError, "out of date"):
            self.check("check")
        self.assertEqual(self.original, self.dest.read_bytes())
        self.check("build")
        self.check("check")
        self.assertNotEqual(self.original, self.dest.read_bytes())

    def test_invalid_topic_never_rewrites_index_or_frozen_manifest(self):
        folder = self.root / bank.DATA / "releases"
        before = {p.name: p.read_bytes() for p in folder.glob("*.json")}
        self.topics[0]["refs"].clear()
        self.source.write_bytes(bank.encode(self.topics))
        with self.assertRaisesRegex(ValueError, "points: empty"):
            self.check("build")
        self.assertEqual(self.original, self.dest.read_bytes())
        self.assertEqual(before, {p.name: p.read_bytes() for p in folder.glob("*.json")})

    def test_unapproved_or_changed_question_is_reported_with_topic(self):
        path = self.root / bank.DATA / "reviews.json"
        reviews = bank.read(path)
        for field, value in [("status", "pending"), ("sha256", "stale")]:
            with self.subTest(field=field):
                altered = deepcopy(reviews)
                altered["T001"][field] = value
                path.write_bytes(bank.encode(altered))
                with self.assertRaisesRegex(ValueError, "signals: T001: stale review"):
                    self.check("build")
                self.assertEqual(self.original, self.dest.read_bytes())


if __name__ == "__main__":
    unittest.main()
