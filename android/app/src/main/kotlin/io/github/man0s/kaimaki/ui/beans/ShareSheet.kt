package io.github.man0s.kaimaki.ui.beans

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Shared
import io.github.man0s.kaimaki.domain.toLink
import io.github.man0s.kaimaki.ui.common.fullName
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.Sheet
import io.github.man0s.kaimaki.ui.component.Title
import kotlin.math.ceil

@Composable
private fun recipeWords(recipe: Recipe, time: Double?) = if (time == null) {
    stringResource(R.string.share_recipe, recipe.dose.text, recipe.out.text)
} else {
    stringResource(R.string.share_recipe_time, recipe.dose.text, recipe.out.text, time.text)
}

/** A recipe as a code to scan, and as a link */
@Composable
fun ShareSheet(shared: Shared, onClose: () -> Unit) {
    val link = remember(shared) { toLink(shared) }
    val context = LocalContext.current
    Sheet(onClose) {
        Title(stringResource(R.string.share_title))
        Text("${shared.name}: ${recipeWords(shared.recipe, shared.time)}")
        Code(link)
        Muted(stringResource(R.string.share_scan))
        SelectionContainer {
            Text(
                link,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        MainButton(stringResource(R.string.share_send), { context.send(shared.name, link) }, Modifier.fillMaxWidth())
        QuietButton(stringResource(R.string.close), onClose, Modifier.fillMaxWidth())
    }
}

private fun Context.send(name: String, link: String) {
    val intent = Intent(
        Intent.ACTION_SEND
    ).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link).putExtra(Intent.EXTRA_TITLE, "Kaimaki: $name")
    startActivity(Intent.createChooser(intent, null))
}

/** Always dark on white, or cameras would not read it. */
@Composable
private fun ColumnScope.Code(text: String) {
    val matrix = remember(text) { Encoder.encode(text, ErrorCorrectionLevel.L).matrix }
    val label = stringResource(R.string.share_code)
    Canvas(
        Modifier.align(Alignment.CenterHorizontally).widthIn(max = 272.dp).fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium)
            .background(Color.White).semantics { contentDescription = label }
    ) {
        val border = 3
        val step = size.width / (matrix.width + 2 * border)
        // Slightly larger than its place, so there are no hairlines in between
        val dot = Size(ceil(step), ceil(step))
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y].toInt() == 1) drawRect(Color(0xFF0B1B20), Offset((x + border) * step, (y + border) * step), dot)
            }
        }
    }
}

/** Someone shared a recipe. @param shared Null when the link does not work */
@Composable
fun ReceivedSheet(shared: Shared?, onAdd: () -> Unit, onClose: () -> Unit) {
    val wide = Modifier.fillMaxWidth()
    Sheet(onClose) {
        if (shared == null) {
            Title(stringResource(R.string.share_broken))
            Text(stringResource(R.string.share_broken_text))
            MainButton(stringResource(R.string.close), onClose, wide)
            return@Sheet
        }
        Muted(stringResource(R.string.share_received))
        Title(shared.name)
        Text("${stringResource(shared.roast.fullName)}. ${recipeWords(shared.recipe, shared.time)}")
        shared.recipe.grind?.let {
            Muted(
                stringResource(
                    R.string.share_theirs,
                    it.text + if (shared.grinder.isEmpty()) "" else " (${shared.grinder})"
                )
            )
        }
        MainButton(stringResource(R.string.share_add), onAdd, wide)
        QuietButton(stringResource(R.string.share_no), onClose, wide)
    }
}
