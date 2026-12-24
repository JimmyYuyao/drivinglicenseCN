package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.datetime.DateTime
import com.tencent.kuikly.core.directives.vbind
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.pager.Pager
import com.tencent.kuikly.core.reactive.handler.observable
import com.tencent.kuikly.core.timer.clearTimeout
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

internal class Palette(night: Boolean) {
    val paper = if (night) Color(0xFF0A1832) else Color.WHITE
    val sky = Color(if (night) 0xFF081D48 else 0xFFA9DFFF)
    val ink = Color(if (night) 0xFFF4F8FF else 0xFF102B4F)
    val muted = Color(if (night) 0xFFB6C8E6 else 0xFF51657E)
    val accent = Color(if (night) 0xFF225AD5 else 0xFF155BD7)
    val tile = Color(if (night) 0xFF16294C else 0xFFF4F8FF)
    val edge = Color(if (night) 0xFF3A547D else 0xFFD2DEEF)
    val radio = Color(if (night) 0xFFB4C9F2 else 0xFF8299B9)
    val rim = Color(if (night) 0xFF74BFFF else 0xFF155BD7)
    val amber = Color(if (night) 0xFFFFC25B else 0xFFED9C23)
    val success = Color(if (night) 0xFF80EBC3 else 0xFF096647)
    val answerPaper = Color(if (night) 0xFF103531 else 0xFFEDFAF4)
}

private val dayColors = Palette(false)
private val nightColors = Palette(true)

