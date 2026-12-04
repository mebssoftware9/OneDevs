package com.devbangs.onedeck.ui.talk

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devbangs.onedeck.R
import com.devbangs.onedeck.deck.Board
import com.devbangs.onedeck.deck.BoardLanguage
import com.devbangs.onedeck.deck.Cell
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.deck.Word
import com.devbangs.onedeck.speech.Speaker
import com.devbangs.onedeck.speech.TalkSettings
import com.devbangs.onedeck.ui.CardShape
import com.devbangs.onedeck.ui.CellPicture
import com.devbangs.onedeck.ui.CellShape
import com.devbangs.onedeck.ui.FolderShape
import com.devbangs.onedeck.ui.PillButton
import com.devbangs.onedeck.ui.RoundButton
import com.devbangs.onedeck.ui.Screen
import com.devbangs.onedeck.ui.TalkModel
import com.devbangs.onedeck.ui.of
import com.devbangs.onedeck.ui.theme.oneDeckColors
import kotlinx.coroutines.launch

/**
 * The core board shows seven rows at once, and every board is drawn on the
 * same grid, so a cell is the same size and in the same place wherever it is.
 * A board with more cells than fit scrolls rather than shrinking them.
 */
private const val ROWS = 7
private val Gap = 6.dp
private val MinCell = 64.dp
private val BarHeight = 72.dp

/** Long enough that a child does not unlock editing by leaning on the screen. */
private const val HOLD_MS = 2_000

@Composable
fun TalkScreen(model: TalkModel, deck: Deck) {
    val board = model.board(deck)
    val status by model.speaker.status.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(8.dp),
    ) {
        if (model.editing) EditBar(model) else MessageBar(model)
        Spacer(Modifier.height(Gap))
        BoardBar(model, deck, board)
        Notice(status, BoardLanguage.of(deck.language), model)
        Spacer(Modifier.height(Gap))
        CellGrid(model, deck, board, Modifier.weight(1f))
    }
}

/**
 * The sentence so far. Tapping anywhere on it says it, which is the one
 * thing anyone tapping it wants; the buttons beside it take a word off, or
 * all of them.
 */
@Composable
private fun MessageBar(model: TalkModel) {
    val message = model.message
    val list = rememberLazyListState()
    LaunchedEffect(message.words.size) {
        if (message.words.isNotEmpty()) list.animateScrollToItem(message.words.lastIndex)
    }
    val speak = stringResource(R.string.talk_speak)
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(BarHeight)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(CardShape)
                .background(oneDeckColors.card)
                .clickable(onClickLabel = speak, role = Role.Button, onClick = model::speakMessage)
                .padding(8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).clip(CircleShape).background(scheme.primary),
            ) {
                Icon(
                    painterResource(R.drawable.ic_speaker_high),
                    contentDescription = speak,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            if (message.isEmpty) {
                // Shrinks to fit rather than cut off: the longer languages and
                // narrow phones would otherwise lose the half that says how to speak.
                val hint = MaterialTheme.typography.bodyMedium
                BasicText(
                    text = stringResource(R.string.talk_message_empty),
                    style = hint.copy(color = scheme.onSurfaceVariant),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = hint.fontSize),
                )
            } else {
                LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxHeight()) {
                    itemsIndexed(message.words) { _, word -> WordChip(word) }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        RoundButton(
            icon = R.drawable.ic_backspace,
            description = stringResource(R.string.talk_backspace),
            onClick = model::backspace,
            onLongClick = model::clear,
            size = 56.dp,
        )
        Spacer(Modifier.width(6.dp))
        RoundButton(
            icon = R.drawable.ic_x,
            description = stringResource(R.string.talk_clear),
            onClick = model::clear,
            size = 56.dp,
        )
    }
}

@Composable
private fun WordChip(word: Word) {
    val tone = oneDeckColors.words.of(word.wordClass)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tone.fill)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        CellPicture(word.symbol, word.photo, Modifier.weight(1f).size(30.dp))
        Text(text = word.text, style = MaterialTheme.typography.labelMedium, color = tone.onFill, maxLines = 1)
    }
}

