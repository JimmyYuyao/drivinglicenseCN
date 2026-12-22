package com.jimmyyuyao.drivinglicensecn.domain.bank

/** 科目一规则统一按北京时间判断，设备切换时区不改变题库适用日。 */
object ChinaDate {
    private const val DAY = 86_400_000L
    private const val OFFSET = 8 * 3_600_000L
    private val days = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    private fun leap(y: Int) = y % 4 == 0 && (y % 100 != 0 || y % 400 == 0)
    private fun monthLength(y: Int, m: Int) = if (m == 2 && leap(y)) 29 else days[m - 1]

    fun valid(value: String): Boolean {
        if (value.length != 10 || value[4] != '-' || value[7] != '-') return false
        val y = value.take(4).toIntOrNull() ?: return false
        val m = value.substring(5, 7).toIntOrNull() ?: return false
        val d = value.takeLast(2).toIntOrNull() ?: return false
        return y in 1..9999 && m in 1..12 && d in 1..monthLength(y, m) && format(y, m, d) == value
    }

    fun today(epochMillis: Long): String {
        var remaining = (epochMillis + OFFSET).floorDiv(DAY)
        var year = 1970
        while (year < 10000 && remaining >= if (leap(year)) 366 else 365) {
            remaining -= if (leap(year)) 366 else 365
            year++
        }
        while (year > 0 && remaining < 0) {
            year--
            remaining += if (leap(year)) 366 else 365
        }
        if (year !in 1..9999) return ""
        var month = 1
        while (remaining >= monthLength(year, month)) {
            remaining -= monthLength(year, month)
            month++
        }
        return format(year, month, remaining.toInt() + 1)
    }

    fun untilMidnight(epochMillis: Long): Int = (DAY - (epochMillis + OFFSET).mod(DAY)).toInt()

    private fun format(y: Int, m: Int, d: Int) =
        listOf(y.toString().padStart(4, '0'), m.toString().padStart(2, '0'), d.toString().padStart(2, '0')).joinToString("-")
}
