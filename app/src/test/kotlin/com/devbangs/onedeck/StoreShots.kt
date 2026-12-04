package com.devbangs.onedeck

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devbangs.onedeck.deck.Assets
import com.devbangs.onedeck.deck.Deck
import com.devbangs.onedeck.ui.talk.CellTile
import com.devbangs.onedeck.ui.theme.OneDeckTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/*
 * The Google Play screenshots and feature graphic, rendered from the app
 * itself in every board language, so the listing always shows the board as it
 * is. Not part of the normal test run; see app/build.gradle.kts:
 *
 *     ./gradlew :app:testDebugUnitTest -Pshots
 *
 * Phones are 360x640dp at xxhdpi: 1080x1920, the size Play asks for, and the
 * narrowest common phone, so the shots double as a check that seven rows fit.
 */

private val out: File get() = File(System.getProperty("shots.dir") ?: error("run with -Pshots"))

private fun save(bitmap: Bitmap, locale: String, path: String) {
    val file = File(out, "$locale/images/$path")
    file.parentFile!!.mkdirs()
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

private const val PHONE = "w360dp-h640dp-xxhdpi"
private const val PHONE_DARK = "w360dp-h640dp-night-xxhdpi"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class StoreShots {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = compose.activity.application as OneDeckApplication
    private val deck: Deck get() = app.deck.deck.value!!

    private fun label(id: String) = deck.boards.flatMap { it.cells }.first { it.id == id }.labelIn(deck.language)
    private fun string(res: Int) = compose.activity.getString(res)
    private fun tap(id: String) = compose.onNodeWithText(label(id)).performClick()

    private fun settle() {
        compose.waitUntil(10_000) { app.deck.deck.value != null }
        // Pictures decode off the main thread.
        repeat(6) {
            Thread.sleep(200)
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
        }
    }

    private fun shot(locale: String, path: String) {
        settle()
        save(compose.onRoot().captureToImage().asAndroidBitmap(), locale, path)
    }

    /** A sentence on the core board, a folder, the editor and the voice settings. */
    private fun phone(locale: String) {
        settle()
        compose.onNodeWithText(string(R.string.talk_tip_ok)).performClick()
        tap("i")
        tap("want")
        tap("folder-food")
        settle()
        tap("apple")
        shot(locale, "phoneScreenshots/1.png")
        tap("folder-food")
        shot(locale, "phoneScreenshots/2.png")
        compose.onNodeWithContentDescription(string(R.string.talk_home)).performClick()
        compose.onNodeWithContentDescription(string(R.string.talk_hold_to_edit))
            .performSemanticsAction(SemanticsActions.OnLongClick)
        settle()
        tap("eat")
        shot(locale, "phoneScreenshots/4.png")
        compose.onNodeWithContentDescription(string(R.string.common_cancel)).performClick()
        compose.onNodeWithContentDescription(string(R.string.settings_title)).performClick()
        shot(locale, "phoneScreenshots/5.png")
    }

    /** The dark theme, part way through a sentence. */
    private fun dark(locale: String) {
        settle()
        compose.onNodeWithText(string(R.string.talk_tip_ok)).performClick()
        tap("i")
        tap("like")
        tap("folder-animals")
        shot(locale, "phoneScreenshots/3.png")
    }

    @Test @Config(qualifiers = "en-rUS-$PHONE") fun phoneEnglish() = phone("en-US")
    @Test @Config(qualifiers = "es-rES-$PHONE") fun phoneSpanish() = phone("es-ES")
    @Test @Config(qualifiers = "fr-rFR-$PHONE") fun phoneFrench() = phone("fr-FR")
    @Test @Config(qualifiers = "pt-rBR-$PHONE") fun phonePortuguese() = phone("pt-BR")

    @Test @Config(qualifiers = "en-rUS-$PHONE_DARK") fun darkEnglish() = dark("en-US")
    @Test @Config(qualifiers = "es-rES-$PHONE_DARK") fun darkSpanish() = dark("es-ES")
    @Test @Config(qualifiers = "fr-rFR-$PHONE_DARK") fun darkFrench() = dark("fr-FR")
    @Test @Config(qualifiers = "pt-rBR-$PHONE_DARK") fun darkPortuguese() = dark("pt-BR")

    /** A 10-inch tablet in landscape; Play shows the phone shots to other locales. */
    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-land-xhdpi")
    fun tablet() {
        settle()
        compose.onNodeWithText(string(R.string.talk_tip_ok)).performClick()
        tap("i")
        tap("want")
        tap("help")
        shot("en-US", "tenInchScreenshots/1.png")
    }
}

/**
 * The 1024x500 banner at the top of the listing: the icon and what the app
 * does on the left, a few real cells from the board on the right.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class StoreShotsGraphic {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val icon: Bitmap = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "art/play/play_icon_512.png") }
        .first(File::isFile)
        .let { BitmapFactory.decodeFile(it.path) }

    private fun banner(locale: String, line: String, more: String) {
        val deck = Assets.starterFor(compose.activity)
        val cells = listOf("i", "want", "more", "eat", "play", "help")
            .map { id -> deck.boards.flatMap { it.cells }.first { it.id == id } }
        compose.setContent {
            OneDeckTheme(darkTheme = false) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF03106B), Color(0xFF0B3BD8))))
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Image(
                            bitmap = icon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "OneDeck",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(line, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Spacer(Modifier.height(2.dp))
                        Text(more, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        cells.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { cell ->
                                    Box(Modifier.width(66.dp).height(92.dp)) {
                                        CellTile(cell = cell, language = deck.language, modifier = Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        repeat(6) {
            Thread.sleep(200)
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
        }
        save(compose.onRoot().captureToImage().asAndroidBitmap(), locale, "featureGraphic.png")
    }

    @Test @Config(qualifiers = "en-rUS-w512dp-h250dp-land-xhdpi")
    fun english() = banner("en-US", "Tap pictures to talk.", "Free and offline.\nNo ads, no account.")

    @Test @Config(qualifiers = "es-rES-w512dp-h250dp-land-xhdpi")
    fun spanish() = banner("es-ES", "Toca imágenes y habla.", "Gratis y sin conexión.\nSin anuncios ni cuentas.")

    @Test @Config(qualifiers = "fr-rFR-w512dp-h250dp-land-xhdpi")
    fun french() = banner("fr-FR", "Des images pour parler.", "Gratuit et hors ligne.\nSans pub, sans compte.")

    @Test @Config(qualifiers = "pt-rBR-w512dp-h250dp-land-xhdpi")
    fun portuguese() = banner("pt-BR", "Toque e fale.", "Grátis e offline.\nSem anúncios, sem conta.")
}
