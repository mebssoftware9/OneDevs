package com.devbangs.onedeck.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.devbangs.onedeck.deck.WordClass
import com.devbangs.onedeck.ui.theme.WordPalette
import com.devbangs.onedeck.ui.theme.WordTone
import com.devbangs.onedeck.ui.theme.oneDeckColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun WordPalette.of(wordClass: WordClass): WordTone = when (wordClass) {
    WordClass.People -> people
    WordClass.Action -> action
    WordClass.Describe -> describe
    WordClass.Thing -> thing
    WordClass.Social -> social
    WordClass.Question -> question
    WordClass.Negate -> negate
    WordClass.Little -> little
    WordClass.Folder -> folder
}

val CardShape = RoundedCornerShape(20.dp)
val CellShape = RoundedCornerShape(14.dp)

/**
 * A folder, drawn as one: a cell with a tab along its top edge, at the start
 * of the reading direction. The shape says "this opens something" to a child
 * who cannot read the label, which a colour alone does not.
 */
class FolderShape(private val radius: Dp = 14.dp, private val tab: Dp = 8.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        val t = with(density) { tab.toPx() }
        val tabWidth = size.width * 0.46f
        val start = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - tabWidth
        val path = Path().apply {
            addRoundRect(RoundRect(0f, t, size.width, size.height, CornerRadius(r)))
            // Overlaps the body by a corner's depth, so the two read as one shape.
            addRoundRect(RoundRect(start, 0f, start + tabWidth, t + r, CornerRadius(r * 0.6f)))
        }
        return Outline.Generic(path)
    }
}

/**
 * Decoded pictures, kept while the app runs. A board redraws its cells every
 * time it is opened, and decoding the same forty images again each time is
 * the difference between a board that appears and one that fills in.
 */
private val pictures = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

private fun decodePicture(context: Context, key: String): ImageBitmap? = runCatching {
    val bitmap = if (key.startsWith("p:")) {
        BitmapFactory.decodeFile(File(File(context.filesDir, "photos"), key.removePrefix("p:")).path)
    } else {
        context.assets.open("symbols/${key.removePrefix("s:")}.webp").use(BitmapFactory::decodeStream)
    }
    bitmap?.asImageBitmap()
}.getOrNull()

/** A cell's picture: its photo if it has one, else its symbol, else nothing. */
@Composable
fun CellPicture(symbol: String?, photo: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val key = photo?.let { "p:$it" } ?: symbol?.let { "s:$it" }
    val image by produceState(key?.let { pictures.get(it) }, key) {
        if (value == null && key != null) {
            value = withContext(Dispatchers.IO) { decodePicture(context, key) }?.also { pictures.put(key, it) }
        }
    }
    val shown = image
    if (shown == null) {
        Spacer(modifier)
    } else {
        Image(
            bitmap = shown,
            contentDescription = null,
            contentScale = if (photo != null) ContentScale.Crop else ContentScale.Fit,
            modifier = if (photo != null) modifier.clip(RoundedCornerShape(10.dp)) else modifier,
        )
    }
}

/** A round control on the page or in a card: a glyph on a filled disc. */
@Composable
fun RoundButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    fill: Color = oneDeckColors.card,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 48.dp,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .combinedClickable(
                onClickLabel = description,
                role = Role.Button,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
    ) {
        Icon(painterResource(icon), contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.44f))
    }
}

/** A pill-shaped action with a glyph and words: Save, Done, Find a symbol. */
@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    fill: Color = oneDeckColors.brandTint,
    ink: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = ink.copy(alpha = if (enabled) 1f else 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
