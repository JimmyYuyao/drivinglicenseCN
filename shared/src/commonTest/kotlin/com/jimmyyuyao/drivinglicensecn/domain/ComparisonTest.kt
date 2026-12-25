package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import kotlin.test.*

class ComparisonTest {
    private val version = PublishedBank.version
    private val day = PublishedBank.asOf
    private val index = BankIndex.load(version, day, PublishedBank.items)
    private val city = ExamRegion.NANJING
    private val catalog = ComparisonCatalog(index.query(day, city), city)
    private val first = catalog.groups.first()
    private val pictures = catalog.items(first)
    private val left = pictures.first()
    private val right = pictures.last()
    private val a = left.ref(version)
    private val b = right.ref(version)
    private val home = ComparisonSession()

    private fun ComparisonSession.ready() = pictures.fold(this) { v, q ->
        v.image(catalog, v.epoch, q.ref(version), requireNotNull(q.media), true)
    }

    @Test fun publishedReferencesResolveWithoutChangingTheBankOrRecallTopics() {
        assertEquals(500, PublishedBank.items.size)
        assertEquals(490, catalog.bank.items.size)
        assertEquals(81, RecallTopics.all.sumOf { it.refs.size })
        assertEquals(11, ComparisonCatalog(index.query(day, null), null).groups.size)
        for (region in ExamRegion.entries) {
            val c = ComparisonCatalog(index.query(day, region), region)
            assertEquals(PublishedComparisons.groups, c.groups)
            assertEquals(12, c.groups.size)
            val rows = c.groups.flatMap(c::items)
            assertEquals(24, rows.map { it.id }.toSet().size)
            assertEquals(14, rows.count { it.media != null })
            assertEquals(2, rows.single { it.id == "JS004" }.revision)
            assertEquals(setOf("管理", "通行", "处罚", "事故", "基础", "地方"), rows.map { it.category }.toSet())
            assertEquals(listOf("T108", "T132"), c.items(c.groups.first()).map { it.id })
            assertTrue(c.groups.all { g -> c.items(g).all { it.topic !in g.title } })
        }
    }

    @Test fun directoryHasNoSubstituteWhenOneReferenceBecomesUnavailable() {
        val session = home.open().open(catalog, first).select(catalog, a, left.correct).ready().reveal(catalog)
        val absent = ComparisonCatalog(index.query(day, city, setOf(requireNotNull(right.media))), city)
        assertEquals(11, absent.groups.size)
        assertNotNull(absent.bank.find(a))
        val stale = first.copy(secondRevision = first.secondRevision + 1)
        val invalid = ComparisonCatalog(catalog.bank, city,
            listOf(stale, first.copy(secondId = first.firstId), first.copy(firstId = "T999")))
        assertTrue(invalid.groups.isEmpty())
        val unavailable = ComparisonCatalog(BankSnapshot(BankStatus.UNAVAILABLE), city)
        for (c in listOf(absent, invalid, unavailable)) {
            assertTrue(c.items(first).isEmpty())
            val directory = session.normalize(c)
            assertTrue(directory.active)
            assertNull(directory.group)
            assertFalse(directory.revealed)
            assertTrue(directory.choices.isEmpty())
            assertTrue(directory.notice.isNotBlank())
            assertEquals(directory, directory.open(c, first))
            assertFalse(directory.back().active)
        }
    }

    @Test fun regionOrExpiryChangesResetThePairButAppearanceDoesNot() {
        val state = StudyState(city, bank = index, day = day)
        val chosen = home.open(catalog, first).select(catalog, a, left.correct).ready()
        val zoom = chosen.enlarge(catalog, a)
        val night = state.withAppearance(true)
        assertEquals(zoom, zoom.normalize(ComparisonCatalog(night.snapshot, night.region)))
        val other = ExamRegion.KUNSHAN
        assertNull(zoom.normalize(ComparisonCatalog(index.query(day, other), other)).group)
        val expires = "2026-12-26"
        val custom = BankIndex.load(version, day, listOf(left.copy(until = expires), right))
        assertEquals(chosen, chosen.normalize(ComparisonCatalog(custom.query(day, city), city)))
        val after = ComparisonCatalog(custom.query(expires, city), city)
        assertEquals(chosen, chosen.reveal(after))
        assertNull(chosen.normalize(after).group)
        val regional = home.open(catalog, catalog.groups.last())
        assertNull(regional.normalize(ComparisonCatalog(index.query(day, null), null)).group)
    }

