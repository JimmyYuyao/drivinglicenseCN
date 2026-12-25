"""Exercise self-test release checks without changing any reviewed content."""
import tempfile
import unittest
import zlib
from copy import deepcopy
from pathlib import Path
from unittest.mock import patch

from PIL import Image

import question_bank as bank
import self_test_bank as audit


class PoolTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        folder = bank.ROOT / bank.DATA
        config = bank.read(folder / "release.json")
        cls.real, _ = bank.load_items(bank.ROOT, config)
        cls.manifest = bank.read(folder / "releases" / (config["version"] + ".json"))
        cls.visual_manifest = bank.read(folder / "releases" / (audit.VISUAL_VERSION + ".json"))
        cls.progress_manifest = bank.read(folder / "releases" / (audit.PROGRESS_VERSION + ".json"))
        cls.before_scenes = bank.read(folder / "releases" / "20261223.3.json")
        cls.scene_manifest = bank.read(folder / "releases" / (audit.SCENE_VERSION + ".json"))
        cls.visual = {key: cls.real[key] for key in cls.visual_manifest["items"]}
        cls.progress = {key: cls.real[key] for key in cls.progress_manifest["items"]}
        cls.scenes = {key: cls.real[key] for key in cls.scene_manifest["items"]}

    def test_current_release_and_both_cities(self):
        with patch.object(audit, "decode_png", wraps=audit.decode_png) as decode, \
                patch.object(audit, "check_release", wraps=audit.check_release) as check:
            audit.run(bank.ROOT)
        self.assertEqual(decode.call_count, 76)
        self.assertEqual({call.args[0].name for call in decode.call_args_list}, self.manifest["media"].keys())
        self.assertEqual([(call.args[1]["version"], call.args[2]["version"]) for call in check.call_args_list], [
            (audit.REGIONAL_VERSION, audit.VISUAL_VERSION),
            (audit.VISUAL_VERSION, audit.PROGRESS_VERSION),
            (audit.PROGRESS_VERSION, audit.SCENE_VERSION),
            (audit.SCENE_VERSION, "20261223.3"),
        ])
        for city, included, excluded in [("NANJING", "NJ", "SZ"), ("KUNSHAN", "SZ", "NJ")]:
            pool = audit.check_pool(self.real, city)
            self.assertEqual(len(pool), 490)
            self.assertEqual(203, sum(len(self.real[k]["q"]["options"]) == 2 for k in pool))
            self.assertTrue(audit.ids(included, 1, 10) <= pool)
            self.assertFalse(audit.ids(excluded, 1, 10) & pool)
            self.assertTrue(audit.ids("JS", 1, 26) <= pool)
            self.assertEqual(76, sum(bool(self.real[k]["media"]) for k in pool))
        national = [x for x in self.real.values() if x["scope"] == "NATIONAL"]
        self.assertEqual(454, len(national))
        self.assertEqual(72, sum(bool(x["media"]) for x in national))

    def test_previous_edition_still_checks_visual(self):
        audit.check_release(self.visual, self.visual_manifest, self.progress_manifest)
        for city, included, excluded in [("NANJING", "NJ001", "SZ001"), ("KUNSHAN", "SZ001", "NJ001")]:
            pool = audit.check_pool(self.visual, city, audit.EDITIONS[audit.VISUAL_VERSION])
            self.assertEqual(len(pool), 352)
            self.assertTrue({included, "JS006", "JS022"} <= pool)
            self.assertNotIn(excluded, pool)
            self.assertTrue(audit.PROGRESS.keys() | audit.VISUAL.keys() <= pool)
            self.assertEqual(36, sum(bool(self.visual[k]["media"]) for k in pool))

    def test_previous_edition_still_checks_progress(self):
        audit.check_release(self.progress, self.progress_manifest, self.scene_manifest)
        for city in audit.SCOPES:
            pool = audit.check_pool(self.progress, city, audit.EDITIONS[audit.PROGRESS_VERSION])
            self.assertEqual(292, len(pool))
            self.assertTrue(audit.PROGRESS.keys() <= pool)
            self.assertEqual(18, sum(bool(self.progress[k]["media"]) for k in pool))

    def test_unapproved_release_or_skipped_predecessor(self):
        for field, value, message in (
                ("version", "20261224.3", "unreviewed"), ("previous", audit.SCENE_VERSION, "previous version"),
                ("androidCode", 10, "first build"), ("asOf", "2026-12-24", "review date"),
                ("previousDigest", "tampered", "previous digest")):
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, message):
                audit.check_batch(self.real, {**self.manifest, field: value}, self.visual_manifest)

    def test_two_editorial_batches_share_one_release(self):
        a = (audit.ids("M", 65, 72) | audit.ids("T", 107, 130) | audit.ids("P", 81, 86)
             | audit.ids("A", 37, 44) | audit.ids("B", 37, 42) | audit.ids("JS", 23, 26)
             | audit.ids("NJ", 9, 10) | audit.ids("SZ", 9, 10))
        b = (audit.ids("M", 73, 86) | audit.ids("T", 131, 162) | audit.ids("P", 87, 100)
             | audit.ids("A", 45, 54) | audit.ids("B", 43, 52))
        self.assertEqual(a | b, set(self.manifest["diff"]["added"]))
        for batch, expected in [(a, (24, 36, 132, 20, 52)), (b, (32, 48, 176, 20, 80))]:
            rows = [self.real[key] for key in batch]
            choices = [x["q"]["options"] for x in rows]
            self.assertEqual(expected, (sum(len(o) == 2 for o in choices), sum(len(o) == 4 for o in choices),
                                        sum(bool(m) for o in choices for _, m in o),
                                        sum(bool(x["media"]) for x in rows),
                                        sum(x["scope"] == "NATIONAL" for x in rows)))
            self.assertEqual(12, sum(x["q"]["category"] == "通行" and bool(x["media"]) for x in rows))

    def test_regional_scope_and_source_cannot_be_inferred_from_totals(self):
        for key, scope in [("SZ009", "KUNSHAN"), ("NJ010", "SUZHOU_CITYWIDE"), ("JS026", "NATIONAL")]:
            items = dict(self.real)
            items[key] = {**items[key], "scope": scope}
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, "wrong scope"):
                audit.check_batch(items, self.manifest, self.visual_manifest)
        items = dict(self.real)
        items["SZ010"] = {**items["SZ010"], "source": items["NJ010"]["source"]}
        with self.assertRaisesRegex(ValueError, "regional source"):
            audit.check_batch(items, self.manifest, self.visual_manifest)

    def test_regional_same_count_substitutions_are_rejected(self):
        items = dict(self.real)
        items["SZ011"] = items.pop("SZ010")
        with self.assertRaisesRegex(ValueError, "unexpected additions"):
            audit.check_batch(items, self.manifest, self.visual_manifest)
        for field, other in (("options", "JS024"), ("category", "A037")):
            items = deepcopy(self.real)
            a, b = items["JS023"]["q"], items[other]["q"]
            a[field], b[field] = b[field], a[field]
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "category|wrong question type"):
                audit.check_batch(items, self.manifest, self.visual_manifest)
        items = deepcopy(self.real)
        items["JS026"]["media"], items["JS023"]["media"] = items["JS023"]["media"], None
        with self.assertRaisesRegex(ValueError, "illustrated IDs"):
            audit.check_batch(items, self.manifest, self.visual_manifest)

    def test_regional_image_reuse_and_wrong_standard(self):
        manifest = deepcopy(self.manifest)
        manifest["media"]["JS023.png"] = manifest["media"]["T002.png"]
        with self.assertRaisesRegex(ValueError, "duplicate figure"):
            audit.check_batch(self.real, manifest, self.visual_manifest)
        for key in ("T107", "T110", "T114", "T131", "T134", "T137"):
            items = dict(self.real)
            items[key] = {**items[key], "source": {**items[key]["source"], "version": "旧版"}}
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, "road figure source"):
                audit.check_batch(items, self.manifest, self.visual_manifest)

    def test_regional_requires_current_reviews_and_effective_dates(self):
        for field, value in (("review", "2026-12-24"), ("revision", 2), ("scope", "KUNSHAN")):
            manifest = deepcopy(self.manifest)
            manifest["items"]["SZ009"][field] = value
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "unexpected manifest"):
                audit.check_batch(self.real, manifest, self.visual_manifest)
        for field, value in (("start", "2026-12-26"), ("end", "2026-12-25")):
            items = dict(self.real)
            items["M065"] = {**items["M065"], field: value}
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "inactive"):
                audit.check_batch(items, self.manifest, self.visual_manifest)

    def test_regional_requires_308_mistakes_and_140_reasons(self):
        items = deepcopy(self.real)
        options = items["T162"]["q"]["options"]
        next(o for o in options if o[1] is not None)[1] = " "
        with self.assertRaisesRegex(ValueError, "56, 84, 308"):
            audit.check_batch(items, self.manifest, self.visual_manifest)
        items = deepcopy(self.real)
        items["JS023"]["q"]["reason"] = ""
        with self.assertRaisesRegex(ValueError, "missing explanation"):
            audit.check_batch(items, self.manifest, self.visual_manifest)

    def test_visual_rejects_changed_ids_categories_and_types_even_at_same_counts(self):
        items = dict(self.visual)
        items["T107"] = items.pop("T106")
        with self.assertRaisesRegex(ValueError, "unexpected additions"):
            audit.check_batch(items, self.visual_manifest, self.progress_manifest)
        for field, other in (("category", "A031"), ("options", "M052")):
            items = deepcopy(self.visual)
            a, b = items["M051"]["q"], items[other]["q"]
            a[field], b[field] = b[field], a[field]
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "category|wrong question type"):
                audit.check_batch(items, self.visual_manifest, self.progress_manifest)

    def test_visual_exact_images_and_digests(self):
        items = deepcopy(self.visual)
        items["T101"]["media"] = items["T089"]["media"]
        items["T089"]["media"] = None
        with self.assertRaisesRegex(ValueError, "illustrated IDs"):
            audit.check_batch(items, self.visual_manifest, self.progress_manifest)
        manifest = deepcopy(self.visual_manifest)
        manifest["media"]["P068.png"] = "changed"
        with self.assertRaisesRegex(ValueError, "PNG does not match"):
            audit.check_batch(self.visual, manifest, self.progress_manifest)
        manifest["media"]["T101.png"] = manifest["media"].pop("P068.png")
        with self.assertRaisesRegex(ValueError, "PNG changes"):
            audit.check_batch(self.visual, manifest, self.progress_manifest)

    def test_manifest_subtotals_are_recounted_from_the_data(self):
        for items, current, previous in [(self.visual, self.visual_manifest, self.progress_manifest),
                                         (self.real, self.manifest, self.visual_manifest)]:
            for field, key in (("visible", "unselected"), ("scope", "JIANGSU"), ("coverage", "事故")):
                manifest = deepcopy(current)
                manifest[field][key] -= 1
                with self.subTest(version=current["version"], field=field), self.assertRaisesRegex(
                        ValueError, "unexpected manifest"):
                    audit.check_release(items, manifest, previous)

    def test_visual_requires_all_132_mistakes_and_60_reasons(self):
        items = deepcopy(self.visual)
        items["P068"]["q"]["options"][0][1] = "  "
        with self.assertRaisesRegex(ValueError, "24, 36, 132"):
            audit.check_batch(items, self.visual_manifest, self.progress_manifest)
        items = deepcopy(self.visual)
        items["A036"]["q"]["reason"] = ""
        with self.assertRaisesRegex(ValueError, "missing explanation"):
            audit.check_batch(items, self.visual_manifest, self.progress_manifest)

    def test_broken_old_image_is_not_hidden_by_new_set(self):
        manifest = deepcopy(self.manifest)
        manifest["media"]["T066.png"] = "tampered"
        with self.assertRaisesRegex(ValueError, "PNG changes"):
            audit.check_batch(self.real, manifest, self.visual_manifest)

    def test_previous_edition_still_checks_the_original_scene_batch(self):
        audit.check_release(self.scenes, self.scene_manifest, self.before_scenes)
        for city in audit.SCOPES:
            self.assertEqual(266, len(audit.check_pool(self.scenes, city, audit.EDITIONS[audit.SCENE_VERSION])))
        edited = deepcopy(self.scene_manifest)
        edited["diff"]["added"].remove("T065")
        with self.assertRaisesRegex(ValueError, "unexpected additions"):
            audit.check_batch(self.scenes, edited, self.before_scenes)

    def test_accident_exceptions_cannot_swap_with_other_jiangsu_singles(self):
        for key in ("JS006", "JS022"):
            items = deepcopy(self.real)
            items[key]["q"]["category"] = "地方"
            items["JS001"]["q"]["category"] = "事故"
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, key):
                audit.check_pool(items, "KUNSHAN")

    def test_city_swap_cannot_hide_behind_equal_totals(self):
        items = deepcopy(self.real)
        items["NJ001"]["scope"], items["SZ001"]["scope"] = "SUZHOU_CITYWIDE", "NANJING"
        for city in audit.SCOPES:
            with self.subTest(city=city), self.assertRaisesRegex(ValueError, "unexpected local"):
                audit.check_pool(items, city)

    def test_wrong_breakdown_rejected_even_when_papers_are_feasible(self):
        items = deepcopy(self.real)
        items["T065"]["q"]["category"] = "处罚"
        with self.assertRaisesRegex(ValueError, "unexpected pool"):
            audit.check_pool(items, "NANJING")

    def test_only_expected_additions_and_no_old_image_changes(self):
        manifest = deepcopy(self.manifest)
        manifest["diff"]["updated"] = ["T001"]
        with self.assertRaisesRegex(ValueError, "unexpected additions"):
            audit.check_batch(self.real, manifest, self.visual_manifest)
        manifest = deepcopy(self.manifest)
        manifest["media"]["T002.png"] = "changed"
        with self.assertRaisesRegex(ValueError, "PNG changes"):
            audit.check_batch(self.real, manifest, self.visual_manifest)

    def test_missing_new_figure_mistake_and_wrong_question_type(self):
        items = deepcopy(self.scenes)
        items["T065"]["media"] = None
        with self.assertRaisesRegex(ValueError, "illustrated IDs"):
            audit.check_batch(items, self.scene_manifest, self.before_scenes)
        for replacement in ([["a", None], ["b", "reason"]], [["a", None]] * 4):
            items = deepcopy(self.scenes)
            items["T065"]["q"]["options"] = replacement
            message = "wrong question type" if len(replacement) == 2 else "10, 14, 52"
            with self.subTest(size=len(replacement)), self.assertRaisesRegex(ValueError, message):
                audit.check_batch(items, self.scene_manifest, self.before_scenes)

    def test_unchanged_diff_cannot_hide_modified_old_item_or_review(self):
        for field in ("sha256", "identity", "review"):
            manifest = deepcopy(self.manifest)
            manifest["items"]["A016"][field] = "changed"
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "previous item changed"):
                audit.check_batch(self.real, manifest, self.visual_manifest)
        items = deepcopy(self.real)
        items["P001"]["sha256"] = "changed"
        with self.assertRaisesRegex(ValueError, "no longer matches"):
            audit.check_batch(items, self.manifest, self.visual_manifest)

    def test_progress_rejects_unapproved_id_and_altered_media_scope_or_revision(self):
        items = dict(self.progress)
        items["M051"] = items.pop("M050")
        with self.assertRaisesRegex(ValueError, "unexpected additions"):
            audit.check_batch(items, self.progress_manifest, self.scene_manifest)
        for field, value, error in (("media", self.progress["T065"]["media"], "illustrated IDs"),
                                    ("scope", "JIANGSU", "wrong scope"), ("revision", 2, "revision")):
            items = deepcopy(self.progress)
            items["P061"][field] = value
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, error):
                audit.check_batch(items, self.progress_manifest, self.scene_manifest)

    def test_swapped_categories_and_types_cannot_hide_behind_equal_totals(self):
        for field, other in (("category", "B023"), ("options", "A024")):
            items = deepcopy(self.progress)
            a, b = items["A023"]["q"], items[other]["q"]
            a[field], b[field] = b[field], a[field]
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "category|wrong question type"):
                audit.check_batch(items, self.progress_manifest, self.scene_manifest)

    def test_text_batch_needs_all_explanations_and_58_mistake_reasons(self):
        items = deepcopy(self.progress)
        items["P064"]["q"]["options"][0][1] = None
        with self.assertRaisesRegex(ValueError, "10, 16, 58"):
            audit.check_batch(items, self.progress_manifest, self.scene_manifest)
        items = deepcopy(self.progress)
        items["B027"]["q"]["reason"] = " "
        with self.assertRaisesRegex(ValueError, "missing explanation"):
            audit.check_batch(items, self.progress_manifest, self.scene_manifest)


