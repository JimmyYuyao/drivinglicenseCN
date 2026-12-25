"""Run one synthetic-only benchmark batch on an explicitly selected emulator."""
import argparse
import os
import json
import re
import statistics
import zlib
import subprocess
import time
from pathlib import Path

PACKAGE = "com.jimmyyuyao.drivinglicensecn"
WORK = Path(__file__).resolve().parents[2] / "build" / "phase9"


def check_fixture(sample, version, count):
    """Only accept the normal and full starting states from JournalFixtureTest."""
    sizes = {"20261224.2": 360, "20261225.1": 500}
    if version not in sizes or count not in (0, sizes[version]):
        raise ValueError("Unexpected version or load")
    tag, _, body = sample.partition(b"\n")
    if (len(sample) > 131072 or not body.endswith(b"\n") or
            tag != f"DLCP3|{len(body)}|{zlib.adler32(body):x}".encode()):
        raise ValueError("Invalid DLCP3 frame")
    rows = body.decode().splitlines()
    n = count
    if len(rows) != (55 + 3*n if n else 3) or rows[1].split("|")[1::2] != [version, str(n)]:
        raise ValueError("Wrong fixture version, count or length")
    if not n:
        if rows[0] != "I|1|-" or not rows[1].endswith("|0|0") or rows[2] != "0|0|0|0|0":
            raise ValueError("Expected empty progress")
        return
    # 2 元数据行、n 条练习、12 行反馈（本轮、队列、十次作答）、1 行账本、n 对身份与汇总、20 对卷头与作答。
    h = 2 + n + 12
    # 固定 JournalFixtureTest.high，防止把同规模且已结算的 full-settled 当作 full。
    if (rows[0] != f"P|{n+13}|TEST" or not rows[2+n].endswith("|NANJING|-|-|REVIEW|1") or
            rows[h] != f"1000000000000000000|{n}|{n}|20|0"):
        raise ValueError("Expected feedback, both summaries, 20 scores and no draft")
    practice = {row.split("|", 1)[0] for row in rows[2:2+n]}
    keys = rows[h+1:h+1+n]
    marks = rows[h+1+n:h+1+2*n]
    directory = Path(__file__).resolve().parents[2] / "content/question-bank/releases"
    released = json.loads((directory / f"{version}.json").read_bytes())["items"]
    scope = {"NATIONAL": "N", "JIANGSU": "J", "NANJING": "M", "SUZHOU_CITYWIDE": "S"}
    identities = {f"{key},{item['revision']},{scope[item['scope']]}" for key, item in released.items()}
    if (len(identities) != n or set(keys) != identities or practice != identities or
            {int(row.split("|")[0], 36) for row in marks} != set(range(n))):
        raise ValueError("Summary identity mismatch")
    for meta, answers in zip(rows[-40::2], rows[-39::2]):
        fields = meta.split("|")
        if len(fields) != 9 or fields[2] != "LONG" or fields[4] != version or len(answers) != 500:
            raise ValueError("Expected 20 current-version 100-question papers")


def parse_log(log, version, count):
    """Check one cold launch plus 100 consecutive acknowledged selections."""
    if "Bench9 FAILED" in log or "FATAL EXCEPTION" in log:
        raise ValueError("Probe failed")
    events = re.findall(r"\bBench9 (LOAD|OK)\b(.*)", log)
    if ([kind for kind, _ in events] != ["LOAD", "OK"] or
            events[0][1].strip() != f"{version} {count}"):
        raise ValueError("Missing, duplicate, reversed or mismatched probe markers")
    shared = [list(map(int, row.split(","))) for row in events[1][1].strip().split("/")]
    host = [list(map(int, row.split())) for row in
            re.findall(r"^I/Bench9[ \t]*\([ \t]*\d+\):(.*)$", log, re.M)]
    if (len(shared) != 100 or len(host) != 101 or
            any(len(r) != 6 or min(r) < 0 or sum(r[1:]) != r[0] for r in shared) or
            any(len(r) != 6 or min(r) < 0 or r[0] != i or min(r[1:3]) == 0
                for i, r in enumerate(host, 2))):
        raise ValueError("Expected request 1 read, 2 start, 3..102 saves and valid timings")
    return shared, host


