package com.moneytracker.app.domain

import com.moneytracker.app.core.TextSearch
import com.moneytracker.app.data.db.MoneyTransaction
import com.moneytracker.app.data.db.TxType

/** A description used before, with the place (null = Available) it was last recorded against. */
data class DescriptionHint(val text: String, val categoryId: Long?, val uses: Int)

object Suggestions {
    /**
     * Descriptions the user already typed for [type], most used first, matching [query].
     * [txs] must be ordered newest first (as the repository returns them).
     */
    fun descriptions(txs: List<MoneyTransaction>, type: TxType, query: String, limit: Int = 6): List<DescriptionHint> {
        val q = TextSearch.normalize(query)
        val found = LinkedHashMap<String, DescriptionHint>()
        for (t in txs) {
            if (t.type != type || t.description.isBlank()) continue
            val key = TextSearch.normalize(t.description)
            if (q.isNotEmpty() && (!key.contains(q) || key == q)) continue
            val old = found[key]
            found[key] = old?.copy(uses = old.uses + 1) ?: DescriptionHint(t.description, t.categoryId, 1)
        }
        // sortedByDescending is stable: ties keep "most recent first".
        return found.values.sortedByDescending { it.uses }.take(limit)
    }
}
