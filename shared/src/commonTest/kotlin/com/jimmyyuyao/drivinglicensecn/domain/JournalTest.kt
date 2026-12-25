package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import kotlin.test.*

class JournalTest {
    private val version = PublishedBank.version
    private val bank = BankIndex.load(version, PublishedBank.asOf, PublishedBank.items)
        .query(PublishedBank.asOf, ExamRegion.NANJING)
    private val first = Practice(version).start(bank, ExamRegion.NANJING,
        Filter(ContentScope.NATIONAL, "通行"), Mode.NEW, 1)
    private val answered = first.submit(bank, 1, first.round!!.current, "b", true)
    private val next = answered.advance(1, answered.round!!.current)
    private val one = RecordFormat.encode(Checkpoint(1, first))
    private val two = RecordFormat.encode(Checkpoint(2, answered))

    // Synthetic 0.3.0 file, independent of the current encoder. T001 was just answered B.
    private val priorVersion = "20261223.2"
    private val priorData = """
        DLCP1|222|f01e38c0
        2|20261223.2|1|1
        1|1|20261223.2,T001,1,NATIONAL,b,0,1|20261223.2,T001,1,NATIONAL,b,0,1
        1|NANJING|NATIONAL|通行|NEW|1
        T001,1|T002,1|T003,2|T004,2|T005,2|T006,1|T007,1|T008,1|T009,1|T010,1
        20261223.2,T001,1,NATIONAL,b,0,1
    """.trimIndent() + "\n"

