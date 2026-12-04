package com.devbangs.onedeck.deck

import java.text.Normalizer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** One entry of assets/symbols/index.json, written by art/gen_symbols.py. */
@Serializable
data class SymbolEntry(val id: String, val name: String, val tags: String = "", val set: String = "")

/**
 * Finding a symbol by what it shows.
 *
 * The libraries name their symbols in English only. So the words of the
 * starter vocabulary are added as extra names in every language it has, which
 * is why "comer" and "manger" both find the plate that "eat" finds.
 */
class SymbolIndex(entries: List<SymbolEntry>, aliases: Map<String, Set<String>> = emptyMap()) {

    private class Item(val entry: SymbolEntry, val names: List<String>, val tags: List<String>, val used: Boolean)

    private val items: List<Item> = entries.map { e ->
        Item(
            entry = e,
            names = (listOf(e.name) + aliases[e.id].orEmpty()).map(::fold).distinct(),
            tags = e.tags.split(' ').filter(String::isNotBlank).map(::fold),
            used = e.id in aliases,
        )
    }

    val size: Int get() = items.size

    /**
     * Best matches first: the whole name, then a name that starts with the
     * query, then a word in a name that does, then a tag, then anywhere in a
     * name. Among equal matches, a symbol the vocabulary already uses comes
     * first: Mulberry has three drawings called "eat", and the one on the
     * board is the one a grown-up expects to see. Then shorter names, because
     * "cat" should come before "catapult".
     */
    fun search(query: String, limit: Int = 120): List<SymbolEntry> {
        val q = fold(query).trim()
        if (q.isEmpty()) return emptyList()
        return items.asSequence()
            .mapNotNull { item -> rank(item, q)?.let { it to item } }
            .sortedWith(
                compareBy(
                    { it.first },
                    { !it.second.used },
                    { it.second.entry.name.length },
                    { it.second.entry.name },
                ),
            )
            .take(limit)
            .map { it.second.entry }
            .toList()
    }

    private fun rank(item: Item, q: String): Int? = when {
        item.names.any { it == q } -> 0
        item.names.any { it.startsWith(q) } -> 1
        item.names.any { name -> name.split(' ').any { it.startsWith(q) } } -> 2
        item.tags.any { it.startsWith(q) } -> 3
        item.names.any { q in it } -> 4
        else -> null
    }

    companion object {
        fun parse(json: String): List<SymbolEntry> =
            DeckJson.decodeFromString(ListSerializer(SymbolEntry.serializer()), json)

        /** Every label a symbol carries in [deck], in every language, by symbol id. */
        fun aliasesFrom(deck: Deck): Map<String, Set<String>> {
            val out = mutableMapOf<String, MutableSet<String>>()
            deck.boards.flatMap { it.cells }.forEach { cell ->
                val symbol = cell.symbol ?: return@forEach
                out.getOrPut(symbol) { mutableSetOf() } += cell.label.values.filter(String::isNotBlank)
            }
            return out
        }

        /** Lower case, accents off, so "cafe" finds "café" and "Nao" finds "não". */
        fun fold(text: String): String =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
    }
}
