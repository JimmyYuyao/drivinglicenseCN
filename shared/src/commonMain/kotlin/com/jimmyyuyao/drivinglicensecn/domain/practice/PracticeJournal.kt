package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankRef

data class Checkpoint(val generation: Long, val progress: Practice)

/** DLCP2 reuses the original practice section so DLCP1 upgrades never regrade answers. */
object RecordFormat {
    const val LIMIT = 128 * 1024
    private const val LEGACY = "DLCP1"
    private const val MAGIC = "DLCP2"
    private const val HEADER_BYTES = 22 // DLCP2|131072|ffffffff + LF
    internal val version = Regex("[0-9]{8}\\.[1-9][0-9]{0,8}")
    internal val identifier = Regex("[A-Z]{1,6}[0-9]{3,8}")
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

    private fun body(point: Checkpoint, terminal: Boolean): String {
        val state = point.progress
        val kind = when {
            terminal -> "T"
            state.ledger == TestLedger() -> "I"
            else -> "P"
        }
        return buildString {
            val lines = 1 + state.records.size + (state.round?.let { 2 + it.answers.size } ?: 0)
            appendLine("$kind|$lines|${state.round?.filter?.origin?.name ?: "-"}")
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
            LedgerCodec.appendTo(this, state.ledger)
        }
    }

    fun encode(point: Checkpoint, terminal: Boolean = false): String {
        val body = body(point, terminal)
        val bytes = body.encodeToByteArray()
        val header = "$MAGIC|${bytes.size}|${checksum(bytes)}\n"
        require(header.length + bytes.size <= LIMIT)
        return header + body
    }

    /** Reserve the largest generation, checksum, cursor, clock and full settlement.
     *  Marks are fixed width. Skipped answers may keep superseded identities. */
    fun fits(value: Practice): Boolean = runCatching {
        fun size(p: Practice) = HEADER_BYTES + body(Checkpoint(Long.MAX_VALUE - 1, p), true).encodeToByteArray().size
        val draft = value.ledger.draft
        if (draft == null) size(value) <= LIMIT else {
            val widest = draft.copy(index = draft.paper.rows.lastIndex, observed = draft.paper.deadline)
            size(value.copy(ledger = value.ledger.copy(draft = widest))) <= LIMIT &&
                size(value.reserveSettlement()) + LedgerCodec.retainedBytes(value) <= LIMIT
        }
    }.getOrDefault(false)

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