    private class Memory(var files: Slots = Slots()) : PracticeStore {
        var drop = false
        var fail = false
        var late: (() -> Unit)? = null
        override fun read(done: (Slots?) -> Unit) = done(if (fail) null else files)
        override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) {
            if (fail) return done(null)
            if (expected == files) files = if (slot == 0) files.copy(a = content) else files.copy(b = content)
            val reply = files
            late = { done(reply) }
            if (!drop) done(reply)
        }
    }

    @Test fun upgradingOnlyTheAppKeepsTheOriginalFeedbackAndQueue() {
        val disk = Memory(Slots(b = priorData))
        val queue = (1..10).map { "T" + it.toString().padStart(3, '0') }
        val previous = BankIndex.load(priorVersion, "2026-12-23", PublishedBank.items.filter { it.id in queue })
        val flow = PracticeFlow(disk, priorVersion, { previous.query("2026-12-23", it) }) {}
        flow.load()
        assertEquals(Screen.HOME, flow.view.screen)
        flow.resume()
        assertEquals(ExamRegion.NANJING, flow.view.round?.region)
        assertEquals(queue, flow.view.round?.queue?.map { it.id })
        assertEquals("T001", flow.view.ref?.id)
        assertEquals("b", flow.view.feedback?.option)
        assertFalse(assertNotNull(flow.view.feedback).correct)
        assertEquals(Slots(b = priorData), disk.files)
    }

    @Test fun expandingTheBankEndsOnlyTheRoundAndRetainsTheOriginalMistake() {
        assertNotEquals(priorVersion, version)
        val disk = Memory(Slots(b = priorData))
        val current = BankIndex.load(version, PublishedBank.asOf, PublishedBank.items)
        val flow = PracticeFlow(disk, version, { current.query(PublishedBank.asOf, it) }) {}
        flow.load()
        assertContains(flow.view.notice, "题库已更新")
        assertNull(flow.view.round)
        val migrated = RecordFormat.recover(disk.files, version).current
        assertEquals(3L, migrated.generation)
        assertEquals(flow.view.progress, migrated.progress)
        assertEquals(version, migrated.progress.version)
        val record = assertNotNull(migrated.progress.matches(bank.items.single { it.id == "T001" }))
        assertEquals(1L, record.wrong)
        assertEquals("b", record.error?.option)
        assertEquals(priorVersion, record.error?.ref?.version)
        flow.setupFromMistakes(Filter(ContentScope.NATIONAL, "通行"))
        flow.start(ExamRegion.NANJING)
        assertEquals(BankRef(version, "T001", 1), flow.view.ref)
        assertNull(flow.view.feedback)
        assertNull(flow.view.choice)
        assertEquals(1L, flow.view.progress?.serial)
    }

    @Test fun migratingFrom040KeepsMistakesFromTheLastExpansion() {
        val v4 = "20261223.3"
        val old = BankIndex.load(v4, "2026-12-23", PublishedBank.items.filter { it.id in listOf("T057", "T058") })
            .query("2026-12-23", null)
        val before = Practice(v4).start(old, null, Filter(), Mode.NEW, 1)
        val answered = before.submit(old, 1, before.round!!.current, "a", true)
        val disk = Memory(Slots(b = RecordFormat.encode(Checkpoint(2, answered))))
        val current = BankIndex.load(version, PublishedBank.asOf, PublishedBank.items)
        val flow = PracticeFlow(disk, version, { current.query(PublishedBank.asOf, it) }) {}
        flow.load()
        assertNull(flow.view.round)
        assertContains(flow.view.notice, "原轮次已结束")
        val saved = RecordFormat.recover(disk.files, version).current.progress
        assertEquals(version, saved.version)
        assertEquals(answered.records, saved.records)
        assertEquals(listOf("T057"), saved.candidates(bank, Filter(), Mode.REVIEW).map { it.id })
    }

    @Test fun feedbackAndNextRestoreAcrossRestart() {
        val disk = Memory()
        for (state in listOf(first, answered, next)) {
            val j = PracticeJournal(disk, version)
            j.load { assertTrue(it) }
            j.save(state) { assertTrue(it) }
            val restored = PracticeJournal(disk, version)
            restored.load { assertTrue(it) }
            assertEquals(state, restored.recovery?.current?.progress)
        }
        assertEquals(two, disk.files.b)
        assertEquals(1L, next.records["T001"]?.wrong)
    }

    @Test fun saveThenLostCallbackAndStaleResponse() {
        val disk = Memory(Slots(one))
        val j = PracticeJournal(disk, version)
        j.load { assertTrue(it) }
        disk.drop = true
        j.save(answered) { fail("expired") }
        j.save(answered) { fail("busy") }
        val expired = disk.late!!
        assertTrue(j.busy)
        j.cancel()
        j.load { assertTrue(it) }
        assertEquals(answered, j.recovery?.current?.progress)
        disk.drop = false
        j.save(next) { assertTrue(it) }
        expired()
        disk.late!!()
        assertEquals(next, j.recovery?.current?.progress)
        assertEquals(1L, j.recovery?.current?.progress?.serial)
    }

    @Test fun retryWithoutOverwritingAfterPermissionFailure() {
        val disk = Memory(Slots(one))
        val j = PracticeJournal(disk, version)
        j.load { assertTrue(it) }
        disk.fail = true
        j.save(answered) { assertFalse(it) }
        j.load { assertFalse(it) }
        assertNull(j.recovery)
        assertEquals(Slots(one), disk.files)
        disk.fail = false
        j.load { assertTrue(it) }
        j.save(answered) { assertTrue(it) }
        assertEquals(Slots(one, two), disk.files)
    }

    @Test fun partialWriteAndUnknownFormats() {
        val prior = RecordFormat.recover(Slots(priorData, priorData.dropLast(15)), version)
        assertTrue(prior.rolledBack)
        assertEquals(2L, prior.current.generation)
        assertEquals(1, prior.nextSlot)
        assertFails { RecordFormat.recover(Slots("broken", "broken"), version) }
        assertFails { RecordFormat.recover(Slots(one, two.dropLast(15)), version) }
        for (format in listOf("DLCP4", "DLCP9999999999")) {
            assertFails { RecordFormat.recover(Slots(one, two.replaceFirst("DLCP3", format)), version) }
        }
        assertFails { RecordFormat.recover(Slots(one, one.replaceFirst("通行", "事故")), version) }
        assertFails { RecordFormat.recover(Slots(two, RecordFormat.encode(Checkpoint(2, next))), version) }
    }

    @Test fun migrationMaySeedAnEmptyTestSectionAtTheOriginalGeneration() {
        val point = RecordFormat.recover(Slots(priorData), version).current
        val older = RecordFormat.encodeV2(point)
        val latest = RecordFormat.encode(point)
        assertTrue(older.startsWith("DLCP2|"))
        assertTrue(latest.startsWith("DLCP3|"))
        for (seed in listOf(older, latest)) {
            for (slots in listOf(Slots(priorData, seed), Slots(seed, priorData))) {
                val restored = RecordFormat.recover(slots, version)
                assertEquals(point, restored.current)
                assertEquals(if (slots.a == seed) 1 else 0, restored.nextSlot)
                assertFalse(restored.legacy)
            }
            for (slots in listOf(Slots(priorData, seed.dropLast(1)), Slots(seed.dropLast(1), priorData))) {
                val disk = Memory(slots)
                val journal = PracticeJournal(disk, version)
                journal.load { assertFalse(it) }
                assertNull(journal.recovery)
                journal.save(next) { assertFalse(it) }
                assertEquals(slots, disk.files)
            }
        }
        assertFails { RecordFormat.recover(Slots(older, latest), version) }
        val different = RecordFormat.encode(point.copy(progress = point.progress.copy(round = null)))
        assertFails { RecordFormat.recover(Slots(priorData, different), version) }
    }

    @Test fun overlappingWritersCannotLoseAnswers() {
        val disk = Memory(Slots(one))
        val j = PracticeJournal(disk, version)
        j.load { assertTrue(it) }
        disk.files = Slots(one, two)
        j.save(first.copy(round = null)) { assertFalse(it) }
        assertEquals(answered, j.recovery?.current?.progress)
        assertEquals(two, disk.files.b)
    }

    @Test fun fullBankCapacityAndLimit() {
        val count = 9_999_999_999L
        fun full(items: List<BankItem>, snapshot: BankSnapshot, expected: Int): Checkpoint {
            val version = snapshot.version
            val rows = items.associate { item ->
                val wrong = item.options.first { it.id != item.correct }
                val attempt = Attempt(item.ref(version), item.scope, wrong.id, false, count)
                item.id to History(count, count, attempt, attempt)
            }
            assertEquals(expected, rows.size)
            val active = Practice(version).start(snapshot, ExamRegion.NANJING,
                Filter(ContentScope.NATIONAL, "通行"), Mode.NEW, 1)
            val point = Checkpoint(count * rows.size + 1, active.copy(serial = count * rows.size, records = rows))
            val data = RecordFormat.encode(point)
            println("${rows.size} records: ${data.encodeToByteArray().size} bytes")
            assertEquals(point, RecordFormat.recover(Slots(data), version).current)
            return point
        }
        val previous = VisualExpansion.index
        full(VisualExpansion.items, previous.query(previous.asOf, ExamRegion.NANJING), 360)
        val point = full(PublishedBank.items, bank, 500)
        fun sparse(count: Int) = point.copy(progress = first.copy(serial = count.toLong(), records = (1..count).associate { i ->
            val key = "M${10000000 + i}"
            val a = Attempt(BankRef(version, key, 1), ContentScope.NATIONAL, "a", false, i.toLong())
            key to History(1, 1, a, a)
        }))
        val formerlyOversized = sparse(2000)
        assertFails { RecordFormat.encodeV2(formerlyOversized) }
        val compressed = RecordFormat.encode(formerlyOversized)
        assertEquals(formerlyOversized, RecordFormat.recover(Slots(compressed), version).current)
        assertFails { RecordFormat.encode(sparse(4000)) }
    }
}
