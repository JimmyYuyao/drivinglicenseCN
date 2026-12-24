"""Audit the reviewed self-test pools and fully decode their PNGs. Read-only."""
import sys
from collections import Counter
from typing import NamedTuple

from PIL import Image

import question_bank as bank
from question_bank import require


# Independent targets from docs/self-test, docs/self-test-progress and docs/redesign.
# Each pair is the number of judgments and single-choice questions in one city's pool.
SCENE_VERSION = "20261223.4"
PROGRESS_VERSION = "20261224.1"
VISUAL_VERSION = "20261224.2"
SCENE_EXPECTED = {"管理": (18, 26), "通行": (36, 52), "处罚": (27, 33),
                  "事故": (10, 14), "基础": (9, 13), "地方": (14, 14)}
PROGRESS_EXPECTED = {"管理": (20, 30), "通行": (36, 52), "处罚": (29, 37),
                     "事故": (13, 19), "基础": (12, 16), "地方": (14, 14)}
EXPECTED = {"管理": (26, 38), "通行": (43, 63), "处罚": (34, 46),
            "事故": (16, 22), "基础": (15, 21), "地方": (14, 14)}
PAPERS = {
    20: (8, {"管理": 4, "通行": 5, "处罚": 5, "事故": 2, "基础": 2, "地方": 2}),
    100: (40, {"管理": 20, "通行": 25, "处罚": 25, "事故": 10, "基础": 10, "地方": 10}),
}
SCOPES = {
    "NANJING": {"NATIONAL", "JIANGSU", "NANJING"},
    "KUNSHAN": {"NATIONAL", "JIANGSU", "SUZHOU_CITYWIDE", "KUNSHAN"},
}
SCENES = {f"T{i:03}" for i in range(65, 89)}
ILLUSTRATED = {"T065", "T066", "T067", "T070", "T074", "T077"}
PROGRESS = {f"{prefix}{i:03}": category
            for prefix, category, first, last in (("M", "管理", 45, 50), ("P", "处罚", 61, 66),
                                                  ("A", "事故", 23, 30), ("B", "基础", 23, 28))
            for i in range(first, last + 1)}
JUDGMENTS = {"M045", "M047", "P062", "P065", "A024", "A026", "A028", "B024", "B026", "B028"}
VISUAL = {f"{prefix}{i:03}": category
          for prefix, category, first, last in (("M", "管理", 51, 64), ("T", "通行", 89, 106),
                                                 ("P", "处罚", 67, 80), ("A", "事故", 31, 36),
                                                 ("B", "基础", 29, 36))
          for i in range(first, last + 1)}
VISUAL_IMAGES = {f"T{i:03}" for i in range(89, 101)} | {"P067", "P068", "B029", "B030", "B031", "B032"}
VISUAL_JUDGMENTS = {"M051", "M053", "M054", "M058", "M061", "M064",
                    "T089", "T091", "T093", "T095", "T101", "T104", "T105",
                    "P069", "P070", "P075", "P076", "P079",
                    "A031", "A035", "A036", "B033", "B034", "B036"}


class Edition(NamedTuple):
    previous: str
    first_build: int
    as_of: str
    added: dict
    judgments: set
    illustrated: set
    image_count: int
    batch: tuple  # judgments, singles, misconception explanations
    total: tuple
    stock: dict
    national_accidents: int
    counts: tuple  # all, Nanjing, intersection, Kunshan, unselected


EDITIONS = {
    SCENE_VERSION: Edition(
        "20261223.3", 6, "2026-12-23", dict.fromkeys(SCENES, "通行"),
        {"T067", "T070", "T072", "T073", "T075", "T079", "T080", "T083", "T085", "T088"},
        ILLUSTRATED, 18, (10, 14, 52), (118, 156, 586), SCENE_EXPECTED, 22, (274, 266, 258, 266, 236)),
    PROGRESS_VERSION: Edition(
        SCENE_VERSION, 7, "2026-12-24", PROGRESS, JUDGMENTS, set(), 18,
        (10, 16, 58), (128, 172, 644), PROGRESS_EXPECTED, 30, (300, 292, 284, 292, 262)),
    VISUAL_VERSION: Edition(
        PROGRESS_VERSION, 9, "2026-12-24", VISUAL, VISUAL_JUDGMENTS, VISUAL_IMAGES, 36,
        (24, 36, 132), (152, 208, 776), EXPECTED, 36, (360, 352, 344, 352, 322)),
}


