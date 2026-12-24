"""Create an isolated Gradle project with a synthetic selection probe, never a release APK."""
from io import BytesIO
from pathlib import Path
import argparse
import shutil
import subprocess
import zipfile

BASE = "da6b5e6885b877c066e6a1d7feb3de02892fcc87"
ROOT = Path(__file__).resolve().parents[2]
PARTS = ["build.gradle.kts", "settings.gradle.kts", "gradle.properties",
         "androidApp/build.gradle.kts", "androidApp/src", "shared/build.gradle.kts", "shared/src"]
PKG = "com.jimmyyuyao.drivinglicensecn"


def patch(path, old, new):
    source = path.read_text(encoding="utf-8")
    if source.count(old) != 1:
        raise ValueError(f"Unexpected injection point in {path}: {old}")
    path.write_text(source.replace(old, new), encoding="utf-8", newline="\n")


def prepare(mode):
    folder = ROOT / "build" / "phase8" / mode
    folder.mkdir(parents=True, exist_ok=False)
    if mode == "base":
        data = subprocess.check_output(["git", "archive", "--format=zip", BASE, "--", *PARTS], cwd=ROOT)
        with zipfile.ZipFile(BytesIO(data)) as archive:
            archive.extractall(folder)
    else:
        for entry in PARTS:
            path = ROOT / entry
            (folder / entry).parent.mkdir(exist_ok=True, parents=True)
            if path.is_dir():
                shutil.copytree(path, folder / entry)
            else:
                shutil.copyfile(path, folder / entry)

    patch(folder / "androidApp/build.gradle.kts", f'applicationId = "{PKG}"',
          f'applicationId = "{PKG}.bench8{mode}"')
    common = folder / "shared/src/commonMain/kotlin" / PKG.replace(".", "/")
    native = folder / "androidApp/src/main/java" / PKG.replace(".", "/") / "KRPracticeModule.kt"
    page = common / "StudyHomePage.kt"
    position = "    private fun renderPractice(next: PracticeView) {"
    patch(page, position, Path(__file__).with_name("selection.kt.in").read_text(encoding="utf-8"))
    module = common / "PracticeModule.kt"
    clock = "com.tencent.kuikly.core.datetime.DateTime.currentTimestamp()"
    patch(module, "        val request = (++sequence).toString()",
          f"        Probe.build = {clock}\n        val request = (++sequence).toString()")
    patch(module, '            asyncToNativeMethod("transact", args) { result ->',
          f'            Probe.sent = {clock}\n            asyncToNativeMethod("transact", args) {{ result ->\n'
          f'                Probe.back = {clock}')
    patch(module, "                done(files)", f"                Probe.checked = {clock}\n                done(files)")
    with module.open("a", encoding="utf-8", newline="\n") as stream:
        stream.write("\ninternal object Probe { var build = 0L; var sent = 0L; var back = 0L; var checked = 0L }\n")
    patch(native, "        val args = JSONObject(raw)",
          "        val t0 = System.nanoTime()\n        val args = JSONObject(raw)")
    patch(native, "        replace(target, value)", """        val t1 = System.nanoTime()
        replace(target, value)
        val t2 = System.nanoTime()""")
    patch(native, "        return reply(x, y)", """        val finalReply = reply(x, y)
        val t3 = System.nanoTime()
        val sizes = finalReply.getValue("a").length + finalReply.getValue("b").length
        android.util.Log.i("Bench8", "$request ${raw.length} $sizes ${(t1-t0)/1000} ${(t2-t1)/1000} ${(t3-t2)/1000}")
        return finalReply""")
    print("Prepared", mode, folder)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("mode", choices=("base", "next"))
    prepare(parser.parse_args().mode)
