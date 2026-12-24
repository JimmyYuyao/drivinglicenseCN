package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import kotlin.test.*

class ReviewTest {
    private val version = PublishedBank.version
    private val day = PublishedBank.asOf
    private val bank = BankIndex.load(version, day, PublishedBank.items)
    private val nj = bank.query(day, ExamRegion.NANJING)
    private val all = Filter()
    private val first = nj.items.single { it.id == "T001" }
    private val start = ReviewSession()
    private val empty = Practice(version)
    private fun catalog(records: Practice? = empty, scope: BankSnapshot = nj) = ReviewCatalog(scope, records)

    private fun Practice.answer(id: String, choice: String): Practice {
        val item = nj.items.single { it.id == id }
        val ref = item.ref(version)
        val active = Round(serial + 1, ExamRegion.NANJING, all, Mode.RANDOM, listOf(ref))
        return copy(round = active).submit(nj, active.id, ref, choice, true).advance(active.id, ref)
    }

    @Test fun correctionsKeepTheLastMistakeUntilAnotherMistake() {
        val twice = empty.answer("T001", "b").answer("T001", "c")
        assertEquals(2L, catalog(twice).group(all, false).single().history.wrong)
        val fixed = twice.answer("T001", "a")
        val c = catalog(fixed)
        assertTrue(c.group(all, false).isEmpty())
        assertTrue(start.open(c, true).corrected)
        val row = c.group(all, true).single()
        assertEquals("c", row.wrongOption.id)
        assertTrue(row.wrongOption.mistake!!.contains("停止线"))
        assertEquals(2L, row.history.wrong)
        val failed = catalog(fixed.answer("T001", "b"))
        assertEquals(3L, failed.group(all, false).single().history.wrong)
        assertTrue(failed.group(all, true).isEmpty())
        assertTrue(catalog(empty.answer("T001", "a")).group(all, true).isEmpty())
    }

    @Test fun cityAndNationalFiltersOnlyShowApplicableHistory() {
        var saved = empty
        for (id in listOf("T001", "JS001", "NJ001")) {
            val item = nj.items.single { it.id == id }
            saved = saved.answer(id, item.options.first { it.id != item.correct }.id)
        }
        fun ids(city: ExamRegion?) = catalog(saved, bank.query(day, city)).group(all, false).map { it.item.id }
        assertEquals(listOf("NJ001", "JS001", "T001"), ids(ExamRegion.NANJING))
        assertEquals(listOf("JS001", "T001"), ids(ExamRegion.KUNSHAN))
        assertEquals(listOf("T001"), ids(null))
        val c = catalog(saved)
        assertEquals(3, c.group(all, false).size)
        val local = nj.items.single { it.id == "NJ001" }
        val session = start.open(c, true).inspect(c, local.ref(version)).begin(c)
        val switched = session.normalize(catalog(saved, bank.query(day, ExamRegion.KUNSHAN)))
        assertEquals(ReviewPage.BOOK, switched.page)
        assertNull(switched.detail)
        assertNull(switched.current)
    }

    @Test fun secondPageAndCardNavigationReturnToSelectedDetail() {
        val items = nj.items.take(12)
        val saved = items.fold(empty) { data, q -> data.answer(q.id, q.options.first { it.id != q.correct }.id) }
        val c = catalog(saved)
        val book = start.open(c, true)
        assertEquals(2, c.pages(book))
        val ref = items[3].ref(version)
        assertEquals(book, book.inspect(c, ref))
        val card = book.list(all, false, 1).inspect(c, ref).begin(c)
        assertEquals(ref, card.card)
        assertEquals(items[4].id, card.step(c, -1).card?.id)
        val detail = card.step(c, -1).back()
        assertEquals(ReviewPage.DETAIL, detail.page)
        assertEquals(ref, detail.current)
        assertEquals(1, detail.back().sheet)
        assertEquals(0, detail.back().list(all, true).sheet)
        assertEquals(0, detail.back().normalize(catalog()).sheet)
    }

    @Test fun tieBreakByIdAndStableWrongOptionAcrossBankVersions() {
        val old = empty.answer("T001", "b")
        val nextVersion = "20990101.1"
        val newer = nj.copy(version = nextVersion, items = listOf(first.copy(options = first.options.reversed())))
        val c = catalog(old.reconcile(newer), newer)
        assertEquals("b", c.group(all, false).single().wrongOption.id)
        val book = start.open(c, true)
        assertEquals(book, book.inspect(c, first.ref(version)))
        assertEquals(ReviewPage.DETAIL, book.inspect(c, first.ref(nextVersion)).page)
        val other = empty.answer("A001", "a")
        val tied = catalog(old.copy(records = old.records + other.records))
        assertEquals(listOf("A001", "T001"), tied.group(all, false).map { it.item.id })
    }

    @Test fun revisedOrRetiredQuestionsNeverUseOldMistakes() {
        val old = empty.answer("T001", "b")
        val revised = first.copy(revision = first.revision + 1)
        val c = catalog(old, nj.copy(items = listOf(revised)))
        assertTrue(c.group(all, false).isEmpty())
        assertEquals(revised.ref(version), start.open(c, false).begin(c).card)
        assertTrue(c.decks.values.flatten().none { it.id == revised.id })
        assertTrue(catalog(old, nj.copy(items = nj.items - first)).group(all, false).isEmpty())
    }

