package com.jimmyyuyao.drivinglicensecn.domain.bank

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion

data class BankOption(val id: String, val text: String, val mistake: String?)

/** 生成器已将题文、法规、选项、解析及媒体的有效期取交集，until 是首个失效日。 */
data class BankItem(
    val id: String,
    val revision: Int,
    val scope: ContentScope,
    val category: String,
    val topic: String,
    val stem: String,
    val options: List<BankOption>,
    val correct: String,
    val reason: String,
    val reference: String,
    val reviewed: String,
    val from: String,
    val until: String?,
    val media: String?,
    val alt: String?,
    val licenses: Set<String> = setOf("C1", "C2"),
    val subject: Int = 1,
    val initial: Boolean = true,
    val jurisdiction: String? = null,
) {
    val kind get() = if (options.size == 2) "判断题" else "单选题"
    val answer get() = options.single { it.id == correct }
    fun ref(version: String) = BankRef(version, id, revision)

    internal fun valid() = id.isNotBlank() && revision > 0 &&
        stem.isNotBlank() && reason.isNotBlank() && reference.isNotBlank() &&
        (options.size == 2 || options.size == 4) &&
        options.map { it.id }.distinct().size == options.size &&
        options.map { it.text.trim() }.distinct().size == options.size &&
        options.count { it.id == correct } == 1 &&
        options.all { it.id.isNotBlank() && it.text.isNotBlank() && (it.id == correct || !it.mistake.isNullOrBlank()) } &&
        ChinaDate.valid(from) && ChinaDate.valid(reviewed) && (until == null || ChinaDate.valid(until) && until > from) &&
        (media == null || media.matches(MEDIA_PATH) && !alt.isNullOrBlank())

    private companion object {
        val MEDIA_PATH = Regex("assets://bank/[A-Za-z0-9_-]+[.]png")
    }
}

data class BankRef(val version: String, val id: String, val revision: Int)

enum class BankStatus { MISSING, UNAVAILABLE, EMPTY, AVAILABLE }

/** 一次只挂载一个已发布版本。不同修订的同号冲突不能靠列表顺序解决。 */
class BankIndex private constructor(
    val version: String,
    val asOf: String,
    private val rows: List<BankItem>,
    private val broken: Boolean = false,
) {
    /** 宿主仅提供包内 bank/ 目录下的文件名。不存在的资源应在进入目录前就排除。 */
    fun missingAssets(files: Set<String>) = rows.mapNotNull { it.media }
        .filter { it.substringAfterLast('/') !in files }
        .toSet()

    fun query(
        day: String,
        region: ExamRegion?,
        missing: Set<String> = emptySet(),
        category: String? = null,
        topic: String? = null,
    ): BankSnapshot {
        if (broken || !ChinaDate.valid(day)) return BankSnapshot(BankStatus.UNAVAILABLE)
        if (rows.isEmpty()) return BankSnapshot(BankStatus.MISSING)
        val matches = rows.filter {
            it.subject == 1 && it.initial && "C1" in it.licenses && "C2" in it.licenses &&
                it.scope.appliesTo(region) && it.from <= day && (it.until == null || day < it.until) &&
                (category == null || it.category == category) && (topic == null || it.topic == topic)
        }
        val items = matches.filterNot { it.media in missing }
        return BankSnapshot(
            if (items.isEmpty()) BankStatus.EMPTY else BankStatus.AVAILABLE,
            version, asOf, items, matches.size - items.size,
        )
    }

    companion object {
        val absent = BankIndex("", "", emptyList())
        val unavailable = BankIndex("", "", emptyList(), broken = true)

        fun load(version: String, asOf: String, items: List<BankItem>): BankIndex {
            if (items.isEmpty()) return absent
            if (version.isBlank() || !ChinaDate.valid(asOf)) return unavailable
            val distinct = items.associateBy(BankItem::id)
            if (items.any { !it.valid() || distinct[it.id] != it }) return unavailable
            return BankIndex(version, asOf, distinct.values.sortedBy(BankItem::id))
        }
    }
}

data class BankSnapshot(
    val status: BankStatus,
    val version: String = "",
    val asOf: String = "",
    val items: List<BankItem> = emptyList(),
    val missingCount: Int = 0,
) {
    val groups = items.groupBy(BankItem::scope)
    fun find(ref: BankRef): BankItem? = items.firstOrNull { it.ref(version) == ref }
}