/** In place of the message while editing: what is happening, and the way out. */
@Composable
private fun EditBar(model: TalkModel) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(BarHeight)
            .clip(CardShape)
            .background(oneDeckColors.card)
            .padding(start = 16.dp, end = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.edit_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.edit_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        RoundButton(
            icon = R.drawable.ic_gear_six,
            description = stringResource(R.string.settings_title),
            onClick = { model.screen = Screen.Settings },
            fill = oneDeckColors.well,
            size = 44.dp,
        )
        Spacer(Modifier.width(8.dp))
        PillButton(
            label = stringResource(R.string.edit_done),
            icon = R.drawable.ic_check,
            onClick = model::lock,
            fill = MaterialTheme.colorScheme.primary,
            ink = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** Where on the vocabulary this is, the way home, and the keyboard. */
@Composable
private fun BoardBar(model: TalkModel, deck: Deck, board: Board) {
    val atHome = model.path.isEmpty()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        RoundButton(
            icon = R.drawable.ic_house,
            description = stringResource(R.string.talk_home),
            onClick = model::home,
            fill = if (atHome) oneDeckColors.card else oneDeckColors.brandTint,
            tint = if (atHome) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
        if (model.path.size > 1) {
            Spacer(Modifier.width(6.dp))
            RoundButton(
                icon = R.drawable.ic_caret_left,
                description = stringResource(R.string.talk_back),
                onClick = model::back,
            )
        }
        Text(
            text = board.nameIn(deck.language),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        RoundButton(
            icon = R.drawable.ic_keyboard,
            description = stringResource(R.string.keyboard_title),
            onClick = { model.screen = Screen.Keyboard },
        )
        if (!model.editing) {
            Spacer(Modifier.width(6.dp))
            HoldToEdit(onUnlocked = { model.editing = true })
        }
    }
}

/**
 * The lock: hold it for two seconds and the board opens for editing, with a
 * fill rising inside it so the grown-up holding it can see it working. A tap
 * does nothing but say how, so a child who finds it finds nothing to change.
 */
@Composable
private fun HoldToEdit(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val unlock by rememberUpdatedState(onUnlocked)
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.talk_hold_to_edit)
    val hint = stringResource(R.string.talk_hold_hint)
    val rising = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(oneDeckColors.card)
            .drawBehind {
                val h = size.height * progress.value
                drawRect(rising, topLeft = Offset(0f, size.height - h), size = Size(size.width, h))
            }
            // A screen reader user holds by double-tap-and-hold, which is the
            // long click this offers; the two-second wait is for small hands.
            .semantics {
                contentDescription = label
                role = Role.Button
                onLongClick(label) {
                    unlock()
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        val hold = scope.launch {
                            progress.animateTo(1f, tween(HOLD_MS, easing = LinearEasing))
                            unlock()
                            progress.snapTo(0f)
                        }
                        tryAwaitRelease()
                        if (hold.isActive) {
                            hold.cancel()
                            if (progress.value < 0.25f) Toast.makeText(context, hint, Toast.LENGTH_SHORT).show()
                            scope.launch { progress.animateTo(0f, tween(180)) }
                        }
                    },
                )
            },
    ) {
        Icon(
            painterResource(R.drawable.ic_lock_simple),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
        )
    }
}

/**
 * The one thing worth saying above the board, if anything: a voice that is
 * missing comes first, because without it nothing on the board is heard.
 */
