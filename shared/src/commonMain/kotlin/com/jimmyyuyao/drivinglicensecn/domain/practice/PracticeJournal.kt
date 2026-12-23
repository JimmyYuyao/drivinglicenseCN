package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankRef

data class Checkpoint(val generation: Long, val progress: Practice)

/**
 * One table per checkpoint. All fields come from the published identifiers, fixed enums
 * and counters. No question text, dates from the system clock, or arbitrary user strings.
 * Header / counts / per-question rows / optional active round, in that order.
 */
object RecordFormat {
    const val LIMIT = 128 * 1024
    private const val MAGIC = "DLCP1"
    private val version = Regex("[0-9]{8}\\.[1-9][0-9]{0,8}")
    private val identifier = Regex("[A-Z]{1,6}[0-9]{3,8}")
    private val categories = setOf("管理", "通行", "处罚", "事故", "基础")
    private fun mark(value: Boolean) = if (value) 1 else 0
    private fun String.flag() = when (this) {
        "1" -> true
        "0" -> false
        else -> error("bad flag")
    }

    // Adler-32 detects truncated or accidentally damaged local data.
    private fun checksum(bytes: ByteArray): String {
        var a = 1
        var b = 0
        for (byte in bytes) {
            a = (a + (byte.toInt() and 255)) % 65521
            b = (b + a) % 65521
        }
        return (b * 65536L + a).toString(16)
    }

    private fun Attempt.line() =
        "${ref.version},${ref.id},${ref.revision},${scope.name},$option,${mark(correct)},$serial"

    fun encode(point: Checkpoint): String {
        val state = point.progress
        val body = buildString {
            appendLine("${point.generation}|${state.version}|${state.serial}|${state.records.size}")
            for ((id, entry) in state.records) {
                require(id == entry.last.ref.id)
                appendLine("${entry.total}|${entry.wrong}|${entry.last.line()}|${entry.error?.line() ?: "-"}")
            }
            state.round?.let { r ->
                appendLine(listOf(r.id, r.region?.name ?: "-", r.filter.scope?.name ?: "-",
                    r.filter.category ?: "-", r.mode.name, mark(r.feedback)).joinToString("|"))
                appendLine(r.queue.joinToString("|") { "${it.id},${it.revision}" })
                r.answers.forEach { appendLine(it.line()) }
            }
        }
        val bytes = body.encodeToByteArray()
        val value = "$MAGIC|${bytes.size}|${checksum(bytes)}\n$body"
        require(value.encodeToByteArray().size <= LIMIT)
        return value
    }

    private fun ref(v: String, id: String, revision: String): BankRef {
        require(version.matches(v) && identifier.matches(id))
        return BankRef(v, id, revision.toInt().also { require(it > 0) })
    }

    private fun String.attempt(serial: Long): Attempt {
        val row = split(',')
        require(row.size == 7 && row[4] in listOf("a", "b", "c", "d"))
        val scope = ContentScope.valueOf(row[3])
        require(scope != ContentScope.UNKNOWN)
        return Attempt(ref(row[0], row[1], row[2]), scope, row[4], row[5].flag(),
            row[6].toLong().also { require(it in 1..serial) })
    }

