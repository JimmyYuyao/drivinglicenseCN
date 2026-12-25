package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import kotlin.test.*

private fun ids(prefix: String, range: IntRange) = range.map { prefix + it.toString().padStart(3, '0') }

/** Project the frozen 360 IDs before deriving 300. Release tooling also compares their audited hashes. */
internal object VisualExpansion {
    const val releaseMorning = 1_798_077_600_000L // 2026-12-24 10:00 Beijing
    private val frozen = (ids("M", 1..64) + ids("T", 1..106) + ids("P", 1..80) +
        ids("A", 1..36) + ids("B", 1..36) + ids("JS", 1..22) + ids("NJ", 1..8) + ids("SZ", 1..8)).toSet()
    val items = PublishedBank.items.filter { it.id in frozen }
    val index = BankIndex.load("20261224.2", "2026-12-24", items)
    val added = (ids("M", 51..64) + ids("T", 89..106) + ids("P", 67..80) +
        ids("A", 31..36) + ids("B", 29..36)).toSet()
    val images = (ids("T", 89..100) + ids("P", 67..68) + ids("B", 29..32)).toSet()
    val previousItems = items.filterNot { it.id in added }
    val previous = BankIndex.load("20261224.1", "2026-12-24", previousItems)
}

internal object RegionalExpansion {
    const val releaseMorning = 1_798_164_000_000L // 2026-12-25 10:00 Beijing
    val first = (ids("M", 65..72) + ids("T", 107..130) + ids("P", 81..86) + ids("A", 37..44) +
        ids("B", 37..42) + ids("JS", 23..26) + ids("NJ", 9..10) + ids("SZ", 9..10)).toSet()
    val second = (ids("M", 73..86) + ids("T", 131..162) + ids("P", 87..100) +
        ids("A", 45..54) + ids("B", 43..52)).toSet()
    val added = first + second
    val images = (ids("M", 65..66) + ids("T", 107..118) + ids("T", 131..142) + ids("P", 87..88) +
        ids("A", 37..38) + ids("A", 45..46) + ids("B", 37..38) + ids("B", 43..46) + ids("JS", 23..24)).toSet()
}

class BankTest {
    private val today = "2026-12-23"
    private val first = BankItem(
        "X001", 1, ContentScope.NATIONAL, "甲类", "专题一", "测试题干",
        listOf(BankOption("a", "正确", "此处是假设条件"), BankOption("b", "错误", null)),
        "b", "用例说明", "测试依据", today, "2026-01-01", null, null, null,
    )
    private val jiangsu = first.copy(id = "JS", scope = ContentScope.JIANGSU, topic = "专题二")
    private val nanjing = first.copy(id = "NJ", scope = ContentScope.NANJING)
    private val suzhou = first.copy(id = "SZ", scope = ContentScope.SUZHOU_CITYWIDE)
    private val kunshan = first.copy(id = "KS", scope = ContentScope.KUNSHAN)
    private fun bank(vararg rows: BankItem) = BankIndex.load("20261223.1", today, rows.toList())
    private fun session(vararg rows: BankItem) = StudyState(bank = bank(*rows), day = today)
    private fun StudyState.detail(item: BankItem) = openGroup(item.scope).open(item.ref(snapshot.version))

    @Test fun publishedSnapshotHasReviewedScopeSetsAndCompleteAnswers() {
        val items = VisualExpansion.previousItems
        val index = VisualExpansion.previous
        fun ids(region: ExamRegion?) = index.query(index.asOf, region).items.map { it.id }.toSet()
        val cn = ids(null)
        val nj = ids(ExamRegion.NANJING)
        val ks = ids(ExamRegion.KUNSHAN)
        assertEquals(300, items.size)
        assertEquals(262, cn.size)
        assertEquals(284, (nj intersect ks).size)
        assertEquals(292, nj.size)
        assertEquals(292, ks.size)
        assertEquals(items.map { it.id }.toSet(), nj union ks)
        assertEquals((1..8).map { "SZ00$it" }.toSet(), ks - nj)
        assertEquals((1..8).map { "NJ00$it" }.toSet(), nj - ks)
        assertEquals((1..22).map { "JS" + it.toString().padStart(3, '0') }.toSet(), (nj intersect ks) - cn)
        assertTrue(cn.all { it in nj && it in ks })
        assertEquals(18, items.count { it.media != null })
        assertTrue(items.all { it.answer.mistake == null && it.options.count { opt -> opt.mistake == null } == 1 })
    }

