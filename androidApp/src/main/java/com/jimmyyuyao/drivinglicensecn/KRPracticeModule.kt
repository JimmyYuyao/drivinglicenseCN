package com.jimmyyuyao.drivinglicensecn

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.AtomicFile
import android.util.Base64
import com.tencent.kuikly.core.render.android.export.KuiklyRenderBaseModule
import com.tencent.kuikly.core.render.android.export.KuiklyRenderCallback
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

internal class KRPracticeModule(private val app: Context) : KuiklyRenderBaseModule() {
    private companion object {
        // Shared by all pagers, including an old Activity finishing its last write.
        val queue = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
    }

    private var disposed = false
    private val files by lazy { PracticeFiles(app.noBackupFilesDir) }

    override fun call(method: String, params: String?, callback: KuiklyRenderCallback?): Any? {
        if (callback == null || disposed) return null
        queue.execute {
            val reply = runCatching {
                require(method == "transact" && params != null)
                files.transact(params)
            }.getOrElse { emptyMap() }
            main.post { if (!disposed) callback(reply) }
        }
        return null
    }

    override fun onDestroy() {
        disposed = true
        super.onDestroy()
    }
}

/** Caller serializes access. File contents are always raw bytes, without bridge framing. */
internal class PracticeFiles(private val directory: File) {
    private var previous: Map<String, String>? = null
    private val a = File(directory, "practice-a")
    private val b = File(directory, "practice-b")

    private fun present(file: File): Boolean = try {
        val stat = Os.lstat(file.path)
        require(OsConstants.S_ISREG(stat.st_mode) && stat.st_size <= LIMIT)
        true
    } catch (error: ErrnoException) {
        if (error.errno != OsConstants.ENOENT) throw error
        false
    }

    private fun read(file: File): String {
        // openRead recovers .bak on older Android. Never treat an inaccessible file as absent.
        val backup = File(file.path + ".bak")
        if (!present(file) && !present(backup)) return "-"
        val bytes = AtomicFile(file).openRead().use { input ->
            check(!present(backup))
            val length = input.channel.size()
            require(length in 0L..LIMIT.toLong())
            val data = ByteArray(length.toInt())
            var offset = 0
            while (offset < data.size) {
                val n = input.read(data, offset, data.size - offset)
                check(n > 0)
                offset += n
            }
            check(input.read() == -1)
            data
        }
        return "+" + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun replace(file: File, value: String) {
        require(value.startsWith('+') && value.length <= 1 + (LIMIT + 2) / 3 * 4)
        val bytes = Base64.decode(value.substring(1), Base64.NO_WRAP)
        require(bytes.size in 1..LIMIT && value == "+" + Base64.encodeToString(bytes, Base64.NO_WRAP))
        val target = AtomicFile(file)
        val stream = target.startWrite()
        try {
            stream.write(bytes)
            stream.fd.sync()
            target.finishWrite(stream)
        } catch (failure: Exception) {
            target.failWrite(stream)
            throw failure
        }
    }

    fun transact(raw: String): Map<String, String> {
        require(directory.isDirectory)
        val args = JSONObject(raw)
        val request = args.get("request") as String
        val first = read(a)
        val second = read(b)
        // Only this module instance can resolve a cached comparison pair. Never
        // accept a stale reference or use it in place of reading either file.
        val prior = previous
        previous = null
        fun reply(x: String, y: String): Map<String, String> {
            val result = mapOf("request" to request, "a" to x, "b" to y)
            if (args.optString("reusePair") != "1") return result
            return (result + ("pair" to "p-${pairIds.incrementAndGet()}")).also { previous = it }
        }
        if (args.get("op") == "read") return reply(first, second)
        require(args.get("op") == "write")
        val target = when (args.get("slot")) {
            "0" -> a
            "1" -> b
            else -> error("invalid slot")
        }
        if (args.has("previous")) {
            require(prior != null && !args.has("a") && !args.has("b") && args.get("previous") == prior["pair"])
            if (first != prior["a"] || second != prior["b"]) return reply(first, second)
        } else if (first != args.get("a") || second != args.get("b")) return reply(first, second)
        val value = args.get("value") as String
        replace(target, value)
        val x = read(a)
        val y = read(b)
        check(x == (if (target == a) value else first) && y == (if (target == b) value else second))
        return reply(x, y)
    }

    private companion object {
        val pairIds = java.util.concurrent.atomic.AtomicLong()
        const val LIMIT = 128 * 1024
    }
}