    private fun decode(value: String): Checkpoint {
        require(value.length <= LIMIT && value.endsWith('\n'))
        val header = value.substringBefore('\n').split('|')
        val body = value.substringAfter('\n')
        val bytes = body.encodeToByteArray()
        require(header.size == 3 && header[0] == MAGIC && header[1].toInt() == bytes.size &&
            header[2] == checksum(bytes) && value.encodeToByteArray().size <= LIMIT)
        val lines = body.dropLast(1).split('\n')
        val meta = lines.first().split('|')
        require(meta.size == 4 && version.matches(meta[1]))
        val generation = meta[0].toLong()
        val serial = meta[2].toLong()
        val count = meta[3].toInt()
        require(generation in 1 until Long.MAX_VALUE && serial in 0..generation && count in 0 until lines.size)
        val records = mutableMapOf<String, History>()
        for (i in 1..count) {
            val row = lines[i].split('|')
            require(row.size == 4)
            val last = row[2].attempt(serial)
            val error = row[3].takeUnless { it == "-" }?.attempt(serial)
            val total = row[0].toLong()
            val wrong = row[1].toLong()
            require(total in 1..serial && wrong in 0..total && (wrong == 0L) == (error == null))
            require(if (last.correct) total > wrong else error == last)
            if (error != null) require(!error.correct && error.serial <= last.serial &&
                error.ref.id == last.ref.id && error.ref.revision == last.ref.revision && error.scope == last.scope)
            require(records.put(last.ref.id, History(total, wrong, last, error)) == null)
        }
        val round = if (lines.size == count + 1) null else {
            val row = lines[count + 1].split('|')
            require(row.size == 6)
            val id = row[0].toLong()
            val region = row[1].takeUnless { it == "-" }?.let { ExamRegion.valueOf(it) }
            val scope = row[2].takeUnless { it == "-" }?.let { ContentScope.valueOf(it) }
            val category = row[3].takeUnless { it == "-" }
            require(id in 1..generation && scope?.appliesTo(region) != false)
            require(category == null || scope == ContentScope.NATIONAL && category in categories)
            val refs = lines[count + 2].split('|').map {
                val pair = it.split(',')
                require(pair.size == 2)
                ref(meta[1], pair[0], pair[1])
            }
            val answers = lines.drop(count + 3).map { it.attempt(serial) }
            val feedback = row[5].flag()
            require(refs.size in 1..10 && refs.map { it.id }.distinct().size == refs.size)
            require(answers.size - mark(feedback) in refs.indices)
            answers.forEachIndexed { i, answer ->
                require(answer.ref == refs[i] && answer.scope.appliesTo(region) &&
                    records[answer.ref.id]?.last == answer && (i == 0 || answers[i - 1].serial < answer.serial))
            }
            Round(id, region, Filter(scope, category), Mode.valueOf(row[4]), refs, answers, feedback)
        }
        return Checkpoint(generation, Practice(meta[1], serial, records, round))
    }

    fun recover(slots: Slots, version: String): Recovery {
        val files = listOf(slots.a, slots.b)
        if (files.all { it == null }) return Recovery(Checkpoint(0, Practice(version)), 0, false)
        // Never downgrade or overwrite an unsupported format, even if the other slot is valid.
        require(files.none { value ->
            val tag = value?.substringBefore('|') ?: return@none false
            tag != MAGIC && tag.startsWith("DLCP") && tag.length > 4 && tag.drop(4).all { it in '0'..'9' }
        })
        val parsed = files.map { value -> value?.let { runCatching { decode(it) }.getOrNull() } }
        val index = if ((parsed[0]?.generation ?: 0) > (parsed[1]?.generation ?: 0)) 0 else 1
        val last = requireNotNull(parsed[index])
        val other = parsed[1 - index]
        require(other?.generation != last.generation || other == last)
        return Recovery(last, 1 - index, other == null && files[1 - index] != null)
    }
}

data class Recovery(val current: Checkpoint, val nextSlot: Int, val rolledBack: Boolean)

/**
 * Single-flight saves. The candidate generation identifies one action and the expected
 * file pair provides compare-and-swap across overlapping page lifetimes. A retry always
 * reads both slots first, including after a missed acknowledgement.
 */
class PracticeJournal(private val store: PracticeStore, private val version: String) {
    private var slots = Slots()
    private var serial = 0L
    var recovery: Recovery? = null
        private set
    var busy = false
        private set

    fun cancel() {
        serial++
        busy = false
        recovery = null
    }

    private fun request(expected: Checkpoint?, send: ((Slots?) -> Unit) -> Unit, done: (Boolean) -> Unit) {
        if (busy) return
        val token = ++serial
        busy = true
        val callback: (Slots?) -> Unit = reply@{ response ->
            if (serial != token || !busy) return@reply
            busy = false
            val result = response?.let { runCatching { RecordFormat.recover(it, version) }.getOrNull() }
            recovery = result
            if (result != null) slots = response
            done(result != null && (expected == null || expected == result.current))
        }
        try {
            send(callback)
        } catch (e: Exception) {
            if (!busy || token != serial) throw e
            callback(null)
        }
    }

    fun load(done: (Boolean) -> Unit) = request(null, store::read, done)

    fun save(value: Practice, done: (Boolean) -> Unit) {
        if (busy) return
        val previous = recovery ?: return done(false)
        val point = Checkpoint(previous.current.generation + 1, value)
        val raw = runCatching { RecordFormat.encode(point) }.getOrNull() ?: return done(false)
        val slot = previous.nextSlot
        request(point, { callback -> store.write(slots, slot, raw, callback) }, done)
    }
}
