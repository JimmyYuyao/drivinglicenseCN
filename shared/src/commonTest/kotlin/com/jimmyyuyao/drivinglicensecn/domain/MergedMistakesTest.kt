package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import kotlin.random.Random
import kotlin.test.*

class MergedMistakesTest {
    private val version = PublishedBank.version
    private val day = PublishedBank.asOf
    private val index = BankIndex.load(version, day, PublishedBank.items)
    private val city = ExamRegion.NANJING
    private val nj = index.query(day, city)
    private val light = nj.items.single { it.id == "T001" }
    private val empty = Practice(version)
    private val all = Filter()
    private val tests = Filter(origin = MistakeOrigin.TEST)
    private val daily = Filter(origin = MistakeOrigin.PRACTICE)
    private val short by lazy { sample(TestMode.SHORT) }
    private val long by lazy { sample(TestMode.LONG) }

    // Use actual dual-quota papers with a common reference question in both lengths.
    private fun sample(mode: TestMode): List<BankItem> {
        val pool = TestPool(mode, nj, city)
        for (seed in 0..200) {
            val refs = pool.draw(Random(seed))
            if (light.ref(version) !in refs) continue
            val items = refs.map { requireNotNull(nj.find(it)) }
            if (mode == TestMode.SHORT || items.any { it.scope == ContentScope.NANJING } &&
                items.any { it.scope == ContentScope.JIANGSU }) return items
        }
        error("No suitable reference paper")
    }

    private fun BankItem.wrong() = options.first { it.id != correct }.id

    private fun Practice.exam(mode: TestMode, answers: Map<BankItem, String>): Practice {
        val items = if (mode == TestMode.SHORT) short else long
        require(items.containsAll(answers.keys))
        val rows = items.map { item ->
            TestRow(item.ref(version), item.scope, item.category, answers[item], answers[item] == item.correct)
        }
        val id = ledger.high + 1
        val start = RegionalExpansion.releaseMorning + id * 3600000L
        val paper = TestPaper(id, city, mode, mode.version, start, start + mode.seconds * 1000L, rows)
        val draft = TestDraft(paper.copy(rows = rows.map { it.copy(correct = false) }), 0, start)
        val pending = copy(ledger = ledger.copy(high = id, draft = draft))
        assertEquals(mistakes(nj), pending.mistakes(nj))
        val score = TestScore(paper, start + 1000, false)
        val saved = pending.settle(score)
        assertEquals(saved, saved.settle(score))
        return saved
    }

    private fun Practice.answer(item: BankItem, choice: String, keepFeedback: Boolean = false): Practice {
        val ref = item.ref(version)
        val round = Round(serial + 1, city, all, Mode.RANDOM, listOf(ref))
        val next = copy(round = round).submit(nj, round.id, ref, choice, true)
        return if (keepFeedback) next else next.advance(round.id, ref)
    }

    private fun Practice.slots(): Slots {
        val content = RecordFormat.encode(Checkpoint(100, this))
        return Slots(content, content)
    }

    @Test fun focusFollowsTheChosenSourceAndUsesDistinctCurrentlyWrongItems() {
        val same = long.first { it != light && it.scope == light.scope && it.category == light.category }
        val other = long.first { it.scope == ContentScope.NATIONAL && it.category != light.category }
        val saved = empty.answer(light, light.wrong()).exam(TestMode.LONG,
            listOf(light, same, other).associateWith { it.wrong() })
        val session = ReviewSession().list(tests, false)
        val group = assertNotNull(ReviewCatalog(nj, saved).focus(session, city))
        assertEquals(2, group.count)
        assertEquals(tests.copy(scope = ContentScope.NATIONAL, category = "通行"), group.filter)
        assertEquals(listOf(light.id, same.id).sorted(), group.refs.map { it.id })
        val cleared = saved.copy(ledger = saved.ledger.copy(scores = emptyList()))
        assertEquals(group, ReviewCatalog(nj, cleared).focus(session, city))
        assertNull(ReviewCatalog(nj, saved).focus(session.list(daily, false), city))
        assertEquals(2, ReviewCatalog(nj, saved).focus(session.list(all, false), city)?.count)
        assertNull(ReviewCatalog(nj, saved.answer(same, same.correct)).focus(session, city))
    }