def measure(adb, serial, mode, load, label):
    if mode not in ("base", "next") or load not in ("normal", "full"):
        raise ValueError("Unknown configuration")
    if not re.fullmatch(r"emulator-\d+", serial):
        raise ValueError("Use a dedicated emulator")
    app = PACKAGE + ".bench9" + mode

    def device(*args, data=None):
        result = subprocess.run([adb, "-s", serial, *args], input=data, capture_output=True,
                                check=True, timeout=120)
        return result.stdout.decode("utf-8", "replace").strip()

    apk = WORK / mode / "androidApp/build/outputs/apk/debug/androidApp-debug.apk"
    version, size = ("20261224.2", 360) if mode == "base" else ("20261225.1", 500)
    count = 0 if load == "normal" else size
    filename = ("360-" if mode == "base" else "") + load + ".txt"
    sample = (WORK / "samples" / filename).read_bytes()
    check_fixture(sample, version, count)
    name = f"{serial}-{mode}-{load}-{label}"
    output = WORK / f"{name}.json"
    if output.exists():
        raise FileExistsError(f"Use another label to preserve {output}")
    # Inspect the built APK before installing it, even if its filename looks right.
    aapt = Path(os.environ["ANDROID_HOME"]) / "build-tools" / "34.0.0" / (
        "aapt.exe" if os.name == "nt" else "aapt")
    # Windows aapt cannot open a non-ASCII absolute workspace path.
    info = subprocess.check_output([aapt, "dump", "badging", apk.name], cwd=apk.parent, timeout=30)
    if not info.startswith(f"package: name='{app}' ".encode()):
        raise ValueError("Unexpected probe APK")
    if "Success" not in device("install", "-r", str(apk)):
        raise RuntimeError("Cannot install isolated probe")
    device("shell", "am", "force-stop", app)
    for slot in "ab":
        device("shell", "-T", "run-as", app, "sh", "-c",
               "'mkdir -p no_backup && cat > no_backup/practice-" + slot + "'", data=sample)
    device("shell", "am", "start", "-W", "-n", f"{app}/{PACKAGE}.MainActivity")
    try:
        time.sleep(3)
        pid = device("shell", "pidof", app)
        if not pid.isdigit():
            raise RuntimeError("Missing isolated probe process")
        start = time.monotonic()
        while time.monotonic() - start < 160:
            log = device("logcat", "-d", "--pid=" + pid, "-v", "brief", "Bench9:I", "System.out:I",
                         "AndroidRuntime:E", "*:S")
            if "Bench9 OK " in log or "Bench9 FAILED" in log or "FATAL EXCEPTION" in log:
                shared, host = parse_log(log, version, count)
                break
            time.sleep(3)
        else:
            raise TimeoutError("Probe did not finish")
        data = {"device": serial, "build": mode, "load": load, "iteration": label,
                "shared_ms": shared, "native": host[1:]}
        with output.open("x", encoding="utf-8") as stream:
            json.dump(data, stream)
        times = sorted(x[0] for x in shared)
        print(name, "median, p95, max", statistics.median(times), times[94], times[99],
              "request, pair payload", max(x[1] for x in data["native"]),
              max(x[2] for x in data["native"]), flush=True)
        return times[94]
    finally:
        device("shell", "am", "force-stop", app)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("serial")
    parser.add_argument("mode", choices=("base", "next"))
    parser.add_argument("label", type=int)
    parser.add_argument("--loads", nargs="+", choices=("normal", "full"), default=["normal", "full"])
    parser.add_argument("--adb", default="adb")
    options = parser.parse_args()
    p95 = [measure(options.adb, options.serial, options.mode, load, options.label) for load in options.loads]
    if options.mode == "next" and max(p95) > 500:
        raise SystemExit("Candidate P95 exceeded 500 ms, results preserved")
