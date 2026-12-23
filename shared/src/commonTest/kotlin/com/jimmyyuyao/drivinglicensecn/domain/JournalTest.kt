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
        val prior = RecordFormat.recover(Slots(one, two.dropLast(15)), version)
        assertTrue(prior.rolledBack)
        assertEquals(Checkpoint(1, first), prior.current)
        assertEquals(1, prior.nextSlot)
        assertFails { RecordFormat.recover(Slots("broken", "broken"), version) }
        for (format in listOf("DLCP2", "DLCP9999999999")) {
            assertFails { RecordFormat.recover(Slots(one, two.replaceFirst("DLCP1", format)), version) }
        }
        assertTrue(RecordFormat.recover(Slots(one, one.replaceFirst("通行", "事故")), version).rolledBack)
        assertFails { RecordFormat.recover(Slots(two, RecordFormat.encode(Checkpoint(2, next))), version) }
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
        val rows = PublishedBank.items.associate { item ->
            val attempt = Attempt(item.ref(version), item.scope, item.options.first().id, false, count)
            item.id to History(count, count, attempt, attempt)
        }
        val point = Checkpoint(count * rows.size + 1, first.copy(records = rows, serial = count * rows.size))
        val data = RecordFormat.encode(point)
        println("238 records: ${data.encodeToByteArray().size} bytes")
        assertEquals(point, RecordFormat.recover(Slots(data), version).current)
        val oversized = (1..2000).associate { i ->
            val key = "M${10000000 + i}"
            val a = Attempt(BankRef(version, key, 1), ContentScope.NATIONAL, "a", false, i.toLong())
            key to History(1, 1, a, a)
        }
        assertFails { RecordFormat.encode(point.copy(progress = first.copy(serial = 2000, records = oversized))) }
    }
}
