"""Audit the reviewed self-test pools and fully decode their PNGs. Read-only."""
import sys
from collections import Counter

from PIL import Image

import question_bank as bank
from question_bank import require


# Independent targets from docs/self-test/research.md, in judgment / single-choice order.
EXPECTED = {"管理": (18, 26), "通行": (36, 52), "处罚": (27, 33),
            "事故": (10, 14), "基础": (9, 13), "地方": (14, 14)}
PAPERS = {
    20: (8, {"管理": 4, "通行": 5, "处罚": 5, "事故": 2, "基础": 2, "地方": 2}),
    100: (40, {"管理": 20, "通行": 25, "处罚": 25, "事故": 10, "基础": 10, "地方": 10}),
}
SCOPES = {
    "NANJING": {"NATIONAL", "JIANGSU", "NANJING"},
    "KUNSHAN": {"NATIONAL", "JIANGSU", "SUZHOU_CITYWIDE", "KUNSHAN"},
}
ADDED = {f"T{i:03}" for i in range(65, 89)}
ILLUSTRATED = {"T065", "T066", "T067", "T070", "T074", "T077"}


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


def check_pool(items, city):
    eligible = {key: x for key, x in items.items() if x["scope"] in SCOPES[city]}
    for key in ("JS006", "JS022"):
        item = eligible.get(key)
        require(item and item["scope"] == "JIANGSU" and item["q"]["category"] == "事故",
                f"{city}: {key} must count as a Jiangsu accident question")
    counts = Counter((x["q"]["category"], len(x["q"]["options"])) for x in eligible.values())
    stock = {c: (counts[c, 2], counts[c, 4]) for c in EXPECTED}
    for size in PAPERS:
        check_capacity(stock, size)
    local = {key for key, x in eligible.items() if x["scope"] not in {"NATIONAL", "JIANGSU"}}
    prefix = "NJ" if city == "NANJING" else "SZ"
    require(len(local) == 8 and local == {key for key in items if key.startswith(prefix)},
            f"{city}: unexpected local questions")
    require(len(eligible) == 266 and stock == EXPECTED, f"{city}: unexpected pool {stock}")
    return set(eligible)


def check_batch(items, manifest, previous):
    require(manifest["diff"] == {"added": sorted(ADDED), "updated": [], "removed": []}
            and items.keys() - previous["items"].keys() == ADDED and len(items) == 274,
            "expected only T065-T088 additions")
    require({key for key in ADDED if items[key]["media"]} == ILLUSTRATED, "unexpected illustrated IDs")
    images = manifest["media"]
    require(len(images) == 18 and previous["media"].items() <= images.items()
            and images.keys() - previous["media"].keys() == {key + ".png" for key in ILLUSTRATED},
            "unexpected PNG changes")
    for keys, expected in [(ADDED, (10, 14, 52)), (items, (118, 156, 586))]:
        choices = [items[key]["q"]["options"] for key in keys]
        counts = Counter(map(len, choices))
        mistakes = sum(bool(reason) for options in choices for _, reason in options)
        require((counts[2], counts[4], mistakes) == expected, f"expected judgments, singles, mistakes {expected}")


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
    check_batch(items, manifest, previous)
    for name in manifest["media"]:
        decode_png(root / bank.ASSETS / name)
    nj = check_pool(items, "NANJING")
    ks = check_pool(items, "KUNSHAN")
    shared = {key for key, x in items.items() if x["scope"] in {"NATIONAL", "JIANGSU"}}
    require(nj & ks == shared and len(shared) == 258 and nj | ks == items.keys(),
            "unexpected shared or city-only membership")
    print("Self-test: 24 added, 18 PNGs decoded, 266 per city, both 20- and 100-question papers feasible")


if __name__ == "__main__":
    try:
        run(bank.ROOT)
    except (ValueError, KeyError, IndexError, OSError, TypeError, AttributeError) as error:
        print(str(error) if type(error) is ValueError else "Invalid or missing self-test data", file=sys.stderr)
        sys.exit(1)
