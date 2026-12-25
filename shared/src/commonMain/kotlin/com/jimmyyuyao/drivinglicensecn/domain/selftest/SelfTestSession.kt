package com.jimmyyuyao.drivinglicensecn.domain.selftest

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import kotlin.random.Random

enum class TestPage { HOME, SETUP, QUESTION, SHEET, SUBMIT, QUIT, RESULT, REVIEW, HISTORY, CLEAR, ABANDON }

sealed interface TestAction {
    data object History : TestAction
    data class ScoresBy(val city: ExamRegion?, val mode: TestMode?) : TestAction
    data object Clear : TestAction
    data class Detail(val id: Long) : TestAction
    data object SwitchCity : TestAction
    data object Resume : TestAction
    data object Later : TestAction
    data object Abandon : TestAction
    data object Open : TestAction
    data class Configure(val mode: TestMode) : TestAction
    data object Start : TestAction
    data class Go(val index: Int) : TestAction
    data class Select(val option: String) : TestAction
    data class Image(val media: String) : TestAction
    data object Zoom : TestAction
    data object Sheet : TestAction
    data object Submit : TestAction
    data object Confirm : TestAction
    data object Back : TestAction
    data object Tick : TestAction
    data class Review(val index: Int) : TestAction
    data object ToggleReasons : TestAction
}

data class ScoreFilter(val city: ExamRegion? = null, val mode: TestMode? = null)

data class TestResult(
    val score: Int,
    val correct: Int,
    val elapsedSeconds: Int,
    val timedOut: Boolean,
    val byCategory: Map<String, Int>,
    val wrongIndices: List<Int>,
    val unansweredIndices: List<Int>,
    val wrongByCategory: Map<String, Int>,
    val unansweredByCategory: Map<String, Int>,
) {
    val wrong get() = wrongIndices.size
    val unanswered get() = unansweredIndices.size
    internal fun canReview(index: Int) = index in wrongIndices || index in unansweredIndices
}

/** null represents a skipped row. For history the verdict and category both come from that paper. */
internal fun TestMode.breakdown(
    elapsed: Int,
    timedOut: Boolean,
    categories: List<String>,
    verdict: (Int) -> Boolean?,
): TestResult {
    val correct = quotas.mapValues { 0 }.toMutableMap()
    val wrong = correct.toMutableMap()
    val skipped = correct.toMutableMap()
    val wrongIndices = mutableListOf<Int>()
    val skippedIndices = mutableListOf<Int>()
    categories.forEachIndexed { index, category ->
        val counts = when (verdict(index)) {
            true -> correct
            false -> {
                wrongIndices += index
                wrong
            }
            null -> {
                skippedIndices += index
                skipped
            }
        }
        counts[category] = counts.getValue(category) + 1
    }
    val total = correct.values.sum()
    return TestResult(total * points, total, elapsed, timedOut, correct, wrongIndices, skippedIndices, wrong, skipped)
}

