package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import java.io.File
import java.util.Base64
import java.util.zip.Adler32
import kotlin.random.Random
import kotlin.test.*

/** Synthetic local benchmark inputs only. Never copy or log live application records. */
class JournalFixtureTest {
    private class Pool(val index: BankIndex, val rows: List<BankItem>) {
        val version get() = index.version
    }

    private val published = Pool(BankIndex.load(PublishedBank.version, PublishedBank.asOf, PublishedBank.items),
        PublishedBank.items)
    private val baseline = Pool(VisualExpansion.index, VisualExpansion.items)
    private val generation = 8_000_000_000_000_000_000L
    private val serial = 4_000_000_000_000_000_000L
    private val high = 1_000_000_000_000_000_000L
    private val now = System.getenv("DLCP_FIXTURE_NOW")?.toLong() ?: System.currentTimeMillis()

    private fun BankItem.wrong() = options.first { it.id != correct }.id

    private fun Pool.paper(offset: Int): TestPaper {
        val city = if (offset % 2 == 0) ExamRegion.NANJING else ExamRegion.KUNSHAN
        val bank = index.query(index.asOf, city)
        val mode = TestMode.LONG
        val start = now - offset * 3_600_000L
        val queue = TestPool(mode, bank, city).draw(Random(offset)).map {
            val item = requireNotNull(bank.find(it))
            TestRow(it, item.scope, item.category, item.wrong())
        }
        return TestPaper(high + 1 - offset, city, mode, mode.version, start, start + 2_700_000, queue)
    }

    private fun Pool.full(size: Int): Practice {
        // Only the old 360+140 stress case uses extra identities, and only in the two summaries.
        // Active queues and retained papers always use real IDs from their own bank.
        val extra = List(size - rows.size) { i ->
            Attempt(BankRef(version, "X${100 + i}", 1), ContentScope.NATIONAL, "a", false, serial)
        }
        val attempts = extra + rows.map { Attempt(it.ref(version), it.scope, it.wrong(), false, serial) }
        val count = serial / size
        val practice = attempts.mapIndexed { i, item ->
            val answer = item.copy(serial = serial - size + i + 1)
            item.ref.id to History(count, count, answer, answer)
        }.toMap()
        val answers = rows.map { practice.getValue(it.id).last }.filter {
            it.scope.appliesTo(ExamRegion.NANJING)
        }.takeLast(10)
        val round = Round(serial, ExamRegion.NANJING, Filter(origin = MistakeOrigin.TEST), Mode.REVIEW,
            answers.map { it.ref }, answers, feedback = true)
        val tests = attempts.mapIndexed { i, answer ->
            val mark = TestMark(answer, high - 21 - i, TestMode.LONG)
            answer.ref.id to TestRecord(count, mark, mark)
        }.toMap()
        var state = Practice(version, serial, practice, round, TestLedger(high - 20, records = tests))
        for (i in 20 downTo 1) {
            val p = paper(i)
            state = state.copy(ledger = state.ledger.copy(high = p.id, draft = TestDraft(p, 99, p.start)))
                .settle(TestScore(p, p.deadline, true))
        }
        return state
    }

    private fun verify(name: String, state: Practice, compareV2: Boolean = false): Int {
        assertTrue(RecordFormat.fits(state))
        val point = Checkpoint(generation, state)
        val raw = RecordFormat.encode(point)
        if (compareV2) {
            val baseline = RecordFormat.encodeV2(point)
            assertTrue(baseline.startsWith("DLCP2|"))
            verifyBytes("v2-$name", point, baseline)
            if (state.records.isNotEmpty()) assertTrue(raw.length < baseline.length)
        }
        assertTrue(raw.startsWith("DLCP3|"))
        return verifyBytes(name, point, raw)
    }

