package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.ReviewCatalog
import com.jimmyyuyao.drivinglicensecn.domain.recall.ReviewSession
import kotlin.test.*

class PracticeFlowTest {
    /** 文件落盘、回执到达可独立控制，便于复现进程切换和回执丢失。 */
    private class Disk : PracticeStore {
        var files = Slots()
        var fail = false
        var delay = false
        var writes = 0
        private val replies = mutableListOf<() -> Unit>()

        private fun respond(done: (Slots?) -> Unit) {
            val reply = if (fail) null else files
            if (delay) replies.add { done(reply) } else done(reply)
        }

        override fun read(done: (Slots?) -> Unit) = respond(done)

        override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) {
            writes++
            if (!fail && expected == files) {
                files = if (slot == 0) files.copy(a = content) else files.copy(b = content)
            }
            respond(done)
        }

        fun takeReply(): () -> Unit = replies.removeAt(0)
    }

    private val disk = Disk()
    private val first = BankItem(
        "X001", 1, ContentScope.NATIONAL, "管理", "仅反馈可见的考点", "测试陈述",
        listOf(BankOption("a", "正确", "陈述有误"), BankOption("b", "错误", null)),
        "b", "判断依据", "测试条文", "2026-12-23", "2026-12-23", null, null, null,
    )
    private val second = first.copy(id = "X002")
    private val local = first.copy(id = "NJ001", scope = ContentScope.NANJING)
    private val figure = first.copy(media = "assets://bank/X001.png", alt = "示意场景")
    private val tomorrow = "2026-12-24"
    private var today = "2026-12-23"
    private var missing = emptySet<String>()
    private var version = "20261223.2"
    private var rows = listOf(first)

    private fun snapshot(region: ExamRegion?) =
        BankIndex.load(version, first.reviewed, rows).query(today, region, missing)

    private fun open(): PracticeFlow = PracticeFlow(disk, version, ::snapshot) {}.apply { load() }

    private fun PracticeFlow.begin(
        region: ExamRegion? = null,
        filter: Filter = Filter(),
        mode: Mode = Mode.NEW,
    ) {
        setup(mode)
        configure(filter, mode)
        start(region)
    }

    private fun PracticeFlow.answer(id: String = "a") {
        select(view.epoch, id)
        submit(view.epoch)
    }

    private fun PracticeFlow.next() = advance(view.epoch)
    private fun PracticeFlow.loadFigure() = image(view.epoch, assertNotNull(view.ref))

    @Test fun pendingReadAndReadErrorDoNotCreateAnEmptyProgressRecord() {
        disk.delay = true
        val flow = open()
        assertTrue(flow.view.busy)
        assertNull(flow.view.progress)
        flow.begin()
        assertEquals(Screen.HOME, flow.view.screen)
        flow.timeout()
        assertTrue(flow.view.problem)
        disk.delay = false
        disk.fail = true
        flow.load()
        disk.takeReply().invoke()
        assertTrue(flow.view.problem)
        assertNull(flow.view.progress)
        flow.setup()
        flow.setupFromMistakes(Filter(ContentScope.NANJING))
        flow.resume()
        assertEquals(Screen.HOME, flow.view.screen)
        assertFalse(flow.view.fromMistakes)
        assertEquals(0, disk.writes)
        disk.fail = false
        flow.load()
        assertTrue(flow.view.ready)
        assertEquals(Practice(version), flow.view.progress)
    }

    @Test fun crossCityDashboardCountsOnlyConfirmedLocalAttemptsEvenAfterTimeout() {
        val nj = ExamRegion.NANJING
        val state = StudyState(region = nj, bank = BankIndex.load(version, first.reviewed, listOf(first, local)), day = today)
        rows = listOf(first, local)
        val flow = open()
        flow.begin(nj, Filter(ContentScope.NANJING))
        disk.delay = true
        flow.select(flow.view.epoch, "b")
        flow.answer("a")
        val old = disk.takeReply()
        assertTrue(flow.view.busy)
        assertFalse(flow.view.canSubmit)
        assertNull(flow.view.feedback)
        assertEquals(HomeTask.WAIT, state.homeTask(flow.view, 0))
        flow.timeout()
        assertTrue(flow.view.problem)
        assertNull(flow.view.feedback)
        disk.delay = false
        flow.load()
        old()
        assertEquals("a", flow.view.feedback?.option)
        assertEquals(false, flow.view.feedback?.correct)
        flow.back()
        val progress = assertNotNull(flow.view.confirmedFor(version))
        assertEquals(1L, progress.serial)
        assertEquals(listOf(local.id), progress.mistakes(state.snapshot).map { it.item.id })
        val away = state.select(ExamRegion.KUNSHAN).withAppearance(true)
        assertTrue(progress.mistakes(away.snapshot).isEmpty())
        assertFalse(away.snapshot.items.any { progress.matches(it) != null })
        assertEquals(HomeTask.RESUME_PRACTICE, away.homeTask(flow.view, 0))
        assertEquals(nj, progress.round?.region)
        assertEquals(2, disk.writes)
    }

    @Test fun changingChoicesIsTemporaryUntilExplicitlySubmitted() {
        val flow = open()
        flow.begin()
        val opened = flow.view
        assertFalse(opened.canSubmit)
        flow.select(opened.epoch, "x")
        flow.submit(opened.epoch)
        flow.details(opened.epoch)
        assertEquals(opened, flow.view)
        flow.select(opened.epoch, "a")
        assertTrue(flow.view.canSubmit)
        flow.select(opened.epoch, "b")
        flow.refresh()
        assertEquals("b", flow.view.choice)
        assertEquals(1, disk.writes)
        flow.back()
        assertNull(flow.view.choice)
        assertEquals(0L, flow.view.progress!!.serial)
        flow.resume()
        flow.select(opened.epoch, "a")
        assertNull(flow.view.choice)
        flow.select(flow.view.epoch, "a")
        flow.answer("b")
        assertTrue(flow.view.feedback!!.correct)
        assertEquals("b", flow.view.feedback!!.option)
        assertEquals(1L, flow.view.progress!!.serial)
    }

    @Test fun imagesMustBelongToTheCurrentQuestionAndZoomReturnsToTheDraft() {
        rows = listOf(figure, second.copy(media = "assets://bank/X002.png", alt = "第二张图"))
        val flow = open()
        flow.begin()
        val entry = flow.view
        flow.image(entry.epoch, flow.view.round!!.queue[1])
        flow.answer()
        assertEquals(entry, flow.view)
        flow.loadFigure()
        flow.select(entry.epoch, "a")
        flow.zoom(entry.epoch)
        assertTrue(flow.view.zoom)
        flow.answer("b")
        flow.back()
        assertFalse(flow.view.zoom)
        assertEquals("a", flow.view.choice)
        flow.submit(flow.view.epoch)
        val submitted = flow.view
        flow.loadFigure()
        flow.details(submitted.epoch)
        flow.zoom(submitted.epoch)
        flow.back()
        assertEquals(submitted.feedback, flow.view.feedback)
        assertTrue(flow.view.details)
        flow.next()
        flow.image(entry.epoch, entry.ref!!)
        flow.image(flow.view.epoch, entry.ref!!)
        flow.answer()
        assertFalse(flow.view.loaded)
        assertFalse(flow.view.details)
        assertNull(flow.view.choice)
        assertEquals(1L, flow.view.progress!!.serial)
    }

    @Test fun feedbackIsLockedAndHiddenUntilTheUserExplicitlyResumes() {
        rows = listOf(first, second)
        val flow = open()
        flow.begin(ExamRegion.NANJING)
        val draft = flow.view
        flow.answer()
        val locked = flow.view
        flow.answer("b")
        flow.advance(draft.epoch)
        assertEquals(locked, flow.view)
        flow.back()
        assertNull(flow.view.feedback)
        flow.details(flow.view.epoch)
        assertFalse(flow.view.details)
        val restarted = open()
        assertEquals(Screen.HOME, restarted.view.screen)
        assertNull(restarted.view.ref)
        assertNull(restarted.view.feedback)
        assertEquals(ExamRegion.NANJING, restarted.view.round!!.region)
        restarted.resume()
        assertEquals(locked.feedback, restarted.view.feedback)
        assertEquals(locked.ref, restarted.view.ref)
        assertFalse(restarted.view.canSubmit)
        val epoch = restarted.view.epoch
        restarted.advance(epoch)
        restarted.advance(epoch)
        restarted.submit(epoch)
        assertEquals("X002", restarted.view.ref!!.id)
        assertEquals(1L, restarted.view.progress!!.serial)
        val again = open()
        again.resume()
        assertEquals(restarted.view.round, again.view.round)
        assertNull(again.view.choice)
        assertNull(again.view.feedback)
    }

    @Test fun repeatingTheSameQuestionClearsFeedbackAndRestoresTheLastCorrectedAnswer() {
        rows = listOf(figure)
        val flow = open()
        flow.begin()
        flow.loadFigure()
        flow.answer()
        val oldEpoch = flow.view.epoch
        flow.details(oldEpoch)
        assertTrue(flow.view.details)
        flow.next()
        flow.begin(mode = Mode.REVIEW)
        assertEquals(Screen.QUESTION, flow.view.screen)
        flow.image(oldEpoch, flow.view.ref!!)
        flow.select(oldEpoch, "a")
        flow.details(oldEpoch)
        assertFalse(flow.view.loaded || flow.view.details || flow.view.canSubmit)
        assertNull(flow.view.choice)
        assertNull(flow.view.feedback)
        assertNull(flow.view.result)
        assertNull(flow.view.review)
        flow.loadFigure()
        flow.answer("b")
        assertTrue(flow.view.progress!!.candidates(snapshot(null), Filter(), Mode.REVIEW).isEmpty())
        val resumed = open()
        resumed.resume()
        assertTrue(resumed.view.feedback!!.correct)
        assertEquals(2L, resumed.view.progress!!.serial)
        resumed.next()
        assertEquals(100, resumed.view.result!!.percent)
        assertNull(open().view.round)
    }

    @Test fun wrongAnswerReviewIsReadOnlyAndLimitedToThisRound() {
        rows = listOf(first, second)
        val flow = open()
        flow.begin()
        flow.answer()
        flow.next()
        flow.answer("b")
        flow.next()
        val result = flow.view.result!!
        assertEquals(50, result.percent)
        val wrong = result.answers.first()
        val writes = disk.writes
        flow.review(result.answers.last())
        flow.review(wrong.copy(serial = 99L))
        assertEquals(Screen.RESULT, flow.view.screen)
        flow.review(wrong)
        assertEquals(Screen.REVIEW, flow.view.screen)
        assertEquals(wrong, flow.view.feedback)
        flow.answer("b")
        flow.next()
        flow.details(flow.view.epoch)
        flow.back()
        assertEquals(result, flow.view.result)
        assertEquals(Screen.RESULT, flow.view.screen)
        flow.back()
        assertEquals(Screen.HOME, flow.view.screen)
        assertNull(flow.view.review)
        assertNull(flow.view.result)
        assertEquals(writes, disk.writes)
    }

    @Test fun randomQueueSurvivesReentryWithoutRebuildingOrRememberingDrafts() {
        rows = (101..117).map { first.copy(id = "X$it") }
        val flow = open()
        flow.begin(mode = Mode.RANDOM)
        val queue = flow.view.round!!.queue
        assertEquals(10, queue.toSet().size)
        flow.answer()
        flow.next()
        flow.select(flow.view.epoch, "b")
        flow.destroy()
        val resumed = open()
        resumed.resume()
        assertEquals(queue, resumed.view.round!!.queue)
        assertNull(resumed.view.round!!.region)
        assertEquals(queue[1], resumed.view.ref)
        assertNull(resumed.view.choice)
        assertNull(resumed.view.feedback)
        assertEquals(1L, resumed.view.progress!!.serial)
    }

    @Test fun mistakeBookUsesTheMostRecentTenAcrossTheWholeFilter() {
        val filter = Filter(ContentScope.NATIONAL, "管理")
        rows = (101..112).map { first.copy(id = "X$it") } + second.copy(category = "通行")
        val flow = open()
        for (count in listOf(10, 2)) {
            flow.begin(filter = filter)
            repeat(count) {
                flow.answer()
                flow.next()
            }
        }
        // A more recent mistake in another category must not displace a selected item.
        flow.begin()
        flow.answer()
        flow.next()
        flow.back()
        val saved = disk.files
        flow.setupFromMistakes(filter)
        assertEquals(Screen.SETUP, flow.view.screen)
        assertTrue(flow.view.fromMistakes)
        assertEquals(Mode.REVIEW, flow.view.mode)
        assertEquals(filter, flow.view.filter)
        assertEquals(saved, disk.files)
        flow.start(null)
        val round = assertNotNull(flow.view.round)
        assertEquals((112 downTo 103).map { "X$it" }, round.queue.map { it.id })
        assertEquals(Mode.REVIEW, round.mode)
        assertEquals(filter, round.filter)
        assertEquals(Screen.QUESTION, flow.view.screen)
        assertFalse(flow.view.fromMistakes)
        assertNull(flow.view.feedback)
        assertNull(flow.view.choice)
        flow.setupFromMistakes(Filter())
        assertEquals(Screen.QUESTION, flow.view.screen)
        assertEquals(round, open().view.round)
    }

    @Test fun focusOpensScopedSetupWithoutWritingOrReplacingAnExistingRound() {
        rows = listOf(first, second, local)
        val city = ExamRegion.NANJING
        val flow = open()
        flow.begin(city)
        repeat(3) {
            flow.answer()
            if (it < 2) flow.next()
        }
        flow.back()
        val before = disk.files
        val writes = disk.writes
        val source = ReviewCatalog(snapshot(city), flow.view.progress)
        val directory = ReviewSession().list(Filter(origin = MistakeOrigin.PRACTICE), false)
        val focus = assertNotNull(source.focus(directory, city))
        flow.setupFromMistakes(focus.filter)
        assertEquals(Mode.REVIEW, flow.view.mode)
        assertEquals(Filter(ContentScope.NATIONAL, "管理", MistakeOrigin.PRACTICE), flow.view.filter)
        flow.start(city)
        assertEquals(Screen.REPLACE, flow.view.screen)
        flow.back()
        flow.back()
        assertEquals(Screen.HOME, flow.view.screen)
        assertEquals(writes, disk.writes)
        assertEquals(before, disk.files)
        flow.setupFromMistakes(focus.filter)
        flow.start(city)
        flow.start(city, confirm = true)
        assertEquals(focus.refs, flow.view.round?.queue)
        assertEquals(writes + 1, disk.writes)
    }

    @Test fun cancellingReplacementFromTheBookPreservesItsFilterAndOriginalRound() {
        rows = listOf(first, local)
        val flow = open()
        val filter = Filter(ContentScope.NANJING)
        flow.begin(ExamRegion.NANJING, filter)
        flow.answer()
        flow.next()
        flow.begin()
        flow.answer()
        flow.back()
        val original = flow.view.round
        val saved = disk.files
        flow.setupFromMistakes(filter)
        flow.start(ExamRegion.NANJING)
        assertEquals(Screen.REPLACE, flow.view.screen)
        assertTrue(flow.view.fromMistakes)
        flow.back()
        assertEquals(Screen.SETUP, flow.view.screen)
        assertTrue(flow.view.fromMistakes)
        assertEquals(filter, flow.view.filter)
        flow.back()
        assertEquals(Screen.HOME, flow.view.screen)
        assertFalse(flow.view.fromMistakes)
        assertEquals(saved, disk.files)
        assertEquals(original, open().view.round)
        flow.setup(Mode.REVIEW)
        assertEquals(Filter(), flow.view.filter)
        assertFalse(flow.view.fromMistakes)
        flow.back()
        flow.setupFromMistakes(filter)
        flow.start(ExamRegion.NANJING)
        flow.start(ExamRegion.NANJING, confirm = true)
        assertFalse(flow.view.fromMistakes)
        assertEquals(listOf(local.ref(version)), flow.view.round!!.queue)
        assertEquals(2L, flow.view.progress!!.serial)
    }

    @Test fun expiredMistakeCannotReplaceAnUnfinishedRoundOrWidenTheFilter() {
        rows = listOf(local.copy(until = tomorrow), first)
        val flow = open()
        val filter = Filter(ContentScope.NANJING)
        flow.begin(ExamRegion.NANJING, filter)
        flow.answer()
        flow.next()
        flow.begin()
        flow.answer()
        flow.back()
        val saved = disk.files
        flow.setupFromMistakes(filter)
        flow.start(ExamRegion.NANJING)
        assertEquals(Screen.REPLACE, flow.view.screen)
        today = tomorrow
        flow.start(ExamRegion.NANJING, confirm = true)
        assertEquals(Screen.SETUP, flow.view.screen)
        assertTrue(flow.view.fromMistakes)
        assertTrue(flow.view.notice.isNotBlank())
        assertEquals(filter, flow.view.filter)
        assertEquals(saved, disk.files)
        assertEquals(first.id, open().view.round!!.current.id)
    }

    @Test fun mistakeBookLeavesOnlyAfterAConfirmedReplacement() {
        val flow = open()
        flow.begin()
        flow.answer()
        flow.back()
        val original = flow.view.round
        val saved = disk.files
        val filter = Filter(ContentScope.NATIONAL, "管理")
        flow.setupFromMistakes(filter)
        flow.start(null)
        disk.fail = true
        flow.start(null, confirm = true)
        assertTrue(flow.view.problem)
        assertTrue(flow.view.fromMistakes)
        assertEquals(saved, disk.files)
        disk.fail = false
        flow.load()
        assertEquals(original, flow.view.round)
        assertEquals(Screen.REPLACE, flow.view.screen)
        assertTrue(flow.view.fromMistakes)
        assertEquals(filter, flow.view.filter)
        disk.delay = true
        flow.start(null, confirm = true)
        assertTrue(flow.view.busy)
        assertTrue(flow.view.fromMistakes)
        val late = disk.takeReply()
        flow.timeout()
        disk.delay = false
        flow.load()
        val confirmed = flow.view
        assertEquals(Screen.QUESTION, confirmed.screen)
        assertFalse(confirmed.fromMistakes)
        assertEquals(filter, confirmed.round!!.filter)
        assertEquals(Mode.REVIEW, confirmed.round!!.mode)
        assertEquals(1L, confirmed.progress!!.serial)
        assertNull(confirmed.feedback)
        late()
        assertEquals(confirmed, flow.view)
    }

    @Test fun replacementRequiresExplicitConfirmationAndKeepsSubmittedHistory() {
        rows = listOf(first, local)
        val flow = open()
        flow.begin(ExamRegion.NANJING, Filter(ContentScope.NANJING))
        flow.answer()
        flow.back()
        val old = flow.view.progress
        flow.begin(ExamRegion.KUNSHAN)
        assertEquals(Screen.REPLACE, flow.view.screen)
        flow.start(ExamRegion.KUNSHAN)
        assertEquals(Screen.REPLACE, flow.view.screen)
        assertEquals(old, flow.view.progress)
        flow.back()
        assertEquals(Screen.SETUP, flow.view.screen)
        flow.back()
        flow.resume()
        assertEquals(local.id, flow.view.ref!!.id)
        flow.back()
        flow.begin(ExamRegion.KUNSHAN)
        flow.start(ExamRegion.KUNSHAN, confirm = true)
        assertEquals(ExamRegion.KUNSHAN, flow.view.round!!.region)
        assertEquals(first.id, flow.view.ref!!.id)
        assertEquals(old!!.records, flow.view.progress!!.records)
        assertNull(flow.view.feedback)
        assertEquals(1L, flow.view.progress!!.serial)
    }

    @Test fun confirmationRechecksMidnightAndCannotReplaceWithAnEmptyQueue() {
        rows = listOf(first, local.copy(until = tomorrow))
        val flow = open()
        flow.begin()
        val old = flow.view.round
        flow.back()
        flow.begin(ExamRegion.NANJING, Filter(ContentScope.NANJING))
        assertEquals(Screen.REPLACE, flow.view.screen)
        today = tomorrow
        flow.start(ExamRegion.NANJING, confirm = true)
        assertEquals(Screen.SETUP, flow.view.screen)
        assertTrue(flow.view.notice.isNotBlank())
        assertEquals(old, flow.view.round)
        assertEquals(old, open().view.round)
        assertEquals(1, disk.writes)
    }

    @Test fun expiringOriginalRoundClosesItsConfirmationWithoutStartingAnother() {
        rows = listOf(first.copy(until = tomorrow), local)
        val flow = open()
        flow.begin()
        flow.back()
        flow.begin(ExamRegion.NANJING, Filter(ContentScope.NANJING))
        assertEquals(Screen.REPLACE, flow.view.screen)
        today = tomorrow
        flow.refresh()
        assertEquals(Screen.SETUP, flow.view.screen)
        assertNull(flow.view.round)
        assertTrue(flow.view.notice.isNotEmpty())
        flow.start(ExamRegion.NANJING, confirm = true)
        assertNull(flow.view.round)
        flow.start(ExamRegion.NANJING)
        assertEquals(local.id, flow.view.ref?.id)
    }

    @Test fun failedReplacementLeavesThePreviousRoundIntact() {
        val flow = open()
        flow.begin()
        val saved = flow.view.round
        flow.back()
        flow.begin(mode = Mode.RANDOM)
        disk.fail = true
        flow.start(null, confirm = true)
        assertTrue(flow.view.problem)
        assertEquals(saved, flow.view.round)
        flow.back()
        assertFalse(flow.view.ready)
        disk.fail = false
        flow.load()
        flow.resume()
        assertEquals(saved, flow.view.round)
        assertEquals(Screen.QUESTION, flow.view.screen)
    }

    @Test fun failedSubmissionDoesNotRevealAnswersAndRetryFirstChecksTheDisk() {
        val flow = open()
        flow.begin()
        disk.fail = true
        flow.answer()
        assertTrue(flow.view.problem)
        assertNull(flow.view.feedback)
        assertEquals(0L, flow.view.progress!!.serial)
        flow.answer("b")
        flow.next()
        assertEquals(2, disk.writes)
        disk.fail = false
        flow.load()
        assertTrue(flow.view.ready)
        assertNull(flow.view.feedback)
        assertEquals(2, disk.writes)
        flow.answer("b")
        assertTrue(flow.view.feedback!!.correct)
        assertEquals(1L, flow.view.progress!!.serial)
        assertEquals(0L, flow.view.progress!!.matches(first)!!.wrong)
    }

    @Test fun timeoutAfterCommitDoesNotDoubleCountOrAcceptLateFeedback() {
        rows = listOf(first, second)
        val flow = open()
        flow.begin()
        disk.delay = true
        flow.answer()
        val delayed = disk.takeReply()
        assertTrue(flow.view.busy)
        flow.answer("b")
        flow.next()
        flow.back()
        assertEquals(2, disk.writes)
        assertEquals(0L, flow.view.progress!!.serial)
        assertNull(flow.view.feedback)
        flow.timeout()
        assertTrue(flow.view.problem)
        assertNull(flow.view.feedback)
        disk.delay = false
        flow.load()
        assertEquals("a", flow.view.feedback!!.option)
        assertEquals(1L, flow.view.progress!!.serial)
        flow.next()
        val next = flow.view
        assertEquals(second.id, next.ref!!.id)
        delayed()
        delayed()
        assertEquals(next, flow.view)
        assertEquals(3, disk.writes)
    }

    @Test fun timedOutCreationAdvanceAndSettlementResumeTheirCommittedStep() {
        rows = listOf(first, second)
        val flow = open()
        fun interrupt(operation: () -> Unit) {
            disk.delay = true
            operation()
            assertTrue(flow.view.busy)
            val old = disk.takeReply()
            flow.timeout()
            assertTrue(flow.view.problem)
            disk.delay = false
            flow.load()
            val recovered = flow.view
            old()
            assertEquals(recovered, flow.view)
            assertTrue(flow.view.ready)
        }
        interrupt { flow.begin() }
        assertEquals(first.id, flow.view.ref!!.id)
        flow.answer()
        interrupt { flow.next() }
        assertEquals(second.id, flow.view.ref!!.id)
        flow.answer("b")
        interrupt { flow.next() }
        assertEquals(Screen.RESULT, flow.view.screen)
        assertEquals(50, flow.view.result!!.percent)
        assertNull(flow.view.round)
        assertEquals(5, disk.writes)
        assertNull(open().view.round)
    }

    @Test fun aDestroyedPageCannotApplyItsLateWriteAcknowledgement() {
        val flow = open()
        flow.begin()
        disk.delay = true
        flow.answer()
        val late = disk.takeReply()
        flow.destroy()
        val before = flow.view
        disk.delay = false
        val reopened = open()
        reopened.resume()
        assertEquals(1L, reopened.view.progress!!.serial)
        assertEquals("a", reopened.view.feedback!!.option)
        late()
        assertEquals(before, flow.view)
        assertEquals(2, disk.writes)
    }

    @Test fun expiredUnansweredChoiceCannotMoveToAnotherQuestion() {
        rows = listOf(first.copy(until = tomorrow), second)
        val flow = open()
        flow.begin()
        val old = flow.view
        flow.select(old.epoch, "b")
        today = tomorrow
        flow.refresh()
        flow.select(old.epoch, "a")
        flow.submit(old.epoch)
        assertEquals(listOf("X002"), flow.view.round!!.queue.map { it.id })
        assertNull(flow.view.choice)
        assertNull(flow.view.feedback)
        assertTrue(flow.view.notice.isNotBlank())
        assertEquals(0L, flow.view.progress!!.serial)
        val restarted = open()
        restarted.resume()
        assertEquals(second.id, restarted.view.ref!!.id)
        assertNull(restarted.view.choice)
    }

    @Test fun submissionAcrossMidnightCountsOnceButTheExpiredAnswerCannotReopen() {
        rows = listOf(first.copy(until = tomorrow))
        val flow = open()
        flow.begin()
        disk.delay = true
        flow.answer()
        val committed = disk.takeReply()
        today = tomorrow
        flow.refresh()
        disk.delay = false
        committed()
        assertEquals(Screen.RESULT, flow.view.screen)
        assertNull(flow.view.round)
        assertEquals(1L, flow.view.progress!!.serial)
        assertEquals(0, flow.view.result!!.percent)
        flow.review(flow.view.result!!.answers.single())
        assertEquals(Screen.RESULT, flow.view.screen)
        assertNull(flow.view.ref)
        assertNull(open().view.round)
    }

    @Test fun anExpiredReviewClosesTheZoomAndNeverReopensFromTheResult() {
        rows = listOf(figure.copy(until = tomorrow))
        val flow = open()
        flow.begin()
        flow.loadFigure()
        flow.answer()
        flow.next()
        val wrong = flow.view.result!!.answers.single()
        flow.review(wrong)
        flow.details(flow.view.epoch)
        flow.loadFigure()
        flow.zoom(flow.view.epoch)
        assertTrue(flow.view.zoom)
        today = tomorrow
        flow.refresh()
        assertEquals(Screen.RESULT, flow.view.screen)
        assertNull(flow.view.ref)
        assertNull(flow.view.feedback)
        assertFalse(flow.view.zoom || flow.view.details)
        flow.review(wrong)
        assertEquals(Screen.RESULT, flow.view.screen)
        assertEquals(3, disk.writes)
    }

    @Test fun brokenFigureIsRemovedAndZeroAttemptsDoNotProduceAPercentage() {
        rows = listOf(figure)
        val flow = open()
        flow.begin()
        val old = flow.view
        missing = setOf(figure.media!!)
        flow.refresh()
        flow.image(old.epoch, old.ref!!)
        assertEquals(Screen.RESULT, flow.view.screen)
        assertFalse(flow.view.loaded)
        assertNull(flow.view.result!!.percent)
        assertEquals(0L, flow.view.progress!!.serial)
        assertTrue(flow.view.progress!!.records.isEmpty())
        assertNull(open().view.round)
    }

    @Test fun theHomeScreenWaitsForUpgradeConfirmationAndRecoveryBeforeShowingCounts() {
        val flow = open()
        flow.begin()
        flow.answer()
        flow.next()
        version = "20261224.1"
        assertNull(flow.view.confirmedFor(version))
        disk.delay = true
        val updated = open()
        disk.takeReply().invoke()
        assertTrue(updated.view.busy)
        assertNull(updated.view.confirmedFor(version))
        val late = disk.takeReply()
        updated.timeout()
        assertTrue(updated.view.problem)
        updated.load()
        assertNull(updated.view.confirmedFor(version))
        late()
        assertNull(updated.view.confirmedFor(version))
        disk.takeReply().invoke()
        assertEquals(1L, updated.view.confirmedFor(version)!!.serial)
        assertFalse(updated.view.notice.contains("轮次"))
    }

    @Test fun aBankUpgradeClosesTheOldRoundButUnchangedMistakesCanBeRetried() {
        val flow = open()
        flow.begin()
        flow.answer()
        val old = flow.view.ref!!
        version = "20261224.1"
        val upgraded = open()
        assertEquals(Screen.HOME, upgraded.view.screen)
        assertNull(upgraded.view.round)
        assertTrue(upgraded.view.notice.isNotBlank())
        assertEquals(version, upgraded.view.progress!!.version)
        assertEquals(old, upgraded.view.progress!!.matches(first)!!.last.ref)
        upgraded.begin(mode = Mode.REVIEW)
        assertEquals(first.ref(version), upgraded.view.ref)
        assertNull(upgraded.view.feedback)
        assertNull(upgraded.view.choice)
        assertEquals(version, open().view.progress!!.version)
    }
}
