package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestMode

/** DLCP2 and DLCP3 share the paper layout. Null compact fields select the old format. */
internal object LedgerCodec {
    private val categories = listOf("管理", "通行", "处罚", "事故", "基础", "地方")
    private val rule = Regex("[a-zA-Z0-9._-]{1,48}")
    private const val WIDTH = 5

    private fun TestRow.identity() = StoredIdentity(ref.id, ref.revision, scope)

    // Fixed-width marks bound the worst case even if a correct answer retains a
    // longer, older version as its last error. Long.MAX_VALUE fits 13 radix-36 digits.
    private fun Long.field() = toString(36).padStart(13, '0')

    private fun option(value: String?, correct: Boolean): Char {
        if (value == null) {
            require(!correct)
            return '-'
        }
        val choice = value.single()
        require(choice in 'a'..'d')
        return if (correct) choice.uppercaseChar() else choice
    }

    private fun TestMark.line(fields: CompactFields?) = with(attempt) {
        val suffix = (if (mode == TestMode.LONG) "L" else "S") + option(option, correct)
        if (fields == null) "${ref.version.padEnd(18)},${serial.field()},${paperId.field()},$suffix"
        else fields.pack(ref.version) + serial.field() + paperId.field() + suffix
    }

    private fun TestPaper.header(time: Long, flag: Int) =
        "$id|${region.name}|${mode.name}|${this.rule}|${rows.first().ref.version}|$start|$deadline|$time|$flag"

    fun appendTo(out: StringBuilder, ledger: TestLedger, fields: CompactFields?) {
        val indices = mutableMapOf<StoredIdentity, String>()
        fun index(key: StoredIdentity) = indices.getOrPut(key) { indices.size.toString(36).padStart(3, '0') }

        val data = StringBuilder()
        for ((id, entry) in ledger.records) {
            val key = entry.last.attempt.identity()
            require(key.id == id && (entry.error == null || entry.error.attempt.identity() == key))
            data.appendLine("${index(key)}|${entry.wrong.field()}|${entry.last.line(fields)}|${entry.error?.line(fields) ?: "-"}")
        }
        fun paper(p: TestPaper, time: Long, flag: Int) {
            val version = p.rows.first().ref.version
            data.appendLine(p.header(time, flag))
            for (row in p.rows) {
                require(row.ref.version == version)
                data.append(index(row.identity())).append(categories.indexOf(row.category))
                    .append(option(row.option, row.correct))
            }
            data.appendLine()
        }
        for (score in ledger.scores) paper(score.paper, score.finished, if (score.timedOut) 1 else 0)
        ledger.draft?.let { paper(it.paper, it.observed, it.index) }
        out.appendLine("${ledger.high}|${indices.size}|${ledger.records.size}|${ledger.scores.size}|${if (ledger.draft == null) 0 else 1}")
        for (key in indices.keys) {
            out.appendLine(if (fields == null) "${key.id},${key.revision},${key.scope.name}" else key.compact())
        }
        out.append(data)
    }

    // compatible() already verified all immutable fields, including the row order.
    // Copy each original four-character identity/category prefix and emit the new choice.
    fun appendDraft(out: StringBuilder, draft: TestDraft, raw: String) {
        val p = draft.paper
        out.appendLine(p.header(draft.observed, draft.index))
        val start = raw.length - 1 - p.rows.size * WIDTH
        for ((i, row) in p.rows.withIndex()) {
            val offset = start + i * WIDTH
            out.appendRange(raw, offset, offset + WIDTH - 1).append(option(row.option, row.correct))
        }
        out.appendLine()
    }

    // A skipped question from a new revision may retain an old identity no longer
    // used by any paper. Reserve that dictionary line as well as its count digit.
    fun retainedBytes(value: Practice): Int {
        val draft = value.ledger.draft ?: return 0
        var extra = 0
        for (row in draft.paper.rows) {
            val old = value.ledger.records[row.ref.id]?.last?.attempt?.identity() ?: continue
            if (old != row.identity()) extra += old.compact().length + 1
        }
        return if (extra == 0) 0 else extra + 4
    }

    private fun Char.choice(): String? = when (this) {
        '-' -> null
        in 'a'..'d', in 'A'..'D' -> lowercaseChar().toString()
        else -> error("invalid option")
    }

