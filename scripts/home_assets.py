"""Verify the dashboard icons, illustrations and optional packaged Android copies."""
from argparse import ArgumentParser
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
HOME = Path("shared/src/commonMain/assets/home")
ICONS = {"route", "timer", "book", "recall", "signal", "bridge", "notebook",
         "pin-active", "pin-bright", "zoom"}
TABS = {name + state for name in ("home", "bank", "score")
        for state in ("", "-active", "-dark", "-bright")}
ART = {"jiangsu": "lake-day", "jiangsu-night": "lake-night"}


def verify(root=ROOT, apk=None):
    home = root / HOME
    expected = {key + ".png" for key in ICONS | TABS | set(ART)}
    if {p.name for p in home.iterdir() if p.is_file()} != expected:
        raise ValueError("unexpected home image inventory")
    for key, original in ART.items():
        if (home / (key + ".png")).read_bytes() != (root / "docs/redesign/art" / (original + ".png")).read_bytes():
            raise ValueError("unreviewed illustration: " + key)
    for name in sorted(expected):
        with Image.open(home / name, formats=["PNG"]) as image:
            image.load()
            if image.n_frames != 1 or not image.getbbox():
                raise ValueError("blank or animated image: " + name)
            if Path(name).stem not in ART and image.width != image.height:
                raise ValueError("unexpected icon aspect ratio: " + name)
    if apk:
        with ZipFile(apk) as bundle:
            files = [n for n in bundle.namelist() if n.startswith("assets/home/") and not n.endswith("/")]
            actual = {n.removeprefix("assets/home/"): sha256(bundle.read(n)).digest() for n in files}
            if len(files) != len(expected) or actual != {n: sha256((home / n).read_bytes()).digest() for n in expected}:
                raise ValueError("APK home asset mismatch")
    return len(expected)


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path)
    print("Home assets checked:", verify(apk=parser.parse_args().apk))
