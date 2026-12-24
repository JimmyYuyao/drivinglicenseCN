package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankItem
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankOption
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankRef
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankSnapshot
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankStatus
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestMode
import kotlin.random.Random

enum class Mode { NEW, RANDOM, REVIEW }

enum class MistakeOrigin { ALL, PRACTICE, TEST }

data class Filter(
    val scope: ContentScope? = null,
    val category: String? = null,
    val origin: MistakeOrigin = MistakeOrigin.ALL,
) {
    internal fun accepts(item: BankItem): Boolean =
        item.scope != ContentScope.UNKNOWN && (scope == null || item.scope == scope) &&
            (category == null || (scope == ContentScope.NATIONAL && item.category == category))
}

data class Attempt(
    val ref: BankRef,
    val scope: ContentScope,
    val option: String,
    val correct: Boolean,
    val serial: Long,
) {
    // 只核对身份。题库版本可变，历史判定不按今天的答案重算。
    internal fun matches(item: BankItem) = ref.id == item.id && ref.revision == item.revision &&
        scope == item.scope && item.options.any { it.id == option }
}

data class History(val total: Long, val wrong: Long, val last: Attempt, val error: Attempt?)

/** 仅用于查询。两种来源各自持久化，错题状态和最近错因分别取最新一次。 */
data class MistakeHistory(
    val practiceWrong: Long,
    val testWrong: Long,
    val last: Attempt,
    val error: Attempt,
    val errorPaperId: Long,
    val errorMode: TestMode?,
) {
    val wrong get() = practiceWrong + testWrong
}

data class Mistake(val item: BankItem, val history: MistakeHistory) {
    val wrongOption: BankOption get() = item.options.single { it.id == history.error.option }

    fun matches(filter: Filter, corrected: Boolean) =
        history.last.correct == corrected && filter.accepts(item) && when (filter.origin) {
            MistakeOrigin.ALL -> true
            MistakeOrigin.PRACTICE -> history.practiceWrong > 0
            MistakeOrigin.TEST -> history.testWrong > 0
        }
}

// 同一练习序号下，练习为卷号 0，每份自测都在它之后。各来源内部已分别保留最新记录。
private fun TestMark.after(daily: Attempt?) = daily == null || attempt.serial >= daily.serial

data class Round(
    val id: Long,
    val region: ExamRegion?,
    val filter: Filter,
    val mode: Mode,
    val queue: List<BankRef>,
    val answers: List<Attempt> = emptyList(),
    val feedback: Boolean = false,
) {
    // 已交题构成队列前缀。反馈页仍停在最后一道已交题。
    val current: BankRef get() = queue[if (feedback) answers.lastIndex else answers.size]
    val percent: Int? get() = if (answers.isEmpty()) null
        else (answers.count { it.correct } * 100 + answers.size / 2) / answers.size
}

/**
 * 每个操作产生候选快照。调用方必须在存储确认后才发布新状态。
 * 传入的题库快照由 BankIndex 按当日、原考试地和可用媒体重新查询。
 */
