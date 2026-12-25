package com.jimmyyuyao.drivinglicensecn.domain.recall

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*

/** Only neutral labels and reviewed identities. Answers always come from the active snapshot. */
data class ComparisonGroup(
    val id: String,
    val title: String,
    val firstId: String,
    val firstRevision: Int,
    val secondId: String,
    val secondRevision: Int,
)

class ComparisonCatalog(
    val bank: BankSnapshot,
    val region: ExamRegion?,
    definitions: List<ComparisonGroup> = PublishedComparisons.groups,
) {
    private val pairs = buildMap {
        if (bank.status != BankStatus.AVAILABLE) return@buildMap
        val byId = bank.items.associateBy { it.id }
        for (group in definitions) {
            val first = byId[group.firstId] ?: continue
            val second = byId[group.secondId] ?: continue
            if (first.id == second.id || first.revision != group.firstRevision ||
                second.revision != group.secondRevision) continue
            if (!first.scope.appliesTo(region) || !second.scope.appliesTo(region)) continue
            put(group, listOf(first, second))
        }
    }

    val groups = pairs.keys.toList()
    fun items(group: ComparisonGroup?) = group?.let { pairs[it] }.orEmpty()
}

/** Independent of both the practice journal and exam clock. All choices disappear on exit. */
data class ComparisonSession(
    val active: Boolean = false,
    val epoch: Long = 0,
    val directoryId: Long = 0,
    val readingId: Long = 0,
    val group: ComparisonGroup? = null,
    val direct: Boolean = false,
    val region: ExamRegion? = null,
    val version: String = "",
    val zoom: BankRef? = null,
    val choices: Map<BankRef, String> = emptyMap(),
    val loaded: Set<BankRef> = emptySet(),
    val failed: Set<BankRef> = emptySet(),
    val revealed: Boolean = false,
    val details: Set<BankRef> = emptySet(),
    val notice: String = "",
) {
    fun open() = ComparisonSession(active = true, epoch = epoch + 1,
        directoryId = if (active) directoryId else epoch + 1)

    fun open(c: ComparisonCatalog, target: ComparisonGroup): ComparisonSession {
        if (target !in c.groups || zoom != null) return this
        return ComparisonSession(active = true, group = target, version = c.bank.version, region = c.region,
            epoch = epoch + 1, readingId = epoch + 1, direct = if (group == null) !active else direct,
            directoryId = if (active) directoryId else epoch + 1)
    }

    fun normalize(c: ComparisonCatalog): ComparisonSession = when {
        group == null -> this
        region != c.region || version != c.bank.version || group !in c.groups ->
            open().copy(notice = "题目或学习范围有变化，请重新选组。")
        else -> this
    }

    fun back(): ComparisonSession = when {
        !active -> this
        zoom != null -> copy(epoch = epoch + 1, zoom = null, loaded = emptySet(), failed = emptySet())
        group != null && !direct -> open()
        else -> ComparisonSession(epoch = epoch + 1)
    }

    private fun members(c: ComparisonCatalog) =
        if (region == c.region && version == c.bank.version) c.items(group) else emptyList()

    private fun item(c: ComparisonCatalog, ref: BankRef) = members(c).find { it.ref(version) == ref }

    fun select(c: ComparisonCatalog, ref: BankRef, option: String): ComparisonSession {
        if (revealed || zoom != null || item(c, ref)?.options?.none { it.id == option } != false) return this
        return copy(choices = choices + (ref to option))
    }

    // Never propagate a local render failure to the shared bank. An unrelated exam may use this image.
    fun image(c: ComparisonCatalog, token: Long, ref: BankRef, media: String, ok: Boolean): ComparisonSession {
        if (token != epoch || (zoom != null && zoom != ref) || item(c, ref)?.media != media ||
            ref in loaded || ref in failed) return this
        return if (ok) copy(loaded = loaded + ref) else copy(failed = failed + ref)
    }

    fun reload() = if (failed.isEmpty()) this
        else copy(epoch = epoch + 1, failed = emptySet(), loaded = emptySet())

    fun enlarge(c: ComparisonCatalog, ref: BankRef): ComparisonSession {
        if (zoom != null || ref !in loaded || item(c, ref)?.media == null) return this
        return copy(epoch = epoch + 1, zoom = ref, loaded = emptySet(), failed = emptySet())
    }

    fun canReveal(c: ComparisonCatalog): Boolean {
        if (zoom != null || revealed || failed.isNotEmpty()) return false
        val pair = members(c)
        return pair.size == 2 && pair.all { it.media == null || it.ref(version) in loaded }
    }

    fun reveal(c: ComparisonCatalog) = if (!canReveal(c)) this else
        copy(revealed = true, epoch = epoch + 1, readingId = epoch + 1, loaded = emptySet())

    fun toggle(c: ComparisonCatalog, ref: BankRef): ComparisonSession {
        if (!revealed || zoom != null || item(c, ref) == null) return this
        return copy(details = if (ref in details) details - ref else details + ref)
    }

    fun restart(c: ComparisonCatalog): ComparisonSession {
        if (zoom != null || !revealed || members(c).isEmpty()) return this
        return open(c, requireNotNull(group))
    }

    fun next(c: ComparisonCatalog): ComparisonSession {
        if (zoom != null || !revealed || members(c).isEmpty()) return this
        val index = c.groups.indexOf(group)
        return open(c, c.groups[(index + 1) % c.groups.size])
    }
}
