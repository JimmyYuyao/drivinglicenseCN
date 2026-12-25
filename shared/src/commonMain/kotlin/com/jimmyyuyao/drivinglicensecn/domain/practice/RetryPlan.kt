package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.SelfTestSession
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestPage

/** In-memory preview. Equality also checks the unselected batches and the round being replaced. */
@ConsistentCopyVisibility
data class RetryPlan internal constructor(
    val origin: MistakeOrigin,
    val sourceId: Long,
    val region: ExamRegion?,
    val previous: Round?,
    val positions: List<Int>,
    val corrected: Int,
    val unavailable: Int,
    internal val refs: List<BankRef>,
    private val version: String,
    private val practiceEpoch: Long,
    private val examEpoch: Long,
    private val activePaperId: Long?,
) {
    // Positions are one-based in the original result. The batch index is zero-based.
    val batches = positions.chunked(Practice.LIMIT)

    internal fun round(id: Long, batch: Int): Round? {
        if (batch !in batches.indices || id <= (previous?.id ?: 0L)) return null
        val queue = refs.drop(batch * Practice.LIMIT).take(Practice.LIMIT)
        return Round(id, region, Filter(origin = origin), Mode.REVIEW, queue)
    }
}

/** An empty list means no eligible errors. A null plan means the source cannot be verified here. */
fun PracticeView.retryPlan(exam: SelfTestSession, bank: BankSnapshot, region: ExamRegion?): RetryPlan? {
    val data = confirmedFor(bank.version) ?: return null
    if (bank.status != BankStatus.AVAILABLE && bank.status != BankStatus.EMPTY) return null
    val items = bank.items.associateBy { it.id }
    val positions = mutableListOf<Int>()
    val refs = mutableListOf<BankRef>()
    val seen = mutableSetOf<String>()
    var corrected = 0
    var unavailable = 0
    val origin = if (exam.active) MistakeOrigin.TEST else MistakeOrigin.PRACTICE

    fun consider(index: Int, ref: BankRef, matches: (BankItem) -> Boolean) {
        if (!seen.add(ref.id)) return
        val item = items[ref.id]?.takeIf { it.scope.appliesTo(region) && matches(it) }
        val history = item?.let(data::mistake)?.history
        when {
            item == null || history == null -> unavailable++
            history.last.correct -> corrected++
            origin == MistakeOrigin.TEST && history.testWrong == 0L -> unavailable++
            origin == MistakeOrigin.PRACTICE && history.practiceWrong == 0L -> unavailable++
            else -> {
                positions += index + 1
                refs += item.ref(bank.version)
            }
        }
    }

    val id = if (exam.active) {
        if (screen != Screen.HOME || exam.page != TestPage.RESULT || exam.result == null ||
            exam.region != region) return null
        val score = data.ledger.scores.singleOrNull { it.paper.id == exam.scoreId } ?: return null
        val paper = score.paper
        if (paper.region != region || paper.mode != exam.mode || paper.start != exam.startedAt ||
            exam.history?.let { score !in data.ledger.visible(it) } == true) return null
        paper.rows.forEachIndexed { index, row ->
            if (row.option != null && !row.correct) consider(index, row.ref) { row.matches(it, paper.region) }
        }
        paper.id
    } else {
        val completed = result ?: return null
        if (screen != Screen.RESULT || completed.region != region) return null
        completed.answers.forEachIndexed { index, answer ->
            if (!answer.correct) consider(index, answer.ref) {
                answer.ref.version == bank.version && answer.matches(it)
            }
        }
        completed.id
    }
    return RetryPlan(origin, id, region, data.round, positions, corrected, unavailable, refs,
        bank.version, epoch, exam.epoch, data.ledger.draft?.paper?.id)
}
