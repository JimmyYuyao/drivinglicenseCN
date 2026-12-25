package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestAction.*
import kotlin.random.Random
import kotlin.test.*

class SelfTestTest {
    private val version = PublishedBank.version
    private val day = PublishedBank.asOf
    private val bank = BankIndex.load(version, day, PublishedBank.items)
    private val city = ExamRegion.NANJING
    private val nj = bank.query(day, city)
    private val noon = RegionalExpansion.releaseMorning + 2 * 3_600_000L
    private val short = TestMode.SHORT
    private val long = TestMode.LONG
    private val categories = listOf("管理", "通行", "处罚", "事故", "基础", "地方")

    private fun SelfTestSession.step(
        action: TestAction,
        time: Long = noon,
        source: BankSnapshot = nj,
        region: ExamRegion? = city,
        token: Long = epoch,
    ) = act(action, time, region, { source }, token, Random(7))

    private fun begin(
        mode: TestMode = short,
        source: BankSnapshot = nj,
        time: Long = noon,
    ) = SelfTestSession().step(Open).step(Configure(mode)).step(Start, time, source)

    private fun SelfTestSession.fill(correct: Int, wrong: Int = 0): SelfTestSession {
        var session = this
        for (i in 0 until correct + wrong) {
            session = session.step(Go(i))
            val item = nj.find(queue[i])!!
            item.media?.let { session = session.step(Image(it)) }
            val answer = if (i < correct) item.correct else item.options.first { it.id != item.correct }.id
            session = session.step(Select(answer))
        }
        return session
    }

    private fun SelfTestSession.submit() = step(Sheet).step(Submit).step(Confirm)

    @Test fun bothCitiesHaveTheReviewedSupplyByCategoryAndType() {
        for (region in ExamRegion.entries) {
            val items = bank.query(day, region).items
            val old = VisualExpansion.previous.query(VisualExpansion.previous.asOf, region).items
            val visual = VisualExpansion.index.query(VisualExpansion.index.asOf, region).items
            fun counts(rows: List<BankItem>, options: Int) = categories.map { category ->
                rows.count { it.category == category && it.options.size == options }
            }
            assertEquals(292, old.size)
            assertEquals(listOf(20, 36, 29, 13, 12, 14), counts(old, 2))
            assertEquals(listOf(30, 52, 37, 19, 16, 14), counts(old, 4))
            assertEquals(352, visual.size)
            assertEquals(listOf(26, 43, 34, 16, 15, 14), counts(visual, 2))
            assertEquals(listOf(38, 63, 46, 22, 21, 14), counts(visual, 4))
            assertEquals(490, items.size)
            assertEquals(listOf(35, 65, 42, 23, 21, 17), counts(items, 2))
            assertEquals(listOf(51, 97, 58, 33, 31, 17), counts(items, 4))
            assertEquals(setOf("JS006", "JS022"), items.filter {
                it.category == "事故" && it.scope != ContentScope.NATIONAL
            }.map { it.id }.toSet())
        }
    }

    @Test fun actualPapersRespectBothQuotasForEverySeedInBothRegions() {
        for (region in ExamRegion.entries) for (mode in TestMode.entries) {
            val snapshot = bank.query(day, region)
            val pool = TestPool(mode, snapshot, region)
            val seen = mutableSetOf<String>()
            val orders = mutableSetOf<List<BankRef>>()
            val localJudgments = mutableSetOf<Int>()
            val shortPaper = mode == short
            val counts = if (shortPaper) listOf(4, 5, 5, 2, 2, 2) else listOf(20, 25, 25, 10, 10, 10)
            val byId = snapshot.items.associateBy { it.id }
            assertNull(pool.problem)
            repeat(100) { seed ->
                val refs = pool.draw(Random(seed))
                assertEquals(refs, pool.draw(Random(seed)))
                assertEquals(if (shortPaper) 20 else 100, refs.size)
                assertEquals(refs.size, refs.distinctBy { it.id }.size)
                orders.add(refs)
                val items = refs.map { ref ->
                    val item = byId.getValue(ref.id)
                    assertEquals(ref, item.ref(version))
                    assertTrue(item.scope.appliesTo(region))
                    if (item.id in listOf("JS006", "JS022")) assertEquals("事故", item.category)
                    seen += ref.id
                    item
                }
                assertEquals(counts, categories.map { category -> items.count { it.category == category } })
                assertEquals(if (shortPaper) 8 else 40, items.count { it.options.size == 2 })
                assertEquals(if (shortPaper) 12 else 60, items.count { it.options.size == 4 })
                localJudgments += items.count { it.category == "地方" && it.options.size == 2 }
            }
            assertTrue(orders.size > 1 && localJudgments.size > 1)
            assertTrue(seen.containsAll(listOf("JS001", "JS006", "JS022")))
            val njSelected = region == ExamRegion.NANJING
            assertEquals(njSelected, seen.any { it.startsWith("NJ") })
            assertEquals(!njSelected, seen.any { it.startsWith("SZ") })
        }
    }