    private fun verifyBytes(name: String, point: Checkpoint, raw: String): Int {
        assertEquals(point, RecordFormat.recover(Slots(raw, raw), point.progress.version).current)
        val bytes = raw.encodeToByteArray()
        val transport = "+" + Base64.getEncoder().encodeToString(bytes)
        val request = """{"request":"100","op":"write","slot":"0","a":"$transport","b":"$transport","value":"$transport"}"""
        val reply = """{"request":"100","a":"$transport","b":"$transport"}"""
        println("$name bytes=${bytes.size} writeJSON=${request.length} replyJSON=${reply.length}")
        System.getenv("DLCP_FIXTURE_DIR")?.let { path ->
            val directory = File(path).also { it.mkdirs() }
            File(directory, "$name.txt").writeBytes(bytes)
        }
        return bytes.size
    }

    @Test fun fullCapacityAndBridgeSizes() {
        assertEquals(500, published.rows.size)
        verify("normal", Practice(published.version))
        published.capacity(published.rows.size, "full", "mixed", compareV2 = false)
    }

    @Test fun frozen360RetainsTheLegacyComparisonAndSynthetic500Boundary() {
        assertEquals(360, baseline.rows.size)
        verify("360-normal", Practice(baseline.version), compareV2 = true)
        baseline.capacity(baseline.rows.size, "360-full", "360-mixed", compareV2 = true)
        baseline.capacity(500, "synthetic-500", "synthetic-500-mixed", compareV2 = false)
    }

    private fun Pool.capacity(size: Int, name: String, mixedName: String, compareV2: Boolean) {
        val state = full(size)
        val active = state.copy(ledger = state.ledger.copy(high = high + 1, draft = TestDraft(paper(0), 99, now)))
        assertEquals(version, active.version)
        assertEquals(size, state.records.size)
        assertEquals(size, state.ledger.records.size)
        val real = rows.map { it.ref(version) }.toSet()
        val practiceRefs = state.records.values.map { it.last.ref }.toSet()
        assertTrue(practiceRefs.containsAll(real))
        assertEquals(practiceRefs, state.ledger.records.values.map { it.last.attempt.ref }.toSet())
        assertEquals(size - rows.size, (practiceRefs - real).size)
        assertEquals(10, state.round?.answers?.size)
        assertTrue(requireNotNull(state.round).queue.all { it in real })
        assertEquals(20, state.ledger.scores.size)
        assertTrue(state.ledger.scores.all { it.summary().wrong == 100 })
        for (sheet in state.ledger.scores.map { it.paper } + requireNotNull(active.ledger.draft).paper) {
            assertEquals(100, sheet.rows.map { it.ref }.distinct().size)
            assertTrue(sheet.rows.all { it.ref in real && it.scope.appliesTo(sheet.region) })
        }
        assertEquals(active, active.reconcile(index.query(index.asOf, ExamRegion.NANJING)))
        verify(name, state, compareV2)
        verify("$name-draft", active, compareV2)
        verify("$name-settled", active.reserveSettlement(), compareV2)

        val old = state.ledger.scores.last()
        val revised = old.paper.rows.map { row ->
            row.copy(ref = row.ref.copy(version = "20261223.1", revision = Int.MAX_VALUE))
        }
        val mixed = state.ledger.scores.dropLast(1) + old.copy(paper = old.paper.copy(rows = revised))
        val sample = active.copy(ledger = active.ledger.copy(scores = mixed))
        assertTrue(verify(mixedName, sample, compareV2) <= RecordFormat.LIMIT - 10 * 1024)
        roundTrip(sample.reserveSettlement())
        if (size == 500) assertFails { RecordFormat.encodeV2(Checkpoint(generation, sample)) }
        checkCorrectionsAndSkips(sample)
    }

