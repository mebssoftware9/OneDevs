package com.devbangs.onedeck.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.devbangs.onedeck.R
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.deck.Phrase
import com.devbangs.onedeck.deck.addPhrase
import com.devbangs.onedeck.deck.removePhrase
import com.devbangs.onedeck.ui.CardShape
import com.devbangs.onedeck.ui.RoundButton
import com.devbangs.onedeck.ui.Screen
import com.devbangs.onedeck.ui.TalkModel
import com.devbangs.onedeck.ui.theme.oneDeckColors

/**
 * Type to talk, for anyone who can spell faster than they can find the
 * words on a board, and saved phrases for the things said every day: a name
 * and address, "I use this app to talk", "please give me more time".
 */
@Composable
fun KeyboardScreen(model: TalkModel, deck: Deck) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    var removing by remember { mutableStateOf<Phrase?>(null) }
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            RoundButton(
                icon = R.drawable.ic_caret_left,
                description = stringResource(R.string.talk_back),
                onClick = { model.screen = Screen.Talk },
            )
            Text(
                text = stringResource(R.string.keyboard_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(oneDeckColors.card)
                .padding(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 112.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(oneDeckColors.well)
                    .padding(14.dp),
            ) {
                if (model.typed.isEmpty()) {
                    Text(
                        text = stringResource(R.string.keyboard_hint),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = model.typed,
                    onValueChange = { model.typed = it },
                    textStyle = MaterialTheme.typography.titleLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { model.say(model.typed) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeakButton(enabled = model.typed.isNotBlank(), onClick = { model.say(model.typed) }, modifier = Modifier.weight(1f))
                RoundButton(
                    icon = R.drawable.ic_bookmark_simple,
                    description = stringResource(R.string.keyboard_save),
                    onClick = { if (model.typed.isNotBlank()) model.change { it.addPhrase(model.typed) } },
                    fill = oneDeckColors.well,
                )
                RoundButton(
                    icon = R.drawable.ic_x,
                    description = stringResource(R.string.talk_clear),
                    onClick = { model.typed = "" },
                    fill = oneDeckColors.well,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.keyboard_saved),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
        )
        if (deck.phrases.isEmpty()) {
            Text(
                text = stringResource(R.string.keyboard_saved_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(oneDeckColors.card)
                    .padding(16.dp),
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            items(deck.phrases, key = { it.id }) { phrase ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(oneDeckColors.card)
                        .clickable(role = Role.Button) { model.say(phrase.text) }
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    Text(
                        text = phrase.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                    )
                    RoundButton(
                        icon = R.drawable.ic_trash,
                        description = stringResource(R.string.keyboard_remove),
                        onClick = { removing = phrase },
                        fill = oneDeckColors.card,
                        tint = scheme.onSurfaceVariant,
                        size = 40.dp,
                    )
                }
            }
        }
    }

    removing?.let { phrase ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.keyboard_remove_title)) },
            text = { Text(phrase.text) },
            confirmButton = {
                TextButton(onClick = {
                    model.change { it.removePhrase(phrase.id) }
                    removing = null
                }) { Text(stringResource(R.string.keyboard_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

/** The hero action here, in the brand's own gradient. */
@Composable
private fun SpeakButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.horizontalGradient(listOf(oneDeckColors.brandNavy, scheme.primary)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Icon(painterResource(R.drawable.ic_speaker_high), contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.talk_speak),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onPrimary,
        )
    }
}
