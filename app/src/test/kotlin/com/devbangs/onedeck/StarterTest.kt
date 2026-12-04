package com.devbangs.onedeck

import com.devbangs.onedeck.deck.BoardLanguage
import com.devbangs.onedeck.deck.SymbolEntry
import com.devbangs.onedeck.deck.SymbolIndex
import com.devbangs.onedeck.deck.WordClass
import com.devbangs.onedeck.deck.parseDeck
import com.devbangs.onedeck.deck.reachable
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Finds app/src/main/assets wherever Gradle starts a test from. */
private val assets: File = generateSequence(File("").absoluteFile) { it.parentFile }
    .map { File(it, "app/src/main/assets").takeIf(File::isDirectory) ?: File(it, "src/main/assets") }
    .first(File::isDirectory)

/**
 * The starter vocabulary is what every family sees first, and the symbols are
 * generated separately from it by art/gen_symbols.py. These check the two
 * agree: a cell whose picture is missing is a blank square on a child's board.
 */
class StarterVocabularyTest {

    private val starter = parseDeck(File(assets, "vocabulary/starter.json").readText())
    private val symbols = File(assets, "symbols")
    private val index = SymbolIndex.parse(File(symbols, "index.json").readText())

    @Test
    fun `the core board is seven full rows`() {
        assertEquals(6, starter.columns)
        assertEquals(starter.columns * 7, starter.homeBoard.cells.size)
    }

    @Test
    fun `every folder opens a board, and every board is reachable`() {
        val ids = starter.boards.map { it.id }.toSet()
        starter.boards.flatMap { it.cells }.filter { it.isFolder }.forEach {
            assertTrue("${it.id} opens ${it.opens}, which is not a board", it.opens in ids)
            assertEquals(WordClass.Folder, it.wordClass)
        }
        assertEquals(ids, starter.reachable())
    }

    @Test
    fun `cell ids are unique across the whole vocabulary`() {
        val ids = starter.boards.flatMap { it.cells }.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `every cell and board speaks every board language`() {
        val tags = BoardLanguage.entries.map { it.tag }
        starter.boards.forEach { board ->
            tags.forEach { assertTrue("${board.id} has no $it name", !board.name[it].isNullOrBlank()) }
            board.cells.forEach { cell ->
                tags.forEach { assertTrue("${cell.id} has no $it label", !cell.label[it].isNullOrBlank()) }
            }
        }
    }

    @Test
    fun `every symbol the starter uses ships`() {
        starter.boards.flatMap { it.cells }.forEach { cell ->
            val symbol = cell.symbol ?: error("${cell.id} has no symbol")
            assertTrue("${cell.id}: missing symbols/$symbol.webp", File(symbols, "$symbol.webp").isFile)
        }
    }

    @Test
    fun `the index and the images match one for one`() {
        val listed = index.map { it.id }.toSet()
        val files = symbols.listFiles()!!.filter { it.extension == "webp" }.map { it.nameWithoutExtension }.toSet()
        assertEquals(index.size, listed.size)
        assertEquals(emptySet<String>(), listed - files)
        assertEquals(emptySet<String>(), files - listed)
        assertTrue("the library looks incomplete: ${files.size} symbols", files.size > 3000)
    }

    @Test
    fun `the symbols are credited where people can read it`() {
        val notices = File(assets, "licenses.txt").readText()
        assertTrue("Mulberry Symbols" in notices)
        assertTrue("OpenMoji" in notices)
        assertTrue("creativecommons.org/licenses/by-sa/4.0" in notices)
    }

    @Test
    fun `the starter's own words find their symbols in every language`() {
        val search = SymbolIndex(index, SymbolIndex.aliasesFrom(starter))
        val eat = starter.boards.flatMap { it.cells }.first { it.id == "eat" }
        listOf("eat", "comer", "manger").forEach { word ->
            assertEquals(word, eat.symbol, search.search(word).firstOrNull()?.id)
        }
    }
}

class SymbolIndexTest {

    private val index = SymbolIndex(
        listOf(
            SymbolEntry("m_catapult", "catapult"),
            SymbolEntry("m_cat", "cat", tags = "animal pet"),
            SymbolEntry("m_black_cat", "black cat"),
            SymbolEntry("m_cafe", "café"),
            SymbolEntry("m_dog", "dog", tags = "animal pet"),
        ),
        aliases = mapOf("m_dog" to setOf("perro", "chien")),
    )

    @Test
    fun `whole names come first, then starts, then words, then tags`() {
        assertEquals(listOf("m_cat", "m_catapult", "m_black_cat"), index.search("cat").map { it.id })
        // Both only match by tag; dog is on the board (it has aliases), so it leads.
        assertEquals(listOf("m_dog", "m_cat"), index.search("pet").map { it.id })
    }

    @Test
    fun `accents and case do not matter`() {
        assertEquals("m_cafe", index.search("CAFE").first().id)
        assertEquals("m_cafe", index.search("café").first().id)
    }

    @Test
    fun `words from the vocabulary find symbols named in English`() {
        assertEquals("m_dog", index.search("perro").first().id)
        assertEquals("m_dog", index.search("chien").first().id)
    }

    @Test
    fun `the drawing the vocabulary uses comes first among equals`() {
        val drawings = SymbolIndex(
            listOf(SymbolEntry("m_eat_1", "eat"), SymbolEntry("m_eat_2", "eat"), SymbolEntry("m_eat", "eat")),
            aliases = mapOf("m_eat" to setOf("comer")),
        )
        assertEquals("m_eat", drawings.search("eat").first().id)
    }

    @Test
    fun `nothing for nothing`() {
        assertTrue(index.search("   ").isEmpty())
        assertTrue(index.search("zebra").isEmpty())
    }
}
