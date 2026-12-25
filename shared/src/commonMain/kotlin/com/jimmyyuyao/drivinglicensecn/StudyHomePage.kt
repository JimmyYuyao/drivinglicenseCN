package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.datetime.DateTime
import com.tencent.kuikly.core.directives.vbind
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.pager.Pager
import com.tencent.kuikly.core.reactive.handler.observable
import com.tencent.kuikly.core.timer.clearTimeout
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

internal class Palette(night: Boolean) {
    val paper = if (night) Color(0xFF10292E) else Color.WHITE
    val sky = paper
    val ink = Color(if (night) 0xFFEFFCF7 else 0xFF123831)
    val muted = Color(if (night) 0xFFB2CCC8 else 0xFF506A66)
    val accent = Color(if (night) 0xFF73E3C2 else 0xFF006B57)
    val onAccent = if (night) Color(0xFF07382F) else Color.WHITE
    val tile = Color(if (night) 0xFF234349 else 0xFFF3F7F5)
    val edge = Color(if (night) 0xFF355659 else 0xFFD7E6DF)
    val radio = muted
    val rim = accent
    val amber = Color(if (night) 0xFFFFC25B else 0xFFED9C23)
    val success = accent
    val answerPaper = Color(if (night) 0xFF17493F else 0xFFDEF5EB)
    val error = Color(if (night) 0xFFFFAD91 else 0xFFAD3C25)
    val errorPaper = Color(if (night) 0xFF492E29 else 0xFFFFF0E7)
    val blue = Color(if (night) 0xFF1B394C else 0xFFE2F2FA)
    val gold = Color(if (night) 0xFF43372B else 0xFFFFF2DC)
    val lake = Color(if (night) 0xFF05273A else 0xFFD0F4EA)
}

private val dayColors = Palette(false)
private val nightColors = Palette(true)

@Page("StudyHome", supportInLocal = true)
internal class StudyHomePage : Pager() {
    internal var state by observable(StudyState())
        private set
    internal val largeType get() = pageData.params.optBoolean("largeType")
    internal val colors get() = if (state.night) nightColors else dayColors
    internal val reviewOffsets = ReviewOffsets()
    // Keep the result screen as the only source of truth until the new round is confirmed.
    internal var retry by observable<RetryPreview?>(null)
        private set
    internal val resultScroll = ResultScroll()

    internal fun currentRetryPlan() = practice.retryPlan(exam, state.snapshot, state.region)

    internal fun openRetry(plan: RetryPlan) {
        if (retry != null || !practice.ready) return
        val before = practice.progress
        update { this }
        if (before != practice.progress || currentRetryPlan() != plan || plan.positions.isEmpty()) return
        retry = RetryPreview(plan, if (plan.batches.size == 1) 0 else null)
    }

    internal fun closeRetry(shown: RetryPreview) {
        if (shown === retry && practice.ready) retry = null
    }

    internal fun pickRetry(shown: RetryPreview, batch: Int?) {
        if (shown !== retry || !practice.ready) return
        update { this }
        if (shown !== retry || currentRetryPlan() != shown.plan) return
        if (batch == null || batch in shown.plan.batches.indices) retry = shown.copy(batch = batch, notice = "")
    }

    internal fun confirmRetry(shown: RetryPreview) {
        val batch = shown.batch ?: return
        if (shown !== retry || !practice.ready) return
        val before = practice.progress
        update { this }
        if (shown !== retry || !practice.ready) return
        if (before != practice.progress || currentRetryPlan() != shown.plan ||
            !flow.startRetry(shown.plan, batch, state.region)) {
            if (retry === shown) retry = shown.copy(notice = practice.notice.ifBlank { "请重新核对后再开始。" })
        }
    }

