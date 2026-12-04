package com.devbangs.onedeck.deck

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps someone's vocabulary safe on this phone.
 *
 * For the person using it, this file is their voice: months of words added one
 * at a time, photos of their own family, phrases they rely on. So the rules are
 * stricter than for ordinary settings.
 *
 * - A write never leaves a half-written file. The new deck goes to a temporary
 *   file, is synced to disk, and only then renamed over the old one, which the
 *   filesystem does in one step.
 * - The version before the last write is kept beside it. If the current file
 *   ever fails to read, that one is used, and the broken file is set aside
 *   rather than deleted.
 * - The starter vocabulary is only used when there is truly nothing: a first
 *   launch, or both files gone.
 *
 * The screen sees every change at once through [deck]; the disk catches up a
 * moment later, one write at a time, always writing the newest deck.
 */
class DeckStore(
    private val dir: File,
    private val starter: () -> Deck,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val file = File(dir, "deck.json")
    private val previous = File(dir, "deck.json.bak")
    val photos: File = File(dir, "photos")

    private val current = MutableStateFlow<Deck?>(null)
    val deck: StateFlow<Deck?> = current.asStateFlow()

    private val writes = Mutex()

    suspend fun load(): Deck = withContext(io) {
        current.value?.let { return@withContext it }
        val loaded = read(file)
            ?: read(previous)?.also {
                // The newest file is unreadable. Keep it for whoever wants to
                // look at it, and put the last good version back in its place.
                if (file.exists()) file.renameTo(File(dir, "deck.json.broken"))
                writeAtomically(file, it.encode().toByteArray())
            }
            ?: starter().also { writeAtomically(file, it.encode().toByteArray()) }
        current.value = loaded
        clearUnusedPhotos(loaded)
        loaded
    }

    /** Applies [change] now, and saves it. Does nothing before [load]. */
    suspend fun update(change: (Deck) -> Deck) {
        current.updateAndGet { it?.let(change) } ?: return
        save()
    }

    /** Puts [deck] in place of everything, as a restore or a reset does. */
    suspend fun replace(deck: Deck) {
        current.value = deck
        save()
    }

    /** The starter again, in the language the deck is spoken in now. */
    suspend fun reset() {
        val language = current.value?.language
        replace(starter().let { if (language != null) it.copy(language = language) else it })
        withContext(io) { photos.listFiles()?.forEach { it.delete() } }
    }

    /** Writes a backup of the deck and its photos to [out]. */
    suspend fun export(out: OutputStream) = withContext(io) {
        val deck = current.value ?: return@withContext
        Backup.write(deck, photos, out)
    }

    /**
     * Replaces everything with the backup in [input]. The backup is read in
     * full and checked before anything is touched, so a bad file changes
     * nothing.
     */
    suspend fun restore(input: InputStream) = withContext(io) {
        val staging = File(dir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            val deck = Backup.read(input, staging)
            photos.deleteRecursively()
            photos.mkdirs()
            staging.listFiles()?.forEach { it.renameTo(File(photos, it.name)) }
            replace(deck)
        } finally {
            staging.deleteRecursively()
        }
    }

    private suspend fun save() = withContext(io) {
        writes.withLock {
            // Whatever is newest when the lock comes free, not what was newest
            // when this write was asked for: two quick edits write twice, and
            // the second write always carries both.
            val latest = current.value ?: return@withLock
            writeAtomically(file, latest.encode().toByteArray())
        }
    }

    private fun read(from: File): Deck? =
        if (from.isFile) runCatching { parseDeck(from.readText()) }.getOrNull() else null

    private fun writeAtomically(target: File, bytes: ByteArray) {
        dir.mkdirs()
        val temporary = File(dir, target.name + ".tmp")
        FileOutputStream(temporary).use {
            it.write(bytes)
            it.fd.sync()
        }
        if (target.exists()) target.copyTo(previous, overwrite = true)
        if (!temporary.renameTo(target)) {
            target.delete()
            check(temporary.renameTo(target)) { "could not save ${target.name}" }
        }
    }

    /**
     * Photos no cell uses any more: the old picture after a cell's photo was
     * changed, or one picked in an edit that was then cancelled. Only done at
     * load, when no edit can be in the middle of using one.
     */
    private fun clearUnusedPhotos(deck: Deck) {
        val used = deck.photos
        photos.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }
}