    @Test fun intervalAllocationMatchesExhaustiveEnumerationOnTinyPools() {
        // In each of three categories try every supply of 0, 1 or 2 of each kind.
        val needs = listOf(1, 2, 1)
        for (sample in 0 until 729) {
            var bits = sample
            val stock = needs.map {
                val pair = bits % 3 to bits / 3 % 3
                bits /= 9
                pair
            }
            val ranges = needs.mapIndexed { i, n ->
                val (j, s) = stock[i]
                maxOf(0, n - s)..minOf(n, j)
            }
            val valid = mutableListOf<List<Int>>()
            for (a in 0..1) for (b in 0..2) for (c in 0..1) {
                val picks = listOf(a, b, c)
                if (picks.indices.all { picks[it] <= stock[it].first && needs[it] - picks[it] <= stock[it].second }) {
                    valid += picks
                }
            }
            for (target in 0..4) {
                val expected = valid.filter { it.sum() == target }
                val plan = JudgmentQuotas(ranges, target)
                assertEquals(expected.isNotEmpty(), plan.feasible)
                if (plan.feasible) assertTrue(plan.draw(Random(sample)) in expected)
            }
        }
    }

    @Test fun unavailableAndImpossiblePoolsCannotStartOrSilentlyShortenAPaper() {
        val setup = SelfTestSession().step(Open, region = null)
        assertTrue(setup.active)
        assertEquals(short, setup.mode)
        assertFalse(setup.running)
        assertNotNull(short.problem(nj, null))
        assertTrue(setup.step(Start, region = null).queue.isEmpty())
        assertFalse(setup.step(Back).active)
        for (status in BankStatus.entries.filterNot { it == BankStatus.AVAILABLE }) {
            assertNotNull(short.problem(nj.copy(status = status), city))
        }
        val noLocal = nj.copy(items = nj.items.filterNot { it.category == "地方" })
        assertTrue(begin(source = noLocal).notice.contains("地方"))
        val limited = nj.copy(items = nj.items.filterNot { it.category == "事故" } +
            nj.items.filter { it.category == "事故" }.take(2))
        assertNull(short.problem(limited, city))
        val attempt = begin(long, limited)
        assertEquals(TestPage.SETUP, attempt.page)
        assertEquals(long, attempt.mode)
        assertTrue(attempt.notice.contains("事故"))
        assertFalse(attempt.running)
        assertEquals(0L, attempt.startedAt)
        val onlyManagementJudgments = nj.items.filter {
            (it.category == "管理") == (it.options.size == 2)
        }
        assertTrue(onlyManagementJudgments.count { it.options.size == 2 } >= 8)
        assertTrue(onlyManagementJudgments.count { it.options.size == 4 } >= 12)
        val denied = begin(source = nj.copy(items = onlyManagementJudgments))
        assertTrue(denied.notice.contains("组合"))
        assertFalse(denied.running)
        val singleKind = nj.copy(items = nj.items.filterNot { it.category == "通行" && it.options.size == 2 })
        val drawn = begin(source = singleKind)
        assertEquals(20, drawn.queue.size)
        assertEquals(8, drawn.queue.count { singleKind.find(it)!!.options.size == 2 })
    }

