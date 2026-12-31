package io.github.man0s.kaimaki.ui.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Flag
import io.github.man0s.kaimaki.domain.Verdict
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.component.Checks
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.Pair
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.Scale
import io.github.man0s.kaimaki.ui.component.Sheet
import io.github.man0s.kaimaki.ui.component.StepperCard
import io.github.man0s.kaimaki.ui.component.TasteMap
import io.github.man0s.kaimaki.ui.component.Title

/** Shows itself while [reviewer] has something to taste. */
@Composable
fun ReviewSheet(reviewer: Reviewer) {
    val review by reviewer.review.collectAsStateWithLifecycle()
    review?.let { ReviewSheet(it, reviewer::change, reviewer::save, reviewer::use, reviewer::close) }
}

@Composable
private fun ReviewSheet(
    review: Review,
    onChange: (Review.() -> Review) -> Unit,
    onSave: () -> Unit,
    onUse: () -> Unit,
    onClose: () -> Unit
) {
    Sheet(onClose) {
        if (review.advice != null) {
            AdviceView(review.advice)
            MainButton(
                stringResource(if (review.good && review.drink == null) R.string.beans_save_best else R.string.review_use),
                onUse,
                Modifier.fillMaxWidth()
            )
            QuietButton(stringResource(if (review.good) R.string.close else R.string.review_keep), onClose, Modifier.fillMaxWidth())
        } else {
            Questions(review, onChange)
            MainButton(stringResource(if (review.tasted) R.string.review_advise else R.string.review_save), onSave, Modifier.fillMaxWidth())
            QuietButton(
                stringResource(
                    if (review.saved != null) {
                        R.string.close
                    } else {
                        R.string.review_discard
                    }
                ),
                onClose,
                Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun Questions(review: Review, onChange: (Review.() -> Review) -> Unit) {
    Title(stringResource(R.string.review_title))
    if (review.drink == null) Muted(stringResource(R.string.review_hint))
    TasteMap(review.taste, { onChange { copy(taste = it) } })
    var unsure by rememberSaveable { mutableStateOf(false) }
    Column {
        QuietButton(stringResource(R.string.review_unsure), {
            unsure = !unsure
        }, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary)
        AnimatedVisibility(unsure) { Text(stringResource(R.string.review_tell), textAlign = TextAlign.Center) }
    }
    Checks(
        Flag.entries.map {
            it to stringResource(it.label)
        },
        review.flags,
        { onChange { copy(flags = it) } },
        stringResource(R.string.review_more)
    )
    if (review.trying != null) {
        Choice(
            Verdict.entries.map { it to stringResource(it.label) },
            review.verdict,
            { onChange { copy(verdict = it) } },
            title = "${stringResource(review.trying.lever.label)}: ${stringResource(R.string.review_helped)}"
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Pair(
            { StepperCard(stringResource(R.string.time), review.time, Scale(1.0, 1.0, 180.0, "s"), { onChange { copy(time = it) } }, it) },
            {
                StepperCard(stringResource(R.string.espresso_out), review.out, Scale(0.5, 1.0, 200.0, "g"), {
                    onChange { copy(out = it) }
                }, it)
            }
        )
    }
}
