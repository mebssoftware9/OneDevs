package com.devbangs.onedeck.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.devbangs.onedeck.speech.TalkSettings
import com.devbangs.onedeck.ui.edit.CellEditor
import com.devbangs.onedeck.ui.keyboard.KeyboardScreen
import com.devbangs.onedeck.ui.settings.SettingsScreen
import com.devbangs.onedeck.ui.talk.TalkScreen
import com.devbangs.onedeck.ui.theme.oneDeckColors

/**
 * Four screens and no navigation library: the board, the keyboard, settings
 * and the cell editor. The board is always underneath; everything else is a
 * step away from it and back is always the way home.
 */
@Composable
fun DeckApp(model: TalkModel = viewModel(factory = TalkModel.Factory)) {
    val stored by model.store.deck.collectAsStateWithLifecycle()
    // The splash is held until the deck has loaded, so this is never seen empty.
    val deck = stored ?: return

    KeepScreenOn(TalkSettings.keepScreenOn && model.screen == Screen.Talk)

    // Back steps out one level at a time: out of a screen, out of a folder,
    // then out of editing, and only then out of the app.
    BackHandler(enabled = model.screen != Screen.Talk || model.path.isNotEmpty() || model.editing) {
        when {
            model.screen == Screen.Edit -> model.closeEditor()
            model.screen != Screen.Talk -> model.screen = Screen.Talk
            model.path.isNotEmpty() -> model.back()
            else -> model.lock()
        }
    }

    Box(Modifier.fillMaxSize().background(oneDeckColors.page)) {
        when (model.screen) {
            Screen.Talk -> TalkScreen(model, deck)
            Screen.Keyboard -> KeyboardScreen(model, deck)
            Screen.Settings -> SettingsScreen(model, deck)
            Screen.Edit -> {
                val draft = model.draft
                if (draft != null) {
                    CellEditor(model, deck, draft)
                } else {
                    LaunchedEffect(Unit) { model.closeEditor() }
                }
            }
        }
    }
}

/** Keeps the screen awake while [on], so a conversation is never cut off by the lock screen. */
@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}
