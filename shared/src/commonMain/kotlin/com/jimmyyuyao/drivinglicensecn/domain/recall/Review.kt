package com.jimmyyuyao.drivinglicensecn.domain.recall

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*

enum class ReviewPage { HOME, BOOK, DETAIL, INDEX, CARD }
enum class ReviewPicker { ORIGIN, RANGE, RULES }

sealed interface CardSource {
    data object Range : CardSource
    data object Images : CardSource
    data object Mistakes : CardSource
    data class Topic(val id: String) : CardSource
}

/** Compare the region and ordered identities again on tap, even if the visible count is unchanged. */
internal data class RetryGroup(val region: ExamRegion?, val filter: Filter, val refs: List<BankRef>) {
    val count get() = refs.size
    val roundSize get() = minOf(count, Practice.LIMIT)
}

/** The current bank owns the text. A past attempt contributes only its original decision and option ID. */
class ReviewCatalog(
    val bank: BankSnapshot,
    progress: Practice?,
    private val topics: List<RecallTopic> = RecallTopics.all,
) {
    val available = bank.status == BankStatus.AVAILABLE
    val recorded = available && progress?.version == bank.version
    val items = if (available) bank.items else emptyList()
    private val mistakes by lazy { progress?.mistakes(bank).orEmpty() }

    fun group(filter: Filter, corrected: Boolean) = mistakes.filter { it.matches(filter, corrected) }

    internal fun focus(session: ReviewSession, region: ExamRegion?): RetryGroup? {
        if (!recorded || session.page != ReviewPage.BOOK || session.picker != null ||
            session.corrected || session.filter.scope != null || session.filter.category != null) return null
        // groupBy preserves the original mistake order. The first maximum wins ties.
        val groups = group(session.filter, false).groupBy { row ->
            val scope = row.item.scope
            val category = row.item.category.takeIf { scope == ContentScope.NATIONAL }
            Filter(scope, category, session.filter.origin)
        }
        if (groups.size < 2) return null
        val best = groups.maxByOrNull { it.value.size } ?: return null
        if (best.value.size < 2) return null
        return RetryGroup(region, best.key, best.value.map { it.item.ref(bank.version) })
    }

    val ranges by lazy {
        buildList {
            add(Filter())
            if (bank.groups.size > 1) add(Filter(ContentScope.NATIONAL))
            for (category in listOf("管理", "通行", "处罚", "事故", "基础")) {
                add(Filter(ContentScope.NATIONAL, category))
            }
            bank.groups.keys.filterNot { it == ContentScope.NATIONAL }.sortedBy { it.ordinal }.forEach {
                add(Filter(it))
            }
        }.filter { filter -> items.any(filter::accepts) }
    }

    private val byId by lazy { items.associateBy { it.id } }
    // No permanent references: the current regional snapshot already excludes expired or missing images.
    val images by lazy { byId.values.filter { it.media != null }.sortedBy { it.id } }
    val decks by lazy {
        topics.associateWith { topic ->
            topic.refs.mapNotNull { ref -> byId[ref.id]?.takeIf { it.revision == ref.revision } }
        }
    }

    fun deck(session: ReviewSession): List<BankItem> = when (val source = session.source) {
        CardSource.Mistakes -> group(session.filter, session.corrected).map { it.item }
        CardSource.Images -> images
        is CardSource.Topic -> decks.entries.firstOrNull { it.key.id == source.id }?.value.orEmpty()
        CardSource.Range -> items.filter(session.filter::accepts)
    }

    fun pages(session: ReviewSession) =
        (group(session.filter, session.corrected).size + StudyState.PAGE_SIZE - 1) / StudyState.PAGE_SIZE
}

