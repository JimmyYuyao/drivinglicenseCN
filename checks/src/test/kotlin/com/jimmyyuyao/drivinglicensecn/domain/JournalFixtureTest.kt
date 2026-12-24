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
    private val version = PublishedBank.version
    private val rows = PublishedBank.items
    private val index = BankIndex.load(version, PublishedBank.asOf, rows)
    private val generation = 8_000_000_000_000_000_000L
    private val serial = 4_000_000_000_000_000_000L
    private val high = 1_000_000_000_000_000_000L
    private val now = System.getenv("DLCP_FIXTURE_NOW")?.toLong() ?: System.currentTimeMillis()

    private fun BankItem.wrong() = options.first { it.id != correct }.id

    private fun paper(offset: Int): TestPaper {
        val city = if (offset % 2 == 0) ExamRegion.NANJING else ExamRegion.KUNSHAN
        val bank = index.query(PublishedBank.asOf, city)
        val mode = TestMode.LONG
        val start = now - offset * 3_600_000L
        val queue = TestPool(mode, bank, city).draw(Random(offset)).map {
            val item = requireNotNull(bank.find(it))
            TestRow(it, item.scope, item.category, item.wrong())
        }
        return TestPaper(high + 1 - offset, city, mode, mode.version, start, start + 2_700_000, queue)
    }

    private fun full(): Practice {
        val count = serial / rows.size
        val practice = rows.mapIndexed { i, item ->
            val answer = Attempt(item.ref(version), item.scope, item.wrong(), false, serial - rows.size + i + 1)
            item.id to History(count, count, answer, answer)
        }.toMap()
        val answers = practice.values.map { it.last }.filter {
            it.scope.appliesTo(ExamRegion.NANJING)
        }.takeLast(10)
        val round = Round(serial, ExamRegion.NANJING, Filter(origin = MistakeOrigin.TEST), Mode.REVIEW,
            answers.map { it.ref }, answers, feedback = true)
        val tests = rows.mapIndexed { i, item ->
            val answer = Attempt(item.ref(version), item.scope, item.wrong(), false, serial)
            val mark = TestMark(answer, high - 21 - i, TestMode.LONG)
            item.id to TestRecord(count, mark, mark)
        }.toMap()
        var state = Practice(version, serial, practice, round, TestLedger(high - 20, records = tests))
        for (i in 20 downTo 1) {
            val p = paper(i)
            state = state.copy(ledger = state.ledger.copy(high = p.id, draft = TestDraft(p, 99, p.start)))
                .settle(TestScore(p, p.deadline, true))
        }
        return state
    }

    private fun verify(name: String, state: Practice) {
        assertTrue(RecordFormat.fits(state))
        val point = Checkpoint(generation, state)
        val raw = RecordFormat.encode(point)
        assertEquals(point, RecordFormat.recover(Slots(raw, raw), version).current)
        val bytes = raw.encodeToByteArray()
        val transport = "+" + Base64.getEncoder().encodeToString(bytes)
        val request = """{"request":"100","op":"write","slot":"0","a":"$transport","b":"$transport","value":"$transport"}"""
        val reply = """{"request":"100","a":"$transport","b":"$transport"}"""
        println("$name bytes=${bytes.size} writeJSON=${request.length} replyJSON=${reply.length}")
        System.getenv("DLCP_FIXTURE_DIR")?.let { path ->
            val directory = File(path).also { it.mkdirs() }
            File(directory, "$name.txt").writeBytes(bytes)
        }
    }

    @Test fun fullCapacityAndBridgeSizes() {
        val state = full()
        val active = state.copy(ledger = state.ledger.copy(high = high + 1, draft = TestDraft(paper(0), 99, now)))
        assertEquals(rows.size, state.records.size)
        assertEquals(rows.size, state.ledger.records.size)
        assertEquals(10, state.round?.answers?.size)
        assertEquals(20, state.ledger.scores.size)
        assertTrue(state.ledger.scores.all { it.summary().wrong == 100 })
        verify("normal", Practice(version))
        verify("full", state)
        verify("full-draft", active)
        verify("full-settled", active.reserveSettlement())

        val old = state.ledger.scores.last()
        val revised = old.paper.rows.map { row ->
            row.copy(ref = row.ref.copy(version = "20261223.1", revision = Int.MAX_VALUE))
        }
        val mixed = state.ledger.scores.dropLast(1) + old.copy(paper = old.paper.copy(rows = revised))
        verify("mixed", active.copy(ledger = active.ledger.copy(scores = mixed)))
    }

    private fun filler(n: Int, second: Long = 1_000L): Practice {
        val tag = "20261223.2"
        val rows = (0 until n).associate { i ->
            val key = "X${10_000_000 + i}"
            val answer = Attempt(BankRef(tag, key, 1), ContentScope.NATIONAL, "a", false, 1)
            val total = when (i) {
                0 -> 1_000_000_000_000L
                1 -> second
                else -> 1L
            }
            key to History(total, 1, answer, answer)
        }
        return Practice(tag, serial, rows)
    }

    @Test fun exactByteLimitAndOneByteOverWithAnIndependentChecksum() {
        val point = Checkpoint(generation, filler(1637))
        val raw = RecordFormat.encode(point)
        assertEquals(131_072, raw.encodeToByteArray().size)
        assertEquals(point, RecordFormat.recover(Slots(raw, raw), version).current)
        val body = raw.substringAfter('\n').replaceFirst("\n1000|", "\n10000|")
        val bytes = body.encodeToByteArray()
        val checksum = Adler32().apply { update(bytes) }.value.toString(16)
        val tooBig = "DLCP2|${bytes.size}|$checksum\n$body"
        assertEquals(131_073, tooBig.encodeToByteArray().size)
        assertFails { RecordFormat.recover(Slots(tooBig, tooBig), version) }
        assertFails { RecordFormat.encode(Checkpoint(generation, filler(1637, 10_000L))) }
    }

    @Test fun fitsIncludesFutureSettlementBeforeAcceptingDraftOrPractice() {
        val p = paper(0)
        val state = filler(1550).copy(version = version,
            ledger = TestLedger(high = p.id, draft = TestDraft(p, 0, now)))
        val raw = RecordFormat.encode(Checkpoint(generation, state))
        assertTrue(raw.encodeToByteArray().size < RecordFormat.LIMIT)
        assertFalse(RecordFormat.fits(state))
        assertFails { RecordFormat.encode(Checkpoint(generation + 1, state.reserveSettlement()), true) }
        assertTrue(RecordFormat.fits(state.copy(records = emptyMap())))
    }
}
