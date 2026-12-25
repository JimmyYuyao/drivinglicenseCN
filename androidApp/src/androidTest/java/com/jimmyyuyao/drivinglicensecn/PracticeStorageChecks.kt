package com.jimmyyuyao.drivinglicensecn

import android.app.Activity
import android.app.Instrumentation
import android.content.ContextWrapper
import android.os.Bundle
import android.os.Looper
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Device-only tests, with synthetic data in a fresh cache directory. No external test runner. */
class PracticeStorageChecks : Instrumentation() {
    private var withInput = false

    override fun onCreate(arguments: Bundle?) {
        withInput = arguments?.getString("search") == "true"
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val directory = File(targetContext.cacheDir, "practice-test-" + System.nanoTime())
        val started = android.os.SystemClock.elapsedRealtime()
        val result = runCatching {
            check(directory.mkdir())
            try {
                exercise(directory)
                if (withInput) checkBankInput()
            } finally {
                directory.listFiles()?.forEach { it.delete() }
                directory.delete()
            }
        }
        val elapsed = android.os.SystemClock.elapsedRealtime() - started
        val status = if (result.isSuccess) "PASS" else {
            val cause = result.exceptionOrNull()
            val line = cause?.stackTrace?.firstOrNull { it.className.contains("Practice") }?.lineNumber
            "FAIL ${cause?.javaClass?.simpleName} at line $line" + if (withInput) " ${cause?.message}" else ""
        }
        val suite = if (withInput) "PracticeStorageChecks + BankInputChecks" else "PracticeStorageChecks"
        finish(if (result.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED, Bundle().apply {
            putString(REPORT_KEY_STREAMRESULT, "$suite $status ($elapsed ms)\n")
        })
    }

    private fun token(data: String) = "+" + Base64.encodeToString(data.toByteArray(), Base64.NO_WRAP)

    private fun write(slot: String, a: String, b: String, data: String) =
        JSONObject().put("request", "2").put("op", "write").put("slot", slot)
            .put("a", a).put("b", b).put("value", token(data)).toString()

    private fun exercise(directory: File) {
        val read = """{"op":"read","request":"1"}"""
        val a = File(directory, "practice-a")
        val b = File(directory, "practice-b")
        val files = PracticeFiles(directory)
        val first = "测试 | 合成记录\n\\\"quoted\"\n"
        val full = "x".repeat(128 * 1024)
        check(files.transact(read) == mapOf("request" to "1", "a" to "-", "b" to "-"))
        files.transact(write("0", "-", "-", first))
        check(a.readText() == first && !b.exists())
        files.transact(write("1", token(first), "-", full))
        check(PracticeFiles(directory).transact(read)["b"] == token(full))
        // Stale second slot and stale first slot must independently block a rewrite.
        files.transact(write("0", token(first), "-", "stale"))
        files.transact(write("1", "-", token(full), "stale"))
        check(a.readText() == first && b.readText() == full)
        for (bad in listOf(
            write("0", token(first), token(full), full + "x"),
            write("1", token(first), token(full), ""),
            write("../", token(first), token(full), "bad"),
        )) {
            check(runCatching { files.transact(bad) }.isFailure)
        }
        check(a.readText() == first && b.readText() == full)
        files.transact(write("1", token(first), token(full), "short"))
        check(b.readText() == "short" && a.readText() == first)
        b.writeText("")
        check(files.transact(read)["b"] == "+")
        b.writeText(full + "x")
        check(runCatching { files.transact(read) }.isFailure)
        check(b.delete() && b.mkdir())
        check(runCatching { files.transact(write("0", token(first), "-", "bad")) }.isFailure)
        check(a.readText() == first && b.delete())

        // Even if the page knows the last pair, a newer write by a different
        // page must win. The single-use reference cannot be replayed elsewhere.
        val reuse = JSONObject(read).put("reusePair", "1").toString()
        fun use(pair: String) = JSONObject().put("request", "5").put("op", "write")
            .put("reusePair", "1").put("previous", pair).put("slot", "1").put("value", token("ok")).toString()
        val pair = files.transact(reuse).getValue("pair")
        check(runCatching { PracticeFiles(directory).transact(use(pair)) }.isFailure)
        b.writeText("other")
        val conflict = files.transact(use(pair))
        check(conflict["b"] == token("other") && b.readText() == "other")
        val success = files.transact(use(conflict.getValue("pair")))
        check(success["a"] == token(first) && success["b"] == token("ok") && b.readText() == "ok")
        check(runCatching { files.transact(use(pair)) }.isFailure)
        // A change in either file must invalidate an otherwise valid comparison, including
        // equal-length values, the empty file and a missing file. A failed attempt consumes its token.
        val changed = files.transact(reuse).getValue("pair")
        a.writeText(first.replace("quoted", "QUOTED"))
        val fresh = files.transact(use(changed))
        check(fresh["a"] == token(a.readText()) && fresh["b"] == token("ok"))
        b.writeText("")
        val blank = files.transact(use(fresh.getValue("pair")))
        check(blank["b"] == "+")
        check(b.delete())
        val absent = files.transact(use(blank.getValue("pair")))
        check(absent["b"] == "-" && !b.exists())
        check(runCatching { files.transact("bad JSON") }.isFailure)
        check(runCatching { files.transact(use(absent.getValue("pair"))) }.isFailure)
        check(!b.exists())
        a.writeText(first)

        // Enter the native bridge on the UI thread and verify ordered background execution.
        val context = object : ContextWrapper(targetContext) {
            override fun getNoBackupFilesDir(): File {
                check(Looper.myLooper() != Looper.getMainLooper())
                return directory
            }
        }
        val module = KRPracticeModule(context)
        val replies = LinkedBlockingQueue<Any>()
        runOnMainSync {
            for (raw in listOf(write("1", token(first), "-", "new"), read, "{}")) {
                module.call("transact", raw) {
                    replies.offer(if (Looper.myLooper() == Looper.getMainLooper()) it ?: false else false)
                }
            }
        }
        val saved = replies.poll(10, TimeUnit.SECONDS) as Map<*, *>
        val restored = replies.poll(10, TimeUnit.SECONDS) as Map<*, *>
        val failed = replies.poll(10, TimeUnit.SECONDS) as Map<*, *>
        check(saved["request"] == "2" && restored["request"] == "1")
        check(saved["b"] == token("new") && restored["b"] == saved["b"] && failed.isEmpty())
        runOnMainSync { module.onDestroy() }
    }
}
