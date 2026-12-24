package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*

data class TestRow(val ref: BankRef, val scope: ContentScope, val category: String,
                   val option: String? = null, val correct: Boolean = false)

data class TestPaper(val id: Long, val region: ExamRegion, val mode: TestMode,
                     val rule: String, val start: Long, val deadline: Long,
                     val rows: List<TestRow>)

data class TestDraft(val paper: TestPaper, val index: Int, val observed: Long)

data class TestScore(val paper: TestPaper, val finished: Long, val timedOut: Boolean)

data class TestMark(val attempt: Attempt, val paperId: Long, val mode: TestMode)
data class TestRecord(val wrong: Long, val last: TestMark, val error: TestMark?)

data class TestLedger(
    val high: Long = 0,
    val draft: TestDraft? = null,
    val scores: List<TestScore> = emptyList(),
    val records: Map<String, TestRecord> = emptyMap(),
)
