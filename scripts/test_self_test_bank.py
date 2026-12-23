"""Exercise self-test release checks without changing any reviewed content."""
import tempfile
import unittest
import zlib
from copy import deepcopy
from pathlib import Path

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
        cls.previous = bank.read(folder / "releases" / (config["previous"] + ".json"))

    def test_current_release_and_both_cities(self):
        audit.run(bank.ROOT)
        for city, included, excluded in [("NANJING", "NJ001", "SZ001"), ("KUNSHAN", "SZ001", "NJ001")]:
            pool = audit.check_pool(self.real, city)
            self.assertEqual(len(pool), 266)
            self.assertTrue({included, "JS006", "JS022"} <= pool)
            self.assertNotIn(excluded, pool)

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
        with self.assertRaisesRegex(ValueError, "only T065"):
            audit.check_batch(self.real, manifest, self.previous)
        manifest = deepcopy(self.manifest)
        manifest["media"]["T002.png"] = "changed"
        with self.assertRaisesRegex(ValueError, "PNG changes"):
            audit.check_batch(self.real, manifest, self.previous)

    def test_missing_new_figure_mistake_and_wrong_question_type(self):
        items = deepcopy(self.real)
        items["T065"]["media"] = None
        with self.assertRaisesRegex(ValueError, "illustrated IDs"):
            audit.check_batch(items, self.manifest, self.previous)
        for replacement in ([["a", None], ["b", "reason"]], [["a", None]] * 4):
            items = deepcopy(self.real)
            items["T065"]["q"]["options"] = replacement
            with self.subTest(size=len(replacement)), self.assertRaisesRegex(ValueError, "10, 14, 52"):
                audit.check_batch(items, self.manifest, self.previous)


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