class CapacityTest(unittest.TestCase):
    def test_one_kind_per_category_can_be_enough(self):
        stock = dict.fromkeys(audit.EXPECTED, (0, 25))
        for key in ("管理", "事故", "基础"):
            stock[key] = (20, 0)
        audit.check_capacity(stock, 20)
        audit.check_capacity(stock, 100)

    def test_missing_category_and_only_short_paper_feasible(self):
        stock = dict(audit.EXPECTED)
        stock["基础"] = (0, 2)
        audit.check_capacity(stock, 20)
        with self.assertRaisesRegex(ValueError, "insufficient 基础"):
            audit.check_capacity(stock, 100)
        stock["基础"] = (0, 0)
        with self.assertRaisesRegex(ValueError, "insufficient 基础"):
            audit.check_capacity(stock, 20)
        del stock["基础"]
        with self.assertRaisesRegex(ValueError, "quota categories"):
            audit.check_capacity(stock, 20)

    def test_totals_sufficient_but_judgments_concentrated_or_forced(self):
        # All categories can fill their own quotas. The global 40/60 split still fails.
        for concentrated, other in [((50, 0), (0, 60)), ((0, 60), (50, 0))]:
            stock = dict.fromkeys(audit.EXPECTED, other)
            stock["通行"] = concentrated
            for size in (20, 100):
                with self.subTest(stock=stock, size=size), self.assertRaisesRegex(ValueError, "infeasible"):
                    audit.check_capacity(stock, size)

    def test_real_city_totals_can_still_force_too_many_judgments(self):
        # The same 292 items, 124 judgments and 168 singles, but management and
        # penalties alone force 9 judgments on a short paper and 45 on a long one.
        stock = {"管理": (50, 0), "通行": (8, 80), "处罚": (66, 0),
                 "事故": (0, 32), "基础": (0, 28), "地方": (0, 28)}
        self.assertEqual({k: sum(v) for k, v in audit.PROGRESS_EXPECTED.items()}, {k: sum(v) for k, v in stock.items()})
        self.assertEqual([124, 168], list(map(sum, zip(*stock.values()))))
        for size in (20, 100):
            with self.subTest(size=size), self.assertRaisesRegex(ValueError, "infeasible"):
                audit.check_capacity(stock, size)


class PngTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.path = Path(temp.name) / "sample.png"

    def test_missing_truncated_and_wrong_size(self):
        with self.assertRaisesRegex(ValueError, "sample.png"):
            audit.decode_png(self.path)
        self.path.write_bytes(b"\x89PNG\r\n\x1a\n")
        with self.assertRaisesRegex(ValueError, "invalid PNG"):
            audit.decode_png(self.path)
        with Image.new("RGB", (1, 1)) as small:
            small.save(self.path)
        with self.assertRaisesRegex(ValueError, "dimensions"):
            audit.decode_png(self.path)

    def test_valid_png_chunks_with_broken_pixel_stream(self):
        with Image.new("RGB", (960, 540)) as fixture:
            fixture.save(self.path)
        data = bytearray(self.path.read_bytes())
        start = data.index(b"IDAT")
        end = start + 4 + int.from_bytes(data[start - 4:start], "big")
        data[start + 4] = 0  # Invalid compression method, but recompute the chunk CRC.
        data[end:end + 4] = zlib.crc32(data[start:end]).to_bytes(4, "big")
        self.path.write_bytes(data)
        with Image.open(self.path) as image:
            image.verify()
        with self.assertRaisesRegex(ValueError, "invalid PNG"):
            audit.decode_png(self.path)


if __name__ == "__main__":
    unittest.main()
