package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.SelfTestSession

enum class Screen { HOME, SETUP, REPLACE, QUESTION, RESULT, REVIEW }

data class PracticeView(
    val progress: Practice? = null,
    val screen: Screen = Screen.HOME,
    val mode: Mode = Mode.NEW,
    val filter: Filter = Filter(),
    val choice: String? = null,
    val loaded: Boolean = false,
    val zoom: Boolean = false,
    val details: Boolean = false,
    val result: Round? = null,
    val review: Attempt? = null,
    val busy: Boolean = true,
    val problem: Boolean = false,
    val notice: String = "",
    val epoch: Long = 0,
    // Only the setup/confirmation screens need the in-session return destination.
    val fromMistakes: Boolean = false,
) {
    val round get() = progress?.round
    val ready get() = !busy && !problem && progress != null
    fun confirmedFor(version: String) = progress?.takeIf { ready && it.version == version }
    val ref get() = when (screen) {
        Screen.QUESTION -> round?.current
        Screen.REVIEW -> review?.ref
        else -> null
    }
    val feedback get() = when (screen) {
        Screen.QUESTION -> round?.takeIf { it.feedback }?.answers?.lastOrNull()
        Screen.REVIEW -> review
        else -> null
    }
    val canSubmit get() = screen == Screen.QUESTION && ready && feedback == null && choice != null
}

