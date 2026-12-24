package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import kotlin.random.Random
import kotlin.test.*

class LedgerCodecTest {
    private val version = PublishedBank.version
    private val city = ExamRegion.KUNSHAN
    private val bank = BankIndex.load(version, PublishedBank.asOf, PublishedBank.items).query(PublishedBank.asOf, city)
    private val mode = TestMode.SHORT
    private val start = 1_800_000_000_000L

    private fun active(id: Long = 1, state: Practice = Practice(version)): Practice {
        val rows = TestPool(mode, bank, city).draw(Random(id)).mapIndexed { i, ref ->
            val item = requireNotNull(bank.find(ref))
            val option = when (i) {
                0 -> item.options.first { it.id != item.correct }.id
                1 -> item.correct
                else -> null
            }
            TestRow(ref, item.scope, item.category, option)
        }
        val p = TestPaper(id, city, mode, mode.version, start, start + mode.seconds * 1000L, rows)
        return state.copy(ledger = state.ledger.copy(high = id, draft = TestDraft(p, 3, start)))
    }

    private fun submit(value: Practice): Practice {
        val p = requireNotNull(value.ledger.draft).paper
        val rows = p.rows.mapIndexed { i, row -> row.copy(correct = i == 1) }
        return value.settle(TestScore(p.copy(rows = rows), start + 100, false))
    }

    private fun encoded(value: Practice, generation: Long = 10, terminal: Boolean = false) =
        RecordFormat.encode(Checkpoint(generation, value), terminal)

    private fun restored(raw: String) = RecordFormat.recover(Slots(raw, raw), version).current.progress

    private class Memory(var files: Slots = Slots()) : PracticeStore {
        var calls = 0
        var stopBefore = 0
        var stopAfter = 0
        var late: (() -> Unit)? = null
        var peerInReply: String? = null