    @Test fun filtersUseEitherPastErrorWhileStatusAndLatestMistakeStayGlobal() {
        val once = empty.answer(light, "b")
        val twice = once.exam(TestMode.SHORT, mapOf(light to "c"))
        val corrected = twice.exam(TestMode.LONG, mapOf(light to "a"))
        val skipped = corrected.exam(TestMode.SHORT, emptyMap())
        assertEquals(once.records, skipped.records)
        assertEquals(once.serial, skipped.serial)
        assertEquals(corrected.mistakes(nj), skipped.mistakes(nj))
        val catalog = ReviewCatalog(nj, skipped)
        for (filter in listOf(all, daily, tests)) {
            val row = catalog.group(filter, true).single()
            assertEquals(1L, row.history.practiceWrong)
            assertEquals(1L, row.history.testWrong)
            assertEquals(2L, row.history.wrong)
            assertEquals(TestMode.SHORT, row.history.errorMode)
            assertEquals("c", row.wrongOption.id)
            assertTrue(row.wrongOption.mistake!!.contains("停止线"))
            assertTrue(catalog.group(filter, false).isEmpty())
            assertTrue(skipped.candidates(nj, filter, Mode.REVIEW).isEmpty())
        }
        val again = skipped.exam(TestMode.LONG, mapOf(light to "b"))
        val row = ReviewCatalog(nj, again).group(daily, false).single()
        assertEquals(3L, row.history.wrong)
        assertEquals(2L, row.history.testWrong)
        assertEquals(TestMode.LONG, row.history.errorMode)
        assertEquals("b", row.wrongOption.id)
        val latest = again.answer(light, "c")
        assertNull(ReviewCatalog(nj, latest).group(tests, false).single().history.errorMode)
        assertEquals(4L, latest.mistakes(nj).single().history.wrong)
    }

    @Test fun scoreEvictionAndRemovalKeepTestOnlyMistakesOutOfPracticeCoverage() {
        var saved = empty.exam(TestMode.SHORT, mapOf(light to "b"))
        repeat(20) { saved = saved.exam(TestMode.SHORT, emptyMap()) }
        assertEquals(20, saved.ledger.scores.size)
        assertTrue(saved.ledger.scores.none { it.paper.id == 1L })
        saved = saved.copy(ledger = saved.ledger.copy(scores = emptyList()))
        val reopened = RecordFormat.recover(saved.slots(), version).current.progress
        assertTrue(reopened.records.isEmpty())
        assertEquals(0L, reopened.serial)
        assertTrue(light in reopened.candidates(nj, all, Mode.NEW))
        assertEquals(listOf(light), reopened.candidates(nj, tests, Mode.REVIEW))
        assertTrue(reopened.candidates(nj, daily, Mode.REVIEW).isEmpty())
        val active = reopened.start(nj, city, tests, Mode.REVIEW, 101)
        val fixed = active.submit(nj, 101, light.ref(version), "a", true)
        assertEquals(1L, fixed.serial)
        assertEquals(0L, fixed.matches(light)?.wrong)
        assertFalse(light in fixed.candidates(nj, all, Mode.NEW))
        assertTrue(fixed.candidates(nj, tests, Mode.REVIEW).isEmpty())
        assertEquals(1L, ReviewCatalog(nj, fixed).group(tests, true).single().history.wrong)
        assertEquals(reopened.ledger, fixed.ledger)
    }

    @Test fun orderByPracticeSerialThenPaperThenIdEvenWhenCorrectedLater() {
        val items = long.sortedBy { it.id }
        val a = items.first()
        val b = items[1]
        val c = items.last()
        val first = empty.answer(c, c.wrong()).exam(TestMode.LONG, mapOf(b to b.wrong(), a to a.wrong()))
        assertEquals(listOf(a, b, c), first.candidates(nj, all, Mode.REVIEW))
        val next = first.exam(TestMode.LONG, mapOf(c to c.wrong()))
        assertEquals(listOf(c, a, b), next.candidates(nj, tests, Mode.REVIEW))
        val last = next.answer(b, b.wrong())
        assertEquals(listOf(b, c, a), last.candidates(nj, tests, Mode.REVIEW))
        val corrected = last.answer(b, b.correct).answer(a, a.correct).answer(c, c.correct)
        assertEquals(listOf(b, c, a), ReviewCatalog(nj, corrected).group(tests, true).map { it.item })
    }

    @Test fun sourceAndScopeIntersectAndOnlyCurrentIdentitiesCanBeRead() {
        val local = long.first { it.scope == ContentScope.NANJING }
        val province = long.first { it.scope == ContentScope.JIANGSU }
        val saved = empty.exam(TestMode.LONG, listOf(light, local, province).associateWith { it.wrong() })
        fun ids(region: ExamRegion?) = saved.candidates(index.query(day, region), tests, Mode.REVIEW).toSet()
        assertEquals(setOf(light, local, province), ids(city))
        assertEquals(setOf(light, province), ids(ExamRegion.KUNSHAN))
        assertEquals(setOf(light), ids(null))
        assertEquals(listOf(local), saved.candidates(nj, tests.copy(scope = local.scope), Mode.REVIEW))
        val changed = nj.copy(version = "20990101.1", items = listOf(
            light.copy(options = light.options.reversed()),
            local.copy(revision = local.revision + 1),
            province.copy(scope = ContentScope.NATIONAL),
        ))
        val updated = saved.reconcile(changed)
        assertEquals(light.wrong(), updated.mistakes(changed).single().wrongOption.id)
        val invalidOption = light.copy(options = light.options.filterNot { it.id == light.wrong() })
        assertNull(updated.mistake(invalidOption))
        assertTrue(saved.mistakes(changed).isEmpty())
    }

