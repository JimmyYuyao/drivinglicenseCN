package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import kotlin.random.Random
import kotlin.test.*

class PracticeTest {
    private val version = PublishedBank.version
    private val index = BankIndex.load(version, PublishedBank.asOf, PublishedBank.items)
    private val cn = index.query(PublishedBank.asOf, null)
    private val nj = index.query(PublishedBank.asOf, ExamRegion.NANJING)
    private val ks = index.query(PublishedBank.asOf, ExamRegion.KUNSHAN)
    private val day = "2026-12-23" // 合成题的生效日，刻意不随发行日变化。
    private val nextVersion = version.substringBefore('.') + "." + (version.substringAfter('.').toInt() + 1)
    private val all = Filter()
    private val traffic = Filter(ContentScope.NATIONAL, "通行")
    private val initial = Practice(version)
    private val single = BankItem(
        "X001", 1, ContentScope.NATIONAL, "管理", "示例", "一项不成立的说法",
        listOf(BankOption("a", "正确", "此说法不成立"), BankOption("b", "错误", null)),
        "b", "理由", "依据", day, day, null, null, null,
    )

    private fun snapshot(vararg items: BankItem, at: String = day, release: String = version) =
        BankIndex.load(release, day, items.toList()).query(at, null)

    private val Practice.active get() = assertNotNull(round)
    private fun Practice.attempt(bank: BankSnapshot, option: String) =
        submit(bank, active.id, active.current, option, imageReady = true)
    private fun Practice.next() = advance(active.id, active.current)
    private fun Practice.review(bank: BankSnapshot) =
        candidates(bank, all, Mode.REVIEW).map { it.id }

    @Test fun publishedScopesAndNationalCategoriesUseActualIds() {
        checkScopes(VisualExpansion.index, 322, 352, 344, 360, 8,
            mapOf("管理" to 64, "通行" to 106, "处罚" to 80, "事故" to 36, "基础" to 36))
        checkScopes(index, 454, 490, 480, 500, 10,
            mapOf("管理" to 86, "通行" to 162, "处罚" to 100, "事故" to 54, "基础" to 52))
    }

    private fun checkScopes(source: BankIndex, national: Int, perCity: Int, common: Int, entire: Int,
                            local: Int, counts: Map<String, Int>) {
        val initial = Practice(source.version)
        val cn = source.query(source.asOf, null)
        val nj = source.query(source.asOf, ExamRegion.NANJING)
        val ks = source.query(source.asOf, ExamRegion.KUNSHAN)
        fun ids(bank: BankSnapshot) = initial.candidates(bank, all, Mode.NEW).map { it.id }.toSet()
        assertEquals(national, ids(cn).size)
        assertEquals(perCity, ids(nj).size)
        assertEquals(perCity, ids(ks).size)
        assertEquals(common, (ids(nj) intersect ids(ks)).size)
        assertEquals(entire, (ids(nj) union ids(ks)).size)
        assertEquals(local, (ids(nj) - ids(ks)).count { it.startsWith("NJ") })
        assertEquals(local, (ids(ks) - ids(nj)).count { it.startsWith("SZ") })
        for ((category, total) in counts) {
            val group = Filter(ContentScope.NATIONAL, category)
            val actual = initial.candidates(nj, group, Mode.NEW)
            assertEquals(total, actual.size)
            assertTrue(actual.all { it.category == category && it.scope == ContentScope.NATIONAL })
        }
        assertEquals(2, initial.candidates(ks, Filter(ContentScope.JIANGSU), Mode.NEW).count { it.category == "事故" })
        assertTrue(initial.candidates(ks, Filter(ContentScope.JIANGSU, "事故"), Mode.NEW).isEmpty())
        assertTrue(initial.candidates(cn, Filter(ContentScope.JIANGSU), Mode.NEW).isEmpty())
    }

