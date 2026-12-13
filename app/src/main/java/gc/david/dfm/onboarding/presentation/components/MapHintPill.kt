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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gc.david.dfm.R

/**
 * What to do next on the map, in a dark pill that holds the text and its close button together, for the top bar.
 * Without [onClose] there is no close button. The bar's gradient is dark too, so the pill is darker still and the
 * text is white.
 */
@Composable
fun MapHintPill(
    text: String,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(Color.Black.copy(alpha = BACKGROUND_ALPHA), RoundedCornerShape(percent = 50))
            // As tall as the close button, also without it, and clear of the bar's edges. The limit makes the text
            // shrink to fit, rather than grow the pill
            .heightIn(min = 48.dp, max = 56.dp)
    ) {
        Text(
            text = text,
            // The line height follows the font size, or three lines would not fit once the text is smaller
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = LINE_HEIGHT),
            color = Color.White,
            // A long hint, as in German, gets smaller before it gets cut: what it says to do comes last
            autoSize = TextAutoSize.StepBased(minFontSize = MIN_FONT_SIZE, maxFontSize = MAX_FONT_SIZE),
            maxLines = MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                // The close button has its own space at the end
                .padding(start = 16.dp, end = if (onClose == null) 16.dp else 0.dp, top = 4.dp, bottom = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (onClose != null) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.map_hint_close),
                    tint = Color.White
                )
            }
        }
    }
}

// The bar's gradient is already dark, so the pill needs to be dark enough to show against it
private const val BACKGROUND_ALPHA = 0.6f

// Up to three lines of text, in a bar that is 64 dp tall
private const val MAX_LINES = 3
private val MIN_FONT_SIZE = 11.sp

// The size of the body text, which a hint that fits uses
private val MAX_FONT_SIZE = 14.sp
private val LINE_HEIGHT = 1.3.em

@Preview
@Composable
private fun MapHintPillPreview() {
    MapHintPill(text = stringResource(R.string.map_hint_open_details), onClose = {})
}

@Preview
@Composable
private fun MapHintPillWithoutButtonPreview() {
    MapHintPill(text = stringResource(R.string.map_hint_waiting_for_location), onClose = null)
}
