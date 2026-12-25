package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import kotlin.random.Random
import kotlin.test.*

class FocusRetryTest {
    private val city = ExamRegion.NANJING
    private val start = RegionalExpansion.releaseMorning
    private val bank = BankIndex.load(PublishedBank.version, PublishedBank.asOf, PublishedBank.items)
        .query(PublishedBank.asOf, city)
    private val version = bank.version

    private fun attempt(item: BankItem, serial: Long, correct: Boolean = false): Attempt {
        val option = if (correct) item.correct else item.options.first { it.id != item.correct }.id
        return Attempt(item.ref(version), item.scope, option, correct, serial)
    }

    private fun Practice.withAttempt(value: Attempt): Practice {
        val old = records[value.ref.id]
        val entry = History((old?.total ?: 0L) + 1, (old?.wrong ?: 0L) + if (value.correct) 0 else 1,
            value, if (value.correct) old?.error else value)
        return copy(serial = value.serial, records = records + (value.ref.id to entry))
    }

    /** Produce a real queue. Only the final verdicts are fixture data. */
    private fun score(wrong: Set<Int>, skipped: Set<Int> = emptySet(), mode: TestMode = TestMode.SHORT): TestScore {
        val session = SelfTestSession(TestPage.SETUP, mode, city)
            .act(TestAction.Start, start, city, { bank }, random = Random(16))
        val paper = session.draft(1, bank).paper
        val rows = paper.rows.mapIndexed { index, row ->
            if (index + 1 in skipped) row
            else {
                val answer = attempt(requireNotNull(bank.find(row.ref)), 0, index + 1 !in wrong)
                row.copy(option = answer.option, correct = answer.correct)
            }
        }
        return TestScore(paper.copy(rows = rows), start + 60_000L, false)
    }

    private fun TestScore.settled() = Practice(version,
        ledger = TestLedger(high = paper.id, draft = TestDraft(paper, 0, finished))).settle(this)

    private fun TestScore.preview(data: Practice = settled(), pool: BankSnapshot = bank): RetryPlan {
        val exam = detail(pool, 4, ScoreFilter())
        return assertNotNull(PracticeView(progress = data, busy = false).retryPlan(exam, pool, city))
    }

    @Test fun dailyResultExcludesUnrelatedMistakesAndRespectsPositionEvenAfterAReview() {
        val items = bank.items.filter { it.scope == ContentScope.NATIONAL }.take(19)
        val old = items.takeLast(9).mapIndexed { i, item -> attempt(item, i + 1L) }
        for (wrong in listOf(0, 1, 10)) {
            val answers = items.take(10).mapIndexed { index, item -> attempt(item, 10L + index, index < 10 - wrong) }
            val data = (old + answers).fold(Practice(version)) { state, answer -> state.withAttempt(answer) }
            val result = Round(10, null, Filter(origin = MistakeOrigin.TEST), Mode.REVIEW,
                answers.map { it.ref }, answers, feedback = true)
            val view = PracticeView(data, Screen.RESULT, result = result, busy = false, epoch = 3)
            val home = SelfTestSession()
            val plan = assertNotNull(view.retryPlan(home, bank, null))
            assertEquals(MistakeOrigin.PRACTICE, plan.origin)
            assertEquals((1..10).toList().takeLast(wrong), plan.positions)
            assertEquals(answers.takeLast(wrong).map { it.ref }, plan.refs)
            assertEquals(wrong + 9, data.mistakes(bank).size)
            assertNull(view.copy(busy = true).retryPlan(home, bank, null))
            assertNull(view.copy(problem = true).retryPlan(home, bank, null))
            assertNull(view.retryPlan(home, bank, city))
            assertNotEquals(plan, view.copy(epoch = 5).retryPlan(home, bank, null))
            assertNull(plan.round(50, -1))
            assertNull(plan.round(50, plan.batches.size))
        }
    }

    @Test fun paperKeepsItsOriginalScoreAndSkippedRowsWhileMistakesChange() {
        val original = score(setOf(3, 9, 16), setOf(19))
        val ninth = requireNotNull(bank.find(original.paper.rows[8].ref))
        val skipped = requireNotNull(bank.find(original.paper.rows[18].ref))
        val initial = original.settled()
        assertNull(initial.mistake(skipped))
        val corrected = initial.withAttempt(attempt(ninth, 1, true)).withAttempt(attempt(skipped, 2))
        val plan = original.preview(corrected)
        assertEquals(listOf(3, 16), plan.positions)
        assertEquals(1, plan.corrected)
        assertEquals(0, plan.unavailable)
        assertEquals(MistakeOrigin.TEST, plan.origin)
        val missedAgain = corrected.withAttempt(attempt(ninth, 3))
        assertEquals(listOf(3, 9, 16), original.preview(missedAgain).positions)
        assertEquals(80, original.summary().score)
        assertEquals(3, original.summary().wrongByCategory.values.sum())
        assertEquals(1, original.summary().unansweredByCategory.values.sum())
        assertEquals(listOf(18), original.summary().unansweredIndices)
        assertEquals(original, missedAgain.ledger.scores.single())
    }