@Page("StudyHome", supportInLocal = true)
internal class StudyHomePage : Pager() {
    internal var state by observable(StudyState())
        private set
    internal val colors get() = if (state.night) nightColors else dayColors
    internal var scoreOffset = 0f
    internal var loaded by observable("")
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
        val active = state.canGoBack || exam.active || review.active || practice.screen != Screen.HOME
        if (active == listening) return
        listening = active
        if (active) getBackPressHandler().addCallback(backCallback)
        else getBackPressHandler().removeCallback(backCallback)
    }

    private fun renderPractice(next: PracticeView) {
        if (!exam.active && next.screen == Screen.QUESTION && next.round != null && next.round?.region != state.region) {
            state = state.select(next.round?.region)
        }
        practice = next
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

    internal fun practiceAction(action: PracticeFlow.() -> Unit) {
        if (exam.active) return
        update { this }
        flow.action()
    }
    internal fun reviewAction(token: Long, change: ReviewSession.(ReviewCatalog) -> ReviewSession) {
        update { this }
        if (exam.active || review.epoch != token || practice.screen != Screen.HOME || state.group != null) return
        val source = catalog
        review = review.change(source).normalize(source)
        syncBack()
    }

    internal fun testAction(token: Long, action: TestAction) {
        if (!::tests.isInitialized || token != exam.epoch) return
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
                state = state.refresh(ChinaDate.today(DateTime.currentTimestamp()))
                flow.refresh()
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
                exam.active -> testAction(exam.epoch, TestAction.Back)
                practice.screen != Screen.HOME -> flow.back()
                review.active -> reviewAction(review.epoch) { back() }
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
                exam = it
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
        state = state.refresh(ChinaDate.today(now)).action()
        if (::tests.isInitialized && exam.active && !exam.running) tests.act(exam.epoch, TestAction.Tick)
        scheduleClock()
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
                if (page.exam.active) {
                    listOf(page.pageData.pageViewWidth, page.exam.epoch, page.exam.notice, current.snapshot, current.region, view.problem,
                        if (page.exam.page == TestPage.HISTORY) view.progress?.ledger?.scores else null)
                } else if (view.screen == Screen.HOME && page.review.active) {
                    listOf(page.pageData.pageViewWidth, page.review.epoch, page.review.sheet, current.snapshot,
                        if (page.review.fromBook) view.ready to view.progress?.ledger?.records else null)
                } else {
                    listOf(page.pageData.pageViewWidth, current.group, current.category, current.page, current.selected,
                        current.enlarged, view.screen, view.epoch, view.ref, view.problem, view.notice,
                        if (view.screen == Screen.HOME) null else current.snapshot,
                        if (view.screen == Screen.QUESTION) view.round?.queue else null,
                        if (view.feedback != null || view.screen == Screen.SETUP || view.screen == Screen.REPLACE)
                            view.progress?.ledger?.records else null)
                }
            }) {
                val width = page.pageData.pageViewWidth.coerceIn(280f, 540f)
                val inset = if (width < 360f) 20f else 24f
                if (page.exam.active) selfTestScreen(page, width, inset)
                else if (page.practice.screen != Screen.HOME) practiceScreen(page, width, inset)
                else if (page.review.active) reviewScreen(page, width, inset)
                else if (page.state.group == null) home(page, width, inset)
                else bankScreen(page, width, inset)
            }
        }
    }

    private companion object {
        private fun ViewContainer<*, *>.home(page: StudyHomePage, width: Float, inset: Float) {
            Scroller {
                attr { flex(1f) }
                View {
                    attr { width(width); alignSelfCenter() }
                    cover(page, width, inset)
                    View {
                        attr {
                            backgroundColor(page.colors.paper)
                            marginTop(-16f)
                            borderRadius(16f)
                            padding(inset)
                        }
                        Text {
                            attr {
                                text(page.state.regionPrompt)
                                accessibility(page.state.regionPrompt)
                                color(page.colors.ink)
                                fontSize(if (width < 360f) 23f else 25f)
                                fontWeightBold()
                            }
                        }
                        View {
                            attr { flexDirectionRow(); marginTop(18f) }
                            cityButton(page, ExamRegion.NANJING)
                            cityButton(page, ExamRegion.KUNSHAN)
                        }
                        practiceEntry(page)
                        scoreEntry(page)
                        bankDirectory(page)
                    }
                }
            }
        }

        private fun ViewContainer<*, *>.cover(page: StudyHomePage, width: Float, inset: Float) {
            View {
                attr { height(width * 1008f / 1561f); backgroundColor(page.colors.sky) }
                Image {
                    attr {
                        absolutePositionAllZero()
                        src(page.state.cover)
                        resizeContain()
                    }
                }
                Text {
                    attr {
                        text(page.state.title)
                        accessibility(page.state.title)
                        marginLeft(inset)
                        marginTop(width * 0.048f)
                        fontSize((width * 0.11f).coerceIn(34f, 46f))
                        fontWeightExtraBold()
                        color(page.colors.ink)
                    }
                }
                Text {
                    attr {
                        text(page.state.license)
                        accessibility(page.state.license)
                        marginLeft(inset + 1f)
                        marginTop(3f)
                        fontSize(if (width < 360f) 14f else 16f)
                        fontWeightSemiBold()
                        color(page.colors.ink)
                    }
                }
            }
        }

        private fun ViewContainer<*, *>.cityButton(page: StudyHomePage, city: ExamRegion) {
            View {
                attr {
                    val selected = page.state.region == city
                    val palette = page.colors
                    flex(1f)
                    if (city == ExamRegion.KUNSHAN) marginLeft(12f)
                    height(70f)
                    borderRadius(16f)
                    paddingLeft(18f)
                    paddingRight(16f)
                    flexDirectionRow()
                    alignItemsCenter()
                    justifyContentSpaceBetween()
                    backgroundColor(if (selected) palette.accent else palette.tile)
                    border(Border(1.5f, BorderStyle.SOLID, if (selected) palette.rim else palette.edge))
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility(city.label + if (selected) "，已选中" else "，未选中")
                }
                event { click { page.update { select(city) } } }
                Text {
                    attr {
                        text(city.label)
                        fontSize(20f)
                        fontWeightBold()
                        color(if (page.state.region == city) Color.WHITE else page.colors.ink)
                    }
                }
                View {
                    attr {
                        val selected = page.state.region == city
                        size(21f, 21f)
                        borderRadius(11f)
                        allCenter()
                        border(Border(1.6f, BorderStyle.SOLID, if (selected) Color.WHITE else page.colors.radio))
                        backgroundColor(if (selected) Color.WHITE else page.colors.tile)
                    }
                    Text {
                        attr {
                            text(if (page.state.region == city) "✓" else "")
                            fontSize(15f)
                            fontWeightBold()
                            color(page.colors.accent)
                        }
                    }
                }
            }
        }
    }
}
