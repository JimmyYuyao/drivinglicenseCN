package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestAction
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

    private fun Practice.miss(vararg ids: String): Practice = ids.fold(this) { state, id ->
        val item = nj.items.single { it.id == id }
        state.answer(id, item.options.first { it.id != item.correct }.id)
    }

    @Test fun focusUsesWholeListKeepsTheMostRecentTieAndExcludesInvalidItems() {
        val city = ExamRegion.NANJING
        val session = start.list(all, false)
        assertNull(catalog(null).focus(session, city))
        assertNull(catalog(empty.miss("M001", "M002")).focus(session, city))
        assertNull(catalog(empty.miss("M001", "T001")).focus(session, city))
        val state = empty.miss("M001", "M002", "T002", "T001")
        val c = catalog(state)
        val group = assertNotNull(c.focus(session, city))
        assertEquals(Filter(ContentScope.NATIONAL, "通行"), group.filter)
        assertEquals(listOf("T001", "T002"), group.refs.map { it.id })
        assertNotEquals(group, c.focus(session, ExamRegion.KUNSHAN))
        assertNull(c.focus(session.copy(corrected = true), city))
        assertNull(c.focus(session.choose(ReviewPicker.RANGE), city))
        assertNull(c.focus(session.list(Filter(ContentScope.NATIONAL), false), city))
        assertNull(c.focus(session.close(), city))
        val revised = nj.copy(items = nj.items.map { if (it == first) it.copy(revision = it.revision + 1) else it })
        val missing = bank.query(day, city, setOf(requireNotNull(first.media)))
        for (bank in listOf(revised, missing, nj.copy(items = nj.items - first))) {
            assertEquals("管理", catalog(state, bank).focus(session, city)?.filter?.category)
        }
        assertEquals("管理", catalog(state.answer("T001", first.correct)).focus(session, city)?.filter?.category)
        assertNotEquals(group, catalog(state.miss("T002")).focus(session, city))
    }

    @Test fun regionalAccidentItemsStayInJiangsuAndReviewDoesNotBorrowFromAnotherGroup() {
        val city = ExamRegion.NANJING
        val directory = start.list(all, false)
        val state = empty.miss("A001", "JS006", "JS022", "NJ001")
        val group = assertNotNull(catalog(state).focus(directory, city))
        assertEquals(Filter(ContentScope.JIANGSU), group.filter)
        assertEquals(listOf("JS022", "JS006"), group.refs.map { it.id })
        assertNull(catalog(state, bank.query(day, null)).focus(directory, null))
        val many = (1..12).fold(state) { s, index -> s.miss("T" + index.toString().padStart(3, '0')) }
        val current = assertNotNull(catalog(many).focus(directory, city))
        val second = directory.list(all, false, 1).normalize(catalog(many))
        assertEquals(1, second.sheet)
        assertEquals(current, catalog(many).focus(second, city))
        assertEquals(12, current.count)
        assertEquals(10, current.roundSize)
        val active = many.start(nj, city, current.filter, Mode.REVIEW, 100L)
        assertEquals(current.refs.take(10), active.round?.queue)
        assertNull(active.round?.answers?.firstOrNull())
    }

    @Test fun regionalFiguresJoinTheExistingJiangsuGroupAndRespectMediaAndCityFilters() {
        val directory = start.list(all, false)
        val saved = empty.miss("A037", "JS006", "JS022", "JS023", "JS024", "NJ009", "NJ010")
        for (city in ExamRegion.entries) {
            val snapshot = bank.query(day, city)
            val group = assertNotNull(catalog(saved, snapshot).focus(directory, city))
            assertEquals(Filter(ContentScope.JIANGSU), group.filter)
            assertEquals(listOf("JS024", "JS023", "JS022", "JS006"), group.refs.map { it.id })
            assertEquals(group.refs, saved.start(snapshot, city, group.filter, Mode.REVIEW, 200L).round?.queue)
        }
        val city = ExamRegion.NANJING
        val missing = setOf("assets://bank/JS023.png", "assets://bank/JS024.png")
        val fallback = assertNotNull(catalog(saved, bank.query(day, city, missing)).focus(directory, city))
        assertEquals(Filter(ContentScope.NANJING), fallback.filter)
        assertEquals(listOf("NJ010", "NJ009"), fallback.refs.map { it.id })
        assertNull(catalog(saved, bank.query(day, null)).focus(directory, null))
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
        val previous = VisualExpansion.index
        val old = catalog(null, previous.query(previous.asOf, ExamRegion.NANJING))
        assertEquals(listOf(26, 4, 16, 16, 8, 11), c.decks.values.map { it.size })
        assertEquals(81, c.decks.values.flatten().distinctBy { it.id }.size)
        assertEquals(old.decks, c.decks)
        fun checkDecks(catalog: ReviewCatalog, count: Int, traffic: Int, accidents: Int, local: Int) {
            assertEquals(count, catalog.items.size)
            fun range(filter: Filter) = catalog.deck(start.open(catalog, false).begin(catalog, filter))
            val allTraffic = range(Filter(ContentScope.NATIONAL, "通行"))
            assertEquals((65..traffic).map { "T" + it.toString().padStart(3, '0') }, allTraffic.drop(64).map { it.id })
            val accidentItems = range(Filter(ContentScope.NATIONAL, "事故"))
            assertEquals(accidents, accidentItems.size)
            val added = (23..accidents).map { "A0$it" }
            assertEquals(added, accidentItems.takeLast(added.size).map { it.id })
            assertTrue(catalog.decks.values.flatten().none {
                it.id in added || it.id in VisualExpansion.added || it.id in RegionalExpansion.added
            })
            assertEquals(local, range(Filter(ContentScope.NANJING)).size)
        }
        checkDecks(old, 352, 106, 36, 8)
        checkDecks(c, 490, 162, 54, 10)
        val card = start.open(c, false).begin(c, topicId = "speed")
        assertEquals("T008", card.card?.id)
        assertEquals("T057", card.step(c, 1).card?.id)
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
            assertEquals(start, start.openImages(missing))
            assertFalse(index.normalize(missing).active)
        }
    }

    @Test fun imageCardsUseTheCurrentRegionalSnapshotWithoutNeedingRecords() {
        val national = listOf(
            "T001", "T002", "T003", "T005", "T017", "T018", "T034", "T039",
            "T044", "T056", "T065", "T066", "T067", "T070", "T074", "T077",
        )
        for (region in listOf(null, ExamRegion.NANJING, ExamRegion.KUNSHAN)) {
            val c = catalog(null, bank.query(day, region))
            val previous = if (region == null) national else listOf("JS001", "JS004") + national
            val old = catalog(null, VisualExpansion.previous.query(VisualExpansion.previous.asOf, region))
            assertEquals(previous, old.images.map { it.id })
            val baseline = catalog(null, VisualExpansion.index.query(VisualExpansion.index.asOf, region))
            val oldIds = (previous + VisualExpansion.images).sorted()
            assertEquals(if (region == null) 34 else 36, oldIds.size)
            assertEquals(oldIds, baseline.images.map { it.id })
            val ids = (oldIds + RegionalExpansion.images.filterNot { region == null && it.startsWith("JS") }).sorted()
            assertEquals(if (region == null) 72 else 76, ids.size)
            val home = start.openImages(c)
            val index = start.open(c, false)
            val fromIndex = index.openImages(c)
            assertEquals(ids, c.images.map { it.id })
            assertEquals(c.images, c.deck(home))
            assertEquals(c.images, c.deck(fromIndex))
            assertEquals(CardSource.Images, home.source)
            assertFalse(home.back().active)
            assertEquals(ReviewPage.INDEX, fromIndex.back().page)
            assertEquals(6, c.decks.size)
            var card = fromIndex
            for (id in ids) {
                assertEquals(id, card.card?.id)
                card = card.step(c, 1)
            }
            assertEquals(ids.last(), card.card?.id)
            val js = start.openRange(c, Filter(ContentScope.JIANGSU))
            if (region == null) assertEquals(start, js)
            else {
                assertEquals(22, baseline.deck(start.openRange(baseline, Filter(ContentScope.JIANGSU))).size)
                assertEquals(26, c.deck(js).size)
                assertTrue(c.deck(js).all { it.scope == ContentScope.JIANGSU })
                assertFalse(js.back().active)
            }
        }
    }

    @Test fun emptyImagesNeverFallBackToTextAndNewFiguresAppearExactlyOnce() {
        val text = nj.items.first { it.media == null }
        val before = catalog(null, nj.copy(items = listOf(text)))
        val index = start.open(before, false)
        assertTrue(before.images.isEmpty())
        assertEquals(start, start.openImages(before))
        assertEquals(index, index.openImages(before))
        val added = first.copy(id = "B999", media = "assets://bank/B999.png")
        val after = catalog(null, nj.copy(items = listOf(first, added, added, text)))
        assertEquals(listOf(added, first), after.images)
        assertEquals("B999", index.openImages(after).card?.id)
        assertEquals(ReviewPage.INDEX, index.openImages(after).normalize(before).page)
    }

    @Test fun imageCardMovesResetAnswerAndRejectStaleMediaAcrossRegionAndVersionChanges() {
        for (id in listOf("JS001", "JS023", "JS024")) checkImageNavigation(id)
    }

    private fun checkImageNavigation(id: String) {
        val c = catalog(null)
        val index = start.open(c, false)
        val local = c.images.indexOfFirst { it.id == id }
        assertTrue(local >= 0)
        val card = (0 until local).fold(index.openImages(c)) { v, _ -> v.step(c, 1) }
        val media = c.images[local].media!!
        assertEquals(card, card.reveal(c))
        val loaded = card.image(c, card.epoch, media)
        val answer = loaded.reveal(c).toggleReasons()
        assertTrue(answer.revealed && answer.expanded)
        val next = answer.step(c, 1)
        assertFalse(next.loaded || next.revealed || next.expanded)
        val previous = next.step(c, -1)
        assertEquals(card.card, previous.card)
        assertEquals(previous, previous.image(c, card.epoch, media))
        val zoom = answer.enlarge()
        assertTrue(zoom.back().revealed)
        val retained = zoom.normalize(catalog(null, bank.query(day, ExamRegion.KUNSHAN)))
        assertEquals(zoom, retained)
        for (changed in listOf(
            bank.query(day, null),
            bank.query(day, ExamRegion.NANJING, setOf(media)),
            nj.copy(version = "20990101.1"),
        )) {
            val update = catalog(null, changed)
            val closed = zoom.normalize(update)
            assertEquals(ReviewPage.INDEX, closed.page)
            assertNull(closed.current)
            assertFalse(closed.zoom || closed.loaded || closed.revealed || closed.expanded)
            assertTrue(closed.notice.isNotEmpty())
            assertFalse(closed.acceptsImage(update, zoom.epoch, media))
            assertEquals(CardSource.Range, closed.source)
        }
    }

    @Test fun foldedFiltersAndReadOnlyVisitsReturnToTheSameDirectory() {
        val c = catalog(empty.answer("T001", "b"))
        val book = start.open(c, true)
        for (picker in ReviewPicker.entries) {
            val choosing = book.choose(picker)
            assertEquals(picker, choosing.picker)
            assertEquals(choosing, choosing.inspect(c, first.ref(version)))
            assertNull(choosing.back().picker)
            assertEquals(book.directoryId, choosing.back().directoryId)
        }
        val filter = Filter(ContentScope.NATIONAL, "通行", MistakeOrigin.PRACTICE)
        val narrowed = book.choose(ReviewPicker.ORIGIN).list(filter, false)
        assertNotEquals(book.directoryId, narrowed.directoryId)
        val detail = narrowed.inspect(c, first.ref(version))
        val answer = detail.begin(c)
        assertEquals(CardSource.Mistakes, answer.source)
        assertEquals(answer, answer.openImages(c))
        assertEquals(listOf(first), c.deck(answer))
        val restored = answer.back().back()
        assertEquals(narrowed.directoryId, restored.directoryId)
        assertEquals(filter, restored.filter)
        assertNull(restored.picker)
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

    @Test fun imageDirectoryHasNoTextFallbackDeduplicatesAndBoundsEveryPage() {
        val text = nj.items.first { it.media == null }
        val images = catalog().images
        for (n in listOf(0, 1, 8, 9, 72, 76)) {
            val rows = images.take(n)
            val c = catalog(null, nj.copy(items = rows.reversed() + text + rows))
            val directory = start.openImages(c).browseImages(c)
            if (n == 0) {
                assertEquals(start, directory)
                continue
            }
            val pages = (n + 7) / 8
            assertEquals(pages, directory.figures?.pages)
            val visited = (0 until pages).flatMap { i ->
                val dir = assertNotNull(directory.figurePage(c, i).figures)
                assertTrue(dir.visible.size in 1..8)
                assertTrue(dir.range(i).startsWith(dir.visible.first().ref.id))
                assertTrue(dir.range(i).endsWith(dir.visible.last().ref.id))
                dir.visible.map { it.ref }
            }
            assertEquals(rows.map { it.ref(version) }, visited)
            assertEquals(directory, directory.figurePage(c, -1))
            assertEquals(directory, directory.figurePage(c, pages))
        }
    }

    @Test fun fourTapsReachT107FromEitherEntranceAndKeepTheWholeDeck() {
        for (city in ExamRegion.entries) {
            val c = catalog(null, bank.query(day, city))
            for (entry in listOf(start, start.open(c, false))) {
                val original = entry.openImages(c)
                val grid = original.browseImages(c)
                val picker = grid.chooseFigurePage()
                val seventh = picker.figurePage(c, 6)
                assertEquals(original.card, seventh.card)
                assertEquals(grid.figures, picker.back().figures)
                assertEquals(original.card, picker.back().back().card)
                val target = assertNotNull(seventh.figures).visible.single { it.ref.id == "T107" }
                val card = seventh.openTile(c, seventh.epoch, target)
                assertNull(card.figures)
                assertEquals(c.images[52].ref(version), card.card)
                assertEquals(card, card.reveal(c))
                assertEquals(6, card.browseImages(c).figures?.page)
                assertEquals(c.images[51].id, card.step(c, -1).card?.id)
                assertEquals(c.images[53].id, card.step(c, 1).card?.id)
                val firstOnPage = seventh.openTile(c, seventh.epoch, seventh.figures!!.visible.first())
                assertEquals(c.images[47].id, firstOnPage.step(c, -1).card?.id)
                assertEquals(entry.page, card.back().page)
                assertEquals(entry.directoryId, card.back().directoryId)
            }
        }
    }

    @Test fun cancelPreservesAnswerButReselectingEvenTheSameItemRequiresFreshMedia() {
        val c = catalog()
        val tile = c.tiles.first()
        val card = start.openImages(c)
        val answer = card.image(c, card.epoch, tile.media).reveal(c).toggleReasons()
        val zoom = answer.enlarge()
        assertEquals(zoom, zoom.browseImages(c))
        val grid = zoom.back().browseImages(c)
        assertEquals(grid, grid.step(c, 1))
        assertEquals(grid, grid.enlarge())
        assertEquals(grid, grid.toggleReasons())
        val original = grid.figurePage(c, 9).back()
        assertEquals(answer.copy(epoch = original.epoch), original)
        val next = grid.openTile(c, grid.epoch, tile)
        assertEquals(answer.card, next.card)
        assertFalse(next.revealed || next.zoom || next.loaded || next.expanded)
        assertEquals(next, next.image(c, grid.epoch, tile.media))
        assertEquals(next, next.reveal(c))
        assertTrue(next.image(c, next.epoch, tile.media).reveal(c).revealed)
        val otherDecks = listOf(
            start.openRange(c, all),
            start.open(c, false).begin(c, topicId = c.decks.keys.first().id),
        )
        for (v in otherDecks) assertEquals(v, v.browseImages(c))
        val mistakes = catalog(empty.miss("T001"))
        val v = start.open(mistakes, true).inspect(mistakes, first.ref(version)).begin(mistakes)
        assertEquals(v, v.browseImages(mistakes))
    }

    @Test fun thumbnailFailureIsLocalAndStaleCallbacksCannotSelectOrInvalidate() {
        val c = catalog(null)
        val grid = start.openImages(c).browseImages(c)
        val tile = c.tiles.first()
        val token = grid.epoch
        assertFalse(grid.acceptsImage(c, token, tile.media))
        assertEquals(grid, grid.image(c, token, tile.media))
        assertEquals(grid, grid.reveal(c))
        for (other in listOf(tile.copy(media = "wrong"), tile.copy(ref = c.tiles[1].ref), c.tiles[8])) {
            assertEquals(grid, grid.thumbnailFailed(c, token, other))
            assertEquals(grid, grid.openTile(c, token, other))
        }
        val failed = grid.thumbnailFailed(c, token, tile)
        assertEquals(setOf(tile.ref), failed.figures?.failed)
        assertEquals(tile.ref, failed.openTile(c, token, tile).card)
        val retry = failed.figurePage(c, 0)
        assertTrue(assertNotNull(retry.figures).failed.isEmpty())
        for (next in listOf(retry, grid.figurePage(c, 9), grid.figurePage(c, 1).figurePage(c, 0),
            grid.chooseFigurePage(), grid.back(), grid.openTile(c, token, tile))) {
            assertEquals(next, next.thumbnailFailed(c, token, tile))
            assertEquals(next, next.openTile(c, token, tile))
        }
        assertEquals(76, c.images.size)
    }

    @Test fun changesInvalidateOldPageTargetsWithoutRedirectingToTheSameIndex() {
        val c = catalog(null)
        val initial = start.openImages(c)
        val grid = initial.browseImages(c).figurePage(c, 2)
        val target = assertNotNull(grid.figures).visible.single { it.ref.id == "JS024" }
        val national = catalog(null, bank.query(day, null))
        val missing = catalog(null, bank.query(day, ExamRegion.NANJING, setOf(target.media)))
        val revised = catalog(null, nj.copy(items = nj.items.map {
            if (it.id == target.ref.id) it.copy(revision = it.revision + 1) else it
        }))
        val expiring = BankIndex.load(version, day, nj.items.map {
            if (it.id == target.ref.id) it.copy(until = "2099-01-01") else it
        })
        val expired = catalog(null, expiring.query("2099-01-01", ExamRegion.NANJING))
        assertEquals(9, grid.normalize(national).figures?.pages)
        for (next in listOf(national, missing, revised, expired)) {
            assertEquals(grid, grid.openTile(next, grid.epoch, target))
            val changed = grid.normalize(next)
            assertTrue(changed.epoch > grid.epoch)
            assertEquals(initial.card, changed.card)
            assertEquals(0, changed.figures?.page)
            assertEquals(changed, changed.openTile(next, grid.epoch, target))
            assertEquals(changed, changed.thumbnailFailed(next, grid.epoch, target))
        }
        val js = grid.openTile(c, grid.epoch, target)
        val ks = catalog(null, bank.query(day, ExamRegion.KUNSHAN))
        assertEquals(js.card, js.browseImages(c).normalize(ks).card)
        val lost = js.browseImages(c).normalize(national)
        assertEquals(ReviewPage.INDEX, lost.page)
        assertNull(lost.card)
        assertNull(lost.figures)
        val noImages = catalog(null, nj.copy(items = nj.items.filter { it.media == null }))
        val emptyGrid = grid.normalize(noImages)
        assertTrue(emptyGrid.notice.isNotBlank())
        assertFalse(emptyGrid.back().active)
    }

    @Test fun browsingAndThumbnailFailuresDoNotWriteOrInterfereWithIndependentExpiry() {
        val city = ExamRegion.NANJING
        val tile = catalog().tiles.first()
        val original = Round(1, city, all, Mode.RANDOM, listOf(tile.ref))
        val saved = RecordFormat.encode(Checkpoint(2, empty.copy(round = original)))
        var slots = Slots(saved, saved)
        var writes = 0
        val store = object : PracticeStore {
            override fun read(done: (Slots?) -> Unit) = done(slots)
            override fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit) {
                assertEquals(slots, expected)
                writes++
                slots = if (slot == 0) slots.copy(a = content) else slots.copy(b = content)
                done(slots)
            }
        }
        var grid = start
        var now = RegionalExpansion.releaseMorning
        val practice = PracticeFlow(store, version, { bank.query(day, it) }) { view ->
            grid = grid.normalize(catalog(view.progress))
        }
        val test = TestFlow(practice, { now }, { date, region -> bank.query(date, region) }, { city }, {}) {}
        practice.load()
        for (action in listOf(TestAction.Open, TestAction.Start, TestAction.Back, TestAction.Later)) {
            test.act(test.session.epoch, action)
        }
        val before = assertNotNull(practice.view.progress)
        val draft = assertNotNull(before.ledger.draft)
        val initialWrites = writes
        val c = catalog(before)
        grid = start.openImages(c).browseImages(c)
        val failed = grid.thumbnailFailed(c, grid.epoch, tile)
        grid = failed.figurePage(c, 9)
        assertEquals(grid, grid.thumbnailFailed(c, failed.epoch, tile))
        practice.refresh()
        assertEquals(initialWrites, writes)
        assertEquals(before, practice.view.progress)
        val lastPage = grid
        now = draft.paper.deadline
        practice.refresh()
        val settled = assertNotNull(practice.view.progress)
        assertNull(settled.ledger.draft)
        assertEquals(draft.paper.id, settled.ledger.scores.single().paper.id)
        assertTrue(settled.ledger.scores.single().timedOut)
        assertEquals(original, settled.round)
        assertEquals(lastPage, grid)
        val confirmed = writes
        practice.refresh()
        assertEquals(confirmed, writes)
    }
}
