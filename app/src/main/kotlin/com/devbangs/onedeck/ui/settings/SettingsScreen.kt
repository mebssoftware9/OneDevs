package com.devbangs.onedeck.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devbangs.onedeck.R
import com.devbangs.onedeck.deck.Backup
import com.devbangs.onedeck.deck.BoardLanguage
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.deck.withLanguage
import com.devbangs.onedeck.speech.Speaker
import com.devbangs.onedeck.speech.TalkSettings
import com.devbangs.onedeck.ui.RoundButton
import com.devbangs.onedeck.ui.Screen
import com.devbangs.onedeck.ui.TalkModel
import com.devbangs.onedeck.ui.edit.SwitchRow
import com.devbangs.onedeck.ui.talk.startFirst
import com.devbangs.onedeck.ui.theme.oneDeckColors
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Reached only from editing, so only by someone who held the lock. */
@Composable
fun SettingsScreen(model: TalkModel, deck: Deck) {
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
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
            VoiceGroup(model, deck)
            TalkingGroup()
            AppSettingsGroup()
            VocabularyGroup(model)
            AboutGroup()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VoiceGroup(model: TalkModel, deck: Deck) {
    val context = LocalContext.current
    val status by model.speaker.status.collectAsStateWithLifecycle()
    val language = BoardLanguage.of(deck.language)
    var open by remember { mutableStateOf<String?>(null) }
    val voices = remember(status, language) { model.speaker.voices() }
    val chosen = voices.indexOfFirst { it.name == TalkSettings.voice }

    SettingsGroup(title = stringResource(R.string.settings_voice)) {
        SettingsRow(
            label = stringResource(R.string.settings_board_language),
            caption = stringResource(R.string.settings_board_language_caption),
            value = language.label,
            expanded = open == "language",
            onClick = { open = if (open == "language") null else "language" },
            icon = R.drawable.ic_chat_circle_text,
            detail = {
                BoardLanguage.entries.forEach { choice ->
                    SettingsChoice(
                        label = choice.label,
                        selected = choice == language,
                        onClick = { model.change { it.withLanguage(choice) } },
                    )
                }
            },
        )
        if (status == Speaker.State.MissingVoice || status == Speaker.State.NoEngine) {
            SettingsRow(
                label = stringResource(R.string.voice_missing, language.label),
                value = stringResource(R.string.voice_get),
                onClick = { context.startFirst(Speaker.installVoice, Speaker.systemSettings) },
                icon = R.drawable.ic_waveform,
            )
        } else {
            SettingsRow(
                label = stringResource(R.string.settings_voice_choice),
                value = if (chosen >= 0) voiceName(chosen, voices[chosen].locale.displayCountry) else stringResource(R.string.settings_voice_default),
                expanded = open == "voice",
                onClick = { open = if (open == "voice") null else "voice" },
                icon = R.drawable.ic_waveform,
                detail = {
                    SettingsChoice(
                        label = stringResource(R.string.settings_voice_default),
                        selected = chosen < 0,
                        onClick = {
                            TalkSettings.saveVoice(null)
                            model.speaker.use(language, null)
                            model.say(language.sample)
                        },
                    )
                    voices.forEachIndexed { i, voice ->
                        SettingsChoice(
                            label = voiceName(i, voice.locale.displayCountry),
                            selected = i == chosen,
                            onClick = {
                                TalkSettings.saveVoice(voice.name)
                                model.speaker.use(language, voice.name)
                                model.say(language.sample)
                            },
                        )
                    }
                },
            )
        }
        SliderRow(
            label = stringResource(R.string.settings_rate),
            value = TalkSettings.rate,
            onChange = TalkSettings::saveRate,
            onDone = { model.say(language.sample) },
        )
        SliderRow(
            label = stringResource(R.string.settings_pitch),
            value = TalkSettings.pitch,
            onChange = TalkSettings::savePitch,
            onDone = { model.say(language.sample) },
        )
        SettingsRow(
            label = stringResource(R.string.settings_try_voice),
            onClick = { model.say(language.sample) },
            icon = R.drawable.ic_play_fill,
        )
        SettingsRow(
            label = stringResource(R.string.settings_system_voices),
            caption = stringResource(R.string.settings_system_voices_caption),
            onClick = { context.startFirst(Speaker.systemSettings) },
            icon = R.drawable.ic_gear_six,
        )
    }
}

@Composable
private fun voiceName(index: Int, country: String): String =
    if (country.isBlank()) {
        stringResource(R.string.settings_voice_n, index + 1)
    } else {
        stringResource(R.string.settings_voice_n_country, index + 1, country)
    }

/** 0.5x to 2x, with the voice trying the new setting when the thumb is let go. */
@Composable
private fun SliderRow(label: String, value: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text("%.1f×".format(LocalLocale.current.platformLocale, value), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = { onChange((it * 10).roundToInt() / 10f) },
            onValueChangeFinished = onDone,
            valueRange = 0.5f..2f,
            steps = 14,
            // It still stops at every tenth; fifteen dots along the track only add noise.
            colors = SliderDefaults.colors(
                inactiveTrackColor = oneDeckColors.well,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun TalkingGroup() {
    SettingsGroup(title = stringResource(R.string.settings_talking)) {
        val rows = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
        SwitchRow(
            label = stringResource(R.string.settings_say_each_word),
            caption = stringResource(R.string.settings_say_each_word_caption),
            checked = TalkSettings.sayEachWord,
            onChange = TalkSettings::saveSayEachWord,
            modifier = rows,
        )
        SwitchRow(
            label = stringResource(R.string.settings_back_to_core),
            caption = stringResource(R.string.settings_back_to_core_caption),
            checked = TalkSettings.backToCore,
            onChange = TalkSettings::saveBackToCore,
            modifier = rows,
        )
        SwitchRow(
            label = stringResource(R.string.settings_clear_after),
            checked = TalkSettings.clearAfterSpeaking,
            onChange = TalkSettings::saveClearAfterSpeaking,
            modifier = rows,
        )
        SwitchRow(
            label = stringResource(R.string.settings_keep_awake),
            caption = stringResource(R.string.settings_keep_awake_caption),
            checked = TalkSettings.keepScreenOn,
            onChange = TalkSettings::saveKeepScreenOn,
            modifier = rows,
        )
    }
}

/**
 * Backups, restore and starting over. Each one that replaces what is there
 * asks first, because what is there may be a year of someone's words.
 */
@Composable
private fun VocabularyGroup(model: TalkModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    val saved = stringResource(R.string.backup_saved)
    val failed = stringResource(R.string.backup_failed)
    val restored = stringResource(R.string.backup_restored)
    val notBackup = stringResource(R.string.backup_not_onedeck)

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Backup.MIME)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)!!.use { model.store.export(it) }
            }.isSuccess
            Toast.makeText(context, if (ok) saved else failed, Toast.LENGTH_LONG).show()
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirm = Confirm.Restore(uri)
    }

    SettingsGroup(title = stringResource(R.string.settings_vocabulary)) {
        SettingsRow(
            label = stringResource(R.string.backup_save),
            caption = stringResource(R.string.backup_save_caption),
            onClick = { save.launch("OneDeck ${LocalDate.now()}.zip") },
            icon = R.drawable.ic_floppy_disk,
        )
        SettingsRow(
            label = stringResource(R.string.backup_restore),
            onClick = { open.launch(arrayOf(Backup.MIME, "application/octet-stream")) },
            icon = R.drawable.ic_clock_counter_clockwise,
        )
        SettingsRow(
            label = stringResource(R.string.reset),
            onClick = { confirm = Confirm.Reset },
            icon = R.drawable.ic_arrow_counter_clockwise,
        )
    }

    when (val asked = confirm) {
        null -> Unit
        is Confirm.Restore -> ConfirmDialog(
            title = stringResource(R.string.backup_restore_title),
            body = stringResource(R.string.backup_restore_body),
            action = stringResource(R.string.backup_restore_action),
            onDismiss = { confirm = null },
            onConfirm = {
                confirm = null
                scope.launch {
                    val ok = runCatching {
                        context.contentResolver.openInputStream(asked.uri)!!.use { model.store.restore(it) }
                    }.isSuccess
                    if (ok) model.home()
                    Toast.makeText(context, if (ok) restored else notBackup, Toast.LENGTH_LONG).show()
                }
            },
        )
        Confirm.Reset -> ConfirmDialog(
            title = stringResource(R.string.reset_title),
            body = stringResource(R.string.reset_body),
            action = stringResource(R.string.reset_action),
            onDismiss = { confirm = null },
            onConfirm = {
                confirm = null
                scope.launch {
                    model.store.reset()
                    model.home()
                }
            },
        )
    }
}

private sealed interface Confirm {
    data class Restore(val uri: android.net.Uri) : Confirm
    data object Reset : Confirm
}

@Composable
private fun ConfirmDialog(title: String, body: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