def check_capacity(stock, size):
    """Enumerate reachable judgment totals independently of the app's interval algorithm."""
    target, quotas = PAPERS[size]
    require(quotas.keys() == stock.keys() and sum(quotas.values()) == size, "quota categories or total")
    totals = {0}
    for category, need in quotas.items():
        judgments, singles = stock[category]
        picks = [n for n in range(need + 1) if n <= judgments and need - n <= singles]
        require(picks, f"{size}: insufficient {category}")
        totals = {total + n for total in totals for n in picks}
    require(target in totals, f"{size}: infeasible judgment / single-choice split")


def check_pool(items, city, expected=EXPECTED):
    eligible = {key: x for key, x in items.items() if x["scope"] in SCOPES[city]}
    for key in ("JS006", "JS022"):
        item = eligible.get(key)
        require(item and item["scope"] == "JIANGSU" and item["q"]["category"] == "事故",
                f"{city}: {key} must count as a Jiangsu accident question")
    counts = Counter((x["q"]["category"], len(x["q"]["options"])) for x in eligible.values())
    stock = {c: (counts[c, 2], counts[c, 4]) for c in expected}
    for size in PAPERS:
        check_capacity(stock, size)
    local = {key for key, x in eligible.items() if x["scope"] not in {"NATIONAL", "JIANGSU"}}
    prefix = "NJ" if city == "NANJING" else "SZ"
    require(len(local) == 8 and local == {key for key in items if key.startswith(prefix)},
            f"{city}: unexpected local questions")
    require(len(eligible) == sum(map(sum, expected.values())) and stock == expected, f"{city}: unexpected pool {stock}")
    return set(eligible)


def check_batch(items, manifest, previous):
    version = manifest["version"]
    require(version in EDITIONS, "unreviewed self-test release")
    edition = EDITIONS[version]
    added = edition.added.keys()
    require(manifest["previous"] == previous["version"] == edition.previous, "unexpected previous version")
    require((manifest["androidCode"], manifest["asOf"]) == (edition.first_build, edition.as_of),
            f"{version}: unexpected first build or review date")
    require(manifest["diff"] == {"added": sorted(added), "updated": [], "removed": []}
            and items.keys() == manifest["items"].keys() == previous["items"].keys() | added
            and not previous["items"].keys() & added, f"{version}: unexpected additions or changes")
    require(previous["items"].items() <= manifest["items"].items(), "previous item changed")
    require({key for key in added if items[key]["media"]} == edition.illustrated, "unexpected illustrated IDs")
    images = manifest["media"]
    require(len(images) == edition.image_count and previous["media"].items() <= images.items()
            and images.keys() - previous["media"].keys() == {key + ".png" for key in edition.illustrated},
            "unexpected PNG changes")
    for key, x in items.items():
        media = x["media"]
        filename = key + ".png"
        require((not media and filename not in images) or
                (media and media["name"] == filename and images.get(filename) == media["sha256"]),
                f"{key}: PNG does not match question")
    for key in added:
        x = items[key]
        q = x["q"]
        require(x["scope"] == "NATIONAL" and q["category"] == edition.added[key]
                and x["revision"] == 1 and q["id"] == key, f"{key}: wrong scope, category, revision or ID")
        require(len(q["options"]) == (2 if key in edition.judgments else 4), f"{key}: wrong question type")
        require(bank.nonempty(q["reason"]), f"{key}: missing explanation")
    for keys, expected in [(added, edition.batch), (items, edition.total)]:
        choices = [items[key]["q"]["options"] for key in keys]
        counts = Counter(map(len, choices))
        mistakes = sum(bank.nonempty(reason) for options in choices for _, reason in options)
        require((counts[2], counts[4], mistakes) == expected, f"expected judgments, singles, mistakes {expected}")
        require(all(sum(reason is None for _, reason in options) == 1 for options in choices),
                "each question must have one correct answer")
    require(all(x["sha256"] == manifest["items"][key]["sha256"] for key, x in items.items()),
            "item no longer matches reviewed release")