    @Test fun visualExpansionAddsOnlyReviewedNationalItemsAndEighteenNewImages() {
        val items = VisualExpansion.items
        val index = VisualExpansion.index
        assertEquals("20261224.2", index.version)
        assertEquals("2026-12-24", index.asOf)
        assertEquals(360, items.size)
        assertEquals(152, items.count { it.options.size == 2 })
        assertEquals(208, items.count { it.options.size == 4 })
        assertEquals(776, items.sumOf { it.options.count { opt -> !opt.mistake.isNullOrBlank() } })
        assertTrue(items.all { it.answer.mistake == null && it.options.count { opt -> opt.mistake == null } == 1 })
        assertEquals(36, items.count { it.media != null })
        val batch = items.filter { it.id in VisualExpansion.added }
        assertEquals(60, batch.size)
        assertEquals(VisualExpansion.added, batch.map { it.id }.toSet())
        assertEquals(24, batch.count { it.options.size == 2 })
        assertEquals(36, batch.count { it.options.size == 4 })
        assertEquals(132, batch.sumOf { it.options.size - 1 })
        assertTrue(batch.all {
            it.scope == ContentScope.NATIONAL && it.revision == 1 &&
                it.initial && it.licenses == setOf("C1", "C2") && it.reviewed == index.asOf
        })
        assertEquals(VisualExpansion.images, batch.filter { it.media != null }.map { it.id }.toSet())
        assertTrue(batch.filter { it.media != null }.all {
            it.media == "assets://bank/${it.id}.png" && !it.alt.isNullOrBlank()
        })
        for (region in listOf(null, ExamRegion.NANJING, ExamRegion.KUNSHAN)) {
            val old = VisualExpansion.previous.query(VisualExpansion.previous.asOf, region).items
            val current = index.query(index.asOf, region)
            assertEquals(old, current.items.filterNot { it.id in VisualExpansion.added })
            assertTrue(batch.all { current.find(it.ref(current.version)) == it })
        }
    }

    @Test fun regionalExpansionHasTwoReviewedBatchesAndOnePublishedVersion() {
        val items = PublishedBank.items
        val day = PublishedBank.asOf
        assertEquals("20261225.1", PublishedBank.version)
        assertEquals("2026-12-25", day)
        assertEquals(day, ChinaDate.today(RegionalExpansion.releaseMorning))
        val oldIds = VisualExpansion.items.map { it.id }.toSet()
        assertEquals(oldIds + RegionalExpansion.added, items.map { it.id }.toSet())
        assertEquals(500, items.size)
        assertEquals(208, items.count { it.options.size == 2 })
        assertEquals(292, items.count { it.options.size == 4 })
        assertEquals(1084, items.sumOf { it.options.count { opt -> !opt.mistake.isNullOrBlank() } })
        assertEquals(76, items.count { it.media != null })
        assertTrue(items.all { it.answer.mistake == null && it.options.count { o -> o.mistake == null } == 1 })
        fun checkBatch(keys: Set<String>, judgments: Int, choices: Int, mistakes: Int) {
            val batch = items.filter { it.id in keys }
            assertEquals(judgments, batch.count { it.options.size == 2 })
            assertEquals(choices, batch.count { it.options.size == 4 })
            assertEquals(mistakes, batch.sumOf { it.options.count { o -> !o.mistake.isNullOrBlank() } })
            assertTrue(batch.all {
                it.subject == 1 && it.initial && it.licenses == setOf("C1", "C2") &&
                    it.revision == 1 && it.reviewed == day && it.reason.isNotBlank() && it.reference.isNotBlank()
            })
            val images = batch.filter { it.media != null }
            assertEquals(20, images.size)
            assertEquals(RegionalExpansion.images intersect keys, images.map { it.id }.toSet())
            assertTrue(images.all { it.media == "assets://bank/${it.id}.png" && !it.alt.isNullOrBlank() })
        }
        checkBatch(RegionalExpansion.first, 24, 36, 132)
        checkBatch(RegionalExpansion.second, 32, 48, 176)
    }

