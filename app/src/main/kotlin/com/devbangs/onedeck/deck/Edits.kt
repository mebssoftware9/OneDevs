package com.devbangs.onedeck.deck

import java.util.UUID

/**
 * Every change a grown-up can make to a deck, as a function from one deck to
 * the next. Nothing here touches a file, so each one is tested on its own and
 * the store only ever has one thing to do: keep the latest deck safe.
 */

fun newId(prefix: String): String = prefix + "-" + UUID.randomUUID().toString().take(12)

private fun Deck.mapBoard(boardId: String, change: (Board) -> Board): Deck =
    copy(boards = boards.map { if (it.id == boardId) change(it) else it })

/** Puts [cell] where the cell with its id is, or at the end if it is new. */
fun Deck.saveCell(boardId: String, cell: Cell): Deck = mapBoard(boardId) { board ->
    if (board.cells.any { it.id == cell.id }) {
        board.copy(cells = board.cells.map { if (it.id == cell.id) cell else it })
    } else {
        board.copy(cells = board.cells + cell)
    }
}

/**
 * Adds a folder to [boardId] and the empty board it opens. The board takes its
 * name from the folder's label, in every language the label has.
 */
fun Deck.addFolder(boardId: String, folder: Cell): Deck {
    val opens = folder.opens ?: newId("b")
    val board = Board(id = opens, name = folder.label, cells = emptyList())
    return copy(boards = boards + board)
        .saveCell(boardId, folder.copy(wordClass = WordClass.Folder, opens = opens))
}

/**
 * Removes a cell. A folder takes its board with it, and every board that only
 * that folder led to, so nothing is left behind that no tap can reach.
 */
fun Deck.removeCell(boardId: String, cellId: String): Deck =
    mapBoard(boardId) { board -> board.copy(cells = board.cells.filterNot { it.id == cellId }) }
        .withoutUnreachableBoards()

/** Moves a cell [by] places along its board, stopping at either end. */
fun Deck.moveCell(boardId: String, cellId: String, by: Int): Deck = mapBoard(boardId) { board ->
    val from = board.cells.indexOfFirst { it.id == cellId }
    if (from < 0) return@mapBoard board
    val to = (from + by).coerceIn(0, board.cells.lastIndex)
    if (to == from) return@mapBoard board
    val cells = board.cells.toMutableList()
    cells.add(to, cells.removeAt(from))
    board.copy(cells = cells)
}

/** Keeps a folder's board name in step with the folder's own label. */
fun Deck.renameBoard(boardId: String, name: Map<String, String>): Deck =
    mapBoard(boardId) { it.copy(name = name) }

fun Deck.withLanguage(language: BoardLanguage): Deck = copy(language = language.tag)

fun Deck.addPhrase(text: String): Deck {
    val clean = text.trim()
    if (clean.isEmpty() || phrases.any { it.text == clean }) return this
    return copy(phrases = listOf(Phrase(newId("p"), clean)) + phrases)
}

fun Deck.removePhrase(id: String): Deck = copy(phrases = phrases.filterNot { it.id == id })

/** Boards a tap can still reach from home. */
fun Deck.reachable(): Set<String> {
    val seen = mutableSetOf<String>()
    val queue = ArrayDeque(listOf(home))
    while (queue.isNotEmpty()) {
        val id = queue.removeFirst()
        if (!seen.add(id)) continue
        board(id)?.cells?.mapNotNullTo(queue) { it.opens }
    }
    return seen
}

fun Deck.withoutUnreachableBoards(): Deck {
    val keep = reachable()
    return copy(boards = boards.filter { it.id in keep })
}
