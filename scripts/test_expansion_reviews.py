"""Check the archived first blind responses against the six reviewed inputs."""
import re
import unittest

import question_bank as qb

BANK = qb.ROOT / qb.DATA
DOCS = qb.ROOT / "docs" / "bank-expansion"
BATCH = {
    "a": ("rules-a", "roads-a", "skills-a"),
    "b1": ("rules-b", "skills-b"),
    "b2": ("roads-b",),
}


def check_responses(table, expected):
    rows = re.findall(r"^\|\s*([A-Z]+\d+)\s*\|\s*([a-d])\s*\|", table, re.MULTILINE)
    if len(rows) != len(dict(rows)):
        raise ValueError("duplicate blind response")
    if dict(rows) != expected:
        raise ValueError("missing, unexpected or different blind response")


class ExpansionReviewsTest(unittest.TestCase):
    def test_three_reviews_cover_the_release_delta(self):
        old, new = [qb.read(BANK / "releases" / f"{version}.json")["items"]
                    for version in ("20261224.2", "20261225.1")]
        reviews = qb.read(BANK / "reviews.json")
        seen = set()
        for batch, names in BATCH.items():
            file = DOCS / f"answers-{batch}.md"
            expected = {}
            for name in names:
                for q in qb.read(BANK / f"{name}.json")["questions"]:
                    key = q["id"]
                    self.assertNotIn(key, seen)
                    seen.add(key)
                    self.assertIn(file.name, reviews[key]["method"])
                    self.assertEqual(new[key]["sha256"], reviews[key]["sha256"])
                    expected[key], = [letter for letter, (_, error) in zip(qb.choice_ids(q), q["options"])
                                      if error is None]
            check_responses(file.read_text(encoding="utf-8"), expected)
        self.assertEqual(set(new) - set(old), seen)
        self.assertEqual(len(seen), 140)
        for key, record in old.items():
            self.assertEqual(record, new[key], key)

    def test_duplicate_missing_altered_or_replaced_response(self):
        first = "| B037 | b | note |\n"
        second = "| B038 | c | note |\n"
        expected = {"B037": "b", "B038": "c"}
        check_responses(first + second, expected)
        for table in (first + second + first, first, first + second.replace(" c ", " b "),
                      first + second.replace("038", "039")):
            with self.subTest(table=table), self.assertRaises(ValueError):
                check_responses(table, expected)