    @Test fun sequentialNationalAccidentsExhaustWithoutSpilloverBeforeAndAfterExpansion() {
        exhaustAccidents(VisualExpansion.previous.query(VisualExpansion.previous.asOf, ExamRegion.NANJING),
            listOf(1..10, 11..20, 21..30))
        exhaustAccidents(VisualExpansion.index.query(VisualExpansion.index.asOf, ExamRegion.NANJING),
            listOf(1..10, 11..20, 21..30, 31..36))
        exhaustAccidents(nj, listOf(1..10, 11..20, 21..30, 31..40, 41..50, 51..54))
    }

    private fun exhaustAccidents(snapshot: BankSnapshot, rounds: List<IntRange>) {
        val filter = Filter(ContentScope.NATIONAL, "事故")
        var p = Practice(snapshot.version)
        for ((i, range) in rounds.withIndex()) {
            p = p.start(snapshot, ExamRegion.NANJING, filter, Mode.NEW, i + 1L)
            assertEquals(range.map { "A" + it.toString().padStart(3, '0') }, p.active.queue.map { it.id })
            repeat(range.count()) {
                p = p.attempt(snapshot, snapshot.find(p.active.current)!!.correct)
                assertSame(p, p.reconcile(snapshot))
                p = p.next()
            }
            assertNull(p.round)
        }
        assertEquals(rounds.last().last.toLong(), p.serial)
        val nextId = rounds.size + 1L
        assertSame(p, p.start(snapshot, ExamRegion.NANJING, filter, Mode.NEW, nextId))
        assertEquals(10, p.start(snapshot, ExamRegion.NANJING, filter, Mode.RANDOM, nextId).active.queue.size)
    }

    @Test fun localQueuesDoNotFillFromOtherScopes() {
        val local = Filter(ContentScope.NANJING)
        val p = initial.start(nj, ExamRegion.NANJING, local, Mode.NEW, 1)
        assertEquals((1..10).map { "NJ" + it.toString().padStart(3, '0') }, p.active.queue.map { it.id })
        val suzhou = Filter(ContentScope.SUZHOU_CITYWIDE)
        val k = initial.start(ks, ExamRegion.KUNSHAN, suzhou, Mode.NEW, 1)
        assertEquals((1..10).map { "SZ" + it.toString().padStart(3, '0') }, k.active.queue.map { it.id })
        assertSame(initial, initial.start(nj, ExamRegion.NANJING, suzhou, Mode.NEW, 1))
        val previous = VisualExpansion.index
        val oldPool = previous.query(previous.asOf, ExamRegion.NANJING)
        val old = Practice(previous.version).start(oldPool, ExamRegion.NANJING, local, Mode.NEW, 1)
        assertEquals(8, old.active.queue.size)
        assertTrue(old.active.queue.all { it.id.startsWith("NJ") })
        assertSame(initial, initial.start(nj, ExamRegion.KUNSHAN, local, Mode.NEW, 1))
        assertSame(initial, initial.start(nj, ExamRegion.NANJING, local, Mode.REVIEW, 1))
        assertSame(initial, initial.start(ks, ExamRegion.KUNSHAN, local, Mode.RANDOM, 1))
    }

    @Test fun randomQueueIsDistinctAndResumesWithoutAnotherDraw() {
        fun draw() = initial.start(cn, null, all, Mode.RANDOM, 1, random = Random(42))
        val p = draw()
        assertEquals(10, p.active.queue.map { it.id }.toSet().size)
        assertEquals(draw().active.queue, p.active.queue)
        val after = p.attempt(cn, "a").next()
        assertEquals(p.active.queue, after.reconcile(cn).active.queue)
        assertEquals(p.active.queue[1], after.active.current)
        assertFalse(after.active.feedback)
        assertNull(after.active.region)
        assertSame(after, after.start(ks, ExamRegion.KUNSHAN, all, Mode.NEW, 3))
        val old = VisualExpansion.index
        assertEquals(322, Practice(old.version).candidates(old.query(old.asOf, null), all, Mode.RANDOM).size)
        assertEquals(454, after.candidates(cn, all, Mode.RANDOM).size)
    }