        override fun read(done: (Slots?) -> Unit) = done(files)
        override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) {
            calls++
            if (calls == stopBefore) return done(null)
            if (expected == files) files = if (slot == 0) files.copy(a = content) else files.copy(b = content)
            val snapshot = peerInReply?.let {
                if (slot == 0) files.copy(b = it) else files.copy(a = it)
            } ?: files
            if (calls == stopAfter) late = { done(snapshot) } else done(snapshot)
        }
    }

    private fun open(disk: Memory) = PracticeJournal(disk, version).also { j ->
        j.load { assertTrue(it) }
    }

    @Test fun matchingTargetWithAnUnexpectedButDecodablePeerIsNotAConfirmation() {
        val original = active()
        val initial = encoded(original)
        val disk = Memory(Slots(initial, initial))
        val journal = open(disk)
        val draft = original.ledger.draft!!
        fun selection(option: String?) = original.copy(ledger = original.ledger.copy(draft = draft.copy(
            paper = draft.paper.copy(rows = draft.paper.rows.mapIndexed { i, row ->
                if (i == draft.index) row.copy(option = option) else row
            }))))
        val selected = selection("a")
        val changed = selection("b")
        journal.save(selected) { assertTrue(it) }
        val unexpected = encoded(selection(null), 11)
        // Both bytestrings parse, but only one slot agrees with the expected readback.
        val target = encoded(changed, 12)
        assertEquals(changed, RecordFormat.recover(Slots(target, unexpected), version).current.progress)
        disk.peerInReply = unexpected
        var accepted: Boolean? = null
        journal.save(changed) { accepted = it }
        assertEquals(false, accepted)
        disk.peerInReply = null
        assertEquals(Slots(target, encoded(selected, 11)), disk.files)
        journal.load { assertTrue(it) }
        assertEquals(Checkpoint(12, changed), journal.recovery?.current)
        assertEquals(2, disk.calls)
    }

    @Test fun oldTerminalMustMirrorItsOriginalBytesBeforeAnyNewFormatWrite() {
        val draft = active()
        val result = submit(draft)
        val previous = RecordFormat.encodeV2(Checkpoint(10, draft))
        val final = RecordFormat.encodeV2(Checkpoint(11, result), terminal = true)
        val resumed = active(2, result)
        val newest = encoded(resumed, 12)
        for (slots in listOf(Slots(previous, final), Slots(final, previous))) {
            val disk = Memory(slots).apply { stopBefore = 1 }
            val failed = PracticeJournal(disk, version)
            failed.load { assertFalse(it) }
            assertEquals(slots, disk.files)
            failed.save(resumed) { assertFalse(it) }
            assertEquals(1, disk.calls)
            val ready = open(disk)
            assertEquals(Slots(final, final), disk.files)
            assertEquals(Checkpoint(11, result), ready.recovery?.current)
            ready.save(resumed) { assertTrue(it) }
            assertEquals(3, disk.calls)
            assertEquals(setOf(final, newest), setOf(disk.files.a, disk.files.b))
            assertEquals(Checkpoint(12, resumed), open(disk).recovery?.current)
            assertEquals(3, disk.calls)
        }
    }

    @Test fun lostFirstTerminalReplyDuringUpgradeCannotRegradeOrDuplicateAResult() {
        val draft = active()
        val before = RecordFormat.encodeV2(Checkpoint(99, draft))
        val settled = submit(draft)
        val final = encoded(settled, 100, terminal = true)
        val disk = Memory(Slots(before, before)).apply { stopAfter = 1 }
        val first = open(disk)
        first.save(settled, terminal = true) { fail("cancelled writer") }
        assertTrue(first.busy)
        assertEquals(setOf(before, final), setOf(disk.files.a, disk.files.b))
        first.cancel()
        assertEquals(settled, open(disk).recovery?.current?.progress)
        disk.late!!.invoke()
        assertEquals(Slots(final, final), disk.files)
        val restored = open(disk).recovery!!.current.progress.ledger
        assertEquals(1, restored.scores.size)
        assertEquals(1L, restored.records.values.sumOf { it.wrong })
        assertEquals(2, disk.calls)
    }

    @Test fun adjacentUpgradeIsAllowedButNeitherDowngradeNorUnrelatedSnapshotsAre() {
        val draft = active()
        val old = RecordFormat.encodeV2(Checkpoint(10, draft))
        val advanced = draft.copy(ledger = draft.ledger.copy(draft = draft.ledger.draft!!.copy(index = 9)))
        val current = encoded(advanced, 11)
        val staleFormat = RecordFormat.encodeV2(Checkpoint(12, advanced))
        for (files in listOf(Slots(current, old), Slots(old, current))) {
            val disk = Memory(files)
            assertEquals(advanced, open(disk).recovery?.current?.progress)
            assertEquals(files, disk.files)
            assertEquals(0, disk.calls)
        }
        for (files in listOf(Slots(current, staleFormat), Slots(staleFormat, current),
            Slots(old, encoded(advanced, 12)), Slots(old, encoded(draft, 10)), Slots(old, current.dropLast(1)))) {
            val disk = Memory(files)
            val journal = PracticeJournal(disk, version)
            journal.load { assertFalse(it) }
            journal.save(advanced) { assertFalse(it) }
            assertEquals(files, disk.files)
            assertEquals(0, disk.calls)
        }
    }

    @Test fun changingMapOrderAndACompetingWriterCannotReuseAnEarlierDraftPrefix() {
        val before = active(2, submit(active()))
        val previous = encoded(before, 98)
        val disk = Memory(Slots(previous, previous))
        val journal = open(disk)
        fun move(value: Practice, index: Int) = value.copy(ledger = value.ledger.copy(
            draft = value.ledger.draft!!.copy(index = index, observed = start + index)))
        val first = move(before, 4)
        journal.save(first) { assertTrue(it) }
        val changedOrder = first.ledger.records.entries.reversed().associate { it.key to it.value }
        val reversed = move(first.copy(ledger = first.ledger.copy(records = changedOrder)), 5)
        assertNotEquals(encoded(move(first, 5), 100), encoded(reversed, 100))
        journal.save(reversed) { assertTrue(it) }
        assertEquals(encoded(reversed, 100), disk.files.a)
        val secondWriter = open(disk)
        val concurrent = move(reversed, 7)
        secondWriter.save(concurrent) { assertTrue(it) }
        val snapshot = disk.files
        journal.save(move(reversed, 6)) { assertFalse(it) }
        assertEquals(snapshot, disk.files)
        assertEquals(concurrent, journal.recovery?.current?.progress)
        journal.load { assertTrue(it) }
        val after = move(concurrent, 8)
        journal.save(after) { assertTrue(it) }
        assertEquals(encoded(after, 102), disk.files.a)
        assertEquals(Checkpoint(102, after), open(disk).recovery?.current)
    }

    @Test fun firstPaperMustHaveAPracticeOnlySeedAndMustSurviveRestart() {
        val disk = Memory().apply { stopBefore = 2 }
        val j = open(disk)
        val state = active()
        j.save(state) { assertFalse(it) }
        assertEquals(2, disk.calls)
        assertNull(disk.files.b)
        assertEquals(Checkpoint(0, Practice(version)), open(disk).recovery?.current)
        open(disk).save(state) { assertTrue(it) }
        assertEquals(Checkpoint(1, state), open(disk).recovery?.current)
        assertEquals(3, disk.calls)
    }

    @Test fun terminalBoundariesAcrossSubmitDiscardInvalidationAndClear() {
        val draft = active()
        val settled = submit(draft)
        val hidden = active(2, settled)
        val cleared = hidden.copy(ledger = hidden.ledger.copy(scores = emptyList(),
            draft = hidden.ledger.draft!!.copy(observed = start + 1)))
        val discarded = draft.copy(ledger = draft.ledger.copy(draft = null))
        val invalidated = hidden.copy(ledger = hidden.ledger.copy(draft = null))
        for ((before, after) in listOf(draft to settled, draft to discarded, hidden to invalidated, hidden to cleared)) {
            val old = encoded(before)
            val final = encoded(after, 11, terminal = true)
            for (stop in 0..3) {
                val disk = Memory(Slots(old, old))
                when (stop) {
                    0 -> disk.stopBefore = 1
                    1 -> disk.stopAfter = 1
                    2 -> disk.stopBefore = 2
                    3 -> disk.stopAfter = 2
                }
                val first = open(disk)
                first.save(after, terminal = true) { assertFalse(it) }
                first.cancel()
                val resumed = open(disk)
                if (stop == 0) {
                    assertEquals(before, resumed.recovery?.current?.progress)
                    resumed.save(after, terminal = true) { assertTrue(it) }
                }
                disk.late?.invoke()
                assertEquals(Checkpoint(11, after), resumed.recovery?.current)
                assertEquals(Slots(final, final), disk.files)
                val writes = disk.calls
                assertEquals(after, open(disk).recovery?.current?.progress)
                assertEquals(writes, disk.calls)
            }
            val broken = final.dropLast(3)
            for (files in listOf(Slots(final), Slots(old, broken), Slots(broken, final), Slots(final, broken))) {
                val disk = Memory(files)
                val j = PracticeJournal(disk, version)
                j.load { assertFalse(it) }
                assertNull(j.recovery)
                j.save(before) { assertFalse(it) }
                assertEquals(0, disk.calls)
                assertEquals(files, disk.files)
            }
        }
        assertEquals(1L, settled.ledger.records.values.sumOf { it.wrong })
        assertEquals(2, settled.ledger.records.size)
        assertEquals(2L, cleared.ledger.high)
        assertEquals(settled.ledger.records, cleared.ledger.records)
    }

    @Test fun ordinaryWriteAfterTerminalCannotBeReplacedByOlderMirror() {
        val settled = submit(active())
        val next = active(2, settled)
        val disk = Memory(Slots(encoded(settled, 10, true), encoded(next, 11)))
        assertEquals(next, open(disk).recovery?.current?.progress)
        assertEquals(0, disk.calls)
        val draft = requireNotNull(next.ledger.draft)
        val mixed = draft.copy(paper = draft.paper.copy(rows = draft.paper.rows.reversed()))
        val conflict = next.copy(ledger = next.ledger.copy(draft = mixed))
        open(disk).save(conflict) { assertFalse(it) }
        assertEquals(0, disk.calls)
        assertFails { RecordFormat.recover(Slots(encoded(next), encoded(conflict, 11)), version) }
        assertFails { RecordFormat.recover(Slots(encoded(next), encoded(conflict)), version) }
    }

    @Test fun finalGenerationIsReservedForClosingALivePaper() {
        val draft = active()
        val last = Long.MAX_VALUE - 2
        val raw = encoded(draft, last)
        val disk = Memory(Slots(raw, raw))
        val journal = open(disk)
        val moved = draft.ledger.copy(draft = draft.ledger.draft!!.copy(index = 4))
        journal.save(draft.copy(ledger = moved)) { assertFalse(it) }
        assertEquals(0, disk.calls)
        val finished = submit(draft)
        journal.save(finished, terminal = true) { assertTrue(it) }
        assertEquals(Checkpoint(last + 1, finished), open(disk).recovery?.current)
        assertEquals(disk.files.a, disk.files.b)
        assertEquals(2, disk.calls)
    }

    @Test fun historicalVerdictsRoundTripWithoutRevealingAnswersInDraft() {
        val draft = active()
        val current = submit(draft)
        assertEquals(draft, restored(encoded(draft)))
        assertEquals(current, restored(encoded(current)))
        val summary = current.ledger.scores.single().summary()
        assertEquals(5, summary.score)
        assertEquals(18, summary.unanswered)
        assertEquals(1, summary.wrong)
        assertTrue(draft.ledger.draft!!.paper.rows.none { it.correct })
        val older = current.ledger.scores.single()
        val revised = older.paper.rows.map { it.copy(ref = it.ref.copy(version = "20261223.1", revision = 99)) }
        val history = listOf(older.copy(paper = older.paper.copy(rows = revised)))
        val mixed = current.copy(ledger = current.ledger.copy(scores = history))
        assertEquals(mixed, restored(encoded(mixed)))
    }

    @Test fun checksumsCannotMakeInvalidPayloadsOrOverflowValid() {
        val draft = active()
        val ledger = draft.ledger
        val d = requireNotNull(ledger.draft)
        val p = d.paper
        val rows = p.rows
        fun reject(bad: TestDraft) {
            assertFails { restored(encoded(draft.copy(ledger = ledger.copy(draft = bad)))) }
        }
        reject(d.copy(index = -1))
        reject(d.copy(index = 20))
        reject(d.copy(observed = start - 1))
        reject(d.copy(paper = p.copy(id = 2)))
        reject(d.copy(paper = p.copy(start = p.start + 1)))
        reject(d.copy(paper = p.copy(rows = rows.drop(1))))
        reject(d.copy(paper = p.copy(rows = listOf(rows[1]) + rows.drop(1))))
        reject(d.copy(paper = p.copy(rows = listOf(rows[0].copy(correct = true)) + rows.drop(1))))
        reject(d.copy(paper = p.copy(rows = listOf(rows[0].copy(category = "类别")) + rows.drop(1))))
        reject(d.copy(paper = p.copy(rows = listOf(rows[0].copy(option = "e")) + rows.drop(1))))
        val state = submit(draft)
        val score = state.ledger.scores.single()
        assertFails { restored(encoded(state.copy(ledger = state.ledger.copy(scores = listOf(score, score))))) }
        val error = state.ledger.records.values.single { it.wrong > 0 }.last.attempt.copy(serial = 1)
        val count = Long.MAX_VALUE - 1
        val overflow = state.copy(serial = count, records = mapOf(error.ref.id to History(count, count, error, error)))
        val marked = TestMark(error, 2, TestMode.SHORT)
        val excessive = overflow.copy(ledger = TestLedger(high = 2,
            records = mapOf(error.ref.id to TestRecord(2, marked, marked))))
        assertFails { restored(encoded(excessive, count)) }
        val impossible = active(2, overflow)
        assertFalse(RecordFormat.fits(impossible.copy(ledger = impossible.ledger.copy(
            draft = d.copy(paper = p.copy(id = 2))))))
    }
}
