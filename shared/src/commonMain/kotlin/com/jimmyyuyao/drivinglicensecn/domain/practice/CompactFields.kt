package com.jimmyyuyao.drivinglicensecn.domain.practice

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankRef

/** Stable on-disk identity. Two marks sharing it can still have different bank versions. */
internal data class StoredIdentity(val id: String, val revision: Int, val scope: ContentScope) {
    fun ref(version: String) = BankRef(version, id, revision)

    fun compact(): String {
        val code = when (scope) {
            ContentScope.NATIONAL -> 'N'
            ContentScope.JIANGSU -> 'J'
            ContentScope.NANJING -> 'M'
            ContentScope.SUZHOU_CITYWIDE -> 'S'
            ContentScope.KUNSHAN -> 'K'
            ContentScope.UNKNOWN -> error("unknown scope")
        }
        return "$id,$revision,$code"
    }

    companion object {
        fun parse(line: String, compact: Boolean): StoredIdentity {
            val row = line.split(',')
            require(row.size == 3 && RecordFormat.identifier.matches(row[0]))
            val scope = if (!compact) ContentScope.valueOf(row[2]) else when (row[2]) {
                "N" -> ContentScope.NATIONAL
                "J" -> ContentScope.JIANGSU
                "M" -> ContentScope.NANJING
                "S" -> ContentScope.SUZHOU_CITYWIDE
                "K" -> ContentScope.KUNSHAN
                else -> error("unknown scope")
            }
            val revision = row[1].toInt()
            require(revision > 0 && scope != ContentScope.UNKNOWN)
            return StoredIdentity(row[0], revision, scope)
        }
    }
}

internal fun Attempt.identity() = StoredIdentity(ref.id, ref.revision, scope)

/** Created per encode or decode. Most neighbouring marks use the same bank version. */
internal class CompactFields {
    private var version: String? = null
    private var field: String? = null

    fun pack(value: String): String {
        if (value == version) return requireNotNull(field)
        require(RecordFormat.version.matches(value))
        val day = value.substring(0, 8).toInt().toString(36).padStart(6, '0')
        val batch = value.substring(9).toInt().toString(36).padStart(6, '0')
        version = value
        return (day + batch).also { field = it }
    }

    fun unpack(mark: String): String {
        val code = mark.substring(0, 12)
        if (code == field) return requireNotNull(version)
        val day = code.substring(0, 6).toInt(36)
        val batch = code.substring(6).toInt(36)
        require(day in 0..99_999_999 && batch in 1..999_999_999)
        field = code
        return (day.toString().padStart(8, '0') + "." + batch).also { version = it }
    }

    private fun mark(attempt: Attempt): String {
        val choice = attempt.option.single()
        require(choice in 'a'..'d')
        val answer = if (attempt.correct) choice.uppercaseChar() else choice
        return pack(attempt.ref.version) + answer + attempt.serial.toString(36)
    }

    fun history(entry: History): String {
        val key = entry.last.identity()
        require(entry.error == null || entry.error.identity() == key)
        return "${key.compact()}|${entry.total.toString(36)}|${entry.wrong.toString(36)}|" +
            "${mark(entry.last)}|${entry.error?.let { mark(it) } ?: "-"}"
    }

    fun history(row: List<String>): History {
        require(row.size == 5)
        val key = StoredIdentity.parse(row[0], compact = true)
        fun attempt(mark: String): Attempt {
            require(mark.length in 14..26)
            val choice = mark[12]
            require(choice in 'a'..'d' || choice in 'A'..'D')
            return Attempt(key.ref(unpack(mark)), key.scope, choice.lowercaseChar().toString(),
                choice in 'A'..'D', mark.substring(13).toLong(36))
        }
        return History(row[1].toLong(36), row[2].toLong(36), attempt(row[3]),
            row[4].takeUnless { it == "-" }?.let { attempt(it) })
    }
}
