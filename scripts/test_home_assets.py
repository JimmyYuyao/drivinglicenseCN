import unittest
from tempfile import TemporaryDirectory
from pathlib import Path
from zipfile import ZipFile

import home_assets as assets


class HomeAssetsTest(unittest.TestCase):
    def test_art_and_icons_are_decodable_and_complete(self):
        self.assertEqual(24, assets.verify())

    def test_packaged_icons_cannot_be_missing_or_replaced(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp) / "test.apk"
            for replacement in (None, b"wrong"):
                with ZipFile(path, "w") as apk:
                    for file in (assets.ROOT / assets.HOME).glob("*.png"):
                        name = "assets/home/" + file.name
                        if file.name != "route.png":
                            apk.write(file, name)
                        elif replacement is not None:
                            apk.writestr(name, replacement)
                with self.assertRaisesRegex(ValueError, "APK home asset mismatch"):
                    assets.verify(apk=path)