    internal var compare by observable(ComparisonSession())
        private set
    internal val comparisonOffsets = ComparisonOffsets()
    internal val comparisonCatalog get() = ComparisonCatalog(state.snapshot, state.region)
    internal var hiddenPreview by observable("")
    internal var homeGeneration = 0L
    internal var homeOffset = 0f
    internal var scoreOffset = 0f
    internal val bankOffsets = BankOffsets()
    internal var bankKeyboardHeight by observable(0f)
    internal var bankInputGeneration by observable(0L)
    internal val bankEditor = BankEditor(this)
    internal val onBankLanding get() = state.bankLanding && !compare.active && !review.active &&
        !exam.active && practice.screen == Screen.HOME
    internal var bankImageEpoch = 0L
    internal var loaded by observable(0L)
    private var timer: String? = null
    private var storageTimer: String? = null
    private var listening = false
    private var clockTimer: String? = null
    private var visible = false
    internal var exam by observable(SelfTestSession())
        private set
    internal var remaining by observable(0)
        private set
    private lateinit var tests: TestFlow
    internal var practice by observable(PracticeView())
        private set
    internal var review by observable(ReviewSession())
        private set
    internal val catalog get() = ReviewCatalog(state.snapshot, practice.progress.takeUnless { practice.problem })
    internal lateinit var flow: PracticeFlow
        private set

    override fun createExternalModules(): Map<String, Module> =
        super.createExternalModules().orEmpty() + (PracticeModule.NAME to PracticeModule())

    private fun syncBack() {
        if (!onBankLanding) bankEditor.release()
        val active = state.canGoBack || compare.active || exam.active || review.active || practice.screen != Screen.HOME
        if (active == listening) return
        listening = active
        if (active) getBackPressHandler().addCallback(backCallback)
        else getBackPressHandler().removeCallback(backCallback)
    }

    private fun renderPractice(next: PracticeView) {
        if (!exam.active && next.screen == Screen.QUESTION && next.round != null && next.round?.region != state.region) {
            state = state.select(next.round?.region)
        }
        if (practice.result != null && next.result == null) resultScroll.clear()
        practice = next
        if (next.problem || (next.screen != Screen.RESULT && exam.page != TestPage.RESULT)) retry = null
        if (next.ready) scheduleClock()
        if (review.active) {
            review = when {
                next.screen == Screen.QUESTION -> review.close()
                next.screen == Screen.HOME -> review.normalize(catalog)
                else -> review
            }
        }
        if (!next.busy) {
            storageTimer?.let { clearTimeout(it) }
            storageTimer = null
        } else if (storageTimer == null) {
            storageTimer = setTimeout(8000) {
                storageTimer = null
                flow.timeout()
            }
        }
        syncBack()
    }

    internal fun compareAction(token: Long, change: ComparisonSession.(ComparisonCatalog) -> ComparisonSession) {
        if (compare.epoch != token || exam.active || review.active || practice.screen != Screen.HOME ||
            state.group != null || state.searching || state.choosingCity) return
        update { this }
        if (token != compare.epoch || exam.active || practice.screen != Screen.HOME) return
        val source = comparisonCatalog
        val next = compare.change(source).normalize(source)
        if (onBankLanding && next.active) bankEditor.release()
        compare = next
        syncBack()
    }

    internal fun practiceAction(action: PracticeFlow.() -> Unit) {
        if (compare.active || exam.active || retry != null) return
        update { this }
        flow.action()
    }
    internal fun reviewAction(token: Long, change: ReviewSession.(ReviewCatalog) -> ReviewSession) {
        update { this }
        if (compare.active || exam.active || review.epoch != token || practice.screen != Screen.HOME || state.group != null) return
        val source = catalog
        review = review.change(source).normalize(source)
        syncBack()
    }

    internal fun testAction(token: Long, action: TestAction) {
        if (compare.active || retry != null || !::tests.isInitialized || token != exam.epoch) return
        if (!exam.active && (practice.screen != Screen.HOME || review.active || state.group != null)) return
        if (practice.problem && action == TestAction.Back) return tests.leaveAfterFailure()
        state = state.refresh(ChinaDate.today(DateTime.currentTimestamp()))
        if (practice.ready && (action == TestAction.History || action is TestAction.ScoresBy)) scoreOffset = 0f
        tests.act(token, action)
        flow.refresh()
    }

