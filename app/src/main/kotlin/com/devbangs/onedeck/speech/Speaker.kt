package com.devbangs.onedeck.speech

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.devbangs.onedeck.deck.BoardLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The voice, through the phone's own text-to-speech.
 *
 * The platform engine rather than a voice of our own: it works offline, it is
 * already on nearly every Android phone, it speaks every language the boards
 * do, and people can choose and install better voices for it in system
 * settings without this app shipping hundreds of megabytes of audio.
 *
 * Started once with the app and kept, because an engine takes a moment to come
 * up, and the first word someone taps should be heard, not lost to start-up.
 */
class Speaker(context: Context) : TextToSpeech.OnInitListener {

    enum class State {
        /** The engine is still starting. */
        Starting,
        Ready,
        /** An engine is there, but has no voice installed for the board's language. */
        MissingVoice,
        /** No text-to-speech engine on this phone at all. */
        NoEngine,
    }

    private val state = MutableStateFlow(State.Starting)
    val status: StateFlow<State> = state.asStateFlow()

    private var started = false
    private var language = BoardLanguage.English
    private var voiceName: String? = null

    // Last, so every field onInit reads is already set: an engine that fails
    // to bind calls onInit from inside this constructor.
    private val engine = TextToSpeech(context.applicationContext, this)

    override fun onInit(result: Int) {
        if (result != TextToSpeech.SUCCESS) {
            state.value = State.NoEngine
            return
        }
        started = true
        apply()
    }

    /** Speaks [language], in the voice called [voice] when there is one by that name. */
    fun use(language: BoardLanguage, voice: String?) {
        this.language = language
        voiceName = voice
        if (started) apply()
    }

    private fun apply() {
        val available = engine.setLanguage(language.locale)
        if (available == TextToSpeech.LANG_MISSING_DATA || available == TextToSpeech.LANG_NOT_SUPPORTED) {
            state.value = State.MissingVoice
            return
        }
        // The chosen voice; else the engine's own default if it works offline;
        // else the best offline voice. Some engines default to a network voice,
        // which would go quiet the moment the phone loses signal.
        val offline = voices()
        val current = runCatching { engine.voice }.getOrNull()
        val pick = offline.firstOrNull { it.name == voiceName }
            ?: current?.takeIf { now -> offline.any { it.name == now.name } }
            ?: offline.firstOrNull()
        if (pick != null && pick.name != current?.name) engine.voice = pick
        state.value = State.Ready
    }

    /**
     * The voices this phone has for the board's language, installed and
     * offline, best first. A voice that needs the network would fall silent
     * the moment the phone loses signal, which is not a voice anyone can rely
     * on to speak for them.
     */
    fun voices(): List<Voice> {
        if (!started) return emptyList()
        val all = runCatching { engine.voices }.getOrNull().orEmpty()
        return all
            .filter { it.locale.language == language.locale.language }
            .filterNot { it.isNetworkConnectionRequired }
            .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }
            .sortedWith(compareByDescending<Voice> { it.quality }.thenBy { it.locale.country }.thenBy { it.name })
    }

    /**
     * Says [text] now, cutting off whatever was being said: when someone taps
     * three words quickly, they want to hear the third, not wait for the first.
     */
    fun say(text: String) {
        if (text.isBlank() || state.value != State.Ready) return
        engine.setSpeechRate(TalkSettings.rate)
        engine.setPitch(TalkSettings.pitch)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "onedeck")
    }

    fun stop() {
        if (started) engine.stop()
    }

    companion object {
        /** The engine's own screen for downloading a voice. */
        val installVoice: Intent
            get() = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        /** The system's text-to-speech settings: which engine, and its voices. */
        val systemSettings: Intent
            get() = Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