    @Test fun t001RequiresAnImageAndExplicitValidChoiceAndIgnoresDuplicateEvents() {
        val p = initial.start(cn, null, traffic, Mode.NEW, 1)
        val ref = p.active.current
        assertEquals("T001", ref.id)
        assertSame(p, p.next())
        assertSame(p, p.attempt(cn, ""))
        assertSame(p, p.attempt(cn, "z"))
        assertSame(p, p.submit(cn, 1, ref, "b", imageReady = false))
        assertSame(p, p.submit(cn, 2, ref, "b", imageReady = true))
        val result = p.attempt(cn, "b")
        val answer = result.active.answers.single()
        assertEquals("b", answer.option)
        assertFalse(answer.correct)
        assertEquals("a", cn.find(ref)!!.correct)
        assertContains(cn.find(ref)!!.options.single { it.id == answer.option }.mistake!!, "没有来车")
        assertTrue(result.active.feedback)
        assertSame(result, result.attempt(cn, "a"))
        assertSame(result, result.attempt(cn, "b"))
        assertEquals(1L, result.serial)
        val next = result.next()
        assertSame(next, next.advance(1, ref))
        assertSame(next, next.submit(cn, 1, ref, "a", imageReady = true))
        assertEquals("T002", next.active.current.id)
    }

    @Test fun falseStatementAndReorderedOptionsAreJudgedById() {
        val reversed = single.copy(options = single.options.reversed())
        val bank = snapshot(reversed)
        assertEquals("错误", reversed.options.first().text)
        val p = initial.start(bank, null, all, Mode.NEW, 1)
        val answer = p.submit(bank, 1, p.active.current, "b", imageReady = false)
        assertTrue(answer.active.answers.single().correct)
        assertEquals(100, answer.active.percent)
        assertEquals(0L, answer.matches(reversed)!!.wrong)
        val four = reversed.copy(options = listOf(
            BankOption("c", "丙", "错因丙"), BankOption("b", "乙", null),
            BankOption("d", "丁", "错因丁"), BankOption("a", "甲", "错因甲"),
        ))
        val choices = snapshot(four)
        val wrong = initial.start(choices, null, all, Mode.NEW, 1).attempt(choices, "c")
        assertFalse(wrong.active.answers.single().correct)
        assertEquals("c", wrong.matches(four)!!.error!!.option)
    }

    @Test fun wrongTwiceThenCorrectThenWrongKeepsOneHistoryAndResumableFeedback() {
        val bank = snapshot(single)
        var p = initial.start(bank, null, all, Mode.NEW, 1).attempt(bank, "a")
        assertEquals(listOf(single.id), p.review(bank))
        p = p.next().start(bank, null, all, Mode.REVIEW, 2).attempt(bank, "a")
        assertEquals(listOf(single.id), p.review(bank))
        assertEquals(2L, p.matches(single)!!.wrong)
        val secondError = p.matches(single)!!.last
        p = p.next().start(bank, null, all, Mode.REVIEW, 3).attempt(bank, "b")
        assertTrue(p.review(bank).isEmpty())
        assertEquals(secondError, p.matches(single)!!.error)
        assertEquals(2L, p.matches(single)!!.wrong)
        assertTrue(p.reconcile(bank).active.feedback)
        assertTrue(p.active.answers.single().correct)
        p = p.next().start(bank, null, all, Mode.RANDOM, 4)
        assertFalse(p.active.feedback)
        assertTrue(p.active.answers.isEmpty())
        p = p.attempt(bank, "a").next()
        assertNull(p.round)
        assertEquals(listOf(single.id), p.review(bank))
        assertEquals(1, p.records.size)
        val history = p.matches(single)!!
        assertEquals(4L, history.total)
        assertEquals(3L, history.wrong)
        assertEquals(4L, history.error!!.serial)
    }

    @Test fun percentageDependsOnlyOnThisRoundAndRoundsToNearestInteger() {
        val bank = snapshot(single, single.copy(id = "X002"), single.copy(id = "X003"))
        var p = initial.start(bank, null, all, Mode.NEW, 1).attempt(bank, "a")
        assertEquals(0, p.active.percent)
        p = p.start(bank, null, all, Mode.RANDOM, 2, replace = true, random = Random(7))
        assertNull(p.active.percent)
        p = p.attempt(bank, "b").next().attempt(bank, "b").next().attempt(bank, "a")
        assertEquals(67, p.active.percent)
        assertEquals(3, p.records.size)
        assertEquals(4L, p.serial)
    }

