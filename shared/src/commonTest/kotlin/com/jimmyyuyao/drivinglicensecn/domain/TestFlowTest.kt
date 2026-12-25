package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import kotlin.test.*

class TestFlowTest {
    /** Separate the physical write from the acknowledgement, including either half of a terminal save. */
    private class Disk : PracticeStore {
        var files = Slots()
        var writes = 0
        var readsFail = false
        var reject = -1
        var delay = -1
        private var pending: (() -> Unit)? = null

        override fun read(done: (Slots?) -> Unit) = done(if (readsFail) null else files)

        override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) {
            writes++
            assertEquals(expected, files)
            if (writes == reject) return done(null)
            files = if (slot == 0) files.copy(a = content) else files.copy(b = content)
            val snapshot = files
            if (writes == delay) pending = { done(snapshot) } else done(snapshot)
        }

        fun acknowledge() {
            val callback = requireNotNull(pending)
            pending = null
            callback()
        }
    }

    private val city = ExamRegion.NANJING
    private val other = ExamRegion.KUNSHAN
    private val original = BankIndex.load(PublishedBank.version, PublishedBank.asOf, PublishedBank.items)

    private inner class Device(
        var bank: BankIndex = original,
        var now: Long = RegionalExpansion.releaseMorning,
    ) {
        val disk = Disk()
        var region: ExamRegion? = city
        var practiceItem: BankItem? = null
        lateinit var practice: PracticeFlow
        lateinit var tests: TestFlow
        val session get() = tests.session
        val progress get() = requireNotNull(practice.view.progress)
        val ledger get() = progress.ledger
        val paper get() = requireNotNull(ledger.draft).paper
        val item get() = requireNotNull(bank.query(ChinaDate.today(now), region).find(requireNotNull(session.current)))

        init { restart() }

        fun restart() {
            if (::practice.isInitialized) practice.destroy()
            practice = PracticeFlow(disk, bank.version, { city ->
                val pool = bank.query(ChinaDate.today(now), city)
                practiceItem?.let { pool.copy(items = listOf(it)) } ?: pool
            }) {}
            tests = TestFlow(practice, { now }, { day, city -> bank.query(day, city) }, { region }, { region = it }) {}
            practice.load()
        }

        fun act(vararg actions: TestAction) {
            for (action in actions) tests.act(session.epoch, action)
        }

        fun open(mode: TestMode = TestMode.SHORT) {
            act(TestAction.Open, TestAction.Configure(mode), TestAction.Start)
            assertEquals(TestPage.QUESTION, session.page)
            assertEquals(mode.count, paper.rows.size)
            assertEquals(now + mode.seconds * 1000L, paper.deadline)
        }

        fun loadImage() {
            item.media?.let { act(TestAction.Image(it)) }
        }

        fun answer(correct: Boolean): String {
            val option = if (correct) item.correct else item.options.first { it.id != item.correct }.id
            loadImage()
            act(TestAction.Select(option))
            return option
        }

        fun later() = act(TestAction.Back, TestAction.Later)
        fun submit() = act(TestAction.Sheet, TestAction.Submit, TestAction.Confirm)

        fun preview() = practice.view.retryPlan(session, bank.query(ChinaDate.today(now), region), region)

        fun inspectFullHistory(id: Long) {
            repeat(20) {
                open()
                now += 1000
                submit()
                act(TestAction.Back)
            }
            region = other
            open(TestMode.LONG)
            later()
            act(TestAction.History, TestAction.ScoresBy(city, TestMode.SHORT), TestAction.Detail(id))
            assertEquals(TestPage.RESULT, session.page)
            assertEquals(20, ledger.scores.size)
            assertEquals(ledger.scores.single { it.paper.id == id }.paper.start, session.startedAt)
        }
    }

    @Test fun retryWaitsForBothGradeWritesAndTheNewRoundAndSurvivesLostAcknowledgements() = with(Device()) {
        open()
        val missed = item
        answer(false)
        disk.delay = disk.writes + 2
        submit()
        assertTrue(practice.view.busy)
        assertNull(session.scoreId)
        assertNull(preview())
        disk.acknowledge()
        val score = ledger.scores.single()
        assertEquals(score.paper.id, session.scoreId)
        val retry = assertNotNull(preview())
        assertEquals(listOf(1), retry.positions)
        val before = disk.writes
        disk.delay = before + 1
        assertTrue(practice.startRetry(retry, 0, city))
        assertFalse(practice.startRetry(retry, 0, city))
        assertEquals(TestPage.RESULT, session.page)
        assertNull(progress.round)
        practice.timeout()
        assertTrue(practice.view.problem)
        assertNull(preview())
        practice.load()
        disk.acknowledge()
        assertEquals(before + 1, disk.writes)
        assertEquals(TestPage.HOME, session.page)
        assertEquals(Screen.QUESTION, practice.view.screen)
        val round = assertNotNull(progress.round)
        assertEquals(listOf(missed.ref(bank.version)), round.queue)
        assertEquals(MistakeOrigin.TEST, round.filter.origin)
        assertTrue(round.answers.isEmpty())
        assertEquals(listOf(score), ledger.scores)
        restart()
        assertEquals(round, progress.round)
        act(TestAction.History, TestAction.Clear, TestAction.Confirm, TestAction.Back)
        assertTrue(ledger.scores.isEmpty())
        assertEquals(round, progress.round)
        practice.resume()
        practice.image(practice.view.epoch, round.current)
        practice.select(practice.view.epoch, missed.correct)
        practice.submit(practice.view.epoch)
        assertEquals(1L, progress.serial)
        assertTrue(progress.mistake(missed)!!.history.last.correct)
        assertEquals(1L, progress.mistake(missed)!!.history.testWrong)
        assertTrue(ledger.scores.isEmpty())
    }

    @Test fun historyRetryRequiresTheSameCityPaperAndReplacementAfterARejectedWrite() = with(Device()) {
        practice.setup()
        practice.start(city)
        val old = assertNotNull(progress.round)
        practice.back()
        open()
        val first = session.queue.first()
        answer(false)
        submit()
        act(TestAction.Back)
        open()
        act(TestAction.Go(5))
        answer(false)
        submit()
        assertEquals(listOf(6), assertNotNull(preview()).positions)
        assertEquals(1, ledger.scores.map { it.finished }.distinct().size)
        assertEquals(1, ledger.scores.map { it.summary().score }.distinct().size)
        region = other
        act(TestAction.Back, TestAction.History, TestAction.ScoresBy(city, TestMode.SHORT), TestAction.Detail(1))
        assertNull(preview())
        act(TestAction.SwitchCity)
        val plan = assertNotNull(preview())
        assertEquals(1L, plan.sourceId)
        assertEquals(listOf(first), plan.refs)
        assertEquals(old, plan.previous)
        val writes = disk.writes
        assertFalse(practice.startRetry(plan, 1, city))
        assertFalse(practice.startRetry(plan, 0, other))
        assertEquals(writes, disk.writes)
        disk.reject = writes + 1
        assertTrue(practice.startRetry(plan, 0, city))
        assertTrue(practice.view.problem)
        assertEquals(old, progress.round)
        practice.load()
        assertEquals(TestPage.RESULT, session.page)
        assertEquals(ScoreFilter(city, TestMode.SHORT), session.history)
        assertTrue(session.notice.contains("未保存"))
        assertEquals(old, progress.round)
        assertFalse(practice.startRetry(plan, 0, city))
        assertTrue(practice.startRetry(assertNotNull(preview()), 0, city))
        assertEquals(listOf(first), progress.round!!.queue)
        assertEquals(TestPage.HOME, session.page)
        assertEquals(writes + 2, disk.writes)
    }

    @Test fun retryRejectsChangedCandidatesBeforeStartingOnlyTheSelectedBatch() = with(Device()) {
        open()
        repeat(12) { i ->
            act(TestAction.Go(i))
            answer(false)
        }
        submit()
        val score = ledger.scores.single()
        val rows = score.paper.rows
        fun omit(i: Int) {
            bank = BankIndex.load(PublishedBank.version, PublishedBank.asOf,
                PublishedBank.items.filterNot { it.id == rows[i].ref.id })
        }
        omit(0)
        val stale = assertNotNull(preview())
        assertEquals(listOf(12), stale.batches[1])
        omit(1)
        val current = assertNotNull(preview())
        // The chosen batch did not change, but the preview's other batch did.
        assertEquals(stale.batches[1], current.batches[1])
        val writes = disk.writes
        assertFalse(practice.startRetry(stale, 1, city))
        assertEquals(writes, disk.writes)
        assertTrue(practice.startRetry(current, 1, city))
        assertEquals(listOf(rows[11].ref), progress.round!!.queue)
        assertEquals(score, ledger.scores.single())
    }

    @Test fun historyRefreshRebindsAnswersForReviewAndRetryWithoutRegrading() = with(Device()) {
        open()
        val first = session.queue.first()
        val option = answer(false)
        submit()
        val saved = progress
        val writes = disk.writes
        val result = session.result
        bank = BankIndex.absent
        act(TestAction.Back, TestAction.History, TestAction.ScoresBy(city, TestMode.SHORT), TestAction.Detail(1))
        val stale = session.epoch
        assertTrue(session.queue.all { it.version.isEmpty() })
        assertNull(preview())
        bank = original
        act(TestAction.Tick)
        assertEquals(mapOf(first to option), session.answers)
        assertEquals(listOf(first), assertNotNull(preview()).refs)
        tests.act(stale, TestAction.Review(0))
        assertEquals(TestPage.RESULT, session.page)
        act(TestAction.Review(0))
        assertEquals(TestPage.REVIEW, session.page)
        assertEquals(option, session.choice)
        act(TestAction.Back)
        bank = BankIndex.load(original.version, original.asOf, PublishedBank.items.filterNot { it.id == first.id })
        act(TestAction.Review(0))
        assertEquals(TestPage.RESULT, session.page)
        assertTrue(session.queue.first().version.isEmpty())
        assertEquals(1, assertNotNull(preview()).unavailable)
        assertEquals(result, session.result)
        assertEquals(saved, progress)
        assertEquals(writes, disk.writes)
    }

    @Test fun historyTickPreservesImageReviewUntilTheCurrentItemIsLost() = with(Device()) {
        val media = "assets://bank/test.png"
        val pictures = PublishedBank.items.map { it.copy(media = media, alt = "示意图") }
        bank = BankIndex.load(original.version, original.asOf, pictures)
        open()
        val second = session.queue[1]
        val option = answer(false)
        submit()
        val saved = progress
        val writes = disk.writes
        act(TestAction.Back, TestAction.History, TestAction.Detail(1), TestAction.Review(0),
            TestAction.Image(media), TestAction.ToggleReasons, TestAction.Zoom)
        val viewing = session
        assertTrue(viewing.zoom && viewing.expanded && viewing.loaded)
        act(TestAction.Tick)
        assertEquals(viewing, session)
        bank = BankIndex.load(original.version, original.asOf, pictures.filterNot { it.id == second.id })
        act(TestAction.Tick)
        assertEquals(viewing, session)
        act(TestAction.Back, TestAction.Back)
        assertEquals(TestPage.RESULT, session.page)
        assertTrue(session.queue[1].version.isEmpty())
        assertEquals(option, session.choice)
        act(TestAction.Review(0), TestAction.Image(media), TestAction.Zoom)
        assertTrue(session.zoom)
        bank = BankIndex.unavailable
        act(TestAction.Tick)
        assertEquals(TestPage.RESULT, session.page)
        assertTrue(session.queue.all { it.version.isEmpty() })
        assertEquals(viewing.result, session.result)
        assertEquals(saved, progress)
        assertEquals(writes, disk.writes)
    }

    @Test fun externalHistoryClearDuringPreviewCannotLeaveTheOldPaperOpen() = with(Device()) {
        open()
        answer(false)
        submit()
        act(TestAction.Back, TestAction.History, TestAction.Detail(1))
        val stale = assertNotNull(preview())
        val cleared = progress.copy(ledger = ledger.copy(scores = emptyList()))
        val raw = RecordFormat.encode(Checkpoint(100, cleared), terminal = true)
        disk.files = Slots(raw, raw)
        practice.load()
        assertEquals(TestPage.HISTORY, session.page)
        assertTrue(session.notice.isNotBlank())
        assertNull(session.scoreId)
        assertFalse(practice.startRetry(stale, 0, city))
        assertEquals(cleared, progress)
    }

    @Test fun insufficientRoomForAFullBatchKeepsTheResultAndOldProgress() = with(Device()) {
        open()
        repeat(10) { i ->
            act(TestAction.Go(i))
            answer(false)
        }
        submit()
        val records = (1..4000).map { i ->
            val ref = BankRef(bank.version, "X${10_000_000 + i}", 1)
            val mark = Attempt(ref, ContentScope.NATIONAL, "a", false, i.toLong())
            ref.id to History(1, 1, mark, mark)
        }
        fun padded(n: Int) = progress.copy(serial = n.toLong(), records = records.take(n).toMap())
        var low = 0
        var high = records.size
        while (high - low > 1) {
            val n = (low + high) / 2
            if (RecordFormat.fits(padded(n))) low = n else high = n
        }
        val full = padded(low)
        val raw = RecordFormat.encode(Checkpoint(5000, full))
        disk.files = Slots(raw, raw)
        restart()
        act(TestAction.History, TestAction.Detail(1))
        val plan = assertNotNull(preview())
        val writes = disk.writes
        assertEquals(10, plan.positions.size)
        assertFalse(practice.startRetry(plan, 0, city))
        assertTrue(session.notice.contains("空间"))
        assertEquals(TestPage.RESULT, session.page)
        assertEquals(writes, disk.writes)
        assertEquals(full, progress)
    }

    @Test fun anotherPaperKeepsItsDeadlineAndCanPreemptOrEvictAPendingRetry() {
        for (expire in listOf(false, true)) with(Device()) {
            open()
            answer(false)
            submit()
            act(TestAction.Back)
            if (expire) repeat(19) {
                open()
                submit()
                act(TestAction.Back)
            }
            open(TestMode.LONG)
            answer(false)
            later()
            val inFlight = paper
            act(TestAction.History, TestAction.Detail(1))
            val plan = assertNotNull(preview())
            now = inFlight.deadline - if (expire) 0L else 1L
            assertEquals(!expire, practice.startRetry(plan, 0, city))
            if (expire) {
                assertEquals(TestPage.HISTORY, session.page)
                assertNull(progress.round)
                assertNull(ledger.draft)
                assertEquals(20, ledger.scores.size)
                assertTrue(ledger.scores.first().timedOut)
                assertTrue(ledger.scores.none { it.paper.id == 1L })
            } else {
                assertEquals(TestPage.HOME, session.page)
                assertEquals(inFlight, paper)
                assertEquals(now, ledger.draft!!.observed)
                assertNotNull(progress.round)
            }
            assertFalse(practice.startRetry(plan, 0, city))
        }
    }

    @Test fun dailyResultRetryKeepsOnlyThisRoundAndCanRetryTheSecondFailure() = with(Device()) {
        region = null
        practice.setup()
        practice.start(null)
        val originalQueue = assertNotNull(progress.round).queue
        val pool = bank.query(ChinaDate.today(now), null)
        originalQueue.forEachIndexed { i, ref ->
            val current = assertNotNull(pool.find(ref))
            practice.image(practice.view.epoch, ref)
            val option = if (i == 4) current.options.first { it.id != current.correct }.id else current.correct
            practice.select(practice.view.epoch, option)
            practice.submit(practice.view.epoch)
            practice.advance(practice.view.epoch)
        }
        val plan = assertNotNull(preview())
        assertEquals(listOf(5), plan.positions)
        assertTrue(practice.startRetry(plan, 0, null))
        assertEquals(MistakeOrigin.PRACTICE, progress.round!!.filter.origin)
        val ref = originalQueue[4]
        assertEquals(listOf(ref), progress.round!!.queue)
        val current = assertNotNull(pool.find(ref))
        practice.image(practice.view.epoch, ref)
        practice.select(practice.view.epoch, current.options.first { it.id != current.correct }.id)
        practice.submit(practice.view.epoch)
        practice.advance(practice.view.epoch)
        val again = assertNotNull(preview())
        assertEquals(listOf(1), again.positions)
        assertEquals(2L, progress.mistake(current)!!.history.practiceWrong)
        assertFalse(practice.startRetry(plan, 0, null))
        assertTrue(practice.startRetry(again, 0, null))
        assertEquals(listOf(ref), progress.round!!.queue)
    }

    @Test fun bothLengthsResumeTheSamePaperAfterProcessLossAndCannotReplacePractice() {
        for (mode in TestMode.entries) with(Device()) {
            practice.setup()
            practice.start(city)
            val originalRound = assertNotNull(progress.round)
            practice.back()
            open(mode)
            val queue = session.queue
            val end = paper.deadline
            answer(false)
            act(TestAction.Go(mode.count - 1))
            answer(true)
            act(TestAction.Go(0))
            val revised = answer(true)
            val cursor = if (mode == TestMode.LONG) 72 else 12
            act(TestAction.Go(cursor), TestAction.Sheet)
            val answers = session.answers
            assertEquals(2, answers.size)
            assertEquals(revised, answers[queue.first()])
            now += 100000
            region = other
            restart()
            assertEquals(TestPage.HOME, session.page)
            act(TestAction.Open, TestAction.Start)
            assertEquals(TestPage.HOME, session.page)
            assertEquals(1L, ledger.high)
            assertEquals(other, region)
            act(TestAction.Resume)
            assertEquals(city, region)
            assertEquals(TestPage.QUESTION, session.page)
            assertEquals(cursor, session.index)
            assertEquals(queue, session.queue)
            assertEquals(answers, session.answers)
            assertEquals(end, session.deadline)
            assertFalse(session.loaded || session.zoom)
            assertNull(session.result)
            assertEquals(mode.seconds - 100, session.remainingSeconds)
            val count = disk.writes
            repeat(5) { now += 1000; act(TestAction.Tick) }
            assertEquals(count, disk.writes)
            later()
            assertEquals(now, ledger.draft?.observed)
            act(TestAction.Resume, TestAction.Back, TestAction.Confirm)
            assertEquals(TestPage.QUIT, session.page)
            act(TestAction.Abandon, TestAction.Back)
            assertEquals(TestPage.QUIT, session.page)
            act(TestAction.Abandon, TestAction.Confirm)
            restart()
            assertEquals(TestLedger(high = 1), ledger)
            assertEquals(originalRound, progress.round)
            assertEquals(disk.files.a, disk.files.b)
            open()
            assertEquals(2L, paper.id)
        }
    }

    @Test fun upgradeFrom080KeepsFeedbackAndHistoryAndOnlyMigratesOnTheNextSave() {
        for (expired in listOf(false, true)) with(Device(VisualExpansion.index, VisualExpansion.releaseMorning)) {
            open()
            val missed = item
            val wrong = answer(false)
            submit()
            act(TestAction.Back)
            val score = ledger.scores.single()
            practice.setupFromMistakes(Filter(origin = MistakeOrigin.TEST))
            practice.start(city)
            val step = practice.view
            if (missed.media != null) practice.image(step.epoch, assertNotNull(step.ref))
            practice.select(step.epoch, wrong)
            practice.submit(step.epoch)
            val feedback = assertNotNull(practice.view.feedback)
            practice.back()
            region = other
            open(TestMode.LONG)
            act(TestAction.Go(75))
            val question = item
            val choice = answer(false)
            later()

            // Freeze a DLCP2 snapshot with both kinds of active progress and an older score.
            val before = progress
            val deadline = paper.deadline
            val old = RecordFormat.encodeV2(Checkpoint(50, before))
            disk.files = Slots(old, old)
            val initialWrites = disk.writes
            region = null
            now = if (expired) deadline + 1 else now + 10_000
            restart()
            if (expired) {
                assertNull(ledger.draft)
                assertEquals(listOf(2L, 1L), ledger.scores.map { it.paper.id })
                val settled = ledger.scores.first()
                assertTrue(settled.timedOut)
                assertEquals(deadline, settled.finished)
                assertEquals(1, settled.summary().wrong)
                assertEquals(99, settled.summary().unanswered)
                assertEquals(initialWrites + 2, disk.writes)
                assertEquals(disk.files.a, disk.files.b)
                assertTrue(assertNotNull(disk.files.a).startsWith("DLCP3|"))
                val after = progress
                restart()
                assertEquals(initialWrites + 2, disk.writes)
                assertEquals(after, progress)
            } else {
                assertEquals(before, progress)
                act(TestAction.History, TestAction.Detail(score.paper.id), TestAction.Back, TestAction.Back)
                act(TestAction.Resume)
                assertEquals(other, region)
                assertEquals(75, session.index)
                assertEquals(question, item)
                assertEquals(choice, session.choice)
                assertEquals(deadline, session.deadline)
                assertEquals(initialWrites, disk.writes)
                assertEquals(Slots(old, old), disk.files)
                answer(true)
                assertEquals(initialWrites + 1, disk.writes)
                val compact = RecordFormat.encode(Checkpoint(51, progress))
                assertEquals(setOf(old, compact), setOf(disk.files.a, disk.files.b))
                restart()
                assertEquals(question.correct, ledger.draft!!.paper.rows[75].option)
                assertEquals(initialWrites + 1, disk.writes)
            }
            assertEquals(before.round, progress.round)
            assertEquals(before.records, progress.records)
            assertEquals(score, ledger.scores.last())
            practice.resume()
            assertEquals(feedback, practice.view.feedback)
        }
    }

    @Test fun repeatedChangesOnALongPaperMatchFullEncodingAfterEachConfirmation() = with(Device()) {
        open()
        answer(false)
        submit()
        act(TestAction.Back)
        open(TestMode.LONG)
        val start = RecordFormat.recover(disk.files, bank.version).current.generation
        fun checkCurrentBytes() {
            val current = RecordFormat.recover(disk.files, bank.version).current
            assertEquals(progress, current.progress)
            assertTrue(RecordFormat.encode(current) in listOf(disk.files.a, disk.files.b))
        }
        repeat(100) { i ->
            if (i == 25) {
                later()
                practice.setup()
                practice.start(city)
                practice.back()
                act(TestAction.Resume)
            }
            if (i == 50) {
                later()
                act(TestAction.History, TestAction.Clear, TestAction.Confirm, TestAction.Back, TestAction.Resume)
                assertTrue(ledger.scores.isEmpty())
                assertEquals(1, ledger.records.size)
            }
            if (i == 75) {
                restart()
                act(TestAction.Resume)
            }
            if (i % 10 == 0 && i > 0) {
                act(TestAction.Go(99 - i / 10))
                checkCurrentBytes()
            }
            now += 10
            val writes = disk.writes
            val selected = answer(i % 2 == 0)
            assertEquals(writes + 1, disk.writes)
            assertEquals(selected, session.choice)
            checkCurrentBytes()
        }
        assertTrue(RecordFormat.recover(disk.files, bank.version).current.generation >= start + 100)
        val confirmed = progress
        restart()
        assertEquals(confirmed, progress)
        assertNotNull(progress.round)
        assertTrue(ledger.scores.isEmpty())
    }

    @Test fun aDueExamSettlesBeforeDailyCorrectionWithoutReplacingTheCurrentQuestion() = with(Device()) {
        open()
        val question = item
        answer(false)
        later()
        practiceItem = question
        practice.setup()
        practice.start(city)
        val current = practice.view
        practice.image(current.epoch, assertNotNull(current.ref))
        practice.select(current.epoch, question.correct)
        now = paper.deadline
        practice.submit(current.epoch)
        assertEquals(TestPage.HOME, session.page)
        assertEquals(Screen.QUESTION, practice.view.screen)
        assertEquals(question.correct, practice.view.choice)
        assertTrue(ledger.scores.single().timedOut)
        assertEquals(0L, progress.serial)
        assertEquals(listOf(question), progress.candidates(original.query(ChinaDate.today(now), city), Filter(), Mode.REVIEW))
        practice.submit(practice.view.epoch)
        assertTrue(practice.view.feedback!!.correct)
        restart()
        assertTrue(progress.mistake(question)!!.history.last.correct)
        assertEquals(1L, progress.serial)
        assertEquals(1L, progress.mistake(question)!!.history.wrong)
        assertEquals(1, ledger.scores.size)
    }

    @Test fun expiryDuringClearConfirmationRequiresReviewOfTheNewHistory() = with(Device()) {
        open()
        val question = item
        answer(false)
        submit()
        act(TestAction.Back)
        region = other
        open(TestMode.LONG)
        later()
        val filter = ScoreFilter(city, TestMode.SHORT)
        act(TestAction.History, TestAction.ScoresBy(city, TestMode.SHORT), TestAction.Clear)
        val stale = session.epoch
        assertEquals(TestPage.CLEAR, session.page)
        now = paper.deadline
        act(TestAction.Confirm)
        assertEquals(TestPage.HISTORY, session.page)
        assertEquals(filter, session.history)
        assertTrue(session.notice.isNotEmpty())
        assertEquals(listOf(2L, 1L), ledger.scores.map { it.paper.id })
        assertEquals(1, ledger.visible(filter).size)
        tests.act(stale, TestAction.Confirm)
        act(TestAction.Clear, TestAction.Back)
        assertEquals(2, ledger.scores.size)
        act(TestAction.Clear, TestAction.Confirm)
        restart()
        assertEquals(2L, ledger.high)
        assertTrue(ledger.scores.isEmpty())
        assertEquals(1L, progress.mistake(question)!!.history.wrong)
        assertEquals(disk.files.a, disk.files.b)
    }

    @Test fun arrivalOfScoreTwentyOneKeepsTheNewestPreviousDetailOpen() = with(Device()) {
        inspectFullHistory(20)
        val detail = session
        now = paper.deadline
        act(TestAction.Tick)
        assertEquals((21L downTo 2L).toList(), ledger.scores.map { it.paper.id })
        assertEquals(TestPage.RESULT, session.page)
        assertEquals(detail.queue, session.queue)
        assertEquals(detail.startedAt, session.startedAt)
        assertEquals(detail.result, session.result)
        act(TestAction.Back)
        assertEquals(TestPage.HISTORY, session.page)
        assertEquals(detail.history, session.history)
    }

    @Test fun arrivalOfScoreTwentyOneClosesOnlyTheEvictedDetailAndKeepsFilters() = with(Device()) {
        inspectFullHistory(1)
        val old = session
        now = paper.deadline
        act(TestAction.Tick)
        assertEquals(TestPage.HISTORY, session.page)
        assertEquals(old.history, session.history)
        assertEquals(19, ledger.visible(assertNotNull(session.history)).size)
        assertNull(session.result)
        assertTrue(session.queue.isEmpty())
        tests.act(old.epoch, TestAction.SwitchCity)
        act(TestAction.Detail(1))
        assertEquals(other, region)
        assertEquals(TestPage.HISTORY, session.page)
    }

    @Test fun delayedSelectionAtTheLastMillisecondIsIncludedOnceAndCannotBeReplaced() {
        for (timeout in listOf(true, false)) with(Device()) {
            open()
            val end = paper.deadline
            val previous = session.epoch
            now = end - 1
            disk.delay = disk.writes + 1
            val choice = answer(false)
            assertTrue(practice.view.busy)
            assertNull(session.choice)
            now = end
            act(TestAction.Go(1), TestAction.Select(item.correct), TestAction.Back, TestAction.Tick)
            assertTrue(ledger.scores.isEmpty())
            if (timeout) {
                practice.timeout()
                assertTrue(practice.view.problem)
                practice.load()
            }
            disk.acknowledge()
            tests.act(previous, TestAction.Confirm)
            val result = ledger.scores.single()
            assertTrue(result.timedOut)
            assertEquals(end, result.finished)
            assertEquals(choice, result.paper.rows.first().option)
            assertEquals(1, result.summary().wrong)
            assertEquals(19, result.summary().unanswered)
            restart()
            assertEquals(listOf(result), ledger.scores)
            assertNull(ledger.draft)
        }
    }

    @Test fun unconfirmedChoiceAndFailedManualSubmitAreResolvedFromDiskAtDeadline() {
        for (manual in listOf(false, true)) with(Device()) {
            open()
            val end = paper.deadline
            now = end - 1
            if (manual) answer(false)
            disk.reject = disk.writes + 1
            if (manual) submit() else answer(false)
            assertTrue(practice.view.problem)
            assertNull(session.result)
            now = end + 5000
            disk.readsFail = true
            practice.load()
            assertTrue(practice.view.problem)
            assertTrue(ledger.scores.isEmpty())
            disk.readsFail = false
            practice.load()
            val score = ledger.scores.single()
            assertTrue(score.timedOut)
            assertEquals(end, score.finished)
            assertEquals(if (manual) 1 else 0, score.summary().wrong)
            assertEquals(if (manual) 19 else 20, score.summary().unanswered)
        }
    }

    @Test fun retryAfterEitherTerminalWriteReusesTheOriginalSubmissionAndIgnoresLateReplies() {
        for (half in 1..2) with(Device()) {
            open()
            val question = item
            answer(false)
            val end = paper.deadline
            now += 1000
            val submitted = now
            disk.delay = disk.writes + half
            submit()
            assertTrue(practice.view.busy)
            assertNull(session.result)
            assertTrue(ledger.scores.isEmpty())
            practice.timeout()
            now = end + 1
            practice.load()
            assertEquals(TestPage.RESULT, session.page)
            assertEquals(disk.files.a, disk.files.b)
            assertFalse(ledger.scores.single().timedOut)
            assertEquals(submitted, ledger.scores.single().finished)
            act(TestAction.Back)
            open()
            val confirmed = progress
            disk.acknowledge()
            assertEquals(confirmed, progress)
            assertEquals(2L, paper.id)
            assertEquals(1L, progress.mistake(question)!!.history.wrong)
        }
    }

    @Test fun historyCanBeReadDuringMissingBankAndRestoresOnlyTheOriginalRegion() = with(Device()) {
        open()
        answer(false)
        submit()
        act(TestAction.Back)
        region = other
        open()
        later()
        val before = ledger
        bank = BankIndex.unavailable
        restart()
        act(TestAction.Resume)
        assertEquals(TestPage.HOME, session.page)
        act(TestAction.History, TestAction.Detail(1))
        assertEquals(TestPage.RESULT, session.page)
        assertEquals(before.scores.single().summary(), session.result)
        act(TestAction.Review(0))
        assertEquals(TestPage.RESULT, session.page)
        assertEquals(before, ledger)
        bank = original
        act(TestAction.Back, TestAction.Detail(1), TestAction.Review(0))
        assertEquals(TestPage.RESULT, session.page)
        assertEquals(other, region)
        act(TestAction.SwitchCity, TestAction.Review(0))
        assertEquals(city, region)
        assertEquals(TestPage.REVIEW, session.page)
        act(TestAction.Back, TestAction.Back, TestAction.Back, TestAction.Resume)
        assertEquals(other, region)
        assertEquals(TestPage.QUESTION, session.page)
        assertEquals(before, ledger)
    }

    @Test fun corruptedPeerCannotResurrectTheOtherDraftOrRemoveTheScore() = with(Device()) {
        open()
        answer(false)
        disk.delay = disk.writes + 1
        submit()
        val files = disk.files
        val damaged = if (files.a!!.contains("\nT|")) files.copy(a = "damaged") else files.copy(b = "damaged")
        disk.files = damaged
        val writes = disk.writes
        restart()
        assertTrue(practice.view.problem)
        assertNull(practice.view.progress)
        act(TestAction.History, TestAction.Resume, TestAction.Start)
        assertEquals(TestPage.HOME, session.page)
        assertEquals(writes, disk.writes)
        assertEquals(damaged, disk.files)
        disk.files = files
        practice.load()
        disk.acknowledge()
        assertEquals(1, ledger.scores.size)
        assertNull(ledger.draft)
        assertEquals(disk.files.a, disk.files.b)
    }

    @Test fun expandingFrom300To360KeepsBothMistakeSourcesAndTheOriginalScore() {
        for (sameBank in listOf(false, true)) {
            verifyExpansion(VisualExpansion.previous, VisualExpansion.index, VisualExpansion.releaseMorning,
                352, sameBank, Format.V3)
        }
    }

    @Test fun expandingFrom360To500PreservesBothSourcesAndDiscardsDraftsAcrossFileFormats() {
        for (format in Format.entries) {
            verifyExpansion(VisualExpansion.index, original, RegionalExpansion.releaseMorning, 490, false, format)
        }
    }

    private enum class Format { V2, V3, MIXED }

    private fun verifyExpansion(
        source: BankIndex, target: BankIndex, day: Long, expected: Int, throughSameBankBuild: Boolean, format: Format,
    ) {
        for (expired in listOf(false, true)) with(Device(source, day)) {
            open()
            val missed = item
            val wrong = answer(false)
            submit()
            act(TestAction.Back)
            val score = ledger.scores.single()
            assertEquals(bank.version, score.paper.rows.first().ref.version)

            practice.setupFromMistakes(Filter(origin = MistakeOrigin.TEST))
            practice.start(city)
            val v = practice.view
            assertEquals(missed.ref(bank.version), v.ref)
            if (missed.media != null) practice.image(v.epoch, assertNotNull(v.ref))
            practice.select(v.epoch, wrong)
            practice.submit(v.epoch)
            assertFalse(assertNotNull(practice.view.feedback).correct)
            practice.back()
            open(TestMode.LONG)
            val blank = progress
            answer(true)
            later()
            val before = progress
            assertTrue(assertNotNull(before.round).feedback)
            assertEquals(1, paper.rows.count { it.option != null })
            if (throughSameBankBuild) {
                restart()
                assertEquals(before, progress)
                act(TestAction.Resume)
                assertEquals(paper.rows.map { it.ref }, session.queue)
                assertEquals(1, session.answers.size)
                later()
            }

            disk.files = when (format) {
                Format.V2 -> RecordFormat.encodeV2(Checkpoint(50, before)).let { Slots(it, it) }
                Format.V3 -> disk.files
                Format.MIXED -> Slots(
                    RecordFormat.encodeV2(Checkpoint(50, blank)), RecordFormat.encode(Checkpoint(51, before)),
                )
            }
            assertEquals(before, RecordFormat.recover(disk.files, source.version).current.progress)
            val previousWrites = disk.writes
            disk.delay = previousWrites + 2
            now = paper.deadline + if (expired) 1L else -1L
            bank = target
            restart()
            // The terminal save mirrors the cancelled paper before the ordinary bank migration.
            assertTrue(practice.view.busy)
            assertEquals(previousWrites + 2, disk.writes)
            assertEquals(disk.files.a, disk.files.b)
            assertTrue(assertNotNull(disk.files.a).startsWith("DLCP3|"))
            assertEquals(before.copy(ledger = before.ledger.copy(draft = null)),
                RecordFormat.recover(disk.files, source.version).current.progress)
            disk.acknowledge()
            assertEquals(previousWrites + 3, disk.writes)
            assertContains(practice.view.notice, "自测作废")
            assertContains(practice.view.notice, "未完练习结束")
            assertEquals(before.copy(version = bank.version, round = null,
                ledger = before.ledger.copy(draft = null)), progress)
            assertEquals(score, ledger.scores.single())
            assertEquals(2L, ledger.high)
            val snapshot = bank.query(ChinaDate.today(now), city)
            assertEquals(expected, snapshot.items.size)
            val row = progress.mistakes(snapshot).single()
            assertEquals(missed, row.item)
            assertEquals(1L, row.history.practiceWrong)
            assertEquals(1L, row.history.testWrong)
            assertEquals(wrong, row.wrongOption.id)
            val migrated = progress
            assertEquals(migrated, RecordFormat.recover(disk.files, bank.version).current.progress)
            restart()
            assertEquals(previousWrites + 3, disk.writes)
            assertEquals(migrated, progress)
            assertNull(ledger.draft)
            assertNull(progress.round)
        }
    }

    @Test fun interruptedBankMigrationCompletesOnceAfterEitherTerminalWriteOrTheVersionSave() {
        for (step in 1..3) with(Device(VisualExpansion.index)) {
            open()
            answer(false)
            submit()
            act(TestAction.Back)
            practice.setup()
            practice.start(city)
            practice.back()
            open(TestMode.LONG)
            answer(true)
            later()
            assertNotNull(progress.round)
            val target = progress.copy(version = original.version, round = null, ledger = ledger.copy(draft = null))
            val previousWrites = disk.writes
            disk.delay = previousWrites + step
            bank = original
            now = paper.deadline + 1L
            restart()
            assertTrue(practice.view.busy)
            assertEquals(step == 1, RecordFormat.recover(disk.files, bank.version).mirror)
            restart()
            assertEquals(target, progress)
            assertEquals(previousWrites + 3, disk.writes)
            disk.acknowledge()
            assertEquals(target, progress)
            assertEquals(target, RecordFormat.recover(disk.files, bank.version).current.progress)
        }
    }

    @Test fun bankOrRuleChangesInvalidateEvenAnExpiredDraftWithoutRegrading() {
        for (rule in listOf(false, true)) with(Device()) {
            open()
            answer(false)
            now = paper.deadline + 1
            if (rule) {
                val draft = ledger.draft!!.copy(paper = paper.copy(rule = "old-rule"))
                val point = Checkpoint(50, progress.copy(ledger = ledger.copy(draft = draft)))
                val data = RecordFormat.encode(point)
                disk.files = Slots(data, data)
            } else bank = BankIndex.load("20990101.1", PublishedBank.asOf, PublishedBank.items)
            restart()
            assertEquals(TestLedger(high = 1), ledger)
            assertTrue(practice.view.notice.contains("作废"))
            assertEquals(bank.version, progress.version)
        }
    }

    @Test fun clockRollbackInvalidatesAgainstBothLiveAndSavedObservations() {
        for (cold in listOf(false, true)) with(Device()) {
            open()
            now += 5000
            act(TestAction.Tick)
            if (cold) later()
            now--
            if (cold) restart() else act(TestAction.Tick)
            assertEquals(TestLedger(high = 1), ledger)
            assertEquals(TestPage.HOME, session.page)
            assertTrue(practice.view.notice.contains("时间回拨"))
        }
    }

    @Test fun coldStartUsesBeijingDateAtDeadlineEvenWhenTheNextDayHasBegun() {
        val midnight = RegionalExpansion.releaseMorning + 14 * 3600_000L
        for (before in listOf(false, true)) with(Device()) {
            now = midnight - TestMode.SHORT.seconds * 1000L - if (before) 1L else 0L
            open()
            val id = item.id
            answer(true)
            bank = BankIndex.load(PublishedBank.version, PublishedBank.asOf,
                PublishedBank.items.map { if (it.id == id) it.copy(until = "2026-12-26") else it })
            now = midnight + 10000
            restart()
            assertNull(ledger.draft)
            assertEquals(if (before) 1 else 0, ledger.scores.size)
            if (before) assertEquals(5, ledger.scores.single().summary().score)
            else assertTrue(ledger.records.isEmpty())
        }
    }

    @Test fun dashboardRequiresVerifiedDataAndPrioritizesTheTimedPaperAcrossCities() = with(Device()) {
        val state = StudyState(bank = original, day = PublishedBank.asOf, region = other)
        fun task(seconds: Int = 120) = state.homeTask(practice.view, seconds)
        assertEquals(HomeTask.START, task())
        assertEquals(HomeTask.WAIT, state.homeTask(practice.view.copy(busy = true), 120))
        assertEquals(HomeTask.WAIT, state.homeTask(practice.view.copy(problem = true), 120))
        assertEquals(HomeTask.UNAVAILABLE, StudyState().homeTask(practice.view, 120))
        practice.setup()
        practice.start(null)
        practice.back()
        assertEquals(HomeTask.RESUME_PRACTICE, task())
        val retained = practice.view.round
        open()
        later()
        restart()
        assertEquals(HomeTask.RESUME_TEST, task())
        assertEquals(HomeTask.WAIT, task(0))
        assertEquals(HomeTask.RESUME_TEST, state.withAppearance(true).homeTask(practice.view, 1))
        assertEquals(retained, practice.view.round)
        now = paper.deadline
        practice.refresh()
        assertEquals(HomeTask.RESUME_PRACTICE, task())
        assertEquals(1, ledger.scores.size)
    }
}
