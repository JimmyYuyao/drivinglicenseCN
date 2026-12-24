package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.practice.PracticeStore
import com.jimmyyuyao.drivinglicensecn.domain.practice.RecordFormat
import com.jimmyyuyao.drivinglicensecn.domain.practice.Slots
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** The bridge transports bytes, never paths. '-' is absent, '+' is an existing empty file. */
@OptIn(ExperimentalEncodingApi::class)
internal class PracticeModule : Module(), PracticeStore {
    companion object {
        const val NAME = "KRPracticeModule"
    }

    private var sequence = 0L

    // Hosts may keep the previous pair until the next request. This only saves
    // resending two large strings. Every reply still contains both complete slots.
    private var lastPair: Pair<String, Slots>? = null
    private var packets = emptyMap<String, String>()

    override fun moduleName() = NAME

    private fun pack(value: String?): String {
        if (value == null) return "-"
        val bytes = value.encodeToByteArray(throwOnInvalidSequence = true)
        require(bytes.size <= RecordFormat.LIMIT)
        return "+" + Base64.encode(bytes)
    }

    private fun unpack(value: String): String? {
        if (value == "-") return null
        require(value.startsWith('+') && value.length <= 1 + (RecordFormat.LIMIT + 2) / 3 * 4)
        val bytes = Base64.decode(value.substring(1))
        require(bytes.size <= RecordFormat.LIMIT)
        return bytes.decodeToString(throwOnInvalidSequence = true)
    }

    override fun read(done: (Slots?) -> Unit) = send(null, -1, null, done)

    override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) =
        send(expected, slot, content, done)

    private fun send(expected: Slots?, slot: Int, content: String?, done: (Slots?) -> Unit) {
        val request = (++sequence).toString()
        val sent = runCatching {
            val args = JSONObject().put("request", request).put("op", if (expected == null) "read" else "write")
            args.put("reusePair", "1")
            val encoded = mutableMapOf<String, String>()
            fun packet(raw: String?): String = if (raw == null) "-" else
                encoded.getOrPut(raw) { packets[raw] ?: pack(raw) }
            if (expected != null) {
                require(slot in 0..1 && !content.isNullOrEmpty())
                args.put("slot", slot.toString())
                val previous = lastPair?.takeIf { it.second == expected }
                if (previous == null) args.put("a", packet(expected.a)).put("b", packet(expected.b))
                else args.put("previous", previous.first)
                args.put("value", packet(content))
            }
            asyncToNativeMethod("transact", args) { result ->
                // A late callback cannot replace a newer read’s single-use reference.
                if (request != sequence.toString()) return@asyncToNativeMethod done(null)
                val files = runCatching {
                    val reply = requireNotNull(result)
                    require(reply.optString("request") == request)
                    val a = reply.optString("a")
                    val b = reply.optString("b")
                    val next = if (expected != null && a == packet(if (slot == 0) content else expected.a) &&
                        b == packet(if (slot == 1) content else expected.b)) {
                        if (slot == 0) expected.copy(a = content) else expected.copy(b = content)
                    } else Slots(unpack(a), unpack(b))
                    lastPair = reply.optString("pair").takeIf { it.startsWith("p-") }?.let { it to next }
                    packets = listOfNotNull(next.a?.let { it to a }, next.b?.let { it to b }).toMap()
                    next
                }.getOrNull()
                done(files)
            }
        }
        if (sent.isFailure) done(null)
    }
}