    @Test fun onlyEligibleErrorsAreCountedAndSortedAcrossRegions() {
        val region = ExamRegion.NANJING
        var p = initial.start(nj, region, traffic, Mode.NEW, 1).attempt(nj, "b")
        p = p.start(nj, region, Filter(ContentScope.JIANGSU), Mode.NEW, 2, replace = true).attempt(nj, "a")
        p = p.start(nj, region, Filter(ContentScope.NANJING), Mode.NEW, 3, replace = true).attempt(nj, "b")
        fun count(bank: BankSnapshot) = bank.items.count { p.matches(it) != null }
        assertEquals(3, count(nj))
        assertEquals(2, count(ks))
        assertEquals(1, count(cn))
        assertEquals(listOf("NJ001", "JS001", "T001"), p.review(nj))
        assertEquals(listOf("JS001", "T001"), p.review(ks))
        assertEquals(listOf("T001"), p.review(cn))
        p = p.start(ks, ExamRegion.KUNSHAN, traffic, Mode.REVIEW, 4, replace = true).attempt(ks, "a")
        assertEquals(listOf("JS001"), p.review(ks))
        assertEquals(listOf("NJ001", "JS001"), p.review(nj))
        assertEquals(3, count(nj))
    }

    @Test fun replacementRevalidatesCandidatesAndRejectsAStaleRound() {
        val bank = snapshot(single.copy(until = "2026-12-24"))
        val p = initial.start(bank, null, all, Mode.NEW, 1)
        assertSame(p, p.start(bank, null, all, Mode.NEW, 2))
        assertSame(p, p.start(bank, null, all, Mode.NEW, 1, replace = true))
        val expired = snapshot(single.copy(until = "2026-12-24"), at = "2026-12-24")
        assertSame(p, p.start(expired, null, all, Mode.NEW, 2, replace = true))
        val other = p.start(bank, null, all, Mode.NEW, 2, replace = true)
        assertSame(other, other.submit(bank, 1, p.active.current, "a", imageReady = true))
        assertTrue(other.active.answers.isEmpty())
    }

    @Test fun expiredUnansweredItemsAreRemovedWithoutRefillOrPenalty() {
        val rows = (1..12).map {
            single.copy(id = "X" + it.toString().padStart(3, '0'), until = if (it in listOf(1, 4)) "2026-12-24" else null)
        }.toTypedArray()
        val p = initial.start(snapshot(*rows), null, all, Mode.NEW, 1)
        val later = snapshot(*rows, at = "2026-12-24")
        assertSame(p, p.attempt(later, "a"))
        val refreshed = p.reconcile(later)
        val remaining = p.active.queue.filterNot { it.id == "X001" || it.id == "X004" }
        assertEquals(remaining, refreshed.active.queue)
        assertEquals(remaining.first(), refreshed.active.current)
        assertNull(refreshed.active.percent)
        assertFalse(refreshed.active.feedback)
        assertTrue(refreshed.records.isEmpty())
    }

    @Test fun disappearingFeedbackKeepsTheOriginalResultAndMovesOnlyIfNeeded() {
        val short = single.copy(until = "2026-12-24")
        val stable = single.copy(id = "X002")
        val p = initial.start(snapshot(short, stable), null, all, Mode.NEW, 1).attempt(snapshot(short, stable), "a")
        val later = snapshot(short, stable, at = "2026-12-24")
        val continuing = p.reconcile(later)
        assertEquals("X002", continuing.active.current.id)
        assertFalse(continuing.active.feedback)
        assertEquals(p.active.answers, continuing.active.answers)
        assertTrue(continuing.review(later).isEmpty())
        assertEquals(50, continuing.attempt(later, "b").active.percent)
        val final = initial.start(snapshot(short), null, all, Mode.NEW, 1)
        val empty = snapshot(short, at = "2026-12-24")
        assertNull(final.reconcile(empty).round)
        val answered = final.attempt(snapshot(short), "a").reconcile(empty)
        assertNull(answered.round)
        assertEquals(1L, answered.serial)
    }

