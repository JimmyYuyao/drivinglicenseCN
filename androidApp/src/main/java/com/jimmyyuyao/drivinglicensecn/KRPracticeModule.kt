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
    // Arrays never escape this serial queue. A packet is reusable only after comparing
    // the bytes read from disk, including the distinction between missing and empty.
    private class Snapshot(val bytes: ByteArray?, encoded: String? = null) {
        val packet by lazy(LazyThreadSafetyMode.NONE) {
            encoded ?: if (bytes == null) "-" else "+" + Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }

    private class PairCache(val id: String, val first: Snapshot, val second: Snapshot)
    private var previous: PairCache? = null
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

    private fun read(file: File, known: Snapshot? = null): Snapshot {
        // openRead recovers .bak on older Android. Never treat an inaccessible file as absent.
        val backup = File(file.path + ".bak")
        if (!present(file) && !present(backup)) return Snapshot(null)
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
        return known?.takeIf { bytes.contentEquals(it.bytes) } ?: Snapshot(bytes)
    }

    private fun candidate(value: String): Snapshot {
        require(value.startsWith('+') && value.length <= 1 + (LIMIT + 2) / 3 * 4)
        val bytes = Base64.decode(value.substring(1), Base64.NO_WRAP)
        require(bytes.size in 1..LIMIT && value == "+" + Base64.encodeToString(bytes, Base64.NO_WRAP))
        return Snapshot(bytes, value)
    }

    private fun replace(file: File, value: Snapshot) {
        val bytes = requireNotNull(value.bytes)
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
        val prior = previous
        previous = null
        require(directory.isDirectory)
        val args = JSONObject(raw)
        val request = args.get("request") as String
        val first = read(a, prior?.first)
        val second = read(b, prior?.second)
        fun reply(x: Snapshot, y: Snapshot): Map<String, String> {
            val result = mapOf("request" to request, "a" to x.packet, "b" to y.packet)
            if (args.optString("reusePair") != "1") return result
            val id = "p-${pairIds.incrementAndGet()}"
            previous = PairCache(id, x, y)
            return result + ("pair" to id)
        }
        if (args.get("op") == "read") return reply(first, second)
        require(args.get("op") == "write")
        val target = when (args.get("slot")) {
            "0" -> a
            "1" -> b
            else -> error("invalid slot")
        }
        if (args.has("previous")) {
            require(prior != null && !args.has("a") && !args.has("b") && args.get("previous") == prior.id)
            if (!first.bytes.contentEquals(prior.first.bytes) || !second.bytes.contentEquals(prior.second.bytes)) return reply(first, second)
        } else if (first.packet != args.get("a") || second.packet != args.get("b")) return reply(first, second)
        val value = candidate(args.get("value") as String)
        replace(target, value)
        val desiredA = if (target == a) value else first
        val desiredB = if (target == b) value else second
        val x = read(a, desiredA)
        val y = read(b, desiredB)
        check(x.bytes.contentEquals(desiredA.bytes) && y.bytes.contentEquals(desiredB.bytes))
        return reply(x, y)
    }

    private companion object {
        val pairIds = java.util.concurrent.atomic.AtomicLong()
        const val LIMIT = 128 * 1024
    }
}