    @Test fun sixReviewedDecksMatchTheApprovedRelease() {
        val c = catalog()
        assertEquals(listOf(26, 4, 16, 16, 8, 11), c.decks.values.map { it.size })
        assertEquals(81, c.decks.values.flatten().distinctBy { it.id }.size)
        assertEquals(292, c.items.size)
        val allTraffic = c.deck(start.open(c, false).begin(c, Filter(ContentScope.NATIONAL, "通行")))
        assertEquals((65..88).map { "T0$it" }, allTraffic.takeLast(24).map { it.id })
        val card = start.open(c, false).begin(c, topicId = "speed")
        assertEquals("T008", card.card?.id)
        assertEquals("T057", card.step(c, 1).card?.id)
        val accidents = c.deck(start.open(c, false).begin(c, Filter(ContentScope.NATIONAL, "事故")))
        assertEquals(30, accidents.size)
        val added = (23..30).map { "A0$it" }
        assertEquals(added, accidents.takeLast(8).map { it.id })
        assertTrue(c.decks.values.flatten().none { it.id in added })
        assertEquals(8, c.deck(start.open(c, false).begin(c, Filter(ContentScope.NANJING))).size)
        assertTrue(catalog(null, bank.query(day, null)).ranges.none { it.scope == ContentScope.NANJING })
    }

    @Test fun noRecordsStillAllowsOrdinaryCardsAndEmptyDecksCannotOpen() {
        val c = catalog(null)
        assertEquals(start, start.open(c, true))
        val index = start.open(c, false)
        assertEquals(index, index.begin(c, topicId = "missing"))
        assertEquals(index, index.begin(c, Filter(ContentScope.KUNSHAN)))
        assertEquals(ReviewPage.CARD, index.begin(c).page)
        for (s in listOf(BankStatus.MISSING, BankStatus.UNAVAILABLE, BankStatus.EMPTY)) {
            val missing = catalog(null, BankSnapshot(s))
            assertEquals(start, start.open(missing, false))
            assertFalse(index.normalize(missing).active)
        }
    }

    @Test fun imageMustLoadAndOnlyTheCurrentCallbackCanUnlockACard() {
        val c = catalog(null, nj.copy(items = listOf(first)))
        val card = start.open(c, false).begin(c)
        assertEquals(card, card.step(c, -1))
        assertEquals(card, card.step(c, 1))
        assertEquals(card, card.reveal(c))
        assertEquals(card, card.image(c, card.epoch, "other"))
        val loaded = card.image(c, card.epoch, first.media!!)
        val zoom = loaded.enlarge()
        assertTrue(zoom.zoom)
        assertEquals(zoom, zoom.reveal(c))
        val answer = zoom.back().reveal(c)
        assertTrue(answer.revealed)
        assertFalse(answer.acceptsImage(c, card.epoch, first.media))
        assertEquals(ReviewPage.INDEX, answer.back().page)
    }

    @Test fun imageFailureOrExpiryReturnsToAValidSourceWithoutChangingHistory() {
        val saved = empty.answer("T001", "b")
        val c = catalog(saved)
        val card = start.open(c, true).inspect(c, first.ref(version)).begin(c)
        val lost = catalog(saved, bank.query(day, ExamRegion.NANJING, setOf(first.media!!)))
        val book = card.image(c, card.epoch, first.media).enlarge().normalize(lost)
        assertEquals(ReviewPage.BOOK, book.page)
        assertFalse(book.zoom)
        assertNull(book.card)
        assertTrue(lost.group(all, false).isEmpty())
        assertEquals(1L, catalog(saved).group(all, false).single().history.wrong)
        val expiring = BankIndex.load(version, day, listOf(first.copy(until = "2099-01-01"), nj.items.first()))
        val ordinary = start.open(c, false).begin(c, Filter(ContentScope.NATIONAL, "通行"))
        assertEquals("T001", ordinary.card?.id)
        assertEquals(ReviewPage.INDEX, ordinary.normalize(catalog(null, expiring.query("2099-01-01", null))).page)
    }

    @Test fun everyNewCardHidesTheLastAnswerAndItsExplanations() {
        val c = catalog()
        val card = start.open(c, false).begin(c)
        assertFalse(card.revealed)
        val answer = card.reveal(c).toggleReasons()
        assertTrue(answer.expanded)
        val again = answer.step(c, 1).step(c, -1)
        assertEquals(card.card, again.card)
        assertTrue(again.epoch > answer.epoch)
        assertFalse(again.revealed)
        assertFalse(again.expanded)
        assertFalse(again.loaded)
        assertEquals(again, again.toggleReasons())
    }

    @Test fun delayedReadsAndBrowsingDoNotWriteOrAdvanceAnExistingRound() {
        val progress = empty.start(nj, ExamRegion.NANJING, all, Mode.RANDOM, 1)
        val disk = Slots(RecordFormat.encode(Checkpoint(1, progress)))
        for (outcome in listOf("success", "failure", "timeout")) {
            var writes = 0
            lateinit var reply: (Slots?) -> Unit
            val store = object : PracticeStore {
                override fun read(done: (Slots?) -> Unit) { reply = done }
                override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) { writes++ }
            }
            var view = start
            val flow = PracticeFlow(store, version, { bank.query(day, it) }) { next ->
                view = view.normalize(catalog(next.progress.takeUnless { next.problem }))
            }
            flow.load()
            val c = catalog(null)
            view = start.open(c, false).begin(c).reveal(c)
            val before = view
            if (outcome == "timeout") flow.timeout()
            reply(if (outcome == "failure") null else disk)
            assertEquals(before, view)
            assertEquals(0, writes)
            if (outcome == "success") {
                flow.resume()
                assertEquals(progress.round, flow.view.round)
            } else assertTrue(flow.view.problem)
        }
    }
}
