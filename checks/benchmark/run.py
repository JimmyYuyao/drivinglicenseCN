"""Run one synthetic-only benchmark batch on an explicitly selected emulator."""
import argparse
import os
import json
import re
import statistics
import subprocess
import time
from pathlib import Path

PACKAGE = "com.jimmyyuyao.drivinglicensecn"
WORK = Path(__file__).resolve().parents[2] / "build" / "phase9"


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
    header = sample.decode("utf-8").splitlines()
    if (not header[0].startswith("DLCP3|") or header[2].split("|")[1::2] != [version, str(count)]):
        raise ValueError("Check fixture version and load")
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
            match = re.search(r"Bench9 OK ([0-9,/-]+)", log)
            if match:
                break
            if "Bench9 FAILED" in log or "FATAL EXCEPTION" in log:
                raise RuntimeError("Probe failed during a save")
            time.sleep(3)
        else:
            raise TimeoutError("Probe did not finish")
        if not re.search(rf"Bench9 LOAD {re.escape(version)} {count}\b", log):
            raise ValueError("Fixture load mismatch")
        shared = [list(map(int, x.split(","))) for x in match[1].split("/")]
        host = [list(map(int, row.split())) for row in
                re.findall(r"I/Bench9\s*\(\s*\d+\):\s*(\d+(?: \d+){5})", log)]
        # One successful start followed by 100 changes, one write per operation.
        if len(shared) != 100 or len(host) != 101 or any(len(row) != 6 or min(row) < 0 or sum(row[1:]) != row[0]
                                                        for row in shared):
            raise ValueError(f"Unexpected samples: shared {len(shared)} host {len(host)}")
        ids = [row[0] for row in host]
        if ids != list(range(ids[0], ids[0] + len(ids))):
            raise ValueError("Unexpected request sequence")
        data = {"device": serial, "build": mode, "load": load, "iteration": label,
                "shared_ms": shared, "native": host[1:]}
        name = f"{serial}-{mode}-{load}-{label}"
        (WORK / f"{name}.json").write_text(json.dumps(data), encoding="utf-8")
        times = sorted(x[0] for x in shared)
        print(name, "median, p95, max", statistics.median(times), times[94], times[99],
              "request, pair payload", max(x[1] for x in data["native"]),
              max(x[2] for x in data["native"]), flush=True)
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
    for load in options.loads:
        measure(options.adb, options.serial, options.mode, load, options.label)
