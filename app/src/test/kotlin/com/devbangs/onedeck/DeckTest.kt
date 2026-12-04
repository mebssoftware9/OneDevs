package com.devbangs.onedeck

import com.devbangs.onedeck.deck.Board
import com.devbangs.onedeck.deck.BoardLanguage
import com.devbangs.onedeck.deck.Cell
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.deck.Message
import com.devbangs.onedeck.deck.WordClass
import com.devbangs.onedeck.deck.addFolder
import com.devbangs.onedeck.deck.addPhrase
import com.devbangs.onedeck.deck.encode
import com.devbangs.onedeck.deck.moveCell
import com.devbangs.onedeck.deck.parseDeck
import com.devbangs.onedeck.deck.removeCell
import com.devbangs.onedeck.deck.removePhrase
import com.devbangs.onedeck.deck.saveCell
import com.devbangs.onedeck.deck.toWord
import com.devbangs.onedeck.deck.withLanguage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun cell(id: String, en: String, wordClass: WordClass = WordClass.Thing, opens: String? = null) =
    Cell(id = id, wordClass = wordClass, symbol = "m_$id", label = mapOf("en" to en, "es" to "$en-es"), opens = opens)

private fun sample() = Deck(
    columns = 6,
    home = "core",
    boards = listOf(
        Board("core", mapOf("en" to "Core"), listOf(cell("i", "I", WordClass.People), cell("want", "want", WordClass.Action), cell("f", "Food", WordClass.Folder, opens = "food"))),
        Board("food", mapOf("en" to "Food"), listOf(cell("apple", "apple"), cell("snacks", "Snacks", WordClass.Folder, opens = "snacks"))),
        Board("snacks", mapOf("en" to "Snacks"), listOf(cell("crisps", "crisps"))),
    ),
)

class DeckEditsTest {

    @Test
    fun `saving an existing cell changes it in place`() {
        val deck = sample().saveCell("core", cell("want", "need", WordClass.Action))
        assertEquals(listOf("i", "want", "f"), deck.board("core")!!.cells.map { it.id })
        assertEquals("need", deck.board("core")!!.cells[1].labelIn("en"))
    }

    @Test
    fun `saving a new cell puts it at the end`() {
        val deck = sample().saveCell("core", cell("more", "more"))
        assertEquals("more", deck.board("core")!!.cells.last().id)
    }

    @Test
    fun `a new folder brings its own board, named after it`() {
        val folder = Cell(id = "p", wordClass = WordClass.Thing, label = mapOf("en" to "Park"), opens = "park")
        val deck = sample().addFolder("core", folder)
        val added = deck.board("core")!!.cells.last()
        assertEquals(WordClass.Folder, added.wordClass)
        assertEquals("park", added.opens)
        assertEquals("Park", deck.board("park")!!.nameIn("en"))
        assertTrue(deck.board("park")!!.cells.isEmpty())
    }

    @Test
    fun `removing a folder removes every board only it led to`() {
        val deck = sample().removeCell("core", "f")
        assertNull(deck.board("food"))
        assertNull(deck.board("snacks"))
        assertEquals(setOf("core"), deck.boards.map { it.id }.toSet())
    }

    @Test
    fun `a board another folder still opens is kept`() {
        val shared = sample().saveCell("core", cell("s2", "Snacks", WordClass.Folder, opens = "snacks"))
        val deck = shared.removeCell("core", "f")
        assertNull(deck.board("food"))
        assertTrue(deck.board("snacks") != null)
    }

    @Test
    fun `moving stops at either end`() {
        val deck = sample()
        assertEquals(listOf("want", "i", "f"), deck.moveCell("core", "i", 1).board("core")!!.cells.map { it.id })
        assertEquals(listOf("i", "want", "f"), deck.moveCell("core", "i", -1).board("core")!!.cells.map { it.id })
        assertEquals(listOf("i", "want", "f"), deck.moveCell("core", "f", 5).board("core")!!.cells.map { it.id })
    }

    @Test
    fun `switching language keeps every cell where it was`() {
        val before = sample()
        val after = before.withLanguage(BoardLanguage.Spanish)
        assertEquals("es", after.language)
        assertEquals(before.boards, after.boards)
        assertEquals("want-es", after.board("core")!!.cells[1].labelIn(after.language))
    }

    @Test
    fun `a cell without the board's language falls back to English`() {
        val typed = Cell(id = "x", wordClass = WordClass.Thing, label = mapOf("en" to "grandma"))
        assertEquals("grandma", typed.labelIn("fr"))
        val onlyFrench = Cell(id = "y", wordClass = WordClass.Thing, label = mapOf("fr" to "mamie"))
        assertEquals("mamie", onlyFrench.labelIn("es"))
    }

    @Test
    fun `phrases are kept once each, newest first`() {
        val deck = sample().addPhrase("My name is Ama").addPhrase("  Please wait  ").addPhrase("My name is Ama").addPhrase("   ")
        assertEquals(listOf("Please wait", "My name is Ama"), deck.phrases.map { it.text })
        assertEquals(listOf("My name is Ama"), deck.removePhrase(deck.phrases.first().id).phrases.map { it.text })
    }

    @Test
    fun `a deck survives being written and read back`() {
        val deck = sample().addPhrase("hello").withLanguage(BoardLanguage.French)
        assertEquals(deck, parseDeck(deck.encode()))
    }

    @Test
    fun `the board language follows the phone where it can`() {
        assertEquals(BoardLanguage.Spanish, BoardLanguage.closestTo(Locale.forLanguageTag("es-MX")))
        assertEquals(BoardLanguage.Portuguese, BoardLanguage.closestTo(Locale.forLanguageTag("pt-PT")))
        assertEquals(BoardLanguage.English, BoardLanguage.closestTo(Locale.forLanguageTag("kri-SL")))
    }
}

class MessageTest {

    @Test
    fun `words join into what is said`() {
        val deck = sample()
        val core = deck.board("core")!!.cells
        val message = Message() + core[0].toWord("en") + core[1].toWord("en")
        assertEquals("I want", message.text)
        assertEquals("I", message.backspace().text)
        assertTrue(message.cleared().isEmpty)
    }

    @Test
    fun `a word is copied, so editing the cell later does not change the sentence`() {
        val original = cell("want", "want")
        val message = Message() + original.toWord("en")
        original.copy(label = mapOf("en" to "need"))
        assertEquals("want", message.text)
    }

    @Test
    fun `blank words are not added and backspace on nothing is nothing`() {
        val empty = Cell(id = "e", wordClass = WordClass.Thing, label = emptyMap())
        assertTrue((Message() + empty.toWord("en")).isEmpty)
        assertTrue(Message().backspace().isEmpty)
        assertFalse((Message() + cell("a", "a").toWord("es")).isEmpty)
    }
}