    @Test fun choicesAreOptionalIndependentAndLockedOnReveal() {
        val v = home.open(catalog, first).ready()
        assertTrue(v.reveal(catalog).choices.isEmpty())
        val wrong = left.options.first { it.id != left.correct }.id
        assertEquals(v, v.select(catalog, b, "unknown"))
        assertEquals(v, v.select(catalog, a.copy(revision = 99), wrong))
        assertEquals(v, v.toggle(catalog, b))
        val tried = v.select(catalog, a, left.correct).select(catalog, a, wrong)
        assertEquals(mapOf(a to wrong), tried.reveal(catalog).choices)
        val result = tried.select(catalog, b, right.correct).reveal(catalog)
        assertTrue(result.revealed)
        assertEquals(mapOf(a to wrong, b to right.correct), result.choices)
        assertEquals(result, result.select(catalog, a, left.correct))
        assertEquals(result, result.reveal(catalog))
        val opened = result.toggle(catalog, b).toggle(catalog, a)
        assertEquals(setOf(a, b), opened.details)
        assertEquals(setOf(b), opened.toggle(catalog, a).details)
        for (next in listOf(opened.restart(catalog), opened.next(catalog), opened.open().open(catalog, first))) {
            assertTrue(next.choices.isEmpty() && next.details.isEmpty() && next.loaded.isEmpty())
            assertFalse(next.revealed)
            assertTrue(next.epoch > opened.epoch)
        }
        assertEquals(first, result.restart(catalog).group)
        assertEquals(catalog.groups[1], result.next(catalog).group)
    }

    @Test fun imageReceiptsRequireTheCurrentEpochExactIdentityAndPath() {
        val v = home.open(catalog, first)
        val media = requireNotNull(left.media)
        assertEquals(v, v.reveal(catalog))
        assertEquals(v, v.enlarge(catalog, a))
        assertEquals(v, v.image(catalog, v.epoch, b, media, true))
        assertEquals(v, v.image(catalog, v.epoch, a.copy(revision = 2), media, true))
        val loaded = v.image(catalog, v.epoch, a, media, true)
        assertFalse(loaded.canReveal(catalog))
        val failed = loaded.image(catalog, loaded.epoch, b, requireNotNull(right.media), false)
        assertFalse(failed.canReveal(catalog))
        assertEquals(setOf(b), failed.failed)
        assertEquals(12, catalog.groups.size)
        val retry = failed.reload()
        assertEquals(retry, retry.image(catalog, failed.epoch, a, media, true))
        assertTrue(retry.ready().canReveal(catalog))
        val result = retry.ready().reveal(catalog)
        for (other in listOf(v.back(), v.back().open(catalog, first), result, result.restart(catalog), result.next(catalog))) {
            assertEquals(other, other.image(catalog, v.epoch, a, media, false))
            assertEquals(other, other.image(catalog, v.epoch, a, media, true))
        }
    }

    @Test fun zoomBackAndReturnToOriginalSourcePreserveTheRightState() {
        val directory = home.open()
        val pair = directory.open(catalog, first).select(catalog, a, left.correct).ready()
        val zoom = pair.enlarge(catalog, a)
        assertEquals(a, zoom.zoom)
        assertEquals(zoom, zoom.select(catalog, b, right.correct))
        assertEquals(zoom, zoom.image(catalog, zoom.epoch, b, requireNotNull(right.media), true))
        assertEquals(zoom, zoom.reveal(catalog))
        val restored = zoom.back()
        assertEquals(pair.choices, restored.choices)
        assertEquals(pair.readingId, restored.readingId)
        val result = restored.ready().reveal(catalog).toggle(catalog, b).ready()
        val back = result.enlarge(catalog, b).back()
        assertTrue(back.revealed)
        assertEquals(result.details, back.details)
        assertEquals(result.choices, back.choices)
        assertEquals(directory.directoryId, back.back().directoryId)
        assertFalse(back.back().back().active)
        val direct = home.open(catalog, catalog.groups.first { it.firstId == "T039" })
        assertTrue(direct.direct)
        assertFalse(direct.back().active)
        assertTrue(direct.open().active)
        assertNull(direct.open().group)
    }

