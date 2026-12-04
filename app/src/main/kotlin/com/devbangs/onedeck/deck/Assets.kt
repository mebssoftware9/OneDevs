package com.devbangs.onedeck.deck

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The parts of a deck that ship inside the app. */
object Assets {

    fun starter(context: Context): Deck = parseDeck(
        context.assets.open("vocabulary/starter.json").bufferedReader().use { it.readText() },
    )

    /**
     * The starter, in the language closest to the phone's: the one Android
     * resolved for this app's resources, so the board starts in the same
     * language as the menus around it.
     */
    fun starterFor(context: Context, locale: Locale = context.resources.configuration.locales[0]): Deck =
        starter(context).withLanguage(BoardLanguage.closestTo(locale))

    suspend fun symbolIndex(context: Context): SymbolIndex = withContext(Dispatchers.IO) {
        val entries = SymbolIndex.parse(
            context.assets.open("symbols/index.json").bufferedReader().use { it.readText() },
        )
        SymbolIndex(entries, SymbolIndex.aliasesFrom(starter(context)))
    }
}

/**
 * Photos people add to cells: their own family, their own cup, the bus they
 * actually take. These matter more than any symbol, so they are kept small
 * enough to be quick and backed up, and large enough to stay recognisable.
 */
object Photos {

    /** The longest side kept. A cell is drawn at well under this on any screen. */
    private const val SIDE = 480

    /**
     * Copies the picture at [uri] into [into], cropped to a centred square, and
     * returns its file name, or null if it could not be read.
     */
    suspend fun import(context: Context, uri: Uri, into: File): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decode(context, uri) ?: return@runCatching null
            val square = centreSquare(bitmap)
            into.mkdirs()
            val name = newId("photo") + ".webp"
            FileOutputStream(File(into, name)).use { out ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                square.compress(format, 85, out)
            }
            name
        }.getOrNull()
    }

    private fun decode(context: Context, uri: Uri): Bitmap? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder turns the photo the right way up from its EXIF data,
            // and scales while decoding so a 48-megapixel photo never sits in
            // memory whole.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = SIDE.toFloat() / min(info.size.width, info.size.height)
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIDE) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }

    private fun centreSquare(bitmap: Bitmap): Bitmap {
        val side = min(bitmap.width, bitmap.height)
        val cropped = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        return if (side > SIDE) cropped.scale(SIDE, SIDE) else cropped
    }
}
