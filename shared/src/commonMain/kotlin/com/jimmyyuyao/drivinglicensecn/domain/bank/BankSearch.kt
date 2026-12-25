package com.jimmyyuyao.drivinglicensecn.domain.bank

enum class MatchField(val label: String) { ID("题号"), TOPIC("考点"), STEM("题干") }

data class SearchHit(val item: BankItem, val field: MatchField)

/** One read-only result set. Keep the literal input for restoring the editor after a detail view. */
class BankSearch private constructor(val input: String, val hits: List<SearchHit>) {
    val items = hits.map { it.item }

    companion object {
        // C1 and C2 are common words in stems. Only an entire published-format ID is a direct lookup.
        private val prefixes = setOf("A", "B", "M", "P", "T", "JS", "NJ", "SZ")

        private fun String.foldForSearch(): String = buildString {
            for (ch in this@foldForSearch.trim()) append(when (ch) {
                in 'Ａ'..'Ｚ' -> 'A' + (ch - 'Ａ')
                in 'ａ'..'ｚ' -> 'A' + (ch - 'ａ')
                in '０'..'９' -> '0' + (ch - '０')
                in 'a'..'z' -> ch.uppercaseChar()
                else -> ch
            })
        }

        fun query(bank: BankSnapshot, input: String): BankSearch? {
            val key = input.foldForSearch()
            if (key.isEmpty()) return null
            val byId = key.dropLast(3) in prefixes && key.takeLast(3).all { it in '0'..'9' }
            val matches = bank.items.mapNotNull { item ->
                val field = when {
                    byId -> if (item.id == key) MatchField.ID else return@mapNotNull null
                    key in item.topic.foldForSearch() -> MatchField.TOPIC
                    key in item.stem.foldForSearch() -> MatchField.STEM
                    else -> return@mapNotNull null
                }
                SearchHit(item, field)
            }.sortedWith(compareBy<SearchHit> { it.field }.thenBy { it.item.id })
            return BankSearch(input, matches.distinctBy { it.item.id })
        }
    }
}