    private fun scheduleClock() {
        val draft = practice.progress?.ledger?.draft
        if (draft == null) {
            stopClock()
            remaining = 0
            return
        }
        val millis = draft.paper.deadline - DateTime.currentTimestamp()
        remaining = ((millis + 999) / 1000).coerceIn(0, draft.paper.mode.seconds.toLong()).toInt()
        if (!visible || clockTimer != null || remaining == 0) return
        val delay = (millis - (remaining - 1) * 1000L).coerceIn(1L, 1000L)
        clockTimer = setTimeout(delay.toInt()) {
            clockTimer = null
            if (visible) {
                val refreshed = state.refresh(ChinaDate.today(DateTime.currentTimestamp()))
                if (refreshed !== state) update { this } else flow.refresh()
                scheduleClock()
            }
        }
    }

    private fun stopClock() {
        clockTimer?.let { clearTimeout(it) }
        clockTimer = null
    }

    private val backCallback = object : BackPressCallback() {
        override fun handleOnBackPressed() {
            when {
                retry != null -> retry?.let { closeRetry(it) }
                exam.active -> testAction(exam.epoch, TestAction.Back)
                practice.screen != Screen.HOME -> flow.back()
                compare.active -> compareAction(compare.epoch) { back() }
                review.active -> reviewAction(review.epoch) { back() }
                onBankLanding && bankKeyboardHeight > 0f -> bankEditor.dismiss()
                onBankLanding && state.searching -> bankEditor.replace("")
                else -> update { back() }
            }
        }
    }

    override fun created() {
        super.created()
        val files = pageData.params.optString("bankFiles").split('|').toSet()
        val library = runCatching {
            BankIndex.load(PublishedBank.version, PublishedBank.asOf, PublishedBank.items)
        }.getOrDefault(BankIndex.unavailable)
        state = StudyState(
            night = pageData.params.optBoolean("isNightMode"),
            bank = library,
            day = ChinaDate.today(DateTime.currentTimestamp()),
            missing = library.missingAssets(files),
        )
        val store = getModule<PracticeModule>(PracticeModule.NAME)
        if (store != null) {
            flow = PracticeFlow(store, PublishedBank.version, { state.snapshotFor(it) }, ::renderPractice)
            tests = TestFlow(flow, { DateTime.currentTimestamp() },
                { day, region -> state.snapshotOn(day, region) }, { state.region }, { state = state.select(it) }) {
                if (exam.result != null && it.result == null) resultScroll.clear()
                exam = it
                if (it.page != TestPage.RESULT && practice.screen != Screen.RESULT) retry = null
                syncBack()
            }
            renderPractice(practice)
            flow.load()
        } else {
            practice = PracticeView(busy = false, notice = "当前设备无法保存练习，请先查阅题库。")
        }
        scheduleRefresh()
    }

    internal fun update(action: StudyState.() -> StudyState) {
        val now = DateTime.currentTimestamp()
        val next = state.refresh(ChinaDate.today(now)).action()
        if (state.bankLanding && !next.bankLanding) bankEditor.release()
        if (bankOffsets.navigate(state, next)) bankImageEpoch++
        state = next
        if (::tests.isInitialized && exam.active && !exam.running) tests.act(exam.epoch, TestAction.Tick)
        scheduleClock()
        if (compare.active) compare = compare.normalize(comparisonCatalog)
        if (review.active && practice.screen == Screen.HOME) review = review.normalize(catalog)
        syncBack()
        if (::flow.isInitialized) flow.refresh()
    }

    private fun stopRefresh() {
        timer?.let { clearTimeout(it) }
        timer = null
    }

    private fun scheduleRefresh() {
        stopRefresh()
        // 北京时间零点立即刷新。手动调时后，即使没有交互也会在一分钟内复核。
        val delay = ChinaDate.untilMidnight(DateTime.currentTimestamp()).coerceAtMost(60_000)
        timer = setTimeout(delay) {
            timer = null
            update { this }
            scheduleRefresh()
        }
    }