    @Test fun duplicateIdentityUnknownCategoryAndMissingImageAreHandledBeforeDrawing() {
        val first = nj.items.first()
        assertEquals(begin().queue, begin(source = nj.copy(items = nj.items + first)).queue)
        for (bad in listOf(first.copy(revision = first.revision + 1),
            first.copy(stem = "同号冲突"), first.copy(id = "X001", category = "其他"))) {
            assertFalse(begin(source = nj.copy(items = nj.items + bad)).running)
        }
        val unavailable = nj.items.mapNotNull { it.media }.toSet()
        val missing = bank.query(day, city, unavailable)
        assertTrue(missing.missingCount > 0)
        val paper = begin(long, missing)
        assertEquals(100, paper.queue.size)
        assertTrue(paper.queue.all { nj.find(it)!!.media == null })
        val expired = nj.items.first { it.category == "管理" }
        val test = BankIndex.load(version, day, nj.items.map {
            if (it == expired) it.copy(from = "2025-01-01", until = "2026-01-01") else it
        })
        val eligible = test.query(day, city)
        assertNull(eligible.find(expired.ref(version)))
        assertEquals(20, begin(source = eligible).queue.size)
    }

    @Test fun changingOneChoiceDoesNotAnswerTheSkippedQuestionOrRevealAnyResults() {
        val session = begin()
        val item = nj.find(session.current!!)!!
        val ready = item.media?.let { session.step(Image(it)) } ?: session
        val picked = ready.step(Select("b"))
        assertEquals(picked, picked.step(Select("unknown")))
        val sheet = picked.step(Go(2)).step(Sheet)
        assertNull(sheet.choice)
        assertEquals(1, sheet.firstUnanswered)
        assertEquals(sheet, sheet.step(Select("a")))
        assertEquals(sheet, sheet.step(Go(20)))
        val revisited = sheet.step(Go(0))
        assertEquals("b", revisited.choice)
        val changed = (item.media?.let { revisited.step(Image(it)) } ?: revisited).step(Select("a"))
        assertEquals("a", changed.choice)
        assertEquals(1, changed.answers.size)
        assertEquals(1, changed.firstUnanswered)
        assertNull(changed.result)
        assertEquals(changed, changed.step(Confirm))
        val last = changed.step(Go(19))
        assertTrue(last.running)
        val cancelSubmit = last.step(Sheet).step(Submit).step(Back)
        assertEquals(TestPage.SHEET, cancelSubmit.page)
        val restored = cancelSubmit.step(Back).step(Back).step(Back)
        assertEquals(TestPage.QUESTION, restored.page)
        assertEquals(last.index, restored.index)
        assertEquals(last.answers, restored.answers)
        val abandoned = restored.step(Back).step(Confirm)
        assertFalse(abandoned.active)
        assertTrue(abandoned.answers.isEmpty())
        assertNull(abandoned.result)
    }

    @Test fun scoringCountsMissesSeparatelyWithBoundariesAndFrozenCategoryTotals() {
        for (mode in TestMode.entries) {
            val cases = if (mode == short) listOf(17 to 85, 18 to 90, 20 to 100)
                else listOf(89 to 89, 90 to 90, 100 to 100)
            val empty = begin(mode).submit().result!!
            assertEquals(0, empty.score)
            assertEquals(0, empty.wrong)
            assertEquals(mode.count, empty.unanswered)
            assertEquals(categories.toSet(), empty.byCategory.keys)
            for ((correct, score) in cases) {
                val wrong = if (correct == mode.count) 0 else 1
                val test = begin(mode).fill(correct, wrong)
                assertEquals(if (correct + wrong == mode.count) -1 else correct + wrong, test.firstUnanswered)
                val submitted = test.submit()
                val result = assertNotNull(submitted.result)
                assertFalse(result.timedOut || submitted.running)
                assertEquals(score, result.score)
                assertEquals(90, mode.passMark)
                assertEquals(correct, result.correct)
                assertEquals(wrong, result.wrong)
                assertEquals(mode.count, result.correct + result.wrong + result.unanswered)
                val expected = test.queue.take(correct).map { nj.find(it)!!.category }
                assertEquals(categories.associateWith { c -> expected.count { it == c } }, result.byCategory)
                assertEquals(submitted, submitted.step(Review(0)))
                assertEquals(submitted, submitted.step(Confirm))
                assertEquals(submitted, submitted.step(Select("a")))
                if (wrong == 0) {
                    assertTrue(result.wrongIndices.isEmpty() && result.unansweredIndices.isEmpty())
                } else {
                    assertEquals(listOf(correct), result.wrongIndices)
                    val mistake = submitted.step(Review(correct))
                    assertEquals(TestPage.REVIEW, mistake.page)
                    assertNotNull(mistake.choice)
                    assertTrue(mistake.step(ToggleReasons).expanded)
                    val missed = mistake.step(Back).step(Review(correct + 1))
                    assertNull(missed.choice)
                    assertFalse(missed.expanded)
                    assertEquals(result, missed.result)
                }
                assertNull(submitted.step(Back).result)
            }
        }
    }