    @Test fun expiredRemainingItemsDoNotCloseCurrentValidFeedback() {
        val short = single.copy(id = "X002", until = "2026-12-24")
        val before = snapshot(single, short)
        val p = initial.start(before, null, all, Mode.NEW, 1).attempt(before, "b")
        val result = p.reconcile(snapshot(single, short, at = "2026-12-24"))
        assertEquals(listOf(single.ref(version)), result.active.queue)
        assertTrue(result.active.feedback)
        assertEquals(100, result.active.percent)
        assertNull(result.next().round)
    }

    @Test fun temporaryMissingFigureAndUnavailableBankDoNotEraseHistory() {
        val p = initial.start(cn, null, traffic, Mode.NEW, 1).attempt(cn, "b")
        val broken = BankSnapshot(BankStatus.UNAVAILABLE)
        assertSame(p, p.reconcile(broken))
        assertSame(p, p.reconcile(BankSnapshot(BankStatus.MISSING)))
        assertSame(p, p.start(broken, null, all, Mode.RANDOM, 2, replace = true))
        val figure = cn.find(p.active.current)!!
        val missing = index.query(day, null, setOf(figure.media!!))
        val resumed = p.reconcile(missing)
        assertEquals(p.records, resumed.records)
        assertTrue(resumed.review(missing).isEmpty())
        assertEquals(listOf("T001"), resumed.review(cn))
        assertEquals("T002", resumed.active.current.id)
    }

    @Test fun bankVersionChangesCloseTheRoundWithoutRegradingOrReusingAnOldRef() {
        val old = snapshot(single)
        val p = initial.start(old, null, all, Mode.NEW, 1).attempt(old, "a")
        assertSame(p, p.reconcile(old))
        val current = snapshot(single, release = nextVersion)
        assertTrue(p.candidates(current, all, Mode.RANDOM).isEmpty())
        assertSame(p, p.start(current, null, all, Mode.RANDOM, 2, replace = true))
        val open = initial.start(old, null, all, Mode.NEW, 1)
        assertSame(open, open.attempt(current, "a"))
        val migrated = p.reconcile(current)
        assertNull(migrated.round)
        assertEquals(p.records, migrated.records)
        assertEquals(listOf(single.id), migrated.review(current))
        assertEquals(version, migrated.matches(single)!!.last.ref.version)
        assertNull(current.find(p.active.current))
        val again = migrated.start(current, null, all, Mode.REVIEW, 2)
        assertEquals(nextVersion, again.active.current.version)
        assertSame(again, again.submit(current, 2, p.active.current, "a", true))
        assertEquals(1L, again.serial)
    }

    @Test fun changedRevisionsScopesAndOptionsDoNotInheritResults() {
        val old = snapshot(single)
        val p = initial.start(old, null, all, Mode.NEW, 1).attempt(old, "a")
        assertNull(p.matches(single.copy(scope = ContentScope.JIANGSU)))
        assertNull(p.matches(single.copy(options = single.options.map { it.copy(id = "new-" + it.id) })))
        val changed = single.copy(revision = 2)
        val replacement = single.copy(id = "X010")
        val current = snapshot(changed, replacement, release = nextVersion)
        val migrated = p.reconcile(current)
        assertNull(migrated.matches(changed))
        assertNull(migrated.matches(replacement))
        assertTrue(migrated.review(current).isEmpty())
        val first = migrated.start(current, null, all, Mode.NEW, 2).attempt(current, "b")
        assertEquals(1L, first.matches(changed)!!.total)
        assertEquals(0L, first.matches(changed)!!.wrong)
        assertNull(first.matches(changed)!!.error)
        assertEquals(2L, first.serial)
        val retired = snapshot(replacement, release = nextVersion)
        val removed = p.reconcile(retired)
        assertTrue(removed.review(retired).isEmpty())
        assertNull(retired.find(p.active.current))
        assertEquals(listOf(replacement), removed.candidates(retired, all, Mode.NEW))
        assertEquals(p.records, removed.records)
    }
}
