package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.BankRef
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestMode
import kotlin.test.*

/** Independent wire examples. A newer correct answer retains an older mistake in each source. */
class MigrationTest {
    private val version = "20261224.2"
    private val oldVersion = "20261224.1"
    private val identity = BankRef(version, "T001", 1)
    private val last = Attempt(identity, ContentScope.NATIONAL, "a", true, 2)
    private val error = last.copy(ref = identity.copy(version = oldVersion), option = "b", correct = false, serial = 1)
    private val record = TestRecord(1, TestMark(last, 2, TestMode.LONG), TestMark(error, 1, TestMode.SHORT))
    private val progress = Practice(version, 2, mapOf("T001" to History(2, 1, last, error)),
        ledger = TestLedger(high = 2, records = mapOf("T001" to record)))
    private val legacy = """
        P|2|-
        15|20261224.2|2|1
        2|1|20261224.2,T001,1,NATIONAL,a,1,2|20261224.1,T001,1,NATIONAL,b,0,1
        2|1|1|0|0
        T001,1,NATIONAL
        000|0000000000001|20261224.2        ,0000000000002,0000000000002,LA|20261224.1        ,0000000000001,0000000000001,Sb
    """.trimIndent() + "\n"
    private val latestVersion = "0c29ns000002"
    private val firstVersion = "0c29ns000001"
    private val practiceRow = "T001,1,N|2|1|${latestVersion}A2|${firstVersion}b1"
    private val testRow = "000|0000000000001|${latestVersion}00000000000020000000000002LA|" +
        "${firstVersion}00000000000010000000000001Sb"
    private val compact = """
        P|2|-
        15|20261224.2|2|1
        $practiceRow
        2|1|1|0|0
        T001,1,N
        $testRow
    """.trimIndent() + "\n"

    // Deliberately recompute a valid checksum for malformed rows, exercising the field parser.
    private fun framed(body: String, format: String = "DLCP3"): String {
        val bytes = body.encodeToByteArray()
        var a = 1L
        var b = 0L
        for (byte in bytes) {
            a += (byte.toInt() and 255)
            b += a
        }
        val checksum = ((b % 65521) * 65536 + a % 65521).toString(16)
        return "$format|${bytes.size}|$checksum\n$body"
    }

    private fun read(raw: String) = RecordFormat.recover(Slots(raw, raw), version).current

    @Test fun frozenExamplesPreserveDistinctVersionsAndOriginalVerdicts() {
        val point = Checkpoint(15, progress)
        val v2 = framed(legacy, "DLCP2")
        val v3 = framed(compact)
        assertEquals(point, read(v2))
        assertEquals(point, read(v3))
        assertEquals(v2, RecordFormat.encodeV2(point))
        assertEquals(v3, RecordFormat.encode(point))
        assertEquals(v3, RecordFormat.encode(read(v2)))
        assertTrue(v3.length < v2.length)
    }

    @Test fun badFieldsAreRejectedEvenWithTwoIdenticalChecksummedFiles() {
        fun reject(from: String, to: String) {
            val changed = compact.replaceFirst(from, to)
            assertNotEquals(compact, changed, from)
            assertFails("Accepted $from → $to") { read(framed(changed)) }
        }
        for (bad in listOf("T001,1,U", "T001,1,n", "T001,1,", "T001,01,N", "T001,+1,N", "T001,0,N")) {
            reject("T001,1,N|", "$bad|")
            reject("T001,1,N\n", "$bad\n")
        }
        for (bad in listOf("02", "2 ", "+2", "-2", "", "00000000000002", "zzzzzzzzzzzzz")) {
            reject("N|2|1|", "N|$bad|1|")
        }
        for (bad in listOf("0c29ns000000", "0C29ns000002", "0c29ns00002", "1njchs000002", "0c29nsgjdgxs")) {
            reject("${latestVersion}A2", "${bad}A2")
            reject("|${latestVersion}000", "|${bad}000")
        }
        for (bad in listOf("a2", "E2", "-2", "A0", "A02", "A+2", "A3", "A")) {
            reject("${latestVersion}A2", "$latestVersion$bad")
        }
        reject("${firstVersion}b1", "${firstVersion}B1")
        reject("000|0000000000001|", "+00|0000000000001|")
        reject("000|0000000000001|", "001|0000000000001|")
        reject("000|0000000000001|", "000|1|")
        reject("000|0000000000001|", "000|+000000000001|")
        reject("000|0000000000001|", "000|zzzzzzzzzzzzz|")
        reject("02LA|", "02Xa|")
        reject("02LA|", "02Le|")
        reject("01Sb\n", "02Sb\n")
        reject("01Sb\n", "01SB\n")
        reject("2|1|1|0|0\n", "2|2|1|0|0\nT001,1,N\n")
        reject("2|1|1|0|0\n", "2|2|1|0|0\nT002,1,N\n")
        reject("P|2|-\n", "P|2|ALL\n")
    }

    @Test fun eachScopeRoundTripsWithExtremeVersionAndCounterFields() {
        val scopes = mapOf(ContentScope.NATIONAL to "N", ContentScope.JIANGSU to "J",
            ContentScope.NANJING to "M", ContentScope.SUZHOU_CITYWIDE to "S", ContentScope.KUNSHAN to "K")
        val limit = Long.MAX_VALUE - 1
        for ((scope, code) in scopes) {
            val newest = last.copy(scope = scope, ref = identity.copy(version = "99999999.999999999"), serial = limit)
            val earliest = error.copy(scope = scope, ref = identity.copy(version = "00000000.1"))
            val historical = TestRecord(1, TestMark(newest, limit, TestMode.LONG), TestMark(earliest, 1, TestMode.SHORT))
            val value = Practice(version, limit, mapOf("T001" to History(limit, 1, newest, earliest)),
                ledger = TestLedger(high = limit, records = mapOf("T001" to historical)))
            val point = Checkpoint(limit, value)
            val raw = RecordFormat.encode(point)
            assertContains(raw, "T001,1,$code|")
            assertContains(raw, "T001,1,$code\n")
            assertContains(raw, "1njchrgjdgxr")
            assertContains(raw, "000000000001")
            assertEquals(point, read(raw))
            assertEquals(point, read(RecordFormat.encodeV2(point)))
        }
    }
}
