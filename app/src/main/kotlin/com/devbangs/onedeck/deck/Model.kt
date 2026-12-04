package com.devbangs.onedeck.deck

import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What part of speech a cell is, which decides its colour (see art/gen_theme.py).
 *
 * The names on the wire are the ones art/vocabulary.py writes, so the starter
 * and a saved vocabulary read the same way.
 */
@Serializable
enum class WordClass {
    @SerialName("people") People,
    @SerialName("action") Action,
    @SerialName("describe") Describe,
    @SerialName("thing") Thing,
    @SerialName("social") Social,
    @SerialName("question") Question,
    @SerialName("negate") Negate,
    @SerialName("little") Little,
    @SerialName("folder") Folder,
    ;

    companion object {
        /** The classes a word can be given. Folder is what a cell is, not a word's class. */
        val words: List<WordClass> = entries.filter { it != Folder }
    }
}

/**
 * The languages a board speaks. [tag] is the key in every cell's labels,
 * [locale] is what the phone's voice is asked for, and [sample] is what trying
 * a voice says: in the board's language, whatever language the menus are in.
 */
enum class BoardLanguage(val tag: String, val label: String, val locale: Locale, val sample: String) {
    English("en", "English", Locale.forLanguageTag("en-US"), "Hello! This is my voice."),
    Spanish("es", "Español", Locale.forLanguageTag("es-ES"), "¡Hola! Esta es mi voz."),
    French("fr", "Français", Locale.forLanguageTag("fr-FR"), "Bonjour ! Voici ma voix."),
    Portuguese("pt", "Português", Locale.forLanguageTag("pt-BR"), "Olá! Esta é a minha voz."),
    ;

    companion object {
        fun of(tag: String): BoardLanguage = entries.firstOrNull { it.tag == tag } ?: English

        /** The board language closest to the phone's own; English when none is. */
        fun closestTo(locale: Locale): BoardLanguage =
            entries.firstOrNull { it.tag == locale.language } ?: English
    }
}

/**
 * One square on a board.
 *
 * [label] holds the words in every language the cell has been given, keyed by
 * [BoardLanguage.tag]. The starter has all four; a cell someone adds has the
 * one they typed it in, and shows that in the others until it is given more.
 * Switching a board's language therefore never moves anything: the hand that
 * knows where "want" is still finds it.
 */
@Serializable
data class Cell(
    val id: String,
    @SerialName("class") val wordClass: WordClass,
    /** A symbol in assets/symbols, by its id. */
    val symbol: String? = null,
    /** A photo in the app's own storage, by its file name. Wins over [symbol]. */
    val photo: String? = null,
    val label: Map<String, String>,
    /** The board this cell opens. Only folders have one. */
    val opens: String? = null,
    /** Kept in its place but not shown, while a child is not ready for it yet. */
    val hidden: Boolean = false,
) {
    val isFolder: Boolean get() = opens != null

    fun labelIn(language: String): String =
        label[language]?.takeIf { it.isNotBlank() }
            ?: label[BoardLanguage.English.tag]?.takeIf { it.isNotBlank() }
            ?: label.values.firstOrNull { it.isNotBlank() }
            ?: ""
}

@Serializable
data class Board(
    val id: String,
    val name: Map<String, String>,
    val cells: List<Cell>,
) {
    fun nameIn(language: String): String =
        name[language]?.takeIf { it.isNotBlank() }
            ?: name[BoardLanguage.English.tag]
            ?: name.values.firstOrNull()
            ?: ""
}

/** Something typed once and kept, to be said again with one tap. */
@Serializable
data class Phrase(val id: String, val text: String)

/**
 * Everything someone says with: their boards, the language they speak them in,
 * and the phrases they have saved. One file, so a backup is one file too.
 */
@Serializable
data class Deck(
    val version: Int = 1,
    val columns: Int,
    val home: String,
    val language: String = BoardLanguage.English.tag,
    val boards: List<Board>,
    val phrases: List<Phrase> = emptyList(),
) {
    fun board(id: String): Board? = boards.firstOrNull { it.id == id }

    val homeBoard: Board get() = board(home) ?: boards.first()

    /** Every photo a cell still uses, so the rest can be cleared away. */
    val photos: Set<String>
        get() = boards.flatMap { b -> b.cells.mapNotNull { it.photo } }.toSet()
}

/** One reader and writer for every file that holds a deck. */
val DeckJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
}

fun parseDeck(text: String): Deck {
    val deck = DeckJson.decodeFromString(Deck.serializer(), text)
    require(deck.boards.isNotEmpty()) { "a deck needs at least one board" }
    require(deck.columns in 2..12) { "a deck needs between 2 and 12 columns" }
    return deck
}

fun Deck.encode(): String = DeckJson.encodeToString(Deck.serializer(), this)