    @Test fun deadlineWinsAgainstEditsAbandonmentAndDoubleSubmission() {
        for (mode in TestMode.entries) {
            val opened = begin(mode)
            val duration = if (mode == short) 540 else 2700
            assertEquals(duration, opened.remainingSeconds)
            assertEquals(noon + duration * 1000L, opened.deadline)
            val at = opened.deadline
            val item = nj.find(opened.current!!)!!
            val ready = item.media?.let { opened.step(Image(it)) } ?: opened
            val first = ready.step(Select("b"), at - 1)
            assertEquals(1, first.remainingSeconds)
            val late = first.step(Select("a"), at)
            assertEquals("b", late.choice)
            assertEquals(0, late.remainingSeconds)
            val expired = assertNotNull(late.result)
            assertTrue(expired.timedOut)
            assertEquals(duration, expired.elapsedSeconds)
            assertEquals(late, late.step(Confirm, at))
            assertEquals(late, late.step(Tick, at + 1500, token = first.epoch))
            val quit = first.step(Back, at - 1)
            assertEquals(TestPage.QUIT, quit.page)
            assertEquals(late.result, quit.step(Confirm, at).result)
            val prompt = first.step(Sheet, at - 1).step(Submit, at - 1)
            assertEquals(late.result, prompt.step(Back, at).result)
            assertEquals(late.result, prompt.step(Confirm, at + 1).result)
            val manual = prompt.step(Confirm, at - 1)
            val onTime = assertNotNull(manual.result)
            assertFalse(onTime.timedOut)
            assertEquals(duration - 1, onTime.elapsedSeconds)
            assertEquals(manual, manual.step(Confirm, at))
        }
    }

    @Test fun expiredTimersAndTimeReversalCannotResumeOrExtendAnExam() {
        val setup = SelfTestSession().step(Open)
        val first = setup.step(Start)
        assertEquals(first, first.step(Start, token = setup.epoch))
        val next = first.submit().step(Back).step(Open).step(Start)
        assertEquals(next, next.step(Tick, next.deadline + 1, token = first.epoch))
        val resumed = next.step(Tick, noon + 90_001)
        assertEquals(450, resumed.remainingSeconds)
        assertEquals(next.deadline, resumed.deadline)
        // An absolute timestamp unchanged by a time zone switch is not a rollback.
        assertEquals(resumed, resumed.step(Tick, noon + 90_001))
        val aborted = resumed.step(Select("a"), noon + 90_000)
        assertEquals(TestPage.SETUP, aborted.page)
        assertTrue(aborted.notice.contains("时间"))
        assertNull(aborted.result)
        assertTrue(aborted.answers.isEmpty())
    }