    private fun Pool.checkCorrectionsAndSkips(active: Practice) {
        val draft = requireNotNull(active.ledger.draft)
        val byId = rows.associateBy { it.id }
        val queued = requireNotNull(active.round).queue.map { it.id }.toSet()
        val oldVersion = "20261223.999999999"
        val practice = active.records.mapValues { (id, entry) ->
            val item = byId[id]
            if (id in queued || item == null) entry else entry.copy(
                wrong = entry.wrong - 1,
                last = entry.last.copy(option = item.correct, correct = true),
                error = entry.last.copy(ref = entry.last.ref.copy(version = oldVersion), serial = entry.last.serial - 1),
            )
        }
        val previous = active.ledger.records.mapValues { (_, entry) ->
            val a = entry.last.attempt
            val old = entry.last.copy(attempt = a.copy(ref = a.ref.copy(version = oldVersion)))
            entry.copy(last = old, error = old)
        }
        val before = active.copy(records = practice, ledger = active.ledger.copy(records = previous))
        val choices = draft.paper.copy(rows = draft.paper.rows.map { row ->
            row.copy(option = byId.getValue(row.ref.id).correct)
        })
        val answered = before.copy(ledger = before.ledger.copy(draft = draft.copy(paper = choices)))
        assertTrue(RecordFormat.fits(answered))
        roundTrip(answered)
        val correct = choices.copy(rows = choices.rows.map { it.copy(correct = true) })
        val corrected = answered.settle(TestScore(correct, correct.deadline, true))
        for (row in correct.rows) {
            val record = corrected.ledger.records.getValue(row.ref.id)
            assertTrue(record.last.attempt.correct)
            assertEquals(previous.getValue(row.ref.id).last, record.error)
        }
        roundTrip(corrected)

        // Skipping a new revision keeps its older summary and dictionary entry
        // even if no score in the retained history references that old identity.
        val skipped = draft.paper.copy(rows = draft.paper.rows.map { it.copy(option = null) })
        val oldIdentities = previous.toMutableMap()
        for (row in skipped.rows) {
            val prior = oldIdentities.getValue(row.ref.id)
            val a = prior.last.attempt
            val mark = prior.last.copy(attempt = a.copy(ref = a.ref.copy(revision = Int.MAX_VALUE - 1)))
            oldIdentities[row.ref.id] = prior.copy(last = mark, error = mark)
        }
        val pending = before.copy(ledger = before.ledger.copy(records = oldIdentities, draft = draft.copy(paper = skipped)))
        assertTrue(RecordFormat.fits(pending))
        roundTrip(pending)
        val settled = pending.settle(TestScore(skipped, skipped.deadline, true))
        assertEquals(oldIdentities, settled.ledger.records)
        assertEquals(20, settled.ledger.scores.size)
        roundTrip(settled)
        roundTrip(pending.reserveSettlement())
    }

    private fun roundTrip(state: Practice) {
        val point = Checkpoint(generation, state)
        val raw = RecordFormat.encode(point)
        assertEquals(point, RecordFormat.recover(Slots(raw, raw), state.version).current)
    }

    private fun filler(n: Int, second: Long = 1_000L, wider: Int = 0): Practice {
        val tag = "20261223.2"
        val rows = (0 until n).associate { i ->
            val key = "X${10_000_000 + i}"
            val answer = Attempt(BankRef(tag, key, 1), ContentScope.NATIONAL, "a", false, 1)
            val total = when (i) {
                0 -> 1_000_000_000_000L
                1 -> second
                in 2 until (2 + wider) -> 36L
                else -> 1L
            }
            key to History(total, 1, answer, answer)
        }
        return Practice(tag, serial, rows)
    }

    private fun oneOver(magic: String, body: String) {
        val bytes = body.encodeToByteArray()
        val checksum = Adler32().apply { update(bytes) }.value.toString(16)
        val tooBig = "$magic|${bytes.size}|$checksum\n$body"
        assertEquals(131_073, tooBig.encodeToByteArray().size)
        assertFails { RecordFormat.recover(Slots(tooBig, tooBig), published.version) }
    }

    @Test fun legacyByteLimitAndShortRowsStillMigrate() {
        val version = published.version
        val point = Checkpoint(generation, filler(1637))
        val raw = RecordFormat.encodeV2(point)
        assertEquals(131_072, raw.encodeToByteArray().size)
        assertEquals(point, RecordFormat.recover(Slots(raw, raw), version).current)
        oneOver("DLCP2", raw.substringAfter('\n').replaceFirst("\n1000|", "\n10000|"))
        assertFails { RecordFormat.encodeV2(Checkpoint(generation, filler(1637, 10_000L))) }
        assertTrue(RecordFormat.fits(point.progress))
        val next = point.copy(generation = generation + 1, progress = point.progress.copy(version = version))
        val compact = RecordFormat.encode(next)
        assertTrue(compact.length < raw.length)
        assertEquals(next, RecordFormat.recover(Slots(raw, compact), version).current)
    }

