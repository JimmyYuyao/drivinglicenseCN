package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*

/** Coordinates the single timed paper with ordinary practice on the same journal. */
class TestFlow(
    private val flow: PracticeFlow,
    private val clock: () -> Long,
    private val bank: (String, ExamRegion?) -> BankSnapshot,
    private val city: () -> ExamRegion?,
    private val switch: (ExamRegion) -> Unit,
    private val changed: (SelfTestSession) -> Unit,
) {
    init { flow.tests = this }
    var session = SelfTestSession()
        private set
    private data class Pending(val value: Practice, val destination: SelfTestSession)
    private var pending: Pending? = null
    private var clearing = emptyList<Long>()
    private var observed = 0L
    private var currentId = 0L
    private val progress get() = flow.view.progress
    private fun show(next: SelfTestSession) {
        if (session == next) return
        session = next
        changed(next)
    }

    private fun home() = SelfTestSession(epoch = session.epoch + 1)

    private fun history(filter: ScoreFilter, note: String = "") =
        home().copy(page = TestPage.HISTORY, history = filter, notice = note)

    // Recheck a historical result at its original exam site. Never replace an active image review on a tick.
    private fun refreshResult(view: SelfTestSession, ledger: TestLedger, day: String): SelfTestSession {
        val filter = view.history ?: return view
        val score = ledger.visible(filter).singleOrNull { it.paper.id == view.scoreId }
            ?.takeIf { it.paper.region == view.region && it.paper.mode == view.mode && it.paper.start == view.startedAt }
            ?: return history(filter, "记录已更新，请核对成绩。")
        val bound = score.bindRows(bank(day, score.paper.region), view.epoch)
        if (bound.queue == view.queue && bound.answers == view.answers) return view
        return view.copy(queue = bound.queue, answers = bound.answers, epoch = view.epoch + 1,
            notice = "题目可用状态已更新，原成绩保留。")
    }

    fun leaveAfterFailure() {
        if (!flow.view.problem) return
        pending = null
        show(home())
    }

    internal fun confirmed(saved: Practice) {
        val waiting = pending
        pending = null
        when {
            waiting != null && waiting.value == saved -> show(waiting.destination)
            session.result != null && saved.ledger.scores.none { it.paper.id == session.scoreId } ->
                show(history(session.history ?: ScoreFilter(), "记录已更新，请核对成绩。"))
            waiting == null -> return
            session.running -> {
                // A conflicting page may have moved within the same paper. Reload the
                // confirmed cursor and answers, never resubmit the old page's copy.
                val draft = saved.ledger.draft
                if (draft == null || draft.paper.id != currentId || draft.paper.region != city()) show(home())
                else if (draft.index != session.index || draft.paper.rows.any { session.answers[it.ref] != it.option })
                    show(draft.resume(session.epoch + 1).copy(notice = "已恢复最新记录，请核对作答。"))
                else show(session.copy(notice = "上一步未保存，请重新操作。"))
            }
            session.result != null ->
                show(session.copy(epoch = session.epoch + 1, notice = "上一步未保存，请重新操作。"))
            else -> show(session.copy(notice = "上一步未保存，请重新操作。"))
        }
    }

    internal fun stamp(value: Practice): Practice {
        val draft = value.ledger.draft ?: return value
        if (draft.paper.id != currentId || observed <= draft.observed) return value
        return value.copy(ledger = value.ledger.copy(draft = draft.copy(observed = observed)))
    }

    internal fun retrySnapshot(region: ExamRegion?): BankSnapshot? {
        val now = clock()
        if (city() != region || checkClock(now)) return null
        return bank(ChinaDate.today(now), region)
    }

    // Retain the source screen until the independent practice round has actually been confirmed.
    internal fun handOffRetry(value: Practice, write: () -> Boolean): Boolean {
        if (session.page != TestPage.RESULT || pending != null) return false
        pending = Pending(value, home())
        if (write()) return true
        pending = null
        show(session.copy(notice = flow.view.notice))
        return false
    }

    private fun save(value: Practice, destination: SelfTestSession, terminal: Boolean, note: String = "") {
        if (value == progress) return show(destination)
        pending = Pending(value, destination)
        if (!flow.saveTest(value, terminal, note)) {
            pending = null
            show(session.copy(notice = flow.view.notice))
        }
    }

    private fun cancel(value: Practice, reason: String) {
        val target = if (session.running) home() else session
        save(value.copy(ledger = value.ledger.copy(draft = null)), target, true, "本卷作废，$reason")
    }

    private fun finish(value: Practice, next: SelfTestSession) {
        val result = value.ledger.draft!!.grade(next)
        val message = when {
            session.running -> ""
            flow.view.canSubmit -> "自测到时已交卷。练习选项已保留，请确认提交。"
            else -> "自测已到时，成绩已保存。"
        }
        val target = when {
            session.running -> next.copy(scoreId = result.paper.id)
            session.page == TestPage.CLEAR -> history(session.history!!, "有新成绩，请核对后重新确认。")
            session.history != null && session.result != null && value.ledger.scores.size >= 20 &&
                value.ledger.scores.last().paper.id == session.scoreId ->
                history(requireNotNull(session.history), message)
            else -> session
        }
        save(value.settle(result), target, true, message)
    }

    /** True means the triggering operation has to yield to recovery, invalidation or settlement. */
    internal fun checkClock(now: Long = clock()): Boolean {
        if (!flow.view.ready) return true
        val value = progress ?: return true
        val draft = value.ledger.draft ?: return false
        val paper = draft.paper
        if (currentId != paper.id) {
            currentId = paper.id
            observed = draft.observed
        }
        val snapshot = bank(ChinaDate.today(minOf(now, paper.deadline)), paper.region)
        if (snapshot.status == BankStatus.MISSING || snapshot.status == BankStatus.UNAVAILABLE) return true
        val current = if (session.running) session else draft.resume(session.epoch)
        val items = snapshot.items.associateBy { it.id }
        val reason = when {
            now < maxOf(observed, draft.observed) -> "设备时间回拨，不计分。"
            paper.rule != paper.mode.version || value.version != snapshot.version -> "题库或规则已更新，不计分。"
            paper.rows.any { row ->
                val item = items[row.ref.id]
                item == null || item.scope != row.scope || item.category != row.category
            } -> "题目已失效或缺图，不计分。"
            else -> null
        }
        if (reason != null) {
            cancel(value, reason)
            return true
        }
        val next = current.act(TestAction.Tick, now, paper.region, { snapshot })
        when {
            next.result != null -> finish(value, next)
            !next.running -> cancel(value, next.notice)
            else -> {
                observed = next.observedAt
                if (session.running) show(next)
                return false
            }
        }
        return true
    }

    fun act(token: Long, action: TestAction) {
        if (!flow.view.ready || session.epoch != token) return
        val now = clock()
        val value = progress ?: return
        val ledger = value.ledger
        val filter = session.history
        // A missing bank still permits reading stored summaries.
        if (checkClock(now) && (!flow.view.ready || progress != value ||
                session.running || action == TestAction.Resume || action == TestAction.Start)) return
        if (token != session.epoch) return
        val v = session
        val day = ChinaDate.today(now)
        if (action == TestAction.History && !v.active) return show(history(ScoreFilter()))
        if (v.page == TestPage.HISTORY && filter != null) {
            when (action) {
                is TestAction.ScoresBy -> show(history(ScoreFilter(action.city, action.mode)))
                is TestAction.Detail -> {
                    val score = ledger.visible(filter).firstOrNull { it.paper.id == action.id } ?: return
                    show(score.detail(bank(day, score.paper.region), v.epoch + 1, filter))
                }
                TestAction.Clear -> if (ledger.scores.isNotEmpty()) {
                    clearing = ledger.scores.map { it.paper.id }
                    show(v.copy(page = TestPage.CLEAR, epoch = v.epoch + 1, notice = ""))
                }
                TestAction.Back -> show(home())
                else -> Unit
            }
            return
        }
        if (v.page == TestPage.CLEAR && filter != null) {
            if (action == TestAction.Back) show(history(filter))
            if (action == TestAction.Confirm) {
                if (clearing != ledger.scores.map { it.paper.id }) show(history(filter, "有新成绩，请核对后重新确认。"))
                else save(stamp(value.copy(ledger = ledger.copy(scores = emptyList()))),
                    history(filter, "全部成绩已清空。"), true)
            }
            return
        }
        if (v.page == TestPage.RESULT && filter != null) {
            if (action == TestAction.Back) return show(history(filter))
            val updated = refreshResult(v, ledger, day)
            if (updated.page != TestPage.RESULT) return show(updated)
            if (action == TestAction.SwitchCity) {
                switch(requireNotNull(v.region))
                return show(updated.copy(epoch = v.epoch + 1, notice = ""))
            }
            if (updated != v || action == TestAction.Tick) return show(updated)
        }
        val draft = ledger.draft
        if (!v.active && action == TestAction.Resume && draft != null) {
            switch(draft.paper.region)
            return show(draft.resume(v.epoch + 1).copy(observedAt = observed))
        }
        if (draft != null && (action == TestAction.Open || action == TestAction.Start)) return
        if (v.page == TestPage.QUIT && action == TestAction.Later) return save(stamp(value), home(), false)
        if (v.page == TestPage.QUIT && action == TestAction.Confirm) return
        val next = v.act(action, now, city(), { bank(it, city()) })
        when {
            v.page == TestPage.REVIEW && next.page == TestPage.RESULT -> show(refreshResult(next, ledger, day))
            v.running && next.result != null -> finish(value, next)
            v.running && !next.running -> save(value.copy(ledger = ledger.copy(draft = null)), home(), true,
                next.notice.ifEmpty { "已放弃自测，本卷不计分。" })
            next.running && !v.running -> {
                if (ledger.high == Long.MAX_VALUE) return show(v.copy(notice = "卷号已用尽，请更新应用。"))
                val id = ledger.high + 1
                val first = next.draft(id, bank(day, next.region))
                save(value.copy(ledger = ledger.copy(high = id, draft = first)), next, false)
            }
            next.running && (next.answers != v.answers || next.index != v.index) -> {
                val update = next.draft(requireNotNull(draft).paper.id, bank(day, next.region))
                save(value.copy(ledger = ledger.copy(draft = update)), next, false)
            }
            else -> show(next)
        }
    }
}
