"""Run after exporting the complete JournalFixtureTest set. No device required."""
import os
import zlib
from pathlib import Path

from run import check_fixture, parse_log


if __name__ == "__main__":
    def rejects(fn, *args):
        try:
            fn(*args)
        except ValueError:
            return
        raise AssertionError(f"{fn.__name__} accepted invalid input")

    samples = Path(os.environ["DLCP_FIXTURE_DIR"])
    for prefix, version, n in [("360-", "20261224.2", 360), ("", "20261225.1", 500)]:
        def get(name):
            return (samples / f"{prefix}{name}.txt").read_bytes()

        check_fixture(get("normal"), version, 0)
        check_fixture(get("full"), version, n)
        for name in ("normal", "full-draft", "full-settled", "mixed"):
            rejects(check_fixture, get(name), version, n)
        rejects(check_fixture, get("full"), version, 0)
        rejects(check_fixture, get("full"), "20261225.1" if prefix else "20261224.2", n)
        # A consistent but fabricated ID in both summaries must also fail.
        body = get("full").split(b"\n", 1)[1].replace(b"A001,1,N", b"A999,1,N")
        rejects(check_fixture, f"DLCP3|{len(body)}|{zlib.adler32(body):x}\n".encode() + body, version, n)
        for i in (2, n+14, n+15, 2*n+15, -2):
            # 重算帧校验，使反例真正触及内部结构。
            rows = get("full").split(b"\n", 1)[1].splitlines(keepends=True)
            rows[i] = rows[i].replace(b"|20|0", b"|19|1") if i == n+14 else rows[i+1]
            body = b"".join(rows)
            rejects(check_fixture, f"DLCP3|{len(body)}|{zlib.adler32(body):x}\n".encode()+body, version, n)

    rejects(check_fixture, (samples / "synthetic-500.txt").read_bytes(), "20261225.1", 500)
    rejects(check_fixture, (samples / "v2-360-full.txt").read_bytes(), "20261224.2", 360)
    version, n = "20261225.1", 500
    load = "I/System.out( 77): Bench9 LOAD 20261225.1 500\n"
    writes = "".join(f"I/Bench9  ( 77): {i} 100 200 1 2 3\n" for i in range(2, 103))
    ok = "I/System.out( 77): Bench9 OK " + "/".join(["5,1,1,1,1,1"] * 100) + "\n"
    log = load + writes + ok
    parse_log(log, version, n)
    for bad in (load+log, log+ok, log+"Bench9 FAILED", log+"FATAL EXCEPTION", writes+ok, ok+load+writes,
                log.replace("500", "360", 1), log.replace(": 3 ", ": 2 ", 1),
                log.replace("1 2 3", "-1 2 3", 1), log.replace("5,1", "3,-1", 1),
                log.replace("5,1", "4,1", 1), log.replace("/5,1,1,1,1,1", "", 1)):
        rejects(parse_log, bad, version, n)
    print("Benchmark fixture and log checks passed")