@Composable
private fun Notice(status: Speaker.State, language: BoardLanguage, model: TalkModel) {
    val context = LocalContext.current
    when {
        status == Speaker.State.MissingVoice -> NoticeCard(
            text = stringResource(R.string.voice_missing, language.label),
            action = stringResource(R.string.voice_get),
            onAction = { context.startFirst(Speaker.installVoice, Speaker.systemSettings) },
        )
        status == Speaker.State.NoEngine -> NoticeCard(
            text = stringResource(R.string.voice_no_engine),
            action = stringResource(R.string.voice_get),
            onAction = {
                context.startFirst(
                    Intent(Intent.ACTION_VIEW, "market://details?id=com.google.android.tts".toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    Speaker.systemSettings,
                )
            },
        )
        !TalkSettings.tipSeen && !model.editing -> NoticeCard(
            text = stringResource(R.string.talk_tip),
            action = stringResource(R.string.talk_tip_ok),
            onAction = TalkSettings::dismissTip,
        )
    }
}

@Composable
private fun NoticeCard(text: String, action: String, onAction: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = Gap)
            .fillMaxWidth()
            .clip(CardShape)
            .background(oneDeckColors.brandTint)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        PillButton(
            label = action,
            onClick = onAction,
            fill = MaterialTheme.colorScheme.primary,
            ink = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** Tries each intent in turn; phones differ in which of these screens they have. */
fun Context.startFirst(vararg intents: Intent) {
    intents.firstOrNull { runCatching { startActivity(it) }.isSuccess }
}

@Composable
private fun CellGrid(model: TalkModel, deck: Deck, board: Board, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val rowHeight = ((maxHeight - Gap * (ROWS - 1)) / ROWS).coerceAtLeast(MinCell)
        if (!model.editing && board.cells.none { !it.hidden }) {
            Text(
                text = stringResource(R.string.talk_board_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            )
            return@BoxWithConstraints
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(deck.columns),
            verticalArrangement = Arrangement.spacedBy(Gap),
            horizontalArrangement = Arrangement.spacedBy(Gap),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(board.cells, key = { it.id }) { cell ->
                if (cell.hidden && !model.editing) {
                    // An empty space, not a gap closed up: the cells after it
                    // stay exactly where the hand already knows they are.
                    Spacer(Modifier.height(rowHeight))
                } else {
                    CellTile(
                        cell = cell,
                        language = deck.language,
                        dimmed = cell.hidden,
                        onClick = { model.tap(cell, deck) },
                        modifier = Modifier.height(rowHeight),
                    )
                }
            }
            if (model.editing) {
                item(key = "add-word") {
                    AddTile(R.drawable.ic_plus, stringResource(R.string.edit_add_word), Modifier.height(rowHeight)) {
                        model.newCell(board.id, folder = false)
                    }
                }
                item(key = "add-folder") {
                    AddTile(R.drawable.ic_folder_simple_plus, stringResource(R.string.edit_add_folder), Modifier.height(rowHeight)) {
                        model.newCell(board.id, folder = true)
                    }
                }
            }
        }
    }
}

/**
 * One cell: its picture, its words, on its word class's colour. Folders are
 * cut with a tab. The words shrink to fit rather than wrap or trail off,
 * because "different" in a phone-sized cell is still the whole word.
 */
@Composable
fun CellTile(
    cell: Cell,
    language: String,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val tone = oneDeckColors.words.of(cell.wordClass)
    val label = cell.labelIn(language)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.45f else 1f)
            .clip(if (cell.isFolder) FolderShape() else CellShape)
            .background(tone.fill)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 4.dp, end = 4.dp, bottom = 4.dp, top = if (cell.isFolder) 12.dp else 4.dp),
        ) {
            CellPicture(cell.symbol, cell.photo, Modifier.weight(1f).fillMaxWidth().padding(2.dp))
            BasicText(
                text = label,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 17.sp, stepSize = 0.5.sp),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = tone.onFill,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (dimmed) {
            Icon(
                painterResource(R.drawable.ic_eye_slash),
                contentDescription = stringResource(R.string.edit_hidden),
                tint = tone.onFill,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp),
            )
        }
    }
}

@Composable
private fun AddTile(icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(CellShape)
            .background(oneDeckColors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(4.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = label,
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
            style = MaterialTheme.typography.labelMedium.copy(
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            ),
        )
    }
}