    @Test fun chooseAnyBatchByOriginalPaperPositionAndNeverPadTheLastBatch() {
        for (count in listOf(0, 1, 10, 11, 100)) {
            val original = score((1..count).toSet(), mode = TestMode.LONG)
            val plan = original.preview()
            assertEquals((1..count).toList().chunked(10), plan.batches)
            assertNull(plan.round(10, plan.batches.size))
            for (batch in plan.batches.indices) {
                val round = assertNotNull(plan.round(10, batch))
                assertEquals(original.paper.rows.take(count).drop(batch * 10).take(10).map { it.ref }, round.queue)
                assertEquals(Filter(origin = MistakeOrigin.TEST), round.filter)
                assertEquals(Mode.REVIEW, round.mode)
                assertTrue(round.answers.isEmpty())
            }
        }
    }

    @Test fun changedBankOnlyRebindsEligibleRowsAndStaleBatchesAreDistinct() {
        val original = score((1..14).toSet())
        val rows = original.paper.rows
        val byId = rows.mapIndexed { i, row -> row.ref.id to i }.toMap()
        val next = bank.copy(version = "20990101.1", items = bank.items.mapNotNull {
            when (byId[it.id]) {
                1 -> null
                4 -> it.copy(scope = ContentScope.UNKNOWN)
                6 -> it.copy(revision = it.revision + 1)
                8 -> it.copy(options = it.options.filterNot { option -> option.id == rows[8].option })
                9 -> it.copy(category = "失效")
                else -> it
            }
        })
        val data = original.settled().copy(version = next.version)
        val plan = original.preview(data, next)
        assertEquals(5, plan.unavailable)
        assertEquals(listOf(1, 3, 4, 6, 8, 11, 12, 13, 14), plan.positions)
        assertTrue(plan.refs.all { it.version == next.version })
        val shifted = next.copy(items = next.items.filterNot { it.id == rows.first().ref.id } +
            requireNotNull(bank.find(rows[1].ref)))
        val changed = original.preview(data, shifted)
        assertEquals(plan.positions.size, changed.positions.size)
        assertNotEquals(plan, changed)
        val exam = original.detail(next, 4, ScoreFilter())
        val view = PracticeView(progress = data, busy = false)
        assertNull(view.retryPlan(exam, next, ExamRegion.KUNSHAN))
        assertNull(view.retryPlan(exam.copy(scoreId = 2L), next, city))
        assertNull(view.retryPlan(exam, next.copy(status = BankStatus.UNAVAILABLE), city))
        assertNull(view.retryPlan(exam, bank, city))
        assertNotEquals(plan, view.retryPlan(exam.copy(epoch = 8), next, city))
        assertEquals(14, original.preview(data, next.copy(status = BankStatus.EMPTY, items = emptyList())).unavailable)
    }

    @Test fun localAccidentRowsRetainTheirPaperCategoryAndRegionalScope() {
        val sample = score(emptySet())
        val local = listOf("JS006", "JS022").map { id -> bank.items.single { it.id == id } }
        val accidents = sample.paper.rows.indices.filter { sample.paper.rows[it].category == "事故" }
        val rows = sample.paper.rows.mapIndexed { i, row ->
            val j = accidents.indexOf(i)
            if (j < 0) row else {
                val item = local[j]
                TestRow(item.ref(version), item.scope, item.category, if (j == 0) attempt(item, 0).option else null)
            }
        }
        val score = sample.copy(paper = sample.paper.copy(rows = rows))
        val summary = score.summary()
        for ((key, quota) in TestMode.SHORT.quotas) {
            assertEquals(quota, summary.byCategory.getValue(key) + summary.wrongByCategory.getValue(key) +
                summary.unansweredByCategory.getValue(key))
        }
        assertEquals(1, summary.wrongByCategory["事故"])
        assertEquals(1, summary.unansweredByCategory["事故"])
        assertEquals(0, summary.wrongByCategory["地方"])
        assertEquals(listOf(local.first().ref(version)), score.preview().refs)
    }
}