    @Test fun expansionKeepsTheTwoCitiesSeparateAndSharesOnlyTheProvincialAdditions() {
        val index = BankIndex.load(PublishedBank.version, PublishedBank.asOf, PublishedBank.items)
        val before = VisualExpansion.index
        fun additions(region: ExamRegion?): List<BankItem> {
            val items = index.query(index.asOf, region).items
            val old = before.query(before.asOf, region).items
            assertEquals(old, items.filterNot { it.id in RegionalExpansion.added })
            return items.filter { it.id in RegionalExpansion.added }
        }
        val cn = additions(null)
        assertEquals(132, cn.size)
        assertTrue(cn.all { it.scope == ContentScope.NATIONAL })
        for (region in ExamRegion.entries) {
            val local = if (region == ExamRegion.NANJING) ContentScope.NANJING else ContentScope.SUZHOU_CITYWIDE
            val prefix = if (region == ExamRegion.NANJING) "NJ" else "SZ"
            val added = additions(region)
            assertEquals(cn, added.filter { it.scope == ContentScope.NATIONAL })
            val regional = added.filterNot { it.scope == ContentScope.NATIONAL }
            assertEquals(6, regional.size)
            assertTrue(regional.all { it.category == "地方" })
            assertEquals(ids("JS", 23..26), regional.filter { it.scope == ContentScope.JIANGSU }.map { it.id })
            assertEquals(ids(prefix, 9..10), regional.filter { it.scope == local }.map { it.id })
        }
    }

    private val progressIds = (45..50).map { "M0$it" } + (61..66).map { "P0$it" } +
        (23..30).map { "A0$it" } + (23..28).map { "B0$it" }

    @Test fun textExpansionIsReviewedForBothLicensesWithAllMistakesExplained() {
        val items = VisualExpansion.previousItems
        val batch = items.filter { it.id in progressIds }
        assertEquals(progressIds.toSet(), batch.map { it.id }.toSet())
        assertEquals(10, batch.count { it.options.size == 2 })
        assertEquals(16, batch.count { it.options.size == 4 })
        assertEquals(58, batch.sumOf { it.options.count { option -> !option.mistake.isNullOrBlank() } })
        assertTrue(batch.all {
            it.scope == ContentScope.NATIONAL && it.revision == 1 && it.media == null &&
                it.initial && it.licenses == setOf("C1", "C2") && it.reviewed == VisualExpansion.previous.asOf
        })
        assertEquals(128, items.count { it.options.size == 2 })
        assertEquals(172, items.count { it.options.size == 4 })
        assertEquals(644, items.sumOf { it.options.size - 1 })
    }

    @Test fun nationalExpansionUsesFreshIdsAndRetainsThePreviousSet() {
        val current = VisualExpansion.previousItems.filter { it.scope == ContentScope.NATIONAL }.associateBy { it.id }
        val previous = mapOf("M" to 44, "T" to 56, "P" to 56, "A" to 22, "B" to 22).flatMap { (prefix, count) ->
            (1..count).map { prefix + it.toString().padStart(3, '0') }
        }.toSet()
        val traffic = (57..88).map { "T0$it" }
        val penalty = (57..60).map { "P0$it" }
        assertEquals(emptySet(), previous - current.keys)
        assertEquals((traffic + penalty + progressIds).toSet(), current.keys - previous)
        for (id in traffic + penalty) {
            val item = current.getValue(id)
            assertEquals(1, item.revision)
            assertEquals(if (id in traffic) "通行" else "处罚", item.category)
        }
    }

