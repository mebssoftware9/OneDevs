package com.devbangs.onedeck.deck

/**
 * One word in the message bar: what was tapped, and what it says.
 *
 * The words are copied rather than referred to, so editing or deleting a cell
 * never changes a sentence someone has already built.
 */
data class Word(
    val text: String,
    val wordClass: WordClass,
    val symbol: String? = null,
    val photo: String? = null,
)

/**
 * The sentence being built. Immutable, so the screen can hold it as state and
 * every change is a new message.
 */
data class Message(val words: List<Word> = emptyList()) {

    val isEmpty: Boolean get() = words.isEmpty()

    /** What the voice says: the words, one space apart. */
    val text: String get() = words.joinToString(" ") { it.text.trim() }.trim()

    operator fun plus(word: Word): Message =
        if (word.text.isBlank()) this else Message(words + word)

    fun backspace(): Message = Message(words.dropLast(1))

    fun cleared(): Message = Message()
}

/** The word a tap on [this] adds, in the board's language. */
fun Cell.toWord(language: String): Word =
    Word(text = labelIn(language), wordClass = wordClass, symbol = symbol, photo = photo)
