"""Audit the reviewed self-test pools and fully decode their PNGs. Read-only."""
import sys
from collections import Counter

from PIL import Image

import question_bank as bank
from question_bank import require


# Independent targets from docs/self-test/research.md and docs/self-test-progress/content-research.md.
# Each pair is the number of judgment and single-choice questions in one city's pool.
SCENE_VERSION = "20261223.4"
PROGRESS_VERSION = "20261224.1"
SCENE_EXPECTED = {"管理": (18, 26), "通行": (36, 52), "处罚": (27, 33),
                  "事故": (10, 14), "基础": (9, 13), "地方": (14, 14)}
EXPECTED = {"管理": (20, 30), "通行": (36, 52), "处罚": (29, 37),
            "事故": (13, 19), "基础": (12, 16), "地方": (14, 14)}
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
    require(version in (SCENE_VERSION, PROGRESS_VERSION), "unreviewed self-test release")
    scenes = version == SCENE_VERSION
    added = SCENES if scenes else PROGRESS.keys()
    illustrated = ILLUSTRATED if scenes else set()
    expected_previous = "20261223.3" if scenes else SCENE_VERSION
    require(manifest["previous"] == previous["version"] == expected_previous, "unexpected previous version")
    require(manifest["diff"] == {"added": sorted(added), "updated": [], "removed": []}
            and items.keys() == manifest["items"].keys() == previous["items"].keys() | added
            and not previous["items"].keys() & added, f"{version}: unexpected additions or changes")
    require(previous["items"].items() <= manifest["items"].items(), "previous item changed")
    require({key for key in added if items[key]["media"]} == illustrated, "unexpected illustrated IDs")
    images = manifest["media"]
    require(len(images) == 18 and previous["media"].items() <= images.items()
            and images.keys() - previous["media"].keys() == {key + ".png" for key in illustrated},
            "unexpected PNG changes")
    for key in added:
        x = items[key]
        q = x["q"]
        require(x["scope"] == "NATIONAL" and q["category"] == ("通行" if scenes else PROGRESS[key])
                and x["revision"] == 1 and q["id"] == key, f"{key}: wrong scope, category, revision or ID")
        if not scenes:
            require(len(q["options"]) == (2 if key in JUDGMENTS else 4), f"{key}: wrong question type")
        require(q["reason"].strip(), f"{key}: missing explanation")
    batch_counts, totals = ((10, 14, 52), (118, 156, 586)) if scenes else ((10, 16, 58), (128, 172, 644))
    for keys, expected in [(added, batch_counts), (items, totals)]:
        choices = [items[key]["q"]["options"] for key in keys]
        counts = Counter(map(len, choices))
        mistakes = sum(bool(reason) for options in choices for _, reason in options)
        require((counts[2], counts[4], mistakes) == expected, f"expected judgments, singles, mistakes {expected}")
    require(all(x["sha256"] == manifest["items"][key]["sha256"] for key, x in items.items()),
            "item no longer matches reviewed release")


def check_release(items, manifest, previous):
    check_batch(items, manifest, previous)
    scenes = manifest["version"] == SCENE_VERSION
    expected = SCENE_EXPECTED if scenes else EXPECTED
    nj = check_pool(items, "NANJING", expected)
    ks = check_pool(items, "KUNSHAN", expected)
    shared = {key for key, x in items.items() if x["scope"] in {"NATIONAL", "JIANGSU"}}
    national = [x for x in items.values() if x["scope"] == "NATIONAL"]
    require(nj & ks == shared and nj | ks == items.keys(), "unexpected shared or city-only membership")
    require(sum(x["q"]["category"] == "事故" for x in national) == (22 if scenes else 30),
            "unexpected national accident count")
    counts = (len(items), len(nj), len(shared), len(ks), len(national))
    require(counts == ((274, 266, 258, 266, 236) if scenes else (300, 292, 284, 292, 262)),
            f"unexpected coverage {counts}")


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
    manifest = bank.read(folder / "releases" / (config["version"] + ".json"))
    previous = bank.read(folder / "releases" / (config["previous"] + ".json"))
    if manifest["version"] == PROGRESS_VERSION:
        # This edition is append-only, so the preceding edition can be reconstructed exactly.
        scenes = {key: items[key] for key in previous["items"]}
        before_scenes = bank.read(folder / "releases" / (previous["previous"] + ".json"))
        check_release(scenes, previous, before_scenes)
    check_release(items, manifest, previous)
    for name in manifest["media"]:
        decode_png(root / bank.ASSETS / name)
    print(f"Self-test: {len(manifest['diff']['added'])} added, 18 PNGs decoded, "
          f"{manifest['visible']['NANJING']} per city, both 20- and 100-question papers feasible")


if __name__ == "__main__":
    try:
        run(bank.ROOT)
    except (ValueError, KeyError, IndexError, OSError, TypeError, AttributeError) as error:
        print(str(error) if type(error) is ValueError else "Invalid or missing self-test data", file=sys.stderr)
        sys.exit(1)