    @Test fun lateWakeUpScoresAtTheDeadlineAndReviewsOnlyTodaysValidItems() {
        val midnight = noon + 12 * 3_600_000
        val today = "2026-12-25"
        val tomorrow = "2026-12-26"
        assertEquals(today, ChinaDate.today(midnight - 1))
        assertEquals(tomorrow, ChinaDate.today(midnight))
        val rows = nj.items.map { it.copy(from = "2026-01-01", until = tomorrow) }
        val expires = BankIndex.load(version, day, rows)
        val before = expires.query(today, city)
        val after = expires.query(tomorrow, city)
        fun at(minute: Int) = begin(source = before, time = midnight - minute * 60_000L)
        fun SelfTestSession.resume(action: TestAction, now: Long) =
            act(action, now, city, { expires.query(it, city) })
        val early = at(20)
        val resumed = early.resume(Tick, midnight + 600_000)
        assertEquals(TestPage.RESULT, resumed.page)
        val result = assertNotNull(resumed.result)
        assertEquals(540, result.elapsedSeconds)
        assertTrue(result.timedOut)
        assertEquals(TestPage.RESULT, resumed.step(Review(0), midnight + 600_001, after).page)
        val review = early.resume(Tick, early.deadline).step(Review(1), early.deadline, before)
        assertEquals(TestPage.REVIEW, review.page)
        val filtered = review.resume(Tick, midnight)
        assertEquals(TestPage.RESULT, filtered.page)
        assertEquals(resumed.result, filtered.result)
        assertTrue(filtered.notice.isNotEmpty())
        for (minutes in listOf(9, 8)) {
            val invalid = at(minutes).resume(Tick, midnight)
            assertEquals(TestPage.SETUP, invalid.page)
            assertFalse(invalid.running)
            assertNull(invalid.result)
            assertTrue(invalid.notice.isNotEmpty())
        }
        val prompt = at(8).step(Sheet, midnight - 1, before).step(Submit, midnight - 1, before)
        assertNull(prompt.resume(Confirm, midnight).result)
        assertNotNull(prompt.resume(Confirm, midnight - 1).result)
    }

    @Test fun everyReferenceMattersEvenAfterAnsweringOrSkippingIt() {
        val test = begin().fill(1).step(Go(3))
        val ref = test.queue.first()
        val last = test.queue.last()
        val changes = listOf(
            nj.copy(version = "20990101.1"),
            nj.copy(items = nj.items.filterNot { it.id == ref.id }),
            nj.copy(items = nj.items.filterNot { it.id == last.id }),
            nj.copy(items = nj.items.map { if (it.id == ref.id) it.copy(revision = it.revision + 1) else it }),
            nj.copy(status = BankStatus.UNAVAILABLE),
        )
        for (invalid in changes) {
            val interrupted = test.step(Tick, test.deadline, invalid)
            assertEquals(TestPage.SETUP, interrupted.page)
            assertTrue(interrupted.notice.isNotEmpty())
            assertNull(interrupted.result)
            assertTrue(interrupted.answers.isEmpty())
        }
        assertFalse(test.step(Tick, region = ExamRegion.KUNSHAN).running)
    }

    @Test fun imagesRequireTheLiveQuestionAndAnOldCallbackCannotInvalidateANewPaper() {
        val media = "assets://bank/scene.png"
        val source = nj.copy(items = nj.items.map { it.copy(media = media, alt = "情境") })
        val unloaded = begin(source = source)
        assertTrue(unloaded.acceptsImage(unloaded.epoch, media, source))
        assertEquals(unloaded, unloaded.step(Select("b"), source = source))
        assertFalse(unloaded.step(Image("wrong"), source = source).loaded)
        val skipped = unloaded.step(Go(1), source = source)
        assertFalse(skipped.acceptsImage(unloaded.epoch, media, source))
        assertFalse(skipped.step(Image(media), source = source, token = unloaded.epoch).loaded)
        val picked = skipped.step(Image(media), source = source).step(Select("b"), source = source)
        val zoom = picked.step(Zoom, source = source)
        assertTrue(zoom.zoom)
        assertEquals("b", zoom.step(Select("a"), source = source).choice)
        assertEquals("b", zoom.step(Back, source = source).choice)
        val lost = source.copy(items = source.items.filterNot { it.id == zoom.current!!.id })
        val aborted = zoom.step(Tick, zoom.deadline, lost)
        assertEquals(TestPage.SETUP, aborted.page)
        assertFalse(aborted.zoom)
        assertNull(aborted.result)
        val restarted = aborted.step(Start, source = source)
        assertFalse(restarted.acceptsImage(zoom.epoch, media, source))
        val result = unloaded.step(Tick, unloaded.deadline, source)
        val review = result.step(Review(1), source = source).step(Image(media), source = source)
        val enlarged = review.step(Zoom, source = source)
        assertTrue(enlarged.zoom)
        val closed = enlarged.step(Tick, source = lost)
        assertEquals(TestPage.RESULT, closed.page)
        assertFalse(closed.zoom)
        assertEquals(result.result, closed.result)
        assertEquals(closed, closed.step(Review(1), source = lost))
    }

