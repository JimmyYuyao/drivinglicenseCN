package com.jimmyyuyao.drivinglicensecn.domain.selftest

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import kotlin.random.Random

enum class TestMode(
    val count: Int,
    val seconds: Int,
    val points: Int,
    val judgments: Int,
    val quotas: Map<String, Int>,
) {
    SHORT(20, 540, 5, 8, mapOf("管理" to 4, "通行" to 5, "处罚" to 5, "事故" to 2, "基础" to 2, "地方" to 2)),
    LONG(100, 2700, 1, 40, mapOf("管理" to 20, "通行" to 25, "处罚" to 25, "事故" to 10, "基础" to 10, "地方" to 10));

    val version = "self-test-v1"
    val passMark = 90

    init {
        require(seconds > 0 && count > 0 && points * count == 100 && passMark in 1..100)
        require(judgments in 0..count && quotas.size == 6 && quotas.values.all { it > 0 })
        require(quotas.values.sum() == count)
    }

    fun problem(bank: BankSnapshot, region: ExamRegion?): String? = TestPool(this, bank, region).problem
}

/** For each category the feasible number of judgment questions is a contiguous interval. */
internal class JudgmentQuotas(private val ranges: List<IntRange>, private val target: Int) {
    private val lower = ranges.sumOf { it.first }
    private val upper = ranges.sumOf { it.last }
    val feasible = ranges.none { it.isEmpty() } && target in lower..upper

    fun draw(random: Random): List<Int> {
        check(feasible)
        var minLeft = lower
        var maxLeft = upper
        var remaining = target
        return ranges.map { range ->
            minLeft -= range.first
            maxLeft -= range.last
            // Leave the following categories a feasible remainder, even for one-kind pools.
            val low = maxOf(range.first, remaining - maxLeft)
            val high = minOf(range.last, remaining - minLeft)
            val take = random.nextInt(low, high + 1)
            remaining -= take
            take
        }
    }
}

/** The caller supplies the date- and asset-filtered BankIndex query for the requested region. */
internal class TestPool(mode: TestMode, private val bank: BankSnapshot, region: ExamRegion?) {
    private class Group(val count: Int, items: List<BankItem>) {
        val judgments = items.filter { it.options.size == 2 }
        val singles = items.filter { it.options.size == 4 }
        val range = maxOf(0, count - singles.size)..minOf(count, judgments.size)
    }

    private val unique = bank.items.associateBy { it.id }
    private val eligible = unique.values.filter { it.scope.appliesTo(region) }
    private val groups = mode.quotas.mapValues { (category, count) ->
        Group(count, eligible.filter { it.category == category })
    }
    private val quotas = JudgmentQuotas(groups.values.map { it.range }, mode.judgments)
    private val shortfall = groups.entries.firstOrNull { it.value.range.isEmpty() }

    val problem: String? = when {
        region == null -> "请先选择南京或昆山。"
        bank.status != BankStatus.AVAILABLE || bank.version.isBlank() -> "当前没有可用题库。"
        bank.items.any { unique[it.id] != it } -> "题号存在冲突，请更新题库。"
        eligible.any { it.category !in groups || (it.options.size != 2 && it.options.size != 4) } ->
            "题目分类或题型无法识别。"
        shortfall != null -> "${shortfall.key}类可用题不足，需要 ${shortfall.value.count} 题。"
        !quotas.feasible -> "判断题与单选题的组合不足，无法按比例组卷。"
        else -> null
    }

    fun draw(random: Random): List<BankRef> {
        check(problem == null)
        val judgments = quotas.draw(random)
        val questions = groups.values.flatMapIndexed { i, group ->
            group.judgments.shuffled(random).take(judgments[i]) +
                group.singles.shuffled(random).take(group.count - judgments[i])
        }
        return questions.shuffled(random).map { it.ref(bank.version) }
    }
}