/** No store dependency. Only an explicit request to practise leaves this read-only session. */
data class ReviewSession(
    val page: ReviewPage = ReviewPage.HOME,
    val corrected: Boolean = false,
    val filter: Filter = Filter(),
    val sheet: Int = 0,
    val picker: ReviewPicker? = null,
    val directoryId: Long = 0,
    val detail: BankRef? = null,
    val source: CardSource = CardSource.Range,
    val direct: Boolean = false,
    val card: BankRef? = null,
    val revealed: Boolean = false,
    val expanded: Boolean = false,
    val loaded: Boolean = false,
    val zoom: Boolean = false,
    val notice: String = "",
    val epoch: Long = 0,
) {
    val active get() = page != ReviewPage.HOME
    val current get() = card ?: detail
    val fromBook get() = page == ReviewPage.BOOK || detail != null

    private fun move(target: ReviewPage) = copy(
        page = target, card = null, revealed = false, expanded = false, loaded = false, zoom = false,
        picker = null, notice = "", epoch = epoch + 1,
    )

    fun close() = ReviewSession(epoch = epoch + 1)

    fun open(c: ReviewCatalog, book: Boolean): ReviewSession {
        if (active || !c.available || book && !c.recorded) return this
        if (!book) return move(ReviewPage.INDEX).copy(directoryId = epoch + 1)
        val onlyCorrected = c.group(Filter(), false).isEmpty() && c.group(Filter(), true).isNotEmpty()
        return list(Filter(), onlyCorrected)
    }

    fun choose(selection: ReviewPicker) = if (page == ReviewPage.BOOK ||
        page == ReviewPage.INDEX && selection == ReviewPicker.RANGE)
        copy(picker = selection.takeUnless { it == picker }, epoch = epoch + 1) else this

    fun list(filter: Filter, corrected: Boolean, sheet: Int = 0) =
        move(ReviewPage.BOOK).copy(filter = filter, corrected = corrected, sheet = sheet, detail = null,
            source = CardSource.Mistakes, directoryId = epoch + 1)

    fun inspect(c: ReviewCatalog, ref: BankRef): ReviewSession {
        if (page != ReviewPage.BOOK || picker != null) return this
        val rows = c.group(filter, corrected).drop(sheet * StudyState.PAGE_SIZE).take(StudyState.PAGE_SIZE)
        return if (rows.any { it.item.ref(c.bank.version) == ref }) move(ReviewPage.DETAIL).copy(detail = ref)
        else this
    }

    fun openImages(c: ReviewCatalog) =
        if (page == ReviewPage.HOME || page == ReviewPage.INDEX) startDeck(c, CardSource.Images) else this

    fun openRange(c: ReviewCatalog, range: Filter) =
        if (page == ReviewPage.HOME) startDeck(c, CardSource.Range, range) else this

    fun begin(c: ReviewCatalog, range: Filter = Filter(), topicId: String? = null) = when (page) {
        ReviewPage.DETAIL -> startDeck(c, CardSource.Mistakes, filter)
        ReviewPage.INDEX -> startDeck(c, if (topicId == null) CardSource.Range else CardSource.Topic(topicId), range)
        else -> this
    }

    private fun startDeck(c: ReviewCatalog, src: CardSource, range: Filter = Filter()): ReviewSession {
        val target = move(ReviewPage.CARD).copy(source = src, filter = range, direct = page == ReviewPage.HOME)
        val deck = c.deck(target)
        val item = if (detail == null) deck.firstOrNull() else deck.find { it.ref(c.bank.version) == detail }
        return if (item == null) this else target.copy(card = item.ref(c.bank.version))
    }

    fun step(c: ReviewCatalog, offset: Int): ReviewSession {
        if (page != ReviewPage.CARD || zoom || (offset != 1 && offset != -1)) return this
        val deck = c.deck(this)
        val index = deck.indexOfFirst { it.ref(c.bank.version) == card }
        if (index < 0) return this
        val item = deck.getOrNull(index + offset) ?: return this
        return move(ReviewPage.CARD).copy(card = item.ref(c.bank.version))
    }

    fun reveal(c: ReviewCatalog): ReviewSession {
        val item = card?.let(c.bank::find) ?: return this
        if (page != ReviewPage.CARD || zoom || revealed || item.media != null && !loaded) return this
        return copy(revealed = true, epoch = epoch + 1)
    }

    fun toggleReasons() = if ((revealed || page == ReviewPage.DETAIL) && !zoom) copy(expanded = !expanded) else this

    fun acceptsImage(c: ReviewCatalog, token: Long, media: String) =
        token == epoch && current?.let(c.bank::find)?.media == media

    fun image(c: ReviewCatalog, token: Long, media: String) =
        if (acceptsImage(c, token, media)) copy(loaded = true) else this

    fun enlarge() = if (loaded && current != null && !zoom) copy(zoom = true, epoch = epoch + 1) else this

    fun back(): ReviewSession = when {
        zoom -> copy(zoom = false, epoch = epoch + 1)
        picker != null -> choose(picker)
        page == ReviewPage.CARD && detail != null -> move(ReviewPage.DETAIL)
        page == ReviewPage.CARD && !direct -> toIndex()
        page == ReviewPage.DETAIL -> move(ReviewPage.BOOK).copy(detail = null)
        else -> close()
    }

    private fun toIndex() = move(ReviewPage.INDEX).copy(filter = Filter(), source = CardSource.Range, direct = false)

    fun normalize(c: ReviewCatalog): ReviewSession {
        if (!active) return this
        if (!c.available || fromBook && !c.recorded) return close()
        val unavailable = if (fromBook && current?.let(c.bank::find) != null)
            "错题状态已变化，已更新列表。" else "题目已不适用或题图不可用，已更新列表。"
        if (fromBook) {
            val rows = c.group(filter, corrected)
            val maxPage = (c.pages(this) - 1).coerceAtLeast(0)
            if (detail != null) {
                val i = rows.indexOfFirst { it.item.ref(c.bank.version) == detail }
                if (i < 0) return list(filter, corrected, sheet.coerceAtMost(maxPage)).copy(notice = unavailable)
                if (sheet != i / StudyState.PAGE_SIZE) return copy(sheet = i / StudyState.PAGE_SIZE).normalize(c)
            } else if (sheet !in 0..maxPage) return list(filter, corrected, sheet.coerceIn(0, maxPage))
        }
        if (card != null && c.deck(this).none { it.ref(c.bank.version) == card }) {
            val source = if (detail == null) toIndex()
                else move(ReviewPage.DETAIL)
            return source.copy(notice = unavailable)
        }
        return this
    }
}
