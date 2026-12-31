package io.github.man0s.kaimaki.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.ui.common.ltr
import io.github.man0s.kaimaki.ui.common.ratio
import io.github.man0s.kaimaki.ui.common.text

/**
 * How the recommended amount is worked out, and whether yours is close.
 * @param coffee Grams
 * @param out What is in the cup now
 * @param onReset Goes back to the usual amount. Null when it is already there.
 */
@Composable
fun Recommended(coffee: Double, out: Double, unit: String, range: kotlin.Pair<Double, Double>, onReset: (() -> Unit)?) {
    val from = round(coffee * range.first, 1.0)
    val to = round(coffee * range.second, 1.0)
    val formula = "${round(coffee, 0.1).text} g × ${range.first.text}–${range.second.text} = ${from.text}–${to.text} $unit"
    val colors = MaterialTheme.colorScheme
    TextButton(onClick = { onReset?.invoke() }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = onReset != null) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(colors.onSurface, fontWeight = FontWeight.Bold)) { append(ratio(out / coffee)) }
                append("  ${stringResource(R.string.freddo_recommended)}: ${ltr(formula)}")
            },
            color = if (out < from || out > to) colors.primary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            textDecoration = if (onReset != null) TextDecoration.Underline else null
        )
    }
}
