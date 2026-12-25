package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import kotlin.test.*

class StudyStateTest {
    private fun library(items: List<BankItem> = PublishedBank.items): StudyState {
        val bank = BankIndex.load(PublishedBank.version, PublishedBank.asOf, items)
        return StudyState(bank = bank, day = bank.asOf).dashboard(true)
    }

    @Test fun exactIdsFoldWidthAndCaseButLicenseNamesRemainSearchableText() {
        val directory = library()
        val result = directory.findQuestions("　ｔ１６２ ")
        val search = assertNotNull(result.search)
        val hit = search.hits.single()
        assertEquals(MatchField.ID, hit.field)
        assertEquals("T162", hit.item.id)
        assertEquals("　ｔ１６２ ", search.input)
        assertEquals("M001", directory.findQuestions("m001").visibleItems.single().id)
        assertTrue(directory.findQuestions("M1").visibleItems.none { it.id == "M001" })
        assertEquals(5, directory.findQuestions("ｃ１").groupItems.size)
        assertEquals(3, directory.findQuestions("C2").groupItems.size)
        assertEquals(0, directory.findQuestions("T999").pages)
        assertEquals(directory, result.findQuestions("  　 "))
        assertEquals(directory, result.clearSearch())
        assertSame(directory, directory.findQuestions("  "))
    }

    @Test fun onlyTopicAndStemAreMatchedAndTheResultDoesNotJoinFields() {
        val item = PublishedBank.items.first().copy(
            id = "A001", topic = "Ｃ２甲", stem = "乙 A002", reason = "解析占位",
            options = listOf(BankOption("a", "选项占位", null), BankOption("b", "另选", "错因占位")),
            correct = "a", reference = "依据占位",
        )
        val directory = library(listOf(item))
        assertEquals(item, directory.findQuestions("c2").visibleItems.single())
        assertEquals(item, directory.findQuestions("乙 ａ００２").visibleItems.single())
        for (word in listOf("甲乙", "a002", "占位", ".*", "长".repeat(4096))) {
            val empty = directory.findQuestions(word)
            assertTrue(empty.searching)
            assertTrue(empty.visibleItems.isEmpty(), word)
            assertEquals(directory, empty.back())
        }
    }

    @Test fun topicHitsRankFirstAndChangingQueryRestartsTheFirstPage() {
        val results = library().findQuestions("实习期")
        val hits = assertNotNull(results.search).hits
        assertEquals(listOf("M025", "M026", "M049", "M061", "P032", "M059",
            "P029", "P030", "P066", "P073", "P074", "P086"), hits.map { it.item.id })
        assertEquals(List(5) { MatchField.TOPIC } + List(7) { MatchField.STEM }, hits.map { it.field })
        assertEquals(8, results.visibleItems.size)
        assertEquals(2, results.pages)
        val page = results.goTo(1)
        assertEquals(4, page.visibleItems.size)
        assertSame(results.search, page.search)
        assertSame(page, page.findQuestions("实习期"))
        val old = page.visibleItems.last().ref(page.snapshot.version)
        assertNull(results.open(old).detail)
        val next = page.findQuestions("会车")
        assertEquals(0, next.page)
        assertEquals(7, next.visibleItems.size)
        assertNull(next.open(old).detail)
        assertSame(next, next.goTo(1))
        assertNull(page.dashboard(false).search)
        assertFalse(page.back().searching)
        assertFalse(page.back().back().canGoBack)
    }

    @Test fun searchRestrictsBothResultsAndDetailsToCurrentCity() {
        val all = library()
        assertTrue(all.findQuestions("js024").visibleItems.isEmpty())
        for ((city, local, other) in listOf(
            Triple(ExamRegion.NANJING, "NJ001", "SZ001"),
            Triple(ExamRegion.KUNSHAN, "SZ001", "NJ001"),
        )) {
            val here = all.select(city)
            assertEquals(8, here.findQuestions("会车").visibleItems.size)
            assertEquals("JS024", here.findQuestions("js024").visibleItems.single().id)
            assertTrue(here.findQuestions(other).visibleItems.isEmpty())
            val result = here.findQuestions(local)
            assertEquals(result, result.chooseCity().back())
            val ref = result.visibleItems.single().ref(here.snapshot.version)
            val detail = result.open(ref)
            assertNull(detail.group)
            assertEquals(local, detail.detail?.id)
            val away = detail.select(ExamRegion.entries.single { it != city })
            assertTrue(away.bankLanding)
            assertFalse(away.searching)
            assertNull(away.open(ref).detail)
        }
    }

    @Test fun zoomBackAndThemeKeepTheOriginalQueryAndRevealStateUntilDetailCloses() {
        val result = library().findQuestions("T107")
        val ref = result.visibleItems.single().ref(result.snapshot.version)
        val detail = result.open(ref)
        assertFalse(detail.expanded)
        val zoom = detail.toggleAnswer().showImage().withAppearance(true)
        assertTrue(zoom.enlarged)
        assertSame(zoom, zoom.findQuestions("T108"))
        assertTrue(zoom.back().expanded)
        val restored = zoom.back().back()
        assertEquals(result.withAppearance(true), restored)
        assertFalse(restored.open(ref).expanded)
        assertFalse(zoom.imageFailed(zoom.detail!!.media!!).let { it.enlarged || it.expanded || it.selected != null })
    }