    @Test fun exactByteLimitAndOneByteOverWithAnIndependentChecksum() {
        // 2,728 short rows. Changing a count from 1 to 36 adds one base-36 digit.
        val point = Checkpoint(generation, filler(2728, wider = 23))
        val raw = RecordFormat.encode(point)
        assertEquals(131_072, raw.encodeToByteArray().size)
        assertEquals(point, RecordFormat.recover(Slots(raw, raw), published.version).current)
        assertTrue(RecordFormat.fits(point.progress))
        oneOver("DLCP3", raw.substringAfter('\n').replaceFirst("X10000025,1,N|1|", "X10000025,1,N|10|"))
        val larger = filler(2728, wider = 24)
        assertFalse(RecordFormat.fits(larger))
        assertFails { RecordFormat.encode(Checkpoint(generation, larger)) }
    }

    @Test fun sparseLegacyRowsLeaveRoomToResumeAndSettleAnExistingDraft() {
        // Most old counts are only one digit. The old all-wrong projection
        // fits with less than 2 KiB spare including these retired identities.
        val sparse = filler(2640).records.mapValues { (_, entry) ->
            History(1, 0, entry.last.copy(correct = true), null)
        }
        val version = baseline.version
        val p = baseline.paper(0)
        val pending = Practice(version, serial, sparse, ledger = TestLedger(
            high = p.id, draft = TestDraft(p, 0, now),
        ))
        val old = RecordFormat.encodeV2(Checkpoint(generation, pending))
        val projection = RecordFormat.encodeV2(Checkpoint(generation + 1, pending.reserveSettlement()), true)
        assertTrue(projection.encodeToByteArray().size in (RecordFormat.LIMIT - 2048)..RecordFormat.LIMIT)
        val loaded = RecordFormat.recover(Slots(old, old), version).current.progress
        assertTrue(RecordFormat.fits(loaded))
        val moved = loaded.copy(ledger = loaded.ledger.copy(draft = TestDraft(p, 99, now)))
        val raw = RecordFormat.encode(Checkpoint(generation + 1, moved))
        val resumed = RecordFormat.recover(Slots(old, raw), version).current.progress
        assertEquals(moved, resumed)
        val result = resumed.reserveSettlement()
        val final = RecordFormat.encode(Checkpoint(generation + 2, result), terminal = true)
        val recovered = RecordFormat.recover(Slots(final, raw), version)
        assertTrue(recovered.mirror)
        assertEquals(result, recovered.current.progress)
        assertEquals(sparse, result.records)
        assertEquals(100, result.ledger.scores.single().summary().wrong)
    }

    @Test fun fitsIncludesFutureSettlementBeforeAcceptingDraftOrPractice() {
        for (pool in listOf(baseline, published)) pool.checkReserve()
    }

    private fun Pool.checkReserve() {
        val p = paper(0)
        val legacy = filler(1550).copy(version = version,
            ledger = TestLedger(high = p.id, draft = TestDraft(p, 0, now)))
        assertTrue(RecordFormat.encodeV2(Checkpoint(generation, legacy)).length < RecordFormat.LIMIT)
        assertFails { RecordFormat.encodeV2(Checkpoint(generation + 1, legacy.reserveSettlement()), true) }
        assertTrue(RecordFormat.fits(legacy))
        val state = legacy.copy(records = filler(2600).records)
        val raw = RecordFormat.encode(Checkpoint(generation, state))
        assertTrue(raw.encodeToByteArray().size < RecordFormat.LIMIT)
        assertFalse(RecordFormat.fits(state))
        assertFails { RecordFormat.encode(Checkpoint(generation + 1, state.reserveSettlement()), true) }
        assertTrue(RecordFormat.fits(state.copy(records = emptyMap())))
    }
}