    private fun practice(lines: List<String>, origin: MistakeOrigin?, initial: Boolean): Checkpoint {
        val meta = lines.first().split('|')
        require(meta.size == 4 && version.matches(meta[1]))
        val generation = meta[0].toLong()
        val serial = meta[2].toLong()
        val count = meta[3].toInt()
        require(generation in 0 until Long.MAX_VALUE && serial in 0..generation && count in 0 until lines.size)
        if (generation == 0L) require(initial && count == 0 && lines.size == 1)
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
            val mode = Mode.valueOf(row[4])
            require(origin == null || origin == MistakeOrigin.ALL || mode == Mode.REVIEW)
            Round(id, region, Filter(scope, category, origin ?: MistakeOrigin.ALL), mode, refs, answers, feedback)
        }
        return Checkpoint(generation, Practice(meta[1], serial, records, round))
    }

    private data class File(val point: Checkpoint, val kind: String)

    private fun decode(value: String): File {
        require(value.length <= LIMIT && value.endsWith('\n'))
        val header = value.substringBefore('\n').split('|')
        val body = value.substringAfter('\n')
        val bytes = body.encodeToByteArray()
        require(header.size == 3 && header[1].toInt() == bytes.size && header[2] == checksum(bytes) &&
            value.length - body.length + bytes.size <= LIMIT)
        val lines = body.dropLast(1).split('\n')
        if (header[0] == LEGACY) return File(practice(lines, null, false), LEGACY)
        require(header[0] == MAGIC)
        val fields = lines[0].split('|')
        require(fields.size == 3 && fields[0] in listOf("I", "P", "T"))
        val end = fields[1].toInt() + 1
        val origin = fields[2].takeUnless { it == "-" }?.let { MistakeOrigin.valueOf(it) }
        val old = practice(lines.subList(1, end), origin, fields[0] == "I")
        require((old.progress.round == null) == (origin == null))
        val ledger = LedgerCodec.read(lines.subList(end, lines.size), old.progress, old.generation)
        require((fields[0] == "I") == (ledger == TestLedger()))
        return File(old.copy(progress = old.progress.copy(ledger = ledger)), fields[0])
    }

    fun recover(slots: Slots, version: String): Recovery {
        val files = listOf(slots.a, slots.b)
        if (files.all { it == null }) return Recovery(Checkpoint(0, Practice(version)), 0, false)
        val parsed = files.map { raw ->
            if (raw == null) null else {
                val tag = raw.substringBefore('|')
                require(!tag.startsWith("DLCP") || tag == LEGACY || tag == MAGIC)
                runCatching { decode(raw) }.getOrNull()
            }
        }
        val index = when {
            parsed[0] == null -> 1
            parsed[1] == null -> 0
            parsed[0]!!.point.generation > parsed[1]!!.point.generation -> 0
            parsed[0]!!.point.generation < parsed[1]!!.point.generation -> 1
            parsed[0]!!.kind == LEGACY -> 1
            else -> 0
        }
        val last = requireNotNull(parsed[index])
        val prior = parsed[1 - index]
        val missing = files[1 - index] == null
        val point = last.point
        if (prior == null) {
            // A lone draft or terminal could be older than its damaged peer.
            // Only a verified practice-only initialization can stand alone.
            require(last.kind == "I" && missing ||
                last.kind == LEGACY && files[1 - index]?.startsWith(MAGIC) != true)
            return Recovery(point, 1 - index, !missing, legacy = last.kind == LEGACY)
        }
        val same = prior.point.generation == point.generation
        if (same) {
            require(slots.a == slots.b || last.kind == "I" && prior.kind == LEGACY && prior.point == point)
        } else if (prior.kind == LEGACY) {
            require(last.kind == LEGACY || last.kind == "I")
        } else {
            require(last.kind != LEGACY && point.generation == prior.point.generation + 1)
            compatible(prior.point.progress, point.progress, last.kind == "T")
        }
        return Recovery(point, 1 - index, false, legacy = last.kind == LEGACY,
            mirror = last.kind == "T" && !same)
    }

    // The reservation covers every possible choice, cursor and observation for this
    // paper. In particular the choice occupies exactly one byte even if unanswered.
    internal fun draftOnly(before: Practice, next: Practice): Boolean {
        val old = before.ledger.draft ?: return false
        val draft = next.ledger.draft ?: return false
        return old.paper.id == draft.paper.id && next.copy(ledger = next.ledger.copy(draft = old)) == before
    }

    // Validate once before CAS. An identical byte-for-byte reply can then reuse
    // this result rather than parsing both 100 KiB snapshots on every selection.
    internal fun prepare(before: Practice, point: Checkpoint, terminal: Boolean): String {
        compatible(before, point.progress, terminal)
        val raw = encode(point, terminal)
        // compatible() has compared every immutable row with the verified source.
        // Check the two remaining scalar fields here. Encoding checks the option alphabet.
        if (!terminal && draftOnly(before, point.progress)) {
            val draft = requireNotNull(point.progress.ledger.draft)
            require(draft.index in draft.paper.rows.indices && draft.observed <= draft.paper.deadline)
        } else require(decode(raw).point == point)
        return raw
    }

    // A later checkpoint can change choices, never the identity of an existing paper.
    private fun compatible(before: Practice, after: Practice, terminal: Boolean) {
        val old = before.ledger
        val next = after.ledger
        require(after.serial >= before.serial && next.high >= old.high)
        if (terminal) {
            require(next.high == old.high)
            val score = next.scores.firstOrNull()?.takeIf { it.paper.id == old.draft?.paper?.id }
            if (score == null) {
                require(next.records == old.records && (next.scores.isEmpty() || next.scores == old.scores))
                require(next.draft == null || next.draft == old.draft?.copy(observed = next.draft.observed))
            } else {
                require(next == before.settle(score).ledger)
            }
        } else {
            require(old.records == next.records && old.scores == next.scores)
            if (old.draft == null && next.draft != null) require(next.high == old.high + 1)
            else require(next.high == old.high)
        }
        val paper = old.draft?.paper ?: return
        if (next.draft != null) require(next.draft.observed >= old.draft.observed)
        val updated = next.draft?.paper ?: next.scores.firstOrNull()?.paper?.takeIf { it.id == paper.id }
        if (updated == null) return require(terminal)
        require(updated.copy(rows = paper.rows) == paper && updated.rows.size == paper.rows.size)
        for (i in paper.rows.indices) {
            val row = updated.rows[i]
            if (terminal) require(row.option == paper.rows[i].option) else require(!row.correct)
            require(row.copy(option = paper.rows[i].option, correct = false) == paper.rows[i])
        }
    }
}