/** Coordinates navigation and storage. Only a confirmed snapshot may change visible results. */
class PracticeFlow(
    store: PracticeStore,
    version: String,
    private val bank: (ExamRegion?) -> BankSnapshot,
    private val changed: (PracticeView) -> Unit,
) {
    private val journal = PracticeJournal(store, version)
    var view = PracticeView()
        private set
    private var pending: PracticeView? = null
    private var reserved: Practice? = null
    internal var tests: TestFlow? = null

    private fun show(next: PracticeView) {
        if (next == view) return
        view = next
        if (next.ready) tests?.confirmed(next.progress!!)
        changed(next)
    }

    private fun PracticeView.move(screen: Screen, message: String = "") =
        copy(screen = screen, choice = null, loaded = false, zoom = false, details = false,
            fromMistakes = fromMistakes && (screen == Screen.SETUP || screen == Screen.REPLACE),
            result = null, review = null, notice = message, epoch = epoch + 1)

    fun destroy() {
        reserved = null
        journal.cancel()
    }

    fun timeout() {
        if (!journal.busy) return
        journal.cancel()
        failed()
    }

    private fun failed() {
        reserved = null
        show(view.copy(busy = false, problem = true, notice = if (pending == null)
            "学习记录无法核验，请重读或更新应用。仍可查阅题库。" else "尚未确认保存。请重试，核对上次进度。"))
    }

    fun load() {
        if (journal.busy) return
        // Loaded drafts, including legacy ones, must earn a reservation in the current format.
        reserved = null
        show(view.copy(busy = true, problem = false, notice = ""))
        journal.load { ok ->
            if (!ok) return@load failed()
            val recovered = journal.recovery!!
            val saved = recovered.current.progress
            val waiting = pending
            pending = null
            val restored = when {
                waiting?.progress == saved -> waiting
                view.progress == saved -> view.copy(notice = "已核对进度，上一步尚未保存，请重新操作。",
                    epoch = if (view.screen == Screen.RESULT) view.epoch + 1 else view.epoch)
                else -> view.move(Screen.HOME)
            }
            val note = if (recovered.rolledBack) "已恢复上一份记录，最近一步可能需要重做。" else restored.notice
            show(restored.copy(progress = saved, busy = false, problem = false, notice = note))
            refresh()
        }
    }

    internal fun saveTest(value: Practice, terminal: Boolean, note: String) =
        commit(view.copy(progress = value, notice = note), terminal)

    private fun save(target: PracticeView) {
        val value = target.progress ?: return
        if (!view.ready || tests?.checkClock() == true) return
        commit(target.copy(progress = tests?.stamp(value) ?: value), false)
    }

    private fun commit(target: PracticeView, terminal: Boolean): Boolean {
        val candidate = target.progress ?: return false
        if (!view.ready || candidate == view.progress) return false
        if (reserved?.let { RecordFormat.draftOnly(it, candidate) } != true && !RecordFormat.fits(candidate)) {
            show(view.copy(notice = "无法为完整成绩预留空间。请先清理历史成绩或更新应用。"))
            return false
        }
        pending = target
        show(view.copy(busy = true, notice = ""))
        journal.save(candidate, terminal) { ok ->
            if (!ok) failed() else {
                reserved = candidate.takeIf { it.ledger.draft != null }
                pending = null
                show(target.copy(busy = false, problem = false))
                refresh()
            }
        }
        return true
    }

    fun refresh() {
        if (!view.ready || tests?.checkClock() == true) return
        val state = view.progress ?: return
        val review = view.review
        if (view.screen == Screen.REVIEW && review != null && bank(view.result?.region).find(review.ref) == null) {
            show(view.move(Screen.RESULT, "这道题已不可用。").copy(result = view.result))
            return
        }
        val active = state.round
        val snapshot = bank(active?.region)
        val next = state.reconcile(snapshot)
        if (next == state) return
        val message = when {
            state.version != next.version && view.notice.contains("作废") -> if (active == null) view.notice
                else "题库已更新，原自测作废，未完练习结束。已交记录保留。"
            state.version == next.version -> "已移除暂不可用的题目，不计为答错。"
            active == null -> "题库已更新，未改题的进度仍保留。"
            else -> "题库已更新，原轮次已结束。未改题的进度仍保留。"
        }
        val updated = view.copy(progress = next)
        val target = when {
            view.screen == Screen.REPLACE && next.round == null -> updated.move(Screen.SETUP, message)
            view.screen != Screen.QUESTION -> updated.copy(notice = message)
            next.round == null -> updated.move(Screen.RESULT, message).copy(result = active)
            next.round.current == active?.current -> updated.copy(notice = message)
            else -> updated.move(Screen.QUESTION, message)
        }
        save(target)
    }

    fun setup(mode: Mode = Mode.NEW) {
        if (view.ready) show(view.move(Screen.SETUP).copy(mode = mode, filter = Filter(), fromMistakes = false))
    }

    fun setupFromMistakes(filter: Filter) {
        if (!view.ready || view.screen != Screen.HOME) return
        show(view.move(Screen.SETUP).copy(mode = Mode.REVIEW, filter = filter, fromMistakes = true))
    }

    fun configure(filter: Filter, mode: Mode) {
        if (view.ready && view.screen == Screen.SETUP) show(view.copy(filter = filter, mode = mode, notice = ""))
    }

    fun start(region: ExamRegion?, confirm: Boolean = false) {
        if (confirm != (view.screen == Screen.REPLACE)) return
        if (!view.ready || view.screen !in listOf(Screen.SETUP, Screen.REPLACE)) return
        val state = view.progress!!
        val pool = bank(region)
        if (state.candidates(pool, view.filter, view.mode).isEmpty()) {
            show(view.move(Screen.SETUP, "这个范围暂时没有可练的题目。"))
            return
        }
        if (state.round != null && view.screen != Screen.REPLACE) {
            show(view.move(Screen.REPLACE))
            return
        }
        val next = state.start(pool, region, view.filter, view.mode, journal.recovery!!.current.generation + 1,
            replace = view.screen == Screen.REPLACE)
        if (next != state) save(view.move(Screen.QUESTION).copy(progress = next))
    }

    /** Rebuild the whole preview before replacing any existing round. Never draw from the general pool. */
    fun startRetry(plan: RetryPlan, batch: Int, region: ExamRegion?): Boolean {
        if (!view.ready || plan.region != region) return false
        val test = tests
        val snapshot = if (test == null) bank(region) else test.retrySnapshot(region) ?: return false
        val current = view.retryPlan(test?.session ?: SelfTestSession(), snapshot, region) ?: return false
        if (current != plan) return false
        val generation = journal.recovery?.current?.generation ?: return false
        val round = current.round(generation + 1, batch) ?: return false
        val next = view.progress!!.copy(round = round)
        val stamped = test?.stamp(next) ?: next
        val target = view.move(Screen.QUESTION).copy(progress = stamped, mode = round.mode, filter = round.filter)
        return if (current.origin == MistakeOrigin.TEST) {
            test!!.handOffRetry(stamped) { commit(target, false) }
        } else commit(target, false)
    }

    fun resume() {
        refresh()
        if (view.ready && view.screen == Screen.HOME && view.round != null) show(view.move(Screen.QUESTION))
    }

    fun select(epoch: Long, option: String) {
        val active = view.round ?: return
        if (!view.ready || epoch != view.epoch || view.screen != Screen.QUESTION || active.feedback || view.zoom) return
        val item = bank(active.region).find(active.current) ?: return
        if ((item.media == null || view.loaded) && item.options.any { it.id == option }) show(view.copy(choice = option))
    }

    fun submit(epoch: Long) {
        val state = view.progress ?: return
        val r = state.round ?: return
        if (!view.canSubmit || view.epoch != epoch || view.zoom) return
        val next = state.submit(bank(r.region), r.id, r.current, view.choice!!, view.loaded)
        if (next != state) save(view.move(Screen.QUESTION).copy(progress = next))
    }

    fun advance(epoch: Long) {
        if (view.screen != Screen.QUESTION || view.epoch != epoch || !view.ready || view.zoom) return
        val state = view.progress ?: return
        val r = state.round ?: return
        val next = state.advance(r.id, r.current)
        if (next == state) return
        val destination = if (next.round == null) view.move(Screen.RESULT).copy(result = r)
            else view.move(Screen.QUESTION)
        save(destination.copy(progress = next))
    }

    fun review(attempt: Attempt) {
        val result = view.result ?: return
        if (view.screen == Screen.RESULT && attempt in result.answers && !attempt.correct &&
            bank(result.region).find(attempt.ref) != null) {
            show(view.move(Screen.REVIEW).copy(result = result, review = attempt))
        }
    }

    fun image(epoch: Long, ref: BankRef) {
        if (view.epoch == epoch && view.ref == ref) show(view.copy(loaded = true))
    }

    fun zoom(epoch: Long) {
        if (view.epoch == epoch && view.loaded && view.ready)
            show(view.copy(zoom = true, epoch = epoch + 1))
    }

    fun details(epoch: Long) {
        if (view.ready && view.epoch == epoch && view.feedback != null) show(view.copy(details = !view.details))
    }

    fun back() {
        if (view.busy) return
        if (view.problem) {
            pending = null
            show(view.move(Screen.HOME, "请先核对保存状态，再继续练习。"))
            return
        }
        show(when {
            view.zoom -> view.copy(zoom = false, epoch = view.epoch + 1)
            view.screen == Screen.REVIEW -> view.move(Screen.RESULT).copy(result = view.result)
            view.screen == Screen.REPLACE -> view.move(Screen.SETUP)
            else -> view.move(Screen.HOME)
        })
    }
}