    @Test fun secondPageUsesWholeFilteredQueueAndCardsReturnToTheSameSource() {
        val traffic = tests.copy(scope = ContentScope.NATIONAL, category = "通行")
        val selected = long.filter { it.category == "通行" }.take(12).sortedBy { it.id }
        val other = nj.items.first { it.category == "通行" && it !in selected }
        val extra = long.first { it.scope == ContentScope.NANJING }
        val saved = empty.exam(TestMode.LONG, (selected + extra).associateWith { it.wrong() })
            .answer(other, other.wrong())
        val catalog = ReviewCatalog(nj, saved)
        val page = ReviewSession().open(catalog, true).list(traffic, false, 1)
        assertEquals(2, catalog.pages(page))
        val card = page.inspect(catalog, selected[8].ref(version)).begin(catalog)
        assertEquals(selected, catalog.deck(card))
        val back = card.step(catalog, -1).back().back()
        assertEquals(1, back.sheet)
        assertEquals(traffic, back.filter)
        val round = saved.start(nj, city, back.filter, Mode.REVIEW, 3)
        assertEquals(selected.take(10).map { it.ref(version) }, round.round!!.queue)
        assertEquals(saved.records, round.records)
        val changed = round.exam(TestMode.LONG, mapOf(selected.first() to selected.first().correct))
        assertNotEquals(round.candidates(nj, traffic, Mode.REVIEW), changed.candidates(nj, traffic, Mode.REVIEW))
        val restored = RecordFormat.recover(changed.slots(), version).current.progress
        assertEquals(round.round, restored.reconcile(nj).round)
        val corrected = saved.exam(TestMode.LONG, mapOf(selected[8] to selected[8].correct))
        val updated = ReviewCatalog(nj, corrected)
        assertEquals(ReviewPage.BOOK, card.normalize(updated).page)
        assertEquals(traffic, card.normalize(updated).filter)
        assertTrue(card.normalize(updated).notice.isNotEmpty())
    }

    @Test fun savedFeedbackAndCurrentStatusAreIndependentInBothDirections() {
        for (correct in listOf(true, false)) {
            val original = empty.answer(light, if (correct) "a" else "b", keepFeedback = true)
            val saved = original.exam(TestMode.SHORT, mapOf(light to if (correct) "b" else "a"))
            val restored = RecordFormat.recover(saved.slots(), version).current.progress
            val view = PracticeView(progress = restored, screen = Screen.QUESTION, busy = false)
            assertEquals(original.round, view.round)
            assertEquals(correct, view.feedback!!.correct)
            assertEquals(!correct, restored.mistake(light)!!.history.last.correct)
            assertEquals(1L, restored.mistake(light)!!.history.wrong)
            assertEquals(restored, restored.submit(nj, 1, light.ref(version), "a", true))
        }
    }

    @Test fun cancellationAndLossOfCandidatesPreserveOriginalPractice() {
        val saved = empty.start(nj, city, all, Mode.NEW, 1)
            .exam(TestMode.SHORT, mapOf(light to "b"))
        val disk = saved.slots()
        val store = object : PracticeStore {
            override fun read(done: (Slots?) -> Unit) = done(disk)
            override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) =
                fail("No replacement was confirmed")
        }
        var bank = nj
        val flow = PracticeFlow(store, version, { bank }) {}
        flow.load()
        flow.setupFromMistakes(tests)
        flow.start(city)
        assertEquals(Screen.REPLACE, flow.view.screen)
        flow.back()
        assertEquals(tests, flow.view.filter)
        assertTrue(flow.view.fromMistakes)
        flow.start(city)
        bank = nj.copy(items = nj.items - light)
        flow.start(city, confirm = true)
        assertEquals(Screen.SETUP, flow.view.screen)
        assertTrue(flow.view.notice.isNotBlank())
        assertEquals(saved, flow.view.progress)
    }

    @Test fun anExhaustedCounterNeverWrapsOrPublishesAnotherWrongAnswer() {
        val once = empty.exam(TestMode.SHORT, mapOf(light to "b"))
        val full = once.ledger.records.getValue(light.id).copy(wrong = Long.MAX_VALUE)
        val saved = once.copy(ledger = once.ledger.copy(records = mapOf(light.id to full)))
        val started = saved.start(nj, city, tests, Mode.REVIEW, 2)
        assertEquals(Long.MAX_VALUE, started.mistake(light)!!.history.wrong)
        assertEquals(started, started.submit(nj, 2, light.ref(version), "b", true))
    }
}