    @Test fun expiryRebindsTheSameReferenceOrClosesItAndClampsThePage() {
        val sample = PublishedBank.items.first { it.media == null && it.scope == ContentScope.NATIONAL }
        val rows = (1..9).map { n -> sample.copy(
            id = "A00$n", topic = "跨日检索", until = when (n) {
                1 -> "2026-12-26"
                9 -> "2026-12-27"
                else -> null
            },
        ) }
        val results = library(rows).findQuestions("跨日检索").goTo(1)
        val ref = rows.last().ref(results.snapshot.version)
        val detail = results.open(ref).toggleAnswer()
        assertEquals(results, detail.back())
        val moved = detail.refresh("2026-12-26")
        assertEquals(0, moved.page)
        assertTrue(moved.expanded)
        assertEquals(ref, moved.selected)
        val closed = moved.refresh("2026-12-27")
        assertTrue(closed.bankLanding && closed.searching)
        assertFalse(closed.expanded)
        assertEquals(7, closed.visibleItems.size)
        assertNull(closed.open(ref).detail)
    }

    @Test
    fun nightLaunchUsesOfflineArtworkWithoutChoosingACity() {
        val state = StudyState(night = true)
        assertNull(state.region)
        assertEquals("assets://home/jiangsu-night.png", state.cover)
        assertEquals(true, state.select(ExamRegion.NANJING).night)
    }

    @Test
    fun switchingAppearanceKeepsTheCurrentRegionAndScope() {
        val initial = StudyState().select(ExamRegion.KUNSHAN)
        val night = initial.withAppearance(true)
        assertEquals("assets://home/jiangsu.png", initial.cover)
        assertEquals(ExamRegion.KUNSHAN, night.region)
        assertEquals(initial.scopeText, night.scopeText)
        assertEquals(initial, night.withAppearance(false))
    }

    @Test
    fun freshPageAsksForRegionAndShowsNoBank() {
        val state = StudyState()
        assertNull(state.region)
        assertEquals("科目一", state.title)
        assertEquals("C1/C2 初次申领", state.license)
        assertEquals("你在哪里考试？", state.regionPrompt)
        assertEquals("全国", state.scopeText)
        assertEquals("题库尚未接入", state.bankStatus)
    }

    @Test
    fun switchingRegionReplacesLocalScopeAndKeepsBankUnavailable() {
        val nanjing = StudyState().select(ExamRegion.NANJING)
        assertEquals(ExamRegion.NANJING, nanjing.region)
        assertEquals("南京", nanjing.region?.label)
        assertEquals("全国、江苏全省、南京", nanjing.scopeText)
        assertEquals("题库尚未接入", nanjing.bankStatus)

        val kunshan = nanjing.select(ExamRegion.KUNSHAN)
        assertEquals(ExamRegion.KUNSHAN, kunshan.region)
        assertEquals("昆山", kunshan.region?.label)
        assertEquals("全国、江苏全省、苏州全市、昆山", kunshan.scopeText)
        assertEquals("题库尚未接入", kunshan.bankStatus)

        val restored = kunshan.select(ExamRegion.NANJING)
        assertEquals(nanjing, restored)
        assertEquals(nanjing.scopeText, restored.scopeText)
    }

    @Test
    fun repeatingSameSelectionKeepsRegionAndScope() {
        for (region in ExamRegion.entries) {
            val first = StudyState().select(region)
            val repeated = first.select(region)
            assertEquals(first, repeated)
            assertEquals(first.scopeText, repeated.scopeText)
            assertEquals(first.bankStatus, repeated.bankStatus)
        }
    }

    @Test
    fun newPageDoesNotInheritSelection() {
        val previous = StudyState().select(ExamRegion.KUNSHAN)
        val fresh = StudyState()
        assertNull(fresh.region)
        assertEquals("全国", fresh.scopeText)
        assertEquals(ExamRegion.KUNSHAN, previous.region)
    }

    @Test
    fun pickerBackAndSelectionPreserveTheSourceTabAndOnlyChangeCityOnConfirmation() {
        val home = StudyState().select(ExamRegion.KUNSHAN)
        val library = home.dashboard(true)
        assertEquals(true, library.canGoBack)
        assertEquals(ExamRegion.KUNSHAN, library.chooseCity().region)
        assertEquals(library, library.chooseCity().back())
        val changed = library.chooseCity().select(ExamRegion.NANJING)
        assertEquals(true, changed.directory)
        assertEquals(false, changed.choosingCity)
        assertEquals(ExamRegion.NANJING, changed.region)
        assertEquals(false, changed.back().canGoBack)
        assertNull(changed.chooseCity().select(null).region)
    }
}