def check_release(items, manifest, previous):
    check_batch(items, manifest, previous)
    edition = EDITIONS[manifest["version"]]
    nj = check_pool(items, "NANJING", edition.stock)
    ks = check_pool(items, "KUNSHAN", edition.stock)
    shared = {key for key, x in items.items() if x["scope"] in {"NATIONAL", "JIANGSU"}}
    national = [x for x in items.values() if x["scope"] == "NATIONAL"]
    require(nj & ks == shared and nj | ks == items.keys(), "unexpected shared or city-only membership")
    require(sum(x["q"]["category"] == "事故" for x in national) == edition.national_accidents,
            "unexpected national accident count")
    counts = (len(items), len(nj), len(shared), len(ks), len(national))
    require(counts == edition.counts, f"unexpected coverage {counts}")
    coverage = Counter(x["q"]["category"] for x in items.values())
    coverage.update({"判断": edition.total[0], "单选": edition.total[1]})
    require(manifest["coverage"] == coverage and
            manifest["scope"] == Counter(x["scope"] for x in items.values()), "unexpected manifest totals")
    require(manifest["visible"] == dict(zip(("NANJING", "both", "KUNSHAN", "unselected"), counts[1:])),
            "unexpected manifest coverage")
    require(sum(bool(x["media"]) for x in national) == edition.image_count - 2
            and {key for key, x in items.items() if x["scope"] != "NATIONAL" and x["media"]} == {"JS001", "JS004"},
            "unexpected regional image pool")


def decode_png(path):
    try:
        with Image.open(path, formats=["PNG"]) as image:
            if image.size != (960, 540) or image.n_frames != 1:
                raise ValueError("unexpected dimensions or frame count")
            image.verify()
        # verify() checks chunks and CRCs but does not inflate IDAT or reconstruct pixels.
        with Image.open(path, formats=["PNG"]) as image:
            image.load()
    except (OSError, ValueError, SyntaxError, Image.DecompressionBombError) as error:
        raise ValueError(f"{path.name}: missing or invalid PNG ({error})") from None


def run(root):
    # First require accepted reviews, validity dates, matching files and frozen output.
    bank.run(root, "check")
    folder = root / bank.DATA
    config = bank.read(folder / "release.json")
    items, _ = bank.load_items(root, config)
    # All audited editions are append-only. Pin each batch against its immediate predecessor.
    releases = folder / "releases"
    manifest = bank.read(releases / (config["version"] + ".json"))
    current = manifest
    pool = items
    while True:
        previous = bank.read(releases / (current["previous"] + ".json"))
        check_release(pool, current, previous)
        if current["version"] == SCENE_VERSION:
            break
        pool = {key: items[key] for key in previous["items"]}
        current = previous
    decoded = 0
    for name in manifest["media"]:
        decode_png(root / bank.ASSETS / name)
        decoded += 1
    require(decoded == EDITIONS[manifest["version"]].image_count, "unexpected decoded PNG count")
    print(f"Self-test: {len(manifest['diff']['added'])} added, {decoded} PNGs decoded, "
          f"{manifest['visible']['NANJING']} per city, both 20- and 100-question papers feasible")


if __name__ == "__main__":
    try:
        run(bank.ROOT)
    except (ValueError, KeyError, IndexError, OSError, TypeError, AttributeError) as error:
        print(str(error) if type(error) is ValueError else "Invalid or missing self-test data", file=sys.stderr)
        sys.exit(1)
