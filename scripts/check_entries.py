"""Check literal Kuikly entry names in the shared page and its three hosts."""

import re
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "com/jimmyyuyao/drivinglicensecn"
ENTRIES = {
    "shared": (
        f"shared/src/commonMain/kotlin/{PACKAGE}/StudyHomePage.kt",
        r'@Page\s*\(\s*"([\w.]+)"\s*,\s*supportInLocal\s*=\s*true\s*,?\s*\)',
    ),
    "Android": (
        f"androidApp/src/main/java/{PACKAGE}/MainActivity.kt",
        r'\brender\s*\.\s*onAttach\s*\(\s*container\s*,\s*""\s*,\s*"([\w.]+)"\s*,',
    ),
    "iOS": (
        "iosApp/iosApp/StudyViewController.m",
        r'\binitWithPageName\s*:\s*@"([\w.]+)"\s+pageData\s*:',
    ),
    "HarmonyOS": (
        "ohosApp/entry/src/main/ets/pages/Index.ets",
        r"""\bpageName\s*:\s*['"]([\w.]+)['"](?=\s*(?:[,}]|$))""",
    ),
}

# Skip whole comments and quoted strings before searching for the next call.
SKIP = r'''//[^\n]*|/\*.*?\*/|""".*?"""|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`'''


def check_entries(root: Path) -> str:
    names = {}
    for platform, (path, pattern) in ENTRIES.items():
        source = (root / path).read_text(encoding="utf-8")
        matches = [
            match[1]
            for match in re.finditer(f"{SKIP}|{pattern}", source, re.DOTALL)
            if match[1] is not None
        ]
        if len(matches) != 1:
            raise ValueError(f"{path}: expected one entry, found {len(matches)}")
        names[platform] = matches[0]

    if len(set(names.values())) != 1:
        raise ValueError("Entry mismatch: " + ", ".join(f"{p}={n}" for p, n in names.items()))
    return names["shared"]


def check_bank_assets(root: Path) -> None:
    """Static guard only. Native packaging and on-device decoding need separate tests."""
    files = {
        "shared/build.gradle.kts": ('assets.srcDir("src/commonMain/assets")',
                                    "'src/commonMain/assets/home'", "'src/commonMain/assets/bank'"),
        "shared/build.ohos.gradle.kts": ("src/commonMain/assets", "src/main/resources/resfile"),
        ENTRIES["Android"][0]: ('assets.list("bank")', "bankFiles"),
        ENTRIES["iOS"][0]: ('stringByAppendingPathComponent:@"bank"', "bankFiles"),
        ENTRIES["HarmonyOS"][0]: ("resourceDir + '/bank'", "bankFiles"),
    }
    for path, markers in files.items():
        source = (root / path).read_text(encoding="utf-8")
        if not all(marker in source for marker in markers):
            raise ValueError(f"missing bank asset binding in {path}")


# Match the registration call itself, not occurrences inside comments or diagnostic strings.
PRACTICE_BINDINGS = {
    ENTRIES["shared"][0]: (
        r'\boverride\s+fun\s+createExternalModules\s*\(',
        r'\bPracticeModule\.NAME\s+to\s+PracticeModule\(\)',
        r'\b(?:get|acquire)Module<PracticeModule>\(PracticeModule\.NAME\)',
    ),
    f"shared/src/commonMain/kotlin/{PACKAGE}/PracticeModule.kt": (
        r'\bconst\s+val\s+NAME\s*=\s*"KRPracticeModule"',
        r'\boverride\s+fun\s+moduleName\(\)\s*=\s*NAME\b',
        r'\basyncToNativeMethod\(\s*"transact"\s*,',
    ),
    ENTRIES["Android"][0]: (
        r'\boverride\s+fun\s+registerExternalModule\(',
        r'\bmoduleExport\(\s*"KRPracticeModule"\s*\)\s*\{\s*KRPracticeModule\(',
    ),
    f"androidApp/src/main/java/{PACKAGE}/KRPracticeModule.kt": (
        r'\bclass\s+KRPracticeModule\b[^{]*:\s*KuiklyRenderBaseModule\(\)',
        r'\bmethod\s*==\s*"transact"',
    ),
    "iosApp/iosApp/KRPracticeModule.m": (
        r'@interface\s+KRPracticeModule\s*:\s*KRBaseModule\b',
        r'@implementation\s+KRPracticeModule\b',
        r'-\s*\(void\)\s*transact\s*:\s*\(NSDictionary\s*\*\)',
    ),
    ENTRIES["HarmonyOS"][0]: (r'\bdelegate\.filesDir\s*=\s*context\?\.filesDir\b',),
    "ohosApp/entry/src/main/ets/kuikly/StudyRuntime.ets": (
        r'\bgetCustomRenderModuleCreatorRegisterMap\(',
        r"""\bmodules\.set\(\s*['"]KRPracticeModule['"]\s*,\s*\(\)\s*=>\s*new\s+KRPracticeModule\(this\.filesDir\)""",
        r'\breturn\s+modules\s*;',
    ),
    "ohosApp/entry/src/main/ets/kuikly/KRPracticeModule.ets": (
        r'\bclass\s+KRPracticeModule\s+extends\s+KuiklyRenderBaseModule\b',
        r"""\bmethod\s*===\s*['"]transact['"]""",
    ),
}
XCODE_PROJECT = "iosApp/iosApp.xcodeproj/project.pbxproj"


def check_practice_modules(root: Path) -> None:
    """Name, binding and build phase guards. Device tests must still exercise the callback."""
    for path, patterns in PRACTICE_BINDINGS.items():
        source = (root / path).read_text(encoding="utf-8")
        for pattern in patterns:
            matches = re.finditer(f"{SKIP}|(?P<binding>{pattern})", source, re.DOTALL)
            if sum(match["binding"] is not None for match in matches) != 1:
                raise ValueError(f"missing or ambiguous practice binding in {path}")

    # Track file reference -> build file -> Sources phase -> app target, ignoring Xcode comments.
    pbx = re.sub(r"/\*.*?\*/", "", (root / XCODE_PROJECT).read_text(encoding="utf-8"), flags=re.DOTALL)
    previous = r"path\s*=\s*KRPracticeModule\.m\s*;"
    for kind, link in (("PBXFileReference", r"fileRef\s*=\s*"), ("PBXBuildFile", ""),
                       ("PBXSourcesBuildPhase", ""), ("PBXNativeTarget", "")):
        pattern = rf"([A-F0-9]{{24}})\s*=\s*\{{\s*isa\s*=\s*{kind};[^}}]*{previous}"
        ids = re.findall(pattern, pbx)
        if len(ids) != 1:
            raise ValueError(f"iOS practice binding missing at {kind}")
        previous = link + rf"\b{ids[0]}\b"


if __name__ == "__main__":
    try:
        print(f"All three hosts match the shared page: {check_entries(ROOT)}")
        check_bank_assets(ROOT)
        print("Bank asset declarations found in all three hosts")
        check_practice_modules(ROOT)
        print("Practice storage binding found in all three hosts")
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        sys.exit(1)
