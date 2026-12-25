package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import kotlin.random.Random
import kotlin.test.*

class TestProgressTest {
    private val city = ExamRegion.KUNSHAN
    private val bank = BankIndex.load(PublishedBank.version, PublishedBank.asOf, PublishedBank.items)
        .query(PublishedBank.asOf, city)
    private val start = RegionalExpansion.releaseMorning

    private fun setUp(mode: TestMode, correct: Int, wrong: Int): Practice {
        val session = SelfTestSession(TestPage.SETUP, mode, city)
            .act(TestAction.Start, start, city, { bank }, random = Random(6))
        val draft = session.draft(1, bank)
        val rows = draft.paper.rows.mapIndexed { i, row ->
            val item = requireNotNull(bank.find(row.ref))
            val option = when {
                i < correct -> item.correct
                i < correct + wrong -> item.options.first { it.id != item.correct }.id
                else -> null
            }
            row.copy(option = option)
        }
        return Practice(bank.version, ledger = TestLedger(high = 1,
            draft = draft.copy(paper = draft.paper.copy(rows = rows))))
    }

    @Test fun savedBreakdownsMatchBothThresholdsAndSurviveReopening() {
        for (mode in TestMode.entries) {
            val pass = mode.passMark / mode.points
            for (correct in listOf(0, pass - 1, pass, mode.count)) {
                val wrong = (mode.count - correct) / 2
                val state = setUp(mode, correct, wrong)
                val draft = state.ledger.draft!!
                val end = draft.paper.deadline
                val next = draft.resume(10).act(TestAction.Tick, end, city, { bank })
                val score = draft.grade(next)
                val updated = state.settle(score)
                val raw = RecordFormat.prepare(state, Checkpoint(2, updated), true)
                val disk = RecordFormat.recover(Slots(raw, raw), bank.version).current.progress
                val original = disk.ledger.scores.single()
                val result = original.summary()
                assertEquals(next.result, result)
                assertEquals(mode.seconds, result.elapsedSeconds)
                assertEquals(correct * mode.points, result.score)
                assertEquals(wrong, result.wrong)
                assertEquals(6, result.byCategory.size)
                assertEquals(correct, result.byCategory.values.sum())
                assertEquals(correct + wrong, disk.ledger.records.size)
                assertEquals(disk, disk.settle(score))
                assertTrue(disk.records.isEmpty())
            }
        }
    }

    @Test fun compatibleUpdatesRebindOnlyEligibleTextAndNeverChangeTheSavedVerdict() {
        val state = setUp(TestMode.SHORT, 3, 14)
        val draft = state.ledger.draft!!
        val score = draft.grade(draft.resume(4).act(TestAction.Tick, draft.paper.deadline, city, { bank }))
        val rows = score.paper.rows
        val changed = bank.copy(version = "20990101.1", items = bank.items.mapNotNull { item ->
            when (item.id) {
                rows[3].ref.id -> null
                rows[4].ref.id -> item.copy(revision = item.revision + 1)
                rows[5].ref.id -> item.copy(options = item.options.filterNot { it.id == rows[5].option })
                rows[6].ref.id -> item.copy(scope = ContentScope.UNKNOWN)
                else -> item
            }
        })
        val detail = score.detail(changed, 8, ScoreFilter())
        assertEquals(score.summary(), detail.result)
        assertEquals(15, detail.result!!.score)
        for (i in 3..6) {
            assertNull(changed.find(detail.queue[i]))
            assertEquals(TestPage.RESULT, detail.act(TestAction.Review(i), start, city, { changed }).page)
        }
        assertNotNull(changed.find(detail.queue[7]))
        assertEquals(rows[7].option, detail.answers[detail.queue[7]])
        assertEquals(TestPage.REVIEW, detail.act(TestAction.Review(7), start, city, { changed }).page)
    }

    @Test fun fixedWidthDraftEditsHaveTheSameBoundsAndDecodeAsTheFullFormat() {
        val original = setUp(TestMode.LONG, 0, 0)
        val paper = original.ledger.draft!!.paper
        val rows = paper.rows.map { it.copy(option = "a") }
        fun edit(value: TestDraft) = original.copy(ledger = original.ledger.copy(draft = value))
        val last = TestDraft(paper.copy(rows = rows), rows.lastIndex, paper.deadline - 1)
        val other = edit(last)
        assertTrue(RecordFormat.draftOnly(original, other))
        assertFalse(RecordFormat.draftOnly(original, other.copy(serial = 1)))
        assertTrue(RecordFormat.fits(original))
        assertTrue(RecordFormat.fits(other))
        val encoded = RecordFormat.prepare(original, Checkpoint(3, other), false)
        assertEquals(other, RecordFormat.recover(Slots(encoded, encoded), bank.version).current.progress)
        for (bad in listOf(last.copy(index = -1), last.copy(index = rows.size),
            last.copy(observed = paper.deadline + 1), last.copy(observed = start - 1),
            last.copy(paper = last.paper.copy(rows = rows.reversed())),
            last.copy(paper = last.paper.copy(rows = rows.map { it.copy(option = "x") })),
            last.copy(paper = last.paper.copy(rows = rows.map { it.copy(correct = true) })))) {
            assertFails { RecordFormat.prepare(original, Checkpoint(3, edit(bad)), false) }
        }
    }
}
