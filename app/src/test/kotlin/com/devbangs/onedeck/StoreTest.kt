package com.devbangs.onedeck

import com.devbangs.onedeck.deck.Backup
import com.devbangs.onedeck.deck.Board
import com.devbangs.onedeck.deck.Cell
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.deck.DeckStore
import com.devbangs.onedeck.deck.WordClass
import com.devbangs.onedeck.deck.addPhrase
import com.devbangs.onedeck.deck.encode
import com.devbangs.onedeck.deck.parseDeck
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private fun starter() = Deck(
    columns = 6,
    home = "core",
    boards = listOf(Board("core", mapOf("en" to "Core"), listOf(Cell("i", WordClass.People, label = mapOf("en" to "I"))))),
)

private fun tempDir(): File = Files.createTempDirectory("onedeck").toFile().apply { deleteOnExit() }

class DeckStoreTest {

    @Test
    fun `a first launch starts from the starter and saves it`() = runBlocking {
        val dir = tempDir()
        val deck = DeckStore(dir, ::starter).load()
        assertEquals(starter(), deck)
        assertEquals(starter(), parseDeck(File(dir, "deck.json").readText()))
    }

    @Test
    fun `changes are saved and read back by the next launch`() = runBlocking {
        val dir = tempDir()
        val store = DeckStore(dir, ::starter)
        store.load()
        store.update { it.addPhrase("hello") }
        store.update { it.addPhrase("goodbye") }
        val reopened = DeckStore(dir, { error("the starter must not be used again") }).load()
        assertEquals(listOf("goodbye", "hello"), reopened.phrases.map { it.text })
    }

    @Test
    fun `a broken file falls back to the version before it, never to the starter`() = runBlocking {
        val dir = tempDir()
        val store = DeckStore(dir, ::starter)
        store.load()
        store.update { it.addPhrase("one") }
        store.update { it.addPhrase("two") }
        // A write that was cut off: half a file where the deck should be.
        File(dir, "deck.json").writeText("{\"version\":1,\"colu")
        val recovered = DeckStore(dir, { error("the starter must not be used") }).load()
        assertEquals(listOf("one"), recovered.phrases.map { it.text })
        assertTrue("the broken file is set aside, not deleted", File(dir, "deck.json.broken").exists())
        assertEquals(recovered, parseDeck(File(dir, "deck.json").readText()))
    }

    @Test
    fun `no temporary file is left behind`() = runBlocking {
        val dir = tempDir()
        val store = DeckStore(dir, ::starter)
        store.load()
        store.update { it.addPhrase("x") }
        assertFalse(File(dir, "deck.json.tmp").exists())
    }

    @Test
    fun `photos no cell uses are cleared at load, and used ones kept`() = runBlocking {
        val dir = tempDir()
        val withPhoto = starter().let { d ->
            d.copy(boards = listOf(d.boards[0].copy(cells = d.boards[0].cells + Cell("m", WordClass.People, photo = "mum.webp", label = mapOf("en" to "Mum")))))
        }
        File(dir, "deck.json").writeText(withPhoto.encode())
        val photos = File(dir, "photos").apply { mkdirs() }
        File(photos, "mum.webp").writeText("kept")
        File(photos, "old.webp").writeText("gone")
        DeckStore(dir, ::starter).load()
        assertTrue(File(photos, "mum.webp").exists())
        assertFalse(File(photos, "old.webp").exists())
    }

    @Test
    fun `a backup restores the deck and its photos`() = runBlocking {
        val from = tempDir()
        val deck = starter().let { d ->
            d.copy(boards = listOf(d.boards[0].copy(cells = d.boards[0].cells + Cell("m", WordClass.People, photo = "mum.webp", label = mapOf("en" to "Mum")))))
        }.addPhrase("My name is Sia")
        File(from, "deck.json").writeText(deck.encode())
        File(from, "photos").mkdirs()
        File(from, "photos/mum.webp").writeBytes(byteArrayOf(1, 2, 3))
        val source = DeckStore(from, ::starter).apply { load() }
        val zip = ByteArrayOutputStream().also { source.export(it) }.toByteArray()

        val to = tempDir()
        val target = DeckStore(to, ::starter).apply { load() }
        target.restore(ByteArrayInputStream(zip))
        assertEquals(deck, target.deck.value)
        assertEquals(listOf<Byte>(1, 2, 3), File(to, "photos/mum.webp").readBytes().toList())
        assertEquals(deck, DeckStore(to, ::starter).load())
    }

    @Test
    fun `a file that is not a backup changes nothing`() = runBlocking {
        val dir = tempDir()
        val store = DeckStore(dir, ::starter)
        store.load()
        store.update { it.addPhrase("keep me") }
        try {
            store.restore(ByteArrayInputStream("not a zip".toByteArray()))
            fail("restoring garbage should fail")
        } catch (_: IOException) {
        }
        assertEquals(listOf("keep me"), store.deck.value!!.phrases.map { it.text })
    }
}

class BackupTest {

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray =
        ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z ->
                entries.forEach { (name, bytes) ->
                    z.putNextEntry(ZipEntry(name))
                    z.write(bytes)
                    z.closeEntry()
                }
            }
        }.toByteArray()

    @Test
    fun `a photo entry can never write outside the folder it is restored into`() {
        val into = tempDir()
        val bytes = zip(
            "deck.json" to starter().encode().toByteArray(),
            "photos/../../evil.txt" to "x".toByteArray(),
            "photos/.hidden" to "x".toByteArray(),
            "photos/ok.webp" to "y".toByteArray(),
        )
        Backup.read(ByteArrayInputStream(bytes), into)
        assertEquals(listOf("ok.webp"), into.list()!!.toList())
        assertFalse(File(into.parentFile, "evil.txt").exists())
    }

    @Test(expected = IOException::class)
    fun `a zip without a deck is refused`() {
        Backup.read(ByteArrayInputStream(zip("photos/a.webp" to byteArrayOf(1))), tempDir())
    }
}