    @Test fun newScenesHaveOriginalMediaAndAreAvailableInBothExamRegions() {
        val items = VisualExpansion.previousItems
        val ids = (65..88).map { "T0$it" }
        val batch = items.filter { it.id in ids }
        assertEquals(10, batch.count { it.options.size == 2 })
        assertEquals(14, batch.count { it.options.size == 4 })
        assertEquals(52, batch.sumOf { it.options.size - 1 })
        assertEquals(586, items.filterNot { it.id in progressIds }.sumOf { it.options.size - 1 })
        assertEquals(setOf("T065", "T066", "T067", "T070", "T074", "T077"),
            batch.filter { it.media != null }.map { it.id }.toSet())
        for (region in ExamRegion.entries) {
            val current = VisualExpansion.previous.query(VisualExpansion.previous.asOf, region)
            assertTrue(batch.all { current.find(it.ref(current.version)) == it })
        }
    }

    @Test fun timedSnapshotChecksTheDeadlineWithoutRevivingMissingPictures() {
        val old = first.copy(until = "2026-12-24")
        val picture = nanjing.copy(media = "assets://bank/NJ.png", alt = "场景")
        val state = session(old, picture).select(ExamRegion.NANJING)
            .imageFailed(picture.media!!).refresh("2026-12-24")
        assertTrue(state.snapshot.items.isEmpty())
        assertEquals(listOf(old), state.snapshotOn(today, ExamRegion.NANJING).items)
        assertSame(state.snapshot, state.snapshotOn("2026-12-24", ExamRegion.NANJING))
    }

    @Test fun onlyCommonSubjectOneInitialBothVehicles() {
        val index = bank(
            first, first,
            first.copy(id = "C1", licenses = setOf("C1")),
            first.copy(id = "C2", licenses = setOf("C2")),
            first.copy(id = "other", subject = 3),
            first.copy(id = "add", initial = false),
            first.copy(id = "unknown", scope = ContentScope.UNKNOWN),
            jiangsu,
        )
        assertEquals(listOf(first), index.query(today, null).items)
        assertEquals(setOf(first, jiangsu), index.query(today, ExamRegion.KUNSHAN).items.toSet())
    }

    @Test fun topicAndCategoryAreIndependentOfRegion() {
        val index = bank(first, jiangsu, nanjing, suzhou, kunshan)
        assertEquals(listOf(jiangsu), index.query(today, ExamRegion.NANJING, category = "甲类", topic = "专题二").items)
        assertTrue(index.query(today, ExamRegion.KUNSHAN, category = "专题二").items.isEmpty())
        assertEquals(setOf(first, jiangsu, suzhou, kunshan), index.query(today, ExamRegion.KUNSHAN).items.toSet())
    }

    @Test fun filterResetsPageAndSurvivesDetailButNeverLeaksToAnotherRegion() {
        val expiring = first.copy(category = "管理", until = "2026-12-24")
        val others = (1..9).map { first.copy(id = "C$it", category = "通行") }
        val catalog = session(expiring, *others.toTypedArray(), jiangsu)
            .openGroup(ContentScope.NATIONAL).goTo(1)
        val filtered = catalog.filter("管理")
        assertEquals(0, filtered.page)
        assertEquals(listOf(expiring), filtered.visibleItems)
        assertEquals(10, filtered.snapshot.items.size)
        val detail = filtered.open(expiring.ref(filtered.snapshot.version))
        assertEquals("管理", detail.back().category)
        assertEquals(others, detail.refresh("2026-12-24").groupItems)
        assertNull(detail.select(ExamRegion.KUNSHAN).category)
    }

