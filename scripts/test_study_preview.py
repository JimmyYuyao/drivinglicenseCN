"""Keep the phase 11 preview faithful to the edition it demonstrates."""
import json
import unittest

from question_bank import DATA, ROOT, load_items, read


def sample_row(item, review):
    question = item["q"]
    return {
        "id": question["id"], "scope": item["scope"], "topic": question["topic"],
        "stem": question["stem"], "image": (item["media"] or {}).get("alt", ""),
        "options": question["options"], "reason": question["reason"],
        "source": item["source"]["title"], "article": question["article"],
        "review": review["date"], "category": question["category"], "revision": item["revision"],
    }


class StudyPreviewTest(unittest.TestCase):
    def test_reference_is_resolved_within_the_original_question_file(self):
        release = read(ROOT / DATA / "release.json")
        if release["version"] != "20261225.1":
            self.skipTest("Archived preview uses 20261225.1")
        items, _ = load_items(ROOT, release)
        reviews = read(ROOT / DATA / "reviews.json")
        demo = (ROOT / "docs/study-atlas/demo-data.js").read_text(encoding="utf-8")
        rows = json.loads(demo.split("const sample = ", 1)[1].strip().removesuffix(";"))
        self.assertEqual(54, len(rows))
        self.assertEqual(54, len({row["id"] for row in rows}))
        for row in rows:
            key = row["id"]
            with self.subTest(key=key):
                self.assertEqual(sample_row(items[key], reviews[key]), row)