    @Test fun practiceReadsLeaveADifferentCityTestAloneAndNeverRewriteTheRound() {
        val ks = bank.query(day, ExamRegion.KUNSHAN)
        val initial = Practice(version).start(ks, ExamRegion.KUNSHAN, Filter(), Mode.RANDOM, 1, random = Random(9))
        val answered = initial.submit(ks, 1, initial.round!!.current, "b", true)
        val slots = Slots(RecordFormat.encode(Checkpoint(1, initial)), RecordFormat.encode(Checkpoint(2, answered)))
        for (status in listOf("ok", "failure", "timeout")) {
            var writes = 0
            lateinit var reply: (Slots?) -> Unit
            val disk = object : PracticeStore {
                override fun read(done: (Slots?) -> Unit) { reply = done }
                override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) { writes++ }
            }
            var test = SelfTestSession()
            val flow = PracticeFlow(disk, version, { bank.query(day, it) }) {
                test = test.step(Tick)
            }
            flow.load()
            test = begin().fill(1, 1).step(Sheet)
            val before = test
            if (status == "timeout") flow.timeout()
            reply(if (status == "failure") null else slots)
            assertEquals(before, test)
            test = test.step(Submit).step(Confirm).step(Back)
            flow.refresh()
            assertFalse(test.active)
            if (status == "ok") {
                flow.resume()
                assertEquals(answered, flow.view.progress)
                assertEquals(ExamRegion.KUNSHAN, flow.view.round!!.region)
                assertEquals("b", flow.view.feedback!!.option)
            } else assertTrue(flow.view.problem)
            assertEquals(0, writes)
        }
    }

    @Test fun practiceCanStillRemoveAnExpiredQuestionAndMigrateCompatibleHistory() {
        val ks = ExamRegion.KUNSHAN
        val original = bank.query(day, ks)
        val started = Practice(version).start(original, ks, Filter(ContentScope.SUZHOU_CITYWIDE), Mode.NEW, 1)
        val first = started.round!!.current
        val item = original.find(first)!!
        val wrong = item.options.first { it.id != item.correct }.id
        val saved = started.submit(original, 1, first, wrong, true).advance(1, first)
        val expires = saved.round!!.current
        var snapshot = original
        var slots = Slots(RecordFormat.encode(Checkpoint(3, saved)))
        var writes = 0
        val store = object : PracticeStore {
            override fun read(done: (Slots?) -> Unit) = done(slots)
            override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) {
                assertEquals(slots, expected)
                writes++
                slots = if (slot == 0) slots.copy(a = content) else slots.copy(b = content)
                done(slots)
            }
        }
        val test = begin().fill(1)
        val practice = PracticeFlow(store, version, { snapshot }) {}
        practice.load()
        assertEquals(0, writes)
        snapshot = original.copy(items = original.items.filterNot { it.id == expires.id })
        practice.refresh()
        assertEquals(1, writes)
        assertFalse(expires in practice.view.round!!.queue)
        assertEquals(test, test.step(Tick))
        snapshot = snapshot.copy(version = "20991231.1")
        practice.refresh()
        assertEquals(2, writes)
        val migrated = RecordFormat.recover(slots, snapshot.version).current.progress
        assertNull(migrated.round)
        assertEquals(saved.matches(item), migrated.matches(item))
        assertEquals(1L, migrated.matches(item)!!.wrong)
        val aborted = test.step(Tick, source = nj.copy(version = snapshot.version))
        assertFalse(aborted.running)
        assertNull(aborted.result)
    }
}
