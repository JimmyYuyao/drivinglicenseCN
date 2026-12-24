package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*

internal fun SelfTestSession.draft(id: Long, bank: BankSnapshot): TestDraft {
    val items = bank.items.associateBy { it.id }
    val rows = queue.map {
        val item = items.getValue(it.id)
        TestRow(it, item.scope, item.category, answers[it])
    }
    return TestDraft(TestPaper(id, requireNotNull(region), mode, mode.version, startedAt, deadline, rows),
        index, observedAt)
}

private fun TestPaper.session(epoch: Long) = SelfTestSession(
    TestPage.QUESTION, mode, region, epoch, start, deadline,
    queue = rows.map { it.ref },
    answers = rows.mapNotNull { row -> row.option?.let { row.ref to it } }.toMap(),
)

fun TestDraft.resume(epoch: Long) = paper.session(epoch).copy(index = index, observedAt = observed)

internal fun TestDraft.grade(session: SelfTestSession): TestScore {
    val result = requireNotNull(session.result)
    val wrong = result.wrongIndices.toSet()
    val rows = paper.rows.mapIndexed { i, row -> row.copy(correct = row.option != null && i !in wrong) }
    return TestScore(paper.copy(rows = rows), session.observedAt, result.timedOut)
}

fun TestScore.summary(): TestResult {
    val byCategory = paper.mode.quotas.mapValues { 0 }.toMutableMap()
    val wrong = mutableListOf<Int>()
    val skipped = mutableListOf<Int>()
    paper.rows.forEachIndexed { i, row ->
        when {
            row.option == null -> skipped += i
            !row.correct -> wrong += i
            else -> byCategory[row.category] = byCategory.getValue(row.category) + 1
        }
    }
    val correct = byCategory.values.sum()
    return TestResult(correct * paper.mode.points, correct, ((finished - paper.start) / 1000).toInt(),
        timedOut, byCategory, wrong, skipped)
}

/** Rebind text only. A new bank may never regrade a score. */
fun TestScore.detail(bank: BankSnapshot, epoch: Long, filter: ScoreFilter): SelfTestSession {
    val items = bank.items.associateBy { it.id }
    val rows = paper.rows.map { row ->
        val item = items[row.ref.id]
        val eligible = item != null && item.revision == row.ref.revision && item.scope == row.scope &&
            item.scope.appliesTo(paper.region) && item.category == row.category &&
            (row.option == null || item.options.any { it.id == row.option })
        row.copy(ref = row.ref.copy(version = if (eligible) bank.version else ""))
    }
    return paper.copy(rows = rows).session(epoch).copy(page = TestPage.RESULT, result = summary(),
        observedAt = finished, history = filter)
}

fun TestLedger.visible(filter: ScoreFilter) = scores.filter {
    (filter.city == null || filter.city == it.paper.region) && (filter.mode == null || filter.mode == it.paper.mode)
}

fun Practice.settle(result: TestScore): Practice {
    val paper = result.paper
    if (ledger.draft?.paper?.id != paper.id) return this
    val updated = ledger.records.toMutableMap()
    for (row in paper.rows) {
        val answer = row.option ?: continue
        val id = row.ref.id
        val mark = TestMark(Attempt(row.ref, row.scope, answer, row.correct, serial), paper.id, paper.mode)
        val previous = updated[id]?.takeIf {
            it.last.attempt.ref.revision == row.ref.revision && it.last.attempt.scope == row.scope
        }
        val wrong = previous?.wrong ?: 0L
        if (!row.correct) {
            val daily = records[id]?.takeIf {
                it.last.ref.revision == row.ref.revision && it.last.scope == row.scope
            }?.wrong ?: 0L
            require(wrong < Long.MAX_VALUE - daily)
        }
        updated[id] = if (row.correct) TestRecord(wrong, mark, previous?.error)
            else TestRecord(wrong + 1, mark, mark)
    }
    return copy(ledger = ledger.copy(draft = null, scores = (listOf(result) + ledger.scores).take(20),
        records = updated))
}

/** Check room for a whole all-wrong submission before accepting progress on either track. */
fun Practice.reserveSettlement(): Practice {
    val paper = ledger.draft?.paper ?: return this
    val rows = paper.rows.map { it.copy(option = it.option ?: "a", correct = false) }
    return settle(TestScore(paper.copy(rows = rows), paper.deadline, true))
}