data class Practice(
    val version: String,
    val serial: Long = 0,
    val records: Map<String, History> = emptyMap(),
    val round: Round? = null,
    val ledger: TestLedger = TestLedger(),
) {
    fun matches(item: BankItem): History? = records[item.id]?.takeIf {
        it.last.matches(item) && it.error?.matches(item) != false
    }

    private fun testRecord(item: BankItem) = ledger.records[item.id]?.takeIf {
        it.last.attempt.matches(item) && it.error?.attempt?.matches(item) != false
    }

    fun mistake(item: BankItem): Mistake? {
        val daily = matches(item)
        val test = testRecord(item)
        val practiceWrong = daily?.wrong ?: 0L
        val testWrong = test?.wrong ?: 0L
        if (practiceWrong < 0 || testWrong < 0 || practiceWrong > Long.MAX_VALUE - testWrong ||
            practiceWrong + testWrong == 0L) return null
        val last = test?.last?.takeIf { it.after(daily?.last) }?.attempt ?: daily?.last ?: return null
        val mark = test?.error?.takeIf { it.after(daily?.error) }
        val error = mark?.attempt ?: daily?.error ?: return null
        if (error.correct) return null
        return Mistake(item, MistakeHistory(practiceWrong, testWrong, last, error, mark?.paperId ?: 0, mark?.mode))
    }

    fun mistakes(bank: BankSnapshot): List<Mistake> {
        if (bank.status != BankStatus.AVAILABLE || version != bank.version) return emptyList()
        return bank.items.distinctBy { it.id }.mapNotNull(::mistake).sortedWith(
            compareByDescending<Mistake> { it.history.error.serial }
                .thenByDescending { it.history.errorPaperId }
                .thenBy { it.item.id }
        )
    }

    fun candidates(bank: BankSnapshot, filter: Filter, mode: Mode): List<BankItem> {
        if (bank.status != BankStatus.AVAILABLE || version != bank.version) return emptyList()
        if (mode == Mode.REVIEW) return mistakes(bank).filter { it.matches(filter, false) }.map { it.item }
        if (filter.origin != MistakeOrigin.ALL) return emptyList()
        val pool = bank.items.filter(filter::accepts).distinctBy { it.id }
        return if (mode == Mode.NEW) pool.filter { matches(it) == null }.sortedBy { it.id } else pool
    }

    fun start(
        bank: BankSnapshot,
        region: ExamRegion?,
        filter: Filter,
        mode: Mode,
        id: Long,
        replace: Boolean = false,
        random: Random = Random.Default,
    ): Practice {
        if (id <= 0 || round != null && (!replace || id <= round.id)) return this
        val pool = candidates(bank, filter, mode).filter { it.scope.appliesTo(region) }
        if (pool.isEmpty()) return this
        val ordered = if (mode == Mode.RANDOM) pool.shuffled(random) else pool
        return copy(round = Round(id, region, filter, mode, ordered.take(LIMIT).map { it.ref(version) }))
    }

    fun submit(bank: BankSnapshot, id: Long, ref: BankRef, choice: String, imageReady: Boolean): Practice {
        val active = round ?: return this
        if (active.id != id || active.feedback || ref != active.current || ref.version != version ||
            bank.version != version || bank.status != BankStatus.AVAILABLE || serial == Long.MAX_VALUE
        ) return this
        val item = bank.find(ref) ?: return this
        if (!item.scope.appliesTo(active.region) || !active.filter.accepts(item) ||
            item.options.none { it.id == choice } || (item.media != null && !imageReady)
        ) return this

        val previous = matches(item)
        val answer = Attempt(ref, item.scope, choice, choice == item.correct, serial + 1)
        if (!answer.correct && (previous?.wrong ?: 0L) >= Long.MAX_VALUE - (testRecord(item)?.wrong ?: 0L)) return this
        val history = History(
            (previous?.total ?: 0L) + 1,
            (previous?.wrong ?: 0L) + if (answer.correct) 0 else 1,
            answer,
            if (answer.correct) previous?.error else answer,
        )
        return copy(
            serial = answer.serial,
            records = records + (item.id to history),
            round = active.copy(answers = active.answers + answer, feedback = true),
        )
    }

    fun advance(id: Long, ref: BankRef): Practice {
        val active = round ?: return this
        if (!active.feedback || active.id != id || active.current != ref) return this
        return copy(round = if (active.answers.size == active.queue.size) null else active.copy(feedback = false))
    }

    fun reconcile(bank: BankSnapshot): Practice {
        if (bank.status == BankStatus.MISSING || bank.status == BankStatus.UNAVAILABLE || bank.version.isBlank()) {
            return this
        }
        if (version != bank.version) return copy(version = bank.version, round = null)
        val active = round ?: return this
        // 只复查适用性，不重新抽题。已答对的重练题仍应保留本轮反馈。
        val eligible = bank.items.filter {
            it.scope.appliesTo(active.region) && active.filter.accepts(it)
        }.map { it.ref(version) }.toSet()
        val submitted = active.answers.size
        val pending = active.queue.drop(submitted).filter { it in eligible }
        val feedback = active.feedback && active.current in eligible
        if (!feedback && pending.isEmpty()) return copy(round = null)
        if (feedback == active.feedback && submitted + pending.size == active.queue.size) return this
        return copy(round = active.copy(queue = active.queue.take(submitted) + pending, feedback = feedback))
    }

    companion object {
        const val LIMIT = 10
    }
}
