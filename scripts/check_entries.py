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


if __name__ == "__main__":
    try:
        print(f"All three hosts match the shared page: {check_entries(ROOT)}")
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        sys.exit(1)
