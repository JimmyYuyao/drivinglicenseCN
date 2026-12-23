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
            if (expected != null) {
                require(slot in 0..1 && !content.isNullOrEmpty())
                args.put("slot", slot.toString())
                args.put("a", pack(expected.a)).put("b", pack(expected.b)).put("value", pack(content))
            }
            asyncToNativeMethod("transact", args) { result ->
                val files = runCatching {
                    val reply = requireNotNull(result)
                    require(reply.optString("request") == request)
                    Slots(unpack(reply.optString("a")), unpack(reply.optString("b")))
                }.getOrNull()
                done(files)
            }
        }
        if (sent.isFailure) done(null)
    }
}