/** Transient presentation. Each rendered control, image and timer captures the epoch of its source page. */
data class SelfTestSession(
    val page: TestPage = TestPage.HOME,
    val mode: TestMode = TestMode.SHORT,
    val region: ExamRegion? = null,
    val epoch: Long = 0,
    val startedAt: Long = 0,
    val deadline: Long = 0,
    val observedAt: Long = 0,
    val queue: List<BankRef> = emptyList(),
    val index: Int = 0,
    val answers: Map<BankRef, String> = emptyMap(),
    val zoom: Boolean = false,
    val loaded: Boolean = false,
    val expanded: Boolean = false,
    val notice: String = "",
    val result: TestResult? = null,
    val history: ScoreFilter? = null,
    val scoreId: Long? = null,
) {
    val active get() = page != TestPage.HOME
    val running get() = queue.isNotEmpty() && result == null
    val remainingSeconds get() = ((deadline - observedAt + 999) / 1000).toInt().coerceIn(0, mode.seconds)
    val current get() = queue.getOrNull(index)
    val choice get() = current?.let { answers[it] }
    val firstUnanswered get() = queue.indexOfFirst { it !in answers }

    private fun move(to: TestPage) = copy(
        page = to, zoom = false, loaded = false, expanded = false, notice = "", epoch = epoch + 1,
    )

    private fun close() = SelfTestSession(epoch = epoch + 1)

    private fun setup(city: ExamRegion?, message: String = "") =
        SelfTestSession(TestPage.SETUP, mode, city, epoch + 1, notice = message)

    fun acceptsImage(token: Long, media: String, snapshot: BankSnapshot): Boolean =
        epoch == token && (page == TestPage.QUESTION || page == TestPage.REVIEW) &&
            current?.let(snapshot::find)?.media == media

    fun act(
        action: TestAction,
        now: Long,
        region: ExamRegion?,
        snapshot: (String) -> BankSnapshot,
        token: Long = epoch,
        random: Random = Random.Default,
    ): SelfTestSession {
        if (token != epoch) return this
        if (page == TestPage.HOME) return if (action == TestAction.Open) setup(region) else this
        if (page == TestPage.SETUP) return when (action) {
            TestAction.Back -> close()
            is TestAction.Configure -> setup(region).copy(mode = action.mode)
            TestAction.Start -> {
                val day = ChinaDate.today(now)
                if (day.isEmpty()) return setup(region, "设备时间异常，无法开始自测。")
                val pool = TestPool(mode, snapshot(day), region)
                if (pool.problem != null) return setup(region, pool.problem)
                move(TestPage.QUESTION).copy(
                    region = region, queue = pool.draw(random), startedAt = now,
                    deadline = now + mode.seconds * 1000L, observedAt = now,
                )
            }
            else -> if (this.region == region) this else setup(region)
        }

        if (result != null) return afterSubmit(action, snapshot(ChinaDate.today(now)), region)
        if (now < observedAt) return setup(region, "设备时间回拨，本次自测已中止，不计分。")
        if (this.region != region) return setup(region, "考试地已改变，本次自测已中止，不计分。")

        // A delayed wake-up may be on a different Beijing date from the actual deadline.
        val effective = minOf(now, deadline)
        val bank = snapshot(ChinaDate.today(effective))
        val items = resolve(bank) ?: return setup(region, "题目已失效或题图不可用，本次自测已中止，不计分。")
        val live = if (effective == observedAt) this else copy(observedAt = effective)
        if (now >= deadline) return live.finish(items, timedOut = true)
        return live.respond(action, items)
    }

    /** Check every reference, including skipped and previously answered questions, before accepting input. */
    private fun resolve(bank: BankSnapshot): List<BankItem>? {
        if (bank.status != BankStatus.AVAILABLE) return null
        val rows = bank.items.associateBy { it.id }
        if (rows.size != bank.items.size && bank.items.any { rows[it.id] != it }) return null
        return queue.map { ref ->
            val item = rows[ref.id] ?: return null
            if (ref.version != bank.version || item.revision != ref.revision ||
                !item.scope.appliesTo(region) || item.category !in mode.quotas
            ) return null
            val choice = answers[ref]
            if (choice != null && item.options.none { it.id == choice }) return null
            item
        }
    }

    private fun respond(action: TestAction, items: List<BankItem>): SelfTestSession {
        val item = items[index]
        if (zoom) return if (action == TestAction.Back) copy(zoom = false, epoch = epoch + 1) else this
        return when (action) {
            TestAction.Back -> move(when (page) {
                TestPage.QUESTION -> TestPage.QUIT
                TestPage.SUBMIT -> TestPage.SHEET
                TestPage.ABANDON -> TestPage.QUIT
                else -> TestPage.QUESTION
            })
            TestAction.Confirm -> when (page) {
                TestPage.SUBMIT -> finish(items, timedOut = false)
                TestPage.QUIT, TestPage.ABANDON -> close()
                else -> this
            }
            TestAction.Abandon -> if (page == TestPage.QUIT) move(TestPage.ABANDON) else this
            TestAction.Sheet -> if (page == TestPage.QUESTION) move(TestPage.SHEET) else this
            TestAction.Submit -> if (page == TestPage.SHEET) move(TestPage.SUBMIT) else this
            is TestAction.Go -> if (action.index in queue.indices &&
                (page == TestPage.QUESTION || page == TestPage.SHEET)
            ) move(TestPage.QUESTION).copy(index = action.index) else this
            is TestAction.Select -> if (page == TestPage.QUESTION && (item.media == null || loaded) &&
                item.options.any { it.id == action.option }
            ) copy(answers = answers + (queue[index] to action.option)) else this
            is TestAction.Image -> if (page == TestPage.QUESTION && item.media == action.media)
                copy(loaded = true) else this
            TestAction.Zoom -> if (page == TestPage.QUESTION && loaded)
                copy(zoom = true, epoch = epoch + 1) else this
            else -> this
        }
    }

    private fun finish(items: List<BankItem>, timedOut: Boolean): SelfTestSession {
        val elapsed = ((observedAt - startedAt) / 1000).toInt()
        val score = mode.breakdown(elapsed, timedOut, items.map { it.category }) { index ->
            answers[queue[index]]?.let { it == items[index].correct }
        }
        return move(TestPage.RESULT).copy(result = score)
    }

    private fun afterSubmit(action: TestAction, bank: BankSnapshot, city: ExamRegion?): SelfTestSession {
        fun available(i: Int): BankItem? {
            if (city != region || bank.status != BankStatus.AVAILABLE) return null
            val ref = queue.getOrNull(i) ?: return null
            return bank.find(ref)?.takeIf { it.scope.appliesTo(city) }
        }
        val unavailable = "这道题已不可用，本次成绩保留。"
        if (page == TestPage.RESULT) {
            if (action == TestAction.Back) return close()
            if (action !is TestAction.Review || result?.canReview(action.index) != true) return this
            return if (available(action.index) != null) move(TestPage.REVIEW).copy(index = action.index)
                else copy(notice = unavailable)
        }

        val item = available(index) ?: return move(TestPage.RESULT).copy(notice = unavailable)
        if (zoom) return if (action == TestAction.Back) copy(zoom = false, epoch = epoch + 1) else this
        return when (action) {
            TestAction.Back -> move(TestPage.RESULT)
            is TestAction.Image -> if (item.media == action.media) copy(loaded = true) else this
            TestAction.Zoom -> if (loaded) copy(zoom = true, epoch = epoch + 1) else this
            TestAction.ToggleReasons -> copy(expanded = !expanded)
            else -> this
        }
    }
}
