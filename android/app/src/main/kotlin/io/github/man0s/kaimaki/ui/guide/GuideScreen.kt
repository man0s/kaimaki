package io.github.man0s.kaimaki.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.PenIcon
import io.github.man0s.kaimaki.ui.component.PenIcons
import io.github.man0s.kaimaki.ui.component.Title
import io.github.man0s.kaimaki.ui.component.cardFrame
import io.github.man0s.kaimaki.ui.theme.card

/** Things to play with, each one about a part of making coffee */
@Composable
fun GuideScreen(contentPadding: PaddingValues, onOpenCups: () -> Unit, onOpenSenses: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        fun part(key: String, content: @Composable () -> Unit) = item(key) {
            Column(
                Modifier.fillMaxWidth().wrapContentWidth().widthIn(
                    max = 560.dp
                ).fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                Arrangement.spacedBy(14.dp)
            ) { content() }
        }
        part("cup") {
            Title(stringResource(R.string.guide_title))
            CupToy()
        }
        part("train") {
            Heading(R.string.guide_train)
            Text(stringResource(R.string.guide_train_text))
            LinkCard(R.string.guide_cups, R.string.guide_cups_text, onOpenCups)
            LinkCard(R.string.guide_taste, R.string.guide_taste_text, onOpenSenses)
        }
        part("puck") {
            Heading(R.string.guide_puck)
            PuckToy()
            Text(stringResource(R.string.guide_puck1))
            Text(stringResource(R.string.guide_puck2))
        }
        part("grind") {
            Heading(R.string.guide_grind)
            GrindToy()
            Text(stringResource(R.string.guide_grind_text))
        }
        part("stop") {
            Heading(R.string.guide_stop)
            StopToy()
            Text(stringResource(R.string.guide_stop_text))
        }
        part("grams") {
            Heading(R.string.guide_grams)
            GlassToy()
            Text(stringResource(R.string.guide_grams_text))
        }
        part("roast") {
            Heading(R.string.guide_roast)
            BeanToy()
            Text(stringResource(R.string.guide_roast_text))
            Muted(stringResource(R.string.guide_models), Modifier.padding(top = 20.dp))
        }
    }
}

@Composable
private fun Heading(text: Int) =
    Text(stringResource(text), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)

@Composable
private fun LinkCard(title: Int, text: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().cardFrame().background(
            MaterialTheme.colorScheme.card
        ).clickable(role = Role.Button, onClick = onClick).padding(18.dp, 14.dp, 12.dp, 14.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Muted(stringResource(text))
        }
        PenIcon(size = 22.dp, draw = PenIcons.forward())
    }
}
