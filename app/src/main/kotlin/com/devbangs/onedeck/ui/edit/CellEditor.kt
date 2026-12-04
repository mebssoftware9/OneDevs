package com.devbangs.onedeck.ui.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.devbangs.onedeck.R
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.deck.Photos
import com.devbangs.onedeck.deck.WordClass
import com.devbangs.onedeck.deck.addFolder
import com.devbangs.onedeck.deck.moveCell
import com.devbangs.onedeck.deck.removeCell
import com.devbangs.onedeck.deck.renameBoard
import com.devbangs.onedeck.deck.saveCell
import com.devbangs.onedeck.ui.CardShape
import com.devbangs.onedeck.ui.Draft
import com.devbangs.onedeck.ui.PillButton
import com.devbangs.onedeck.ui.RoundButton
import com.devbangs.onedeck.ui.TalkModel
import com.devbangs.onedeck.ui.of
import com.devbangs.onedeck.ui.talk.CellTile
import com.devbangs.onedeck.ui.theme.oneDeckColors
import kotlinx.coroutines.launch

/**
 * Changing one cell: what it says, its picture, its colour, and where it sits.
 *
 * Nothing changes on the board until Save, so a grown-up can try a picture or
 * a word and walk away from it.
 */
@Composable
fun CellEditor(model: TalkModel, deck: Deck, draft: Draft) {
    var picking by remember { mutableStateOf(false) }
    if (picking) {
        SymbolPicker(
            model = model,
            initialQuery = draft.cell.label[deck.language].orEmpty(),
            onPicked = {
                model.changeDraft(draft.cell.copy(symbol = it, photo = null))
                picking = false
            },
            onBack = { picking = false },
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cell = draft.cell
    val language = deck.language
    var deleting by remember { mutableStateOf(false) }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                Photos.import(context, uri, model.store.photos)?.let { name ->
                    model.changeDraft(model.draft?.cell?.copy(photo = name) ?: return@let)
                }
            }
        }
    }
    val canSave = cell.labelIn(language).isNotBlank()

    fun save() {
        model.change { current ->
            when {
                draft.isNew && cell.isFolder -> current.addFolder(draft.boardId, cell)
                cell.isFolder -> current.saveCell(draft.boardId, cell).renameBoard(cell.opens!!, cell.label)
                else -> current.saveCell(draft.boardId, cell)
            }
        }
        model.closeEditor()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            RoundButton(
                icon = R.drawable.ic_x,
                description = stringResource(R.string.common_cancel),
                onClick = model::closeEditor,
            )
            Text(
                text = stringResource(
                    when {
                        draft.isNew && cell.isFolder -> R.string.edit_new_folder
                        draft.isNew -> R.string.edit_new_word
                        cell.isFolder -> R.string.edit_folder
                        else -> R.string.edit_word
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            PillButton(
                label = stringResource(R.string.edit_save),
                icon = R.drawable.ic_check,
                onClick = ::save,
                enabled = canSave,
                fill = MaterialTheme.colorScheme.primary,
                ink = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Spacer(Modifier.height(12.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                CellTile(cell = cell, language = language, modifier = Modifier.width(120.dp).height(140.dp))
            }

            Group(stringResource(R.string.edit_words)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(oneDeckColors.well)
                        .padding(14.dp),
                ) {
                    val words = cell.label[language].orEmpty()
                    if (words.isEmpty()) {
                        Text(
                            text = stringResource(R.string.edit_words_hint),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = words,
                        onValueChange = { model.changeDraft(cell.copy(label = cell.label + (language to it))) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Group(stringResource(R.string.edit_picture)) {
                // A flow, not a row: in French "Utiliser une photo" does not
                // fit beside the symbol button on a small phone, and a pill
                // squeezed into what is left breaks its words apart.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        label = stringResource(R.string.edit_find_symbol),
                        icon = R.drawable.ic_magnifying_glass,
                        onClick = { picking = true },
                    )
                    PillButton(
                        label = stringResource(R.string.edit_photo),
                        icon = R.drawable.ic_image,
                        onClick = {
                            photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                    if (cell.symbol != null || cell.photo != null) {
                        PillButton(
                            label = stringResource(R.string.edit_no_picture),
                            icon = R.drawable.ic_trash,
                            onClick = { model.changeDraft(cell.copy(symbol = null, photo = null)) },
                            fill = oneDeckColors.well,
                            ink = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!cell.isFolder) {
                Group(stringResource(R.string.edit_kind)) {
                    WordClassChoice(selected = cell.wordClass, onSelect = { model.changeDraft(cell.copy(wordClass = it)) })
                }
            }

            Group(stringResource(R.string.edit_on_board)) {
                SwitchRow(
                    label = stringResource(R.string.edit_hide),
                    caption = stringResource(R.string.edit_hide_caption),
                    checked = cell.hidden,
                    onChange = { model.changeDraft(cell.copy(hidden = it)) },
                )
                if (!draft.isNew) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(
                            label = stringResource(R.string.edit_move_earlier),
                            icon = R.drawable.ic_caret_left,
                            onClick = { model.change { it.moveCell(draft.boardId, cell.id, -1) } },
                            fill = oneDeckColors.well,
                            ink = MaterialTheme.colorScheme.onSurface,
                        )
                        PillButton(
                            label = stringResource(R.string.edit_move_later),
                            icon = R.drawable.ic_caret_right,
                            onClick = { model.change { it.moveCell(draft.boardId, cell.id, 1) } },
                            fill = oneDeckColors.well,
                            ink = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (cell.isFolder) {
                        Spacer(Modifier.height(8.dp))
                        PillButton(
                            label = stringResource(R.string.edit_open_folder),
                            icon = R.drawable.ic_pencil_simple,
                            onClick = { model.open(cell.opens!!) },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton(
                        label = stringResource(if (cell.isFolder) R.string.edit_delete_folder else R.string.edit_delete),
                        icon = R.drawable.ic_trash,
                        onClick = { deleting = true },
                        fill = MaterialTheme.colorScheme.errorContainer,
                        ink = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(if (cell.isFolder) R.string.edit_delete_folder_title else R.string.edit_delete_title)) },
            text = {
                Text(
                    stringResource(
                        if (cell.isFolder) R.string.edit_delete_folder_body else R.string.edit_delete_body,
                        cell.labelIn(language),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    model.change { it.removeCell(draft.boardId, cell.id) }
                    model.closeEditor()
                }) { Text(stringResource(R.string.edit_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

/** A titled card, the editor's unit of grouping. */
@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(oneDeckColors.card)
                .padding(12.dp),
            content = content,
        )
    }
}

/**
 * The colour key, as choices. Each shows its own colour, and the chosen one
 * sits on the brand tint, so the choice reads without relying on colour alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordClassChoice(selected: WordClass, onSelect: (WordClass) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WordClass.words.forEach { option ->
            val chosen = option == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (chosen) oneDeckColors.brandTint else oneDeckColors.well)
                    .clickable(role = Role.RadioButton) { onSelect(option) }
                    .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(24.dp).clip(CircleShape).background(oneDeckColors.words.of(option).fill),
                ) {
                    if (chosen) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = oneDeckColors.words.of(option).onFill,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(option.label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

val WordClass.label: Int
    get() = when (this) {
        WordClass.People -> R.string.class_people
        WordClass.Action -> R.string.class_action
        WordClass.Describe -> R.string.class_describe
        WordClass.Thing -> R.string.class_thing
        WordClass.Social -> R.string.class_social
        WordClass.Question -> R.string.class_question
        WordClass.Negate -> R.string.class_negate
        WordClass.Little -> R.string.class_little
        WordClass.Folder -> R.string.class_folder
    }

/** A switch with its words beside it. The whole row toggles, not only the knob. */
@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (caption != null) {
                Text(text = caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = null, colors = filledSwitch())
    }
}

/** Material's switch with its outline taken off: here a track is a fill like everything else. */
@Composable
fun filledSwitch() = SwitchDefaults.colors(
    uncheckedBorderColor = Color.Transparent,
    checkedBorderColor = Color.Transparent,
    uncheckedTrackColor = oneDeckColors.well,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
)
