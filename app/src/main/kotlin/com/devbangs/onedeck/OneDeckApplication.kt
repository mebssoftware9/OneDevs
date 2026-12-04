package com.devbangs.onedeck

import android.app.Application
import com.devbangs.onedeck.deck.Assets
import com.devbangs.onedeck.deck.BoardLanguage
import com.devbangs.onedeck.deck.DeckStore
import com.devbangs.onedeck.settings.ThemeStore
import com.devbangs.onedeck.speech.Speaker
import com.devbangs.onedeck.speech.TalkSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Holds the two things every screen shares: the vocabulary and the voice.
 *
 * Both start here rather than with the first screen. The vocabulary is read
 * while the splash is up, so the board appears already filled, and the speech
 * engine is warm by the time the first word is tapped.
 */
class OneDeckApplication : Application() {

    /** Lives as long as the process: saves must finish even as screens close. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var deck: DeckStore
        private set
    lateinit var speaker: Speaker
        private set

    override fun onCreate() {
        super.onCreate()
        // Read before anything draws, so the first frame is already right.
        ThemeStore.load(this)
        TalkSettings.load(this)
        deck = DeckStore(dir = filesDir, starter = { Assets.starterFor(this) })
        speaker = Speaker(this)
        scope.launch { deck.load() }
        // The voice follows the board: change the board's language and the
        // next word is spoken in it.
        scope.launch {
            deck.deck.filterNotNull().map { it.language }.distinctUntilChanged().collect {
                speaker.use(BoardLanguage.of(it), TalkSettings.voice)
            }
        }
    }
}
