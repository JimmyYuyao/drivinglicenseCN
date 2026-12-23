import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from check_entries import (
    ENTRIES, PRACTICE_BINDINGS, ROOT, XCODE_PROJECT,
    check_bank_assets, check_entries, check_practice_modules,
)


SOURCES = {
    "shared": '@Page("StudyHome", supportInLocal = true)',
    "Android": 'render.onAttach(\n    container, "", "StudyHome", emptyMap()\n)',
    "iOS": '[[Renderer alloc] initWithPageName:@"StudyHome" pageData:@{}];',
    "HarmonyOS": "Kuikly({ pageName: 'StudyHome' })",
}


class EntryCheckTest(unittest.TestCase):
    def setUp(self):
        workspace = TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        for platform, source in SOURCES.items():
            path = self.root / ENTRIES[platform][0]
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding="utf-8")

    def test_matching_entries(self):
        self.assertEqual(check_entries(self.root), "StudyHome")

    def test_missing_ios_bank_directory_is_detected(self):
        check_bank_assets(ROOT)
        path = self.root / "shared/build.gradle.kts"
        path.write_text((ROOT / "shared/build.gradle.kts").read_text(encoding="utf-8")
                        .replace("assets/bank", "assets/other"), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "bank asset binding"):
            check_bank_assets(self.root)

    def test_each_host_must_match_the_shared_page(self):
        for platform in ("Android", "iOS", "HarmonyOS"):
            with self.subTest(platform=platform):
                source = SOURCES[platform]
                path = self.root / ENTRIES[platform][0]
                changed = source.replace("StudyHome", "OtherPage")
                path.write_text(f"/* {source} */\n{changed}", encoding="utf-8")
                with self.assertRaisesRegex(ValueError, f"{platform}=OtherPage"):
                    check_entries(self.root)
                path.write_text(source, encoding="utf-8")

    def test_comments_and_strings_are_not_entries(self):
        path = self.root / ENTRIES["HarmonyOS"][0]
        source = SOURCES["HarmonyOS"]
        path.write_text(f'// {source}\n/*\n{source}\n*/\nconst text = "{source}"', encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "found 0"):
            check_entries(self.root)

    def test_duplicate_registration_is_ambiguous(self):
        path = self.root / ENTRIES["shared"][0]
        path.write_text((SOURCES["shared"] + "\n") * 2, encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "found 2"):
            check_entries(self.root)


class PracticeBindingTest(unittest.TestCase):
    def setUp(self):
        workspace = TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        for filename in (*PRACTICE_BINDINGS, XCODE_PROJECT):
            path = self.root / filename
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes((ROOT / filename).read_bytes())

    def test_actual_registrations(self):
        check_practice_modules(self.root)

    def test_old_binding_in_comment_cannot_mask_a_rename(self):
        for filename in PRACTICE_BINDINGS:
            if not filename.endswith(("PracticeModule.kt", "KRPracticeModule.m", "StudyRuntime.ets",
                                      "KRPracticeModule.ets", "MainActivity.kt")):
                continue
            with self.subTest(filename=filename):
                path = self.root / filename
                original = path.read_text(encoding="utf-8")
                path.write_text("// " + original.replace("\n", "\n// ") + "\n" +
                                original.replace("KRPracticeModule", "OldStorage"), encoding="utf-8")
                with self.assertRaisesRegex(ValueError, "practice binding"):
                    check_practice_modules(self.root)
                path.write_text(original, encoding="utf-8")

    def test_declared_module_still_needs_registration(self):
        for path, name in ((ENTRIES["shared"][0], "createExternalModules"),
                           (ENTRIES["Android"][0], "registerExternalModule"),
                           ("ohosApp/entry/src/main/ets/kuikly/StudyRuntime.ets",
                            "getCustomRenderModuleCreatorRegisterMap")):
            with self.subTest(path=path):
                file = self.root / path
                original = file.read_text(encoding="utf-8")
                file.write_text(original.replace(name, "obsolete"), encoding="utf-8")
                with self.assertRaisesRegex(ValueError, "practice binding"):
                    check_practice_modules(self.root)
                file.write_text(original, encoding="utf-8")

    def test_ios_module_outside_sources_is_rejected(self):
        path = self.root / XCODE_PROJECT
        project = path.read_text(encoding="utf-8")
        lines = [line for line in project.splitlines() if "KRPracticeModule.m in Sources */," not in line]
        path.write_text("\n".join(lines), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "PBXSourcesBuildPhase"):
            check_practice_modules(self.root)
