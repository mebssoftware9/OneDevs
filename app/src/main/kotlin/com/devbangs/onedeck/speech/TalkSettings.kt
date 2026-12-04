package com.devbangs.onedeck.speech

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/**
 * How the app speaks and behaves while someone is talking with it.
 *
 * Compose state, so a change shows at once, backed by preferences so it
 * survives. Kept apart from the deck: these belong to this phone and this
 * person's habits, not to the vocabulary a backup carries between phones.
 */
object TalkSettings {

    private const val PREFS = "settings"
    private lateinit var prefs: SharedPreferences

    /** 1.0 is the voice's own pace. */
    var rate by mutableFloatStateOf(1f)
        private set
    var pitch by mutableFloatStateOf(1f)
        private set

    /** The chosen voice's name, or null for the phone's default in that language. */
    var voice by mutableStateOf<String?>(null)
        private set

    /** Say each word as it is tapped, as well as the whole message. */
    var sayEachWord by mutableStateOf(true)
        private set

    /** After a word in a folder, go back to the core board for the next one. */
    var backToCore by mutableStateOf(true)
        private set

    /** Empty the message once it has been spoken. */
    var clearAfterSpeaking by mutableStateOf(false)
        private set

    /** Keep the screen awake on the board, so it is not dark mid-conversation. */
    var keepScreenOn by mutableStateOf(false)
        private set

    /** Whether the note about holding the lock to edit has been dismissed. */
    var tipSeen by mutableStateOf(false)
        private set

    /** Called once, from Application.onCreate, before anything draws. */
    fun load(context: Context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        rate = prefs.getFloat("rate", 1f)
        pitch = prefs.getFloat("pitch", 1f)
        voice = prefs.getString("voice", null)
        sayEachWord = prefs.getBoolean("say_each_word", true)
        backToCore = prefs.getBoolean("back_to_core", true)
        clearAfterSpeaking = prefs.getBoolean("clear_after_speaking", false)
        keepScreenOn = prefs.getBoolean("keep_screen_on", false)
        tipSeen = prefs.getBoolean("tip_seen", false)
    }

    fun saveRate(value: Float) {
        rate = value
        prefs.edit { putFloat("rate", value) }
    }

    fun savePitch(value: Float) {
        pitch = value
        prefs.edit { putFloat("pitch", value) }
    }

    fun saveVoice(name: String?) {
        voice = name
        prefs.edit { putString("voice", name) }
    }

    fun saveSayEachWord(on: Boolean) {
        sayEachWord = on
        prefs.edit { putBoolean("say_each_word", on) }
    }

    fun saveBackToCore(on: Boolean) {
        backToCore = on
        prefs.edit { putBoolean("back_to_core", on) }
    }

    fun saveClearAfterSpeaking(on: Boolean) {
        clearAfterSpeaking = on
        prefs.edit { putBoolean("clear_after_speaking", on) }
    }

    fun saveKeepScreenOn(on: Boolean) {
        keepScreenOn = on
        prefs.edit { putBoolean("keep_screen_on", on) }
    }

    fun dismissTip() {
        tipSeen = true
        prefs.edit { putBoolean("tip_seen", true) }
    }
}