    @Test fun rejectsConflictingRevisionsAndIncompleteExplanations() {
        assertEquals(BankStatus.UNAVAILABLE, session(first, first.copy(revision = 2)).snapshot.status)
        val incomplete = first.copy(options = first.options.map { it.copy(mistake = null) })
        assertEquals(BankStatus.UNAVAILABLE, session(incomplete).snapshot.status)
        assertEquals(BankStatus.UNAVAILABLE, session(first.copy(correct = "x")).snapshot.status)
        assertEquals(BankStatus.UNAVAILABLE, session(first.copy(media = "https://invalid", alt = "图")).snapshot.status)
    }

    @Test fun noLibraryAndNoEligibleItemsAndDamageAreDifferent() {
        assertEquals(BankStatus.MISSING, StudyState().snapshot.status)
        val empty = session(nanjing)
        assertEquals(BankStatus.EMPTY, empty.snapshot.status)
        assertNull(empty.openGroup(ContentScope.NANJING).group)
        assertEquals(BankStatus.AVAILABLE, empty.select(ExamRegion.NANJING).snapshot.status)
        val broken = StudyState(bank = BankIndex.unavailable)
        assertEquals(BankStatus.UNAVAILABLE, broken.select(ExamRegion.NANJING).snapshot.status)
        assertFalse(broken.canGoBack)
    }

    @Test fun correctAndWrongOptionsUseStableIdsAfterReorder() {
        val choices = first.options + listOf(BankOption("c", "丙", "错因丙"), BankOption("d", "丁", "错因丁"))
        val reordered = first.copy(options = choices.reversed())
        val detail = session(reordered).detail(reordered).detail!!
        assertEquals("单选题", detail.kind)
        assertEquals("错误", detail.answer.text)
        assertEquals("错因丙", detail.options.single { it.id == "c" }.mistake)
    }

    @Test fun revisedRetiredAndOldVersionReferencesCannotReopen() {
        val revised = first.copy(revision = 2, stem = "更正文字")
        val state = session(revised).openGroup(ContentScope.NATIONAL)
        assertNull(state.open(first.ref(state.snapshot.version)).detail)
        assertNull(state.open(revised.ref("20261222.1")).detail)
        assertEquals(revised, state.open(revised.ref(state.snapshot.version)).detail)
        val replaced = session(first.copy(id = "X002")).openGroup(ContentScope.NATIONAL)
        assertNull(replaced.open(first.ref(replaced.snapshot.version)).detail)
    }

    @Test fun chinaDateUsesUtcPlusEightAndHandlesLeapDays() {
        assertEquals("1970-01-01", ChinaDate.today(0))
        val cut = 16 * 3_600_000L
        assertEquals("1970-01-01", ChinaDate.today(cut - 1))
        assertEquals("1970-01-02", ChinaDate.today(cut))
        assertEquals(1, ChinaDate.untilMidnight(cut - 1))
        assertEquals(86_400_000, ChinaDate.untilMidnight(cut))
        assertEquals("2024-02-29", ChinaDate.today(1709136000000L))
        assertEquals("2024-03-01", ChinaDate.today(1709222400000L))
        assertFalse(ChinaDate.valid("2100-02-29"))
        assertFalse(ChinaDate.valid("2026-13-01"))
        assertTrue(ChinaDate.valid("2000-02-29"))
    }

    @Test fun effectiveIntervalIncludesFirstDayAndExcludesFirstExpiredDay() {
        // 合成题的 until 已取题文、依据与各项授权的最早截止日。
        val timed = first.copy(from = today, until = "2026-12-24")
        val before = session(timed).refresh("2026-12-22")
        assertEquals(BankStatus.EMPTY, before.snapshot.status)
        val open = before.refresh(today).detail(timed).toggleAnswer()
        assertTrue(open.expanded)
        assertEquals(timed, open.detail)
        val expired = open.refresh("2026-12-24")
        assertEquals(BankStatus.EMPTY, expired.snapshot.status)
        assertNull(expired.detail)
        assertFalse(expired.expanded)
        assertNull(expired.back().open(open.selected!!).detail)
    }

