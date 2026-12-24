package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankRef
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestMode

/** DLCP2 test section. Wire codes are explicit, independent of enum ordinals and item ordering. */
internal object LedgerCodec {
    private val categories = listOf("管理", "通行", "处罚", "事故", "基础", "地方")
    private val rule = Regex("[a-zA-Z0-9._-]{1,48}")
    private const val WIDTH = 5

    private data class Identity(val id: String, val revision: Int, val scope: ContentScope) {
        fun ref(version: String) = BankRef(version, id, revision)
        fun line() = "$id,$revision,${scope.name}\n"
    }

    private fun Attempt.identity() = Identity(ref.id, ref.revision, scope)
    private fun TestRow.identity() = Identity(ref.id, ref.revision, scope)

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

    private fun TestMark.line() = with(attempt) {
        "${ref.version.padEnd(18)},${serial.field()},${paperId.field()}," +
            (if (mode == TestMode.LONG) "L" else "S") + option(option, correct)
    }

    fun appendTo(out: StringBuilder, ledger: TestLedger) {
        val indices = mutableMapOf<Identity, String>()
        fun index(key: Identity) = indices.getOrPut(key) { indices.size.toString(36).padStart(3, '0') }

        val data = StringBuilder()
        for ((id, entry) in ledger.records) {
            val key = entry.last.attempt.identity()
            require(key.id == id && (entry.error == null || entry.error.attempt.identity() == key))
            data.appendLine("${index(key)}|${entry.wrong.field()}|${entry.last.line()}|${entry.error?.line() ?: "-"}")
        }
        fun paper(p: TestPaper, time: Long, flag: Int) {
            val version = p.rows.first().ref.version
            data.appendLine("${p.id}|${p.region.name}|${p.mode.name}|${p.rule}|$version|${p.start}|${p.deadline}|$time|$flag")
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
        for (key in indices.keys) out.append(key.line())
        out.append(data)
    }

    // A skipped question from a new revision may retain an old identity no longer
    // used by any paper. Reserve that dictionary line as well as its count digit.
    fun retainedBytes(value: Practice): Int {
        val draft = value.ledger.draft ?: return 0
        var extra = 0
        for (row in draft.paper.rows) {
            val old = value.ledger.records[row.ref.id]?.last?.attempt?.identity() ?: continue
            if (old != row.identity()) extra += old.line().length
        }
        return if (extra == 0) 0 else extra + 4
    }

    private fun Char.choice(): String? = when (this) {
        '-' -> null
        in 'a'..'d', in 'A'..'D' -> lowercaseChar().toString()
        else -> error("invalid option")
    }

    private fun String.mark(key: Identity, high: Long, serial: Long): TestMark {
        val row = split(',')
        require(row.size == 4 && row[0].length == 18 && row[3].length == 2)
        val version = row[0].trimEnd(' ')
        require(RecordFormat.version.matches(version))
        val turn = row[1].toLong(36)
        val paperId = row[2].toLong(36)
        require(turn in 0..serial && paperId in 1..high)
        val mode = when (row[3][0]) {
            'S' -> TestMode.SHORT
            'L' -> TestMode.LONG
            else -> error("invalid mode")
        }
        val answer = row[3][1]
        return TestMark(Attempt(key.ref(version), key.scope, requireNotNull(answer.choice()),
            answer in 'A'..'D', turn), paperId, mode)
    }

    fun read(lines: List<String>, state: Practice, generation: Long): TestLedger {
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
        val keys = List(identities) {
            val row = lines[i++].split(',')
            require(row.size == 3 && RecordFormat.identifier.matches(row[0]))
            val key = Identity(row[0], row[1].toInt(), ContentScope.valueOf(row[2]))
            require(key.revision > 0 && key.scope != ContentScope.UNKNOWN)
            key
        }
        require(keys.toSet().size == keys.size)
        val completed = high - drafts
        val records = mutableMapOf<String, TestRecord>()
        repeat(count) {
            val row = lines[i++].split('|')
            require(row.size == 4 && row[0].length == 3)
            val key = keys[row[0].toInt(36)]
            val wrong = row[1].toLong(36)
            val last = row[2].mark(key, completed, state.serial)
            val error = row[3].takeUnless { it == "-" }?.mark(key, completed, state.serial)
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
