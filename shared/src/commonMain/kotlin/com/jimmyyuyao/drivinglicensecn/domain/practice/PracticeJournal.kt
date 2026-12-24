package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankRef

data class Checkpoint(val generation: Long, val progress: Practice)

/** DLCP1/2 remain readable. Business writes use DLCP3 without regrading old decisions. */
object RecordFormat {
    const val LIMIT = 128 * 1024
    private const val LEGACY = "DLCP1"
    private const val PREVIOUS = "DLCP2"
    private const val MAGIC = "DLCP3"
    private const val HEADER_BYTES = 22 // DLCP3|131072|ffffffff + LF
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
        var i = 0
        while (i < bytes.size) {
            // At most 3,800 terms keep the running sums within a signed Int.
            val end = minOf(i + 3_800, bytes.size)
            while (i < end) {
                a += bytes[i++].toInt() and 255
                b += a
            }
            a %= 65521
            b %= 65521
        }
        return (b * 65536L + a).toString(16)
    }

    private fun Attempt.line() =
        "${ref.version},${ref.id},${ref.revision},${scope.name},$option,${mark(correct)},$serial"

    private fun body(point: Checkpoint, terminal: Boolean, fields: CompactFields? = CompactFields()): String {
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
                if (fields != null) appendLine(fields.history(entry))
                else appendLine("${entry.total}|${entry.wrong}|${entry.last.line()}|${entry.error?.line() ?: "-"}")
            }
            state.round?.let { r ->
                appendLine(listOf(r.id, r.region?.name ?: "-", r.filter.scope?.name ?: "-",
                    r.filter.category ?: "-", r.mode.name, mark(r.feedback)).joinToString("|"))
                appendLine(r.queue.joinToString("|") { "${it.id},${it.revision}" })
                r.answers.forEach { appendLine(it.line()) }
            }
            LedgerCodec.appendTo(this, state.ledger, fields)
        }
    }

    private fun wrap(tag: String, body: String): String {
        val bytes = body.encodeToByteArray()
        val header = "$tag|${bytes.size}|${checksum(bytes)}\n"
        require(header.length + bytes.size <= LIMIT)
        return header + body
    }

    fun encode(point: Checkpoint, terminal: Boolean = false): String =
        wrap(MAGIC, body(point, terminal))

    /** Compatibility fixtures only. Never used to save a new action. */
    internal fun encodeV2(point: Checkpoint, terminal: Boolean = false): String =
        wrap(PREVIOUS, body(point, terminal, fields = null))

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

    private fun practice(lines: List<String>, origin: MistakeOrigin?, initial: Boolean,
                         fields: CompactFields? = null): Checkpoint {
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
            val entry = if (fields != null) fields.history(row) else {
                require(row.size == 4)
                History(row[0].toLong(), row[1].toLong(), row[2].attempt(serial),
                    row[3].takeUnless { it == "-" }?.attempt(serial))
            }
            val (total, wrong, last, error) = entry
            require(last.serial in 1..serial && (error == null || error.serial in 1..last.serial))
            require(total in 1..serial && wrong in 0..total && (wrong == 0L) == (error == null))
            require(if (last.correct) total > wrong else error == last)
            if (error != null) require(!error.correct && error.identity() == last.identity())
            require(records.put(last.ref.id, entry) == null)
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

    private data class File(val point: Checkpoint, val kind: String, val tag: String)

    private fun decode(value: String, fromDisk: Boolean = true): File {
        require(value.length <= LIMIT && value.endsWith('\n'))
        val header = value.substringBefore('\n').split('|')
        val body = value.substringAfter('\n')
        val bytes = body.encodeToByteArray()
        require(header.size == 3 && header[1].toInt() == bytes.size && header[2] == checksum(bytes) &&
            value.length - body.length + bytes.size <= LIMIT)
        val lines = body.dropLast(1).split('\n')
        val tag = header[0]
        if (tag == LEGACY) return File(practice(lines, null, false), LEGACY, tag)
        require(tag == MAGIC || tag == PREVIOUS)
        val compact = if (tag == MAGIC) CompactFields() else null
        val fields = lines[0].split('|')
        require(fields.size == 3 && fields[0] in listOf("I", "P", "T"))
        val end = fields[1].toInt() + 1
        val origin = fields[2].takeUnless { it == "-" }?.let { MistakeOrigin.valueOf(it) }
        val old = practice(lines.subList(1, end), origin, fields[0] == "I", compact)
        require((old.progress.round == null) == (origin == null))
        val ledger = LedgerCodec.read(lines.subList(end, lines.size), old.progress, old.generation, compact)
        require((fields[0] == "I") == (ledger == TestLedger()))
        val point = old.copy(progress = old.progress.copy(ledger = ledger))
        // Also rejects unused dictionary rows and alternate spellings (sign, width, case).
        if (fromDisk && compact != null) require(value == encode(point, fields[0] == "T"))
        return File(point, fields[0], tag)
    }

    fun recover(slots: Slots, version: String): Recovery {
        val files = listOf(slots.a, slots.b)
        if (files.all { it == null }) return Recovery(Checkpoint(0, Practice(version)), 0, false)
        fun parse(raw: String?): File? {
            if (raw == null) return null
            val tag = raw.substringBefore('|')
            require(!tag.startsWith("DLCP") || tag == LEGACY || tag == PREVIOUS || tag == MAGIC)
            return runCatching { decode(raw) }.getOrNull()
        }
        val first = parse(slots.a)
        val parsed = listOf(first, if (slots.a == slots.b) first else parse(slots.b))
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
            val peer = files[1 - index]
            require(last.kind == "I" && missing ||
                last.kind == LEGACY && peer?.startsWith(PREVIOUS) != true && peer?.startsWith(MAGIC) != true)
            return Recovery(point, 1 - index, !missing, legacy = last.kind == LEGACY)
        }
        val same = prior.point.generation == point.generation
        if (same) {
            require(slots.a == slots.b || last.kind == "I" && prior.kind == LEGACY && prior.point == point)
        } else if (prior.kind == LEGACY) {
            require(last.kind == LEGACY || last.kind == "I" && point.generation == prior.point.generation + 1)
        } else {
            require(last.kind != LEGACY && point.generation == prior.point.generation + 1)
            require(prior.tag != MAGIC || last.tag == MAGIC)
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

    // The sole reusable input is this journal's last confirmed, locally encoded
    // nonterminal draft. Replace generation and both draft lines, then rewrap.
    private fun revisedDraft(raw: String, generation: Long, draft: TestDraft): String {
        val control = raw.indexOf('\n') + 1
        val generationStart = raw.indexOf('\n', control) + 1
        val generationEnd = raw.indexOf('|', generationStart)
        val rows = raw.lastIndexOf('\n', raw.lastIndex - 1)
        val paper = raw.lastIndexOf('\n', rows - 1) + 1
        return wrap(MAGIC, buildString(raw.length) {
            appendRange(raw, control, generationStart)
            append(generation)
            appendRange(raw, generationEnd, paper)
            LedgerCodec.appendDraft(this, draft, raw)
        })
    }

    // Validate once before CAS. An identical byte-for-byte reply can then reuse
    // this result rather than parsing both snapshots on every selection.
    internal fun prepare(before: Practice, point: Checkpoint, terminal: Boolean, confirmed: String? = null): String {
        compatible(before, point.progress, terminal)
        // compatible() has compared every immutable row with the verified source.
        // Check the two remaining scalar fields here. Encoding checks the option alphabet.
        val next = point.progress
        if (!terminal && draftOnly(before, next)) {
            val draft = requireNotNull(next.ledger.draft)
            require(draft.index in draft.paper.rows.indices && draft.observed <= draft.paper.deadline)
            // Equal maps can have a different iteration order, changing dictionary indices.
            if (confirmed != null && next.records === before.records && next.ledger.records === before.ledger.records)
                return revisedDraft(confirmed, point.generation, draft)
            return encode(point)
        }
        val raw = encode(point, terminal)
        require(decode(raw, fromDisk = false).point == point)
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
    private var confirmedDraft: String? = null
    private var serial = 0L
    var recovery: Recovery? = null
        private set
    var busy = false
        private set

    fun cancel() {
        serial++
        confirmedDraft = null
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

    fun load(done: (Boolean) -> Unit) {
        confirmedDraft = null
        request(store::read) {
            if (it == null) done(false) else confirm(it, done)
        }
    }

    fun save(value: Practice, terminal: Boolean = false, done: (Boolean) -> Unit) {
        if (busy) return
        val previous = recovery ?: return done(false)
        val reusable = confirmedDraft
        confirmedDraft = null
        // A live paper needs at least one further generation for its terminal save.
        val lastPossible = if (value.ledger.draft == null) Long.MAX_VALUE - 1 else Long.MAX_VALUE - 2
        if (previous.mirror || previous.current.generation >= lastPossible) return done(false)
        val point = Checkpoint(previous.current.generation + 1, value)
        val raw = runCatching { RecordFormat.prepare(previous.current.progress, point, terminal, reusable) }
            .getOrNull() ?: return done(false)

        fun write(slot: Int) {
            val expected = if (slot == 0) slots.copy(a = raw) else slots.copy(b = raw)
            val verified = Recovery(point, 1 - slot, false, mirror = terminal)
            request({ store.write(slots, slot, raw, it) }, expected to verified) { result ->
                // A valid target does not make an unexpected change to the other slot safe.
                if (result == null || result.current != point || slots != expected) done(false)
                else {
                    if (!terminal && value.ledger.draft != null) confirmedDraft = raw
                    confirm(result, done)
                }
            }
        }

        if (value.ledger != TestLedger() && (previous.legacy || slots == Slots())) {
            // Seed an empty test section first. This is a representation change,
            // not another user operation, so it keeps the original generation.
            val seed = runCatching { RecordFormat.encode(previous.current) }.getOrNull() ?: return done(false)
            val expected = if (previous.nextSlot == 0) slots.copy(a = seed) else slots.copy(b = seed)
            request({ store.write(slots, previous.nextSlot, seed, it) }) { result ->
                if (result == null || result.legacy || result.current != previous.current || slots != expected) done(false)
                else write(result.nextSlot)
            }
        } else write(previous.nextSlot)
    }
}