    @Test fun equalTotalsDoNotLeakLocalDetails() {
        val nj = session(first, jiangsu, nanjing, kunshan)
            .select(ExamRegion.NANJING).detail(nanjing).toggleAnswer()
        assertEquals(nj, nj.select(ExamRegion.NANJING))
        val ks = nj.select(ExamRegion.KUNSHAN)
        assertEquals(nj.snapshot.items.size, ks.snapshot.items.size)
        assertEquals(setOf(first, jiangsu, kunshan), ks.snapshot.items.toSet())
        assertNull(ks.group)
        assertNull(ks.back().detail)
        assertFalse(ks.expanded)
    }

    @Test fun nightSwitchAndBackKeepPageAndRegion() {
        val rows = (1..10).map { first.copy(id = "T" + it.toString().padStart(2, '0')) }
        val list = session(*rows.toTypedArray()).select(ExamRegion.KUNSHAN)
            .openGroup(ContentScope.NATIONAL).goTo(1)
        assertEquals(2, list.pages)
        assertEquals(rows.takeLast(2), list.visibleItems)
        val answer = list.open(rows.last().ref(list.snapshot.version)).toggleAnswer()
        val night = answer.withAppearance(true)
        assertTrue(night.expanded)
        assertEquals(answer, night.withAppearance(false))
        assertEquals(list, answer.back())
        assertFalse(list.back().canGoBack)
        assertEquals(ExamRegion.KUNSHAN, list.back().region)
    }

    @Test fun unavailableMediaRemovesAllAffectedRowsAndClosesEnlargement() {
        val path = "assets://bank/x.png"
        val figure = first.copy(media = path, alt = "示意图")
        val state = session(figure, figure.copy(id = "X002"), first.copy(id = "X003"))
            .detail(figure).toggleAnswer().showImage()
        assertTrue(state.enlarged)
        assertTrue(state.back().expanded)
        val broken = state.imageFailed(path)
        assertFalse(broken.expanded || broken.enlarged)
        assertNull(broken.detail)
        assertEquals(2, broken.snapshot.missingCount)
        assertEquals("X003", broken.visibleItems.single().id)
        assertEquals(BankStatus.EMPTY, session(figure).imageFailed(path).snapshot.status)
    }

    @Test fun preflightUsesPackagedFilenamesBeforeShowingCounts() {
        val a = first.copy(media = "assets://bank/a.png", alt = "甲图")
        val b = first.copy(id = "X002", media = "assets://bank/b.png", alt = "乙图", until = "2026-12-24")
        val index = bank(a, b)
        val missing = index.missingAssets(setOf("a.png", "other.png"))
        assertEquals(setOf(b.media), missing)
        val state = StudyState(bank = index, day = today, missing = missing)
        assertEquals(listOf(a), state.snapshot.items)
        assertEquals(1, state.snapshot.missingCount)
        val tomorrow = state.refresh("2026-12-24")
        assertEquals(state.snapshot.items, tomorrow.snapshot.items)
        assertEquals(0, tomorrow.snapshot.missingCount)
        assertNotEquals(state.snapshot, tomorrow.snapshot)
    }

    @Test fun survivingDetailFollowsTheItemAcrossPageBoundaries() {
        val rows = (1..9).map { first.copy(id = "X$it", until = if (it == 1) "2026-12-24" else null) }
        val list = session(*rows.toTypedArray()).openGroup(ContentScope.NATIONAL).goTo(1)
        val detail = list.open(rows.last().ref(list.snapshot.version)).toggleAnswer()
        val refreshed = detail.refresh("2026-12-24")
        assertTrue(refreshed.expanded)
        assertEquals(rows.last(), refreshed.detail)
        assertEquals(0, refreshed.back().page)
        assertEquals(rows.drop(1), refreshed.back().visibleItems)
        assertEquals(BankStatus.UNAVAILABLE, refreshed.refresh("2026-02-29").snapshot.status)
        assertNull(refreshed.refresh("2026-02-29").selected)
    }
}