data class Recovery(
    val current: Checkpoint, val nextSlot: Int, val rolledBack: Boolean,
    internal val legacy: Boolean = false, internal val mirror: Boolean = false,
)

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

    private fun request(
        send: ((Slots?) -> Unit) -> Unit, verified: Pair<Slots, Recovery>? = null, done: (Recovery?) -> Unit,
    ) {
        if (busy) return
        val token = ++serial
        busy = true
        val callback: (Slots?) -> Unit = reply@{ response ->
            if (serial != token || !busy) return@reply
            busy = false
            val result = response?.let {
                if (verified != null && verified.first == it) verified.second
                else runCatching { RecordFormat.recover(it, version) }.getOrNull()
            }
            recovery = result
            if (result != null) slots = response
            done(result)
        }
        try {
            send(callback)
        } catch (e: Exception) {
            if (!busy || token != serial) throw e
            callback(null)
        }
    }

    private fun confirm(found: Recovery, done: (Boolean) -> Unit) {
        if (!found.mirror) return done(true)
        val raw = requireNotNull(if (found.nextSlot == 0) slots.b else slots.a)
        request({ store.write(slots, found.nextSlot, raw, it) }) { verified ->
            done(verified?.current == found.current && slots.a == raw && slots.b == raw)
        }
    }

    fun load(done: (Boolean) -> Unit) = request(store::read) {
        if (it == null) done(false) else confirm(it, done)
    }

    fun save(value: Practice, terminal: Boolean = false, done: (Boolean) -> Unit) {
        if (busy) return
        val previous = recovery ?: return done(false)
        // A live paper needs at least one further generation for its terminal save.
        val lastPossible = if (value.ledger.draft == null) Long.MAX_VALUE - 1 else Long.MAX_VALUE - 2
        if (previous.mirror || previous.current.generation >= lastPossible) return done(false)
        val point = Checkpoint(previous.current.generation + 1, value)
        val raw = runCatching { RecordFormat.prepare(previous.current.progress, point, terminal) }
            .getOrNull() ?: return done(false)

        fun write(slot: Int) {
            val expected = if (slot == 0) slots.copy(a = raw) else slots.copy(b = raw)
            val verified = Recovery(point, 1 - slot, false, mirror = terminal)
            request({ store.write(slots, slot, raw, it) }, expected to verified) { result ->
                if (result == null || result.current != point || (if (slot == 0) slots.a else slots.b) != raw)
                    done(false)
                else confirm(result, done)
            }
        }

        if (value.ledger != TestLedger() && (previous.legacy || slots == Slots())) {
            // Seed an empty test section first. This is a representation change,
            // not another user operation, so it keeps the original generation.
            val seed = runCatching { RecordFormat.encode(previous.current) }.getOrNull() ?: return done(false)
            request({ store.write(slots, previous.nextSlot, seed, it) }) { result ->
                if (result == null || result.legacy || result.current != previous.current) done(false)
                else write(result.nextSlot)
            }
        } else write(previous.nextSlot)
    }
}
