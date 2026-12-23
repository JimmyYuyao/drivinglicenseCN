package com.jimmyyuyao.drivinglicensecn.domain.recall

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*

enum class ReviewPage { HOME, BOOK, DETAIL, INDEX, CARD }

data class Mistake(val item: BankItem, val history: History, val wrongOption: BankOption)

/** The current bank owns the text. A past attempt contributes only its original decision and option ID. */
class ReviewCatalog(
    val bank: BankSnapshot,
    progress: Practice?,
    private val topics: List<RecallTopic> = RecallTopics.all,
) {
    val available = bank.status == BankStatus.AVAILABLE
    val recorded = available && progress?.version == bank.version
    val items = if (available) bank.items else emptyList()
    private val mistakes by lazy {
        if (!recorded) emptyList() else items.mapNotNull { item ->
            val history = progress?.matches(item) ?: return@mapNotNull null
            val error = history.error ?: return@mapNotNull null
            if (history.wrong <= 0 || error.correct) return@mapNotNull null
            Mistake(item, history, item.options.single { it.id == error.option })
        }.sortedWith(compareByDescending<Mistake> { it.history.error!!.serial }.thenBy { it.item.id })
    }

    fun group(filter: Filter, corrected: Boolean): List<Mistake> = mistakes.filter {
        it.history.last.correct == corrected && filter.accepts(it.item)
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
    val decks by lazy {
        topics.associateWith { topic ->
            topic.refs.mapNotNull { ref -> byId[ref.id]?.takeIf { it.revision == ref.revision } }
        }
    }

    fun deck(session: ReviewSession): List<BankItem> = when {
        session.detail != null -> group(session.filter, session.corrected).map { it.item }
        session.topic != null -> decks.entries.firstOrNull { it.key.id == session.topic }?.value.orEmpty()
        else -> items.filter(session.filter::accepts)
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
    val choosing: Boolean = false,
    val detail: BankRef? = null,
    val topic: String? = null,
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
        choosing = false, notice = "", epoch = epoch + 1,
    )

    fun close() = ReviewSession(epoch = epoch + 1)

    fun open(c: ReviewCatalog, book: Boolean): ReviewSession {
        if (active || !c.available || book && !c.recorded) return this
        if (!book) return move(ReviewPage.INDEX)
        val onlyCorrected = c.group(Filter(), false).isEmpty() && c.group(Filter(), true).isNotEmpty()
        return move(ReviewPage.BOOK).copy(corrected = onlyCorrected)
    }

    fun toggleRanges() = if (page == ReviewPage.BOOK || page == ReviewPage.INDEX)
        copy(choosing = !choosing, epoch = epoch + 1) else this

    fun list(filter: Filter, corrected: Boolean, sheet: Int = 0) =
        move(ReviewPage.BOOK).copy(filter = filter, corrected = corrected, sheet = sheet, detail = null)

    fun inspect(c: ReviewCatalog, ref: BankRef): ReviewSession {
        if (page != ReviewPage.BOOK) return this
        val rows = c.group(filter, corrected).drop(sheet * StudyState.PAGE_SIZE).take(StudyState.PAGE_SIZE)
        return if (rows.any { it.item.ref(c.bank.version) == ref }) move(ReviewPage.DETAIL).copy(detail = ref)
        else this
    }

    fun begin(c: ReviewCatalog, range: Filter = Filter(), topicId: String? = null): ReviewSession {
        val target = when (page) {
            ReviewPage.DETAIL -> move(ReviewPage.CARD)
            ReviewPage.INDEX -> move(ReviewPage.CARD).copy(filter = range, topic = topicId)
            else -> return this
        }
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

    fun toggleReasons() = if (revealed && !zoom) copy(expanded = !expanded) else this

    fun acceptsImage(c: ReviewCatalog, token: Long, media: String) =
        token == epoch && current?.let(c.bank::find)?.media == media

    fun image(c: ReviewCatalog, token: Long, media: String) =
        if (acceptsImage(c, token, media)) copy(loaded = true) else this

    fun enlarge() = if (loaded && current != null && !zoom) copy(zoom = true, epoch = epoch + 1) else this

    fun back(): ReviewSession = when {
        zoom -> copy(zoom = false, epoch = epoch + 1)
        choosing -> toggleRanges()
        page == ReviewPage.CARD && detail != null -> move(ReviewPage.DETAIL)
        page == ReviewPage.CARD -> move(ReviewPage.INDEX).copy(filter = Filter(), topic = null)
        page == ReviewPage.DETAIL -> list(filter, corrected, sheet)
        else -> close()
    }

    fun normalize(c: ReviewCatalog): ReviewSession {
        if (!active) return this
        if (!c.available || fromBook && !c.recorded) return close()
        val unavailable = "题目已不适用或题图不可用，已更新列表。"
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
            val source = if (detail == null) move(ReviewPage.INDEX).copy(filter = Filter(), topic = null)
                else move(ReviewPage.DETAIL)
            return source.copy(notice = unavailable)
        }
        return this
    }
}