    private fun String.mark(key: StoredIdentity, high: Long, serial: Long, fields: CompactFields?): TestMark {
        val version: String
        val turn: Long
        val paperId: Long
        if (fields == null) {
            val row = split(',')
            require(row.size == 4 && row[0].length == 18 && row[3].length == 2)
            version = row[0].trimEnd(' ')
            require(RecordFormat.version.matches(version))
            turn = row[1].toLong(36)
            paperId = row[2].toLong(36)
        } else {
            require(length == 40)
            version = fields.unpack(this)
            turn = substring(12, 25).toLong(36)
            paperId = substring(25, 38).toLong(36)
        }
        require(turn in 0..serial && paperId in 1..high)
        val mode = when (this[length - 2]) {
            'S' -> TestMode.SHORT
            'L' -> TestMode.LONG
            else -> error("invalid mode")
        }
        val answer = last()
        return TestMark(Attempt(key.ref(version), key.scope, requireNotNull(answer.choice()),
            answer in 'A'..'D', turn), paperId, mode)
    }

    fun read(lines: List<String>, state: Practice, generation: Long, compact: CompactFields?): TestLedger {
        val header = lines.first().split('|')
        require(header.size == 5)
        val high = header[0].toLong()
        val identities = header[1].toInt()
        val count = header[2].toInt()
        val scores = header[3].toInt()
        val drafts = header[4].toInt()
        require(high in 0..generation && count in 0..identities && identities in 0 until lines.size)
        require(scores in 0..20 && drafts in 0..1 && 1 + identities + count + 2 * (scores + drafts) == lines.size)
        var i = 1
        val keys = List(identities) { StoredIdentity.parse(lines[i++], compact != null) }
        require(keys.toSet().size == keys.size)
        val completed = high - drafts
        val records = mutableMapOf<String, TestRecord>()
        repeat(count) {
            val row = lines[i++].split('|')
            require(row.size == 4 && row[0].length == 3)
            val key = keys[row[0].toInt(36)]
            val wrong = row[1].toLong(36)
            val last = row[2].mark(key, completed, state.serial, compact)
            val error = row[3].takeUnless { it == "-" }?.mark(key, completed, state.serial, compact)
            require(wrong in 0..last.paperId && (wrong == 0L) == (error == null))
            if (last.attempt.correct) {
                require(error == null || error.paperId < last.paperId)
            } else require(error == last)
            if (error != null) require(!error.attempt.correct && error.paperId >= wrong &&
                error.attempt.serial <= last.attempt.serial)
            val practice = state.records[key.id]
            if (practice?.last?.identity() == key) require(wrong <= Long.MAX_VALUE - practice.wrong)
            require(records.put(key.id, TestRecord(wrong, last, error)) == null)
        }

        val results = mutableListOf<TestScore>()
        var draft: TestDraft? = null
        repeat(scores + drafts) { n ->
            val fields = lines[i++].split('|')
            require(fields.size == 9)
            val id = fields[0].toLong()
            val city = ExamRegion.valueOf(fields[1])
            val mode = TestMode.valueOf(fields[2])
            val version = fields[4]
            require(id > 0 && rule.matches(fields[3]) && RecordFormat.version.matches(version))
            val start = fields[5].toLong()
            val deadline = fields[6].toLong()
            val time = fields[7].toLong()
            val flag = fields[8].toInt()
            require(start >= 0 && deadline - start == mode.seconds * 1000L && time in start..deadline)
            val encoded = lines[i++]
            require(encoded.length == WIDTH * mode.count)
            val seen = mutableSetOf<String>()
            val rows = List(mode.count) { pos ->
                val offset = pos * WIDTH
                val key = keys[encoded.substring(offset, offset + 3).toInt(36)]
                val category = categories[encoded[offset + 3].digitToInt()]
                val answer = encoded[offset + 4]
                require(seen.add(key.id) && key.scope.appliesTo(city))
                TestRow(key.ref(version), key.scope, category, answer.choice(), answer in 'A'..'D')
            }
            require(rows.groupingBy { it.category }.eachCount() == mode.quotas)
            val paper = TestPaper(id, city, mode, fields[3], start, deadline, rows)
            if (n == scores) {
                require(id == high && flag in rows.indices && rows.none { it.correct })
                draft = TestDraft(paper, flag, time)
            } else {
                require(id <= completed && id < (results.lastOrNull()?.paper?.id ?: Long.MAX_VALUE))
                require(flag in 0..1 && (flag == 1) == (time == deadline))
                results += TestScore(paper, time, flag == 1)
            }
        }
        return TestLedger(high, draft, results, records)
    }
}