    @Test fun textPairsAreReadOnlyEvenAsABackgroundExamExpires() {
        val store = object : PracticeStore {
            var files = Slots()
            var writes = 0
            override fun read(done: (Slots?) -> Unit) = done(files)
            override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) {
                assertEquals(files, expected)
                writes++
                files = if (slot == 0) files.copy(a = content) else files.copy(b = content)
                done(files)
            }
        }
        var now = RegionalExpansion.releaseMorning
        val practice = PracticeFlow(store, version, { index.query(ChinaDate.today(now), it) }) {}
        val tests = TestFlow(practice, { now }, { date, region -> index.query(date, region) }, { city }, {}) {}
        practice.load()
        practice.setup()
        practice.start(city)
        practice.back()
        val original = assertNotNull(practice.view.round)
        for (action in listOf(TestAction.Open, TestAction.Start, TestAction.Back, TestAction.Later)) {
            tests.act(tests.session.epoch, action)
        }
        val draft = assertNotNull(practice.view.progress?.ledger?.draft)
        val saved = store.files
        val writes = store.writes
        val group = catalog.groups.first { catalog.items(it).all { row -> row.media == null } }
        val q = catalog.items(group).first()
        val v = home.open().open(catalog, group).select(catalog, q.ref(version), q.correct)
        assertTrue(v.canReveal(catalog))
        assertEquals(saved, store.files)
        assertEquals(writes, store.writes)
        now = draft.paper.deadline
        practice.refresh()
        val settled = assertNotNull(practice.view.progress)
        assertEquals(original, settled.round)
        assertNull(settled.ledger.draft)
        assertTrue(settled.ledger.scores.single().timedOut)
        val after = store.files
        val result = v.normalize(catalog).reveal(catalog)
        assertTrue(result.revealed)
        assertEquals(v.choices, result.choices)
        practice.refresh()
        assertEquals(after, store.files)
        assertEquals(settled, practice.view.progress)
        practice.destroy()
    }

    @Test fun remountKeepsTrialButRequiresNewReceiptsAndRejectsStaleSuccessAndFailure() {
        val offsets = ComparisonOffsets()
        val front = home.open(catalog, first).select(catalog, a, left.correct)
        val old = offsets.attach(front)
        val ready = offsets.onFrame(old, front) { this.ready() }
        assertTrue(ready.canReveal(catalog))
        val current = offsets.attach(ready)
        val waiting = ready.mounted(current)
        assertEquals(ready.epoch, waiting.epoch)
        assertEquals(ready.choices, waiting.choices)
        assertFalse(waiting.canReveal(catalog))
        assertEquals(waiting, waiting.enlarge(catalog, a))
        assertEquals(ready, offsets.onFrame(old, ready) { reveal(catalog) })
        val failure = offsets.onFrame(current, ready) {
            image(catalog, front.epoch, a, requireNotNull(left.media), false)
        }
        assertEquals(setOf(a), failure.failed)
        assertTrue(failure.loaded.isEmpty())
        assertEquals(failure, offsets.onFrame(old, failure) { this.ready() })
        assertFalse(failure.canReveal(catalog))

        val fresh = offsets.attach(failure)
        val recovered = offsets.onFrame(fresh, failure) { this.ready() }
        assertTrue(recovered.canReveal(catalog))
        assertEquals(recovered, offsets.onFrame(current, recovered) {
            image(catalog, front.epoch, b, requireNotNull(right.media), false)
        })
        val answered = recovered.reveal(catalog).toggle(catalog, a).ready()
        val changed = answered.mounted(offsets.attach(answered))
        assertTrue(changed.revealed && changed.loaded.isEmpty())
        assertEquals(ready.choices, changed.choices)
        assertEquals(setOf(a), changed.details)
    }

    @Test fun scrollRestoresOncePerMountWithoutJumpingOnExplanationExpansion() {
        val offsets = ComparisonOffsets()
        val directory = home.open()
        offsets.attach(directory)
        offsets.directory = 240f
        val result = directory.open(catalog, first).ready().reveal(catalog)
        val previous = offsets.attach(result)
        offsets.reading = 420f
        val current = offsets.attach(result)
        assertNull(offsets.consumeOffset(previous, 400f, 1000f))
        assertNull(offsets.consumeOffset(current, 0f, 1000f))
        assertEquals(420f, offsets.consumeOffset(current, 400f, 1000f))
        offsets.reading = 550f
        assertNull(offsets.consumeOffset(current, 400f, 1600f))
        val expanded = result.toggle(catalog, b)
        val resized = offsets.attach(expanded)
        assertEquals(350f, offsets.consumeOffset(resized, 500f, 850f))
        assertNull(offsets.consumeOffset(resized, 500f, 1700f))
        val back = offsets.attach(expanded.back())
        assertEquals(240f, offsets.consumeOffset(back, 420f, 850f))
    }
}
