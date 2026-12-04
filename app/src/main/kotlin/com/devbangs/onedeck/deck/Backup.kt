package com.devbangs.onedeck.deck

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * A backup is a zip: deck.json, and the photos the cells use under photos/.
 *
 * A zip rather than a single JSON so photos stay the files they are, and so a
 * therapist who wants to see what is in one can open it on any computer. It is
 * a file the person saves wherever they like, and the only way anything here
 * leaves the phone.
 */
object Backup {

    const val MIME = "application/zip"
    private const val DECK = "deck.json"
    private const val PHOTOS = "photos/"

    /** Generous for a vocabulary, small enough that a wrong file is caught quickly. */
    private const val MAX_DECK_BYTES = 8L * 1024 * 1024
    private const val MAX_PHOTO_BYTES = 8L * 1024 * 1024
    private const val MAX_ENTRIES = 10_000

    /** A photo's name as the app writes it. Anything else in a backup is ignored. */
    private val photoName = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,99}")

    fun write(deck: Deck, photos: File, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(DECK))
            zip.write(deck.encode().toByteArray())
            zip.closeEntry()
            deck.photos.sorted().forEach { name ->
                val file = File(photos, name)
                if (!file.isFile) return@forEach
                zip.putNextEntry(ZipEntry(PHOTOS + name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * Reads a backup, writing its photos into [into], and returns its deck.
     * Throws if there is no readable deck in it; [into] is then the caller's
     * to throw away.
     */
    fun read(input: InputStream, into: File): Deck {
        var deck: Deck? = null
        var entries = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (++entries > MAX_ENTRIES) throw IOException("too many files in the backup")
                when {
                    entry.isDirectory -> Unit
                    entry.name == DECK -> {
                        deck = parseDeck(String(zip.readAtMost(MAX_DECK_BYTES)))
                    }
                    entry.name.startsWith(PHOTOS) -> {
                        // Only a bare file name, never a path: a crafted entry
                        // such as photos/../../deck.json must not reach outside.
                        val name = entry.name.removePrefix(PHOTOS)
                        if (photoName.matches(name)) {
                            File(into, name).writeBytes(zip.readAtMost(MAX_PHOTO_BYTES))
                        }
                    }
                }
                zip.closeEntry()
            }
        }
        return deck ?: throw IOException("no OneDeck vocabulary in this file")
    }

    /** readNBytes would do this, but only from Android 13. */
    private fun InputStream.readAtMost(limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > limit) throw IOException("a file in the backup is too large")
        }
        return out.toByteArray()
    }
}
