package com.devbangs.onedeck.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.devbangs.onedeck.OneDeckApplication
import com.devbangs.onedeck.deck.Assets
import com.devbangs.onedeck.deck.Board
import com.devbangs.onedeck.deck.Cell
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.deck.Message
import com.devbangs.onedeck.deck.SymbolIndex
import com.devbangs.onedeck.deck.WordClass
import com.devbangs.onedeck.deck.newId
import com.devbangs.onedeck.deck.toWord
import com.devbangs.onedeck.speech.TalkSettings
import kotlinx.coroutines.launch

enum class Screen { Talk, Keyboard, Settings, Edit }

/**
 * A cell being edited, before it is saved. [isNew] is a cell that is not on
 * the board yet; saving adds it at the end.
 */
data class Draft(val boardId: String, val cell: Cell, val isNew: Boolean)

/**
 * What the screens share while the app is open: the sentence being built,
 * which board is showing, and whether a grown-up has unlocked editing.
 *
 * A ViewModel so that turning the phone does not empty a half-built sentence.
 */
class TalkModel(application: Application) : AndroidViewModel(application) {

    companion object {
        /**
         * Builds the model from the Application this activity belongs to, as
         * the creation extras name it, rather than one a factory kept from
         * earlier. On a phone they are the same object; in tests, where many
         * Applications come and go in one process, they are not.
         */
        val Factory = viewModelFactory {
            initializer { TalkModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!) }
        }
    }

    private val app = application as OneDeckApplication
    val store = app.deck
    val speaker = app.speaker

    var screen by mutableStateOf(Screen.Talk)
    var message by mutableStateOf(Message())
        private set

    /** The folders opened from home, in order. Empty means the home board. */
    var path by mutableStateOf(emptyList<String>())
        private set

    var editing by mutableStateOf(false)
    var draft by mutableStateOf<Draft?>(null)
        private set
    var symbols by mutableStateOf<SymbolIndex?>(null)
        private set

    /** What is in the keyboard's field, kept while the screen is away. */
    var typed by mutableStateOf("")

    fun board(deck: Deck): Board = path.lastOrNull()?.let(deck::board) ?: deck.homeBoard

    fun tap(cell: Cell, deck: Deck) {
        if (editing) {
            edit(board(deck).id, cell, isNew = false)
            return
        }
        cell.opens?.let { opens ->
            if (deck.board(opens) != null) path = path + opens
            return
        }
        val word = cell.toWord(deck.language)
        message += word
        if (TalkSettings.sayEachWord) speaker.say(word.text)
        if (TalkSettings.backToCore) path = emptyList()
    }

    fun speakMessage() {
        speaker.say(message.text)
        if (TalkSettings.clearAfterSpeaking) message = message.cleared()
    }

    fun say(text: String) = speaker.say(text)

    fun backspace() {
        message = message.backspace()
    }

    fun clear() {
        message = message.cleared()
    }

    fun home() {
        path = emptyList()
    }

    fun back() {
        path = path.dropLast(1)
    }

    /** Opens a folder from the editor, so its own cells can be edited. */
    fun open(boardId: String) {
        path = path + boardId
        screen = Screen.Talk
        draft = null
    }

    fun edit(boardId: String, cell: Cell, isNew: Boolean) {
        draft = Draft(boardId, cell, isNew)
        screen = Screen.Edit
    }

    fun newCell(boardId: String, folder: Boolean) {
        val cell = Cell(
            id = newId("c"),
            wordClass = if (folder) WordClass.Folder else WordClass.Thing,
            label = emptyMap(),
            opens = if (folder) newId("b") else null,
        )
        edit(boardId, cell, isNew = true)
    }

    fun changeDraft(cell: Cell) {
        draft = draft?.copy(cell = cell)
    }

    fun closeEditor() {
        draft = null
        screen = Screen.Talk
    }

    fun change(update: (Deck) -> Deck) {
        app.scope.launch { store.update(update) }
    }

    fun loadSymbols() {
        if (symbols != null) return
        app.scope.launch { symbols = Assets.symbolIndex(app) }
    }

    /** Leaves editing, and leaves the board where a child expects it: home. */
    fun lock() {
        editing = false
        path = emptyList()
    }
}
