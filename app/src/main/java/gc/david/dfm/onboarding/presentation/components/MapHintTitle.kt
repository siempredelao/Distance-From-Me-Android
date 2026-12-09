/*
 * Copyright (c) 2026 David Aguiar Gonzalez
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package gc.david.dfm.onboarding.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gc.david.dfm.R

/**
 * What to do next on the map, as the title of the top bar. The bar's gradient is dark, so the text is white.
 */
@Composable
fun MapHintTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White,
        // A long hint, as in German, gets smaller before it gets cut: what it says to do comes last
        autoSize = TextAutoSize.StepBased(minFontSize = MIN_FONT_SIZE, maxFontSize = MAX_FONT_SIZE),
        maxLines = MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

/**
 * Closes a hint that the user has no need of any more, as an action of the top bar.
 */
@Composable
fun MapHintCloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = stringResource(R.string.map_hint_close),
            tint = Color.White
        )
    }
}

// The bar is 64 dp tall, which holds three lines of text this size
private const val MAX_LINES = 3
private val MIN_FONT_SIZE = 11.sp

// The size of the body text, which a hint that fits uses
private val MAX_FONT_SIZE = 14.sp

@Preview
@Composable
private fun MapHintTitlePreview() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(Color.Black)
            .padding(horizontal = 16.dp)
    ) {
        MapHintTitle(text = stringResource(R.string.map_hint_open_details), modifier = Modifier.weight(1f))
        MapHintCloseButton(onClick = {})
    }
}

@Preview
@Composable
private fun MapHintTitleWithoutButtonPreview() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(Color.Black)
            .padding(horizontal = 16.dp)
    ) {
        MapHintTitle(text = stringResource(R.string.map_hint_waiting_for_location), modifier = Modifier.weight(1f))
    }
}