    override fun pageDidAppear() {
        super.pageDidAppear()
        visible = true
        update { this }
        scheduleRefresh()
    }

    override fun pageDidDisappear() {
        visible = false
        stopClock()
        stopRefresh()
        super.pageDidDisappear()
    }

    override fun pageWillDestroy() {
        visible = false
        bankEditor.release()
        homeGeneration++
        bankImageEpoch++
        stopClock()
        stopRefresh()
        storageTimer?.let { clearTimeout(it) }
        if (::flow.isInitialized) flow.destroy()
        super.pageWillDestroy()
    }

    override fun themeDidChanged(data: JSONObject) {
        update { withAppearance(data.optBoolean("isNightMode")) }
    }

    override fun body(): ViewBuilder {
        val page = this
        return {
            attr { backgroundColor(page.colors.paper) }
            vbind({
                val current = page.state
                val view = page.practice
                // A late storage acknowledgement must not reset the scroll position of a recall card.
                if (page.exam.page == TestPage.RESULT || view.screen == Screen.RESULT) {
                    listOf(page.pageData.pageViewWidth, current.snapshot, current.region, page.retry,
                        page.exam.epoch, page.exam.notice, view.screen, view.epoch, view.notice,
                        view.ready, view.problem, view.progress)
                } else if (page.exam.active) {
                    listOf(page.pageData.pageViewWidth, page.exam.epoch, page.exam.notice, current.snapshot, current.region, view.problem,
                        if (page.exam.page == TestPage.REVIEW) view.ready else null,
                        if (page.exam.page == TestPage.HISTORY) view.progress?.ledger?.scores else null)
                } else if (view.screen == Screen.HOME && page.compare.active) {
                    listOf(page.pageData.pageViewWidth, current.snapshot, current.region, page.compare.epoch, current.night)
                } else if (view.screen == Screen.HOME && page.review.active) {
                    listOf(page.pageData.pageViewWidth, page.review.epoch, page.review.sheet, current.snapshot,
                        if (page.review.fromBook) view.ready to view.progress?.ledger?.records else null)
                } else if (view.screen == Screen.HOME && current.bankLanding) {
                    // Only the result pane changes while typing. Never remount a native editor on a clock tick,
                    // a page change, a storage acknowledgement or a new input composition.
                    listOf("bank", page.pageData.pageViewWidth, current.region)
                } else {
                    listOf(page.pageData.pageViewWidth, current.directory, current.choosingCity, current.group, current.category, current.page, current.selected,
                        current.enlarged, view.screen, view.epoch, view.ref, view.problem, view.notice,
                        if (view.screen == Screen.HOME) null else current.snapshot,
                        if (view.screen == Screen.QUESTION) view.round?.queue else null,
                        if (view.feedback != null || view.screen == Screen.SETUP || view.screen == Screen.REPLACE)
                            view.progress?.ledger?.records else null)
                }
            }) {
                val width = page.pageData.pageViewWidth.coerceIn(280f, 540f)
                val inset = if (width < 360f) 13f else 18f
                // Kuikly can render the new screen before the preview observable is cleared.
                // A preview belongs exclusively to its original result screen.
                val preview = page.retry?.takeIf {
                    !page.practice.problem && when (it.plan.origin) {
                        MistakeOrigin.TEST -> page.exam.page == TestPage.RESULT
                        else -> page.practice.screen == Screen.RESULT
                    }
                }
                if (preview != null) retryPreview(page, preview, width, inset)
                else if (page.exam.active) selfTestScreen(page, width, inset)
                else if (page.practice.screen != Screen.HOME) practiceScreen(page, width, inset)
                else if (page.compare.active) comparisonScreen(page, width, inset)
                else if (page.review.active) reviewScreen(page, width, inset)
                else if (page.state.group == null && page.state.selected == null) studyDashboard(page, width, inset)
                else bankScreen(page, width, inset)
            }
        }
    }

}
