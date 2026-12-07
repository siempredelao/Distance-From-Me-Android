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

package gc.david.dfm.elevation.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gc.david.dfm.elevation.R
import gc.david.dfm.elevation.presentation.model.ElevationUiModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
fun ElevationChart(
    isVisible: Boolean,
    elevationData: ElevationUiModel?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The data goes away together with the chart, so the exit animation shows the last profile instead of an empty one
    var lastElevationData by remember { mutableStateOf(elevationData) }
    if (elevationData != null) lastElevationData = elevationData

    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically(expandFrom = Alignment.Top),
        exit = shrinkVertically(shrinkTowards = Alignment.Top),
        modifier = modifier
    ) {
        lastElevationData?.let { data ->
            ElevationProfile(
                elevation = data,
                onClose = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .padding(2.dp)
            )
        }
    }
}

@Composable
private fun ElevationProfile(
    elevation: ElevationUiModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(ChartBackground)
            .padding(2.dp)
    ) {
        ProfileLine(elevation = elevation, modifier = Modifier.fillMaxSize())
        Text(
            text = stringResource(R.string.elevation_chart_title, elevation.altitudeUnit),
            style = TitleStyle,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        // The icon is 25dp, but the button has the 48dp that Material asks for, with the icon in its corner
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.TopEnd
        ) {
            Image(
                painter = painterResource(R.drawable.ic_crop_white_24dp),
                contentDescription = stringResource(R.string.elevation_chart_close),
                modifier = Modifier.size(25.dp)
            )
        }
    }
}

/**
 * The profile as a line over the horizontal lines of its axis, labelled on the left, below the title. Like the chart
 * it replaces, it has no labels for the distance: the samples are evenly spread along the path.
 */
@Composable
private fun ProfileLine(elevation: ElevationUiModel, modifier: Modifier = Modifier) {
    val elevations = elevation.elevationList
    val locale = LocalConfiguration.current.locales[0]
    val textMeasurer = rememberTextMeasurer()
    // The line is only a drawing, so a screen reader gets its lowest and highest point instead
    val description = ElevationRange.of(elevation.lowest, elevation.highest, locale)?.let {
        stringResource(R.string.elevation_chart_description, it.lowest, it.highest, elevation.altitudeUnit)
    }

    Spacer(
        modifier = modifier.semantics { description?.let { contentDescription = it } }.drawWithCache {
            val titleHeight = textMeasurer.measure("0", TitleStyle).size.height
            val labelHeight = textMeasurer.measure("0", LabelStyle).size.height
            val top = titleHeight.toFloat()
            // The lowest label is centred on the bottom line, so half of it hangs below
            val bottom = size.height - labelHeight / 2f
            // As many lines as fit without their labels overlapping
            val maxTicks = ((bottom - top) / labelHeight).toInt().plus(1).coerceIn(2, 5)

            val axis = ElevationAxis.of(elevations, maxTicks)
            val labels = axis.labels(locale).map { textMeasurer.measure(it, LabelStyle) }
            val left = labels.maxOf { it.size.width } + 4.dp.toPx()
            val right = size.width
            fun yOf(elevation: Double): Float =
                bottom - ((elevation - axis.min) / (axis.max - axis.min)).toFloat() * (bottom - top)

            val lineWidth = 2.5.dp.toPx()
            val path = Path()
            val stepWidth = (right - left) / (elevations.size - 1).coerceAtLeast(1)
            elevations.forEachIndexed { index, elevation ->
                val x = left + index * stepWidth
                if (index == 0) path.moveTo(x, yOf(elevation)) else path.lineTo(x, yOf(elevation))
            }

            onDrawBehind {
                axis.ticks.zip(labels).forEach { (tick, label) ->
                    val y = yOf(tick)
                    drawLine(GridColor, Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
                    drawText(label, topLeft = Offset(left - 4.dp.toPx() - label.size.width, y - label.size.height / 2f))
                }
                val axisWidth = 2.dp.toPx()
                drawLine(Color.White, Offset(left, top), Offset(left, bottom), strokeWidth = axisWidth)
                drawLine(Color.White, Offset(left, bottom), Offset(right, bottom), strokeWidth = axisWidth)

                if (elevations.size == 1) {
                    drawCircle(LineColor, radius = lineWidth, center = Offset((left + right) / 2, yOf(elevations.single())))
                } else {
                    drawPath(path, LineColor, style = Stroke(width = lineWidth, join = StrokeJoin.Round))
                }
            }
        }
    )
}

private val ChartBackground = Color(0x66191919)
private val LineColor = Color(0xFF00FA9A)
private val GridColor = Color.White.copy(alpha = 0.6f)
private val TitleStyle = TextStyle(color = Color.White, fontSize = 15.sp)
private val LabelStyle = TextStyle(color = Color.White, fontSize = 15.sp)

@Preview(name = "Steep, metres", widthDp = 411)
@Composable
private fun ElevationChartSteepPreview() {
    OnMap { ElevationChart(isVisible = true, elevationData = previewProfile(STEEP_PROFILE, "m"), onClose = {}) }
}

@Preview(name = "Steep, feet", widthDp = 411)
@Composable
private fun ElevationChartFeetPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(STEEP_PROFILE.map { it * FEET_PER_METRE }, "ft"),
            onClose = {}
        )
    }
}

@Preview(name = "Near-flat", widthDp = 411)
@Composable
private fun ElevationChartNearFlatPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(List(40) { 3.0 + (it % 7) * 0.4 }, "m"),
            onClose = {}
        )
    }
}

@Preview(name = "Without slope", widthDp = 411)
@Composable
private fun ElevationChartConstantPreview() {
    OnMap { ElevationChart(isVisible = true, elevationData = previewProfile(List(40) { 12.0 }, "m"), onClose = {}) }
}

@Preview(name = "Below sea level, narrow", widthDp = 320)
@Composable
private fun ElevationChartBelowSeaLevelPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(STEEP_PROFILE.map { -it - 20 }, "m"),
            onClose = {}
        )
    }
}

/**
 * The chart is drawn over the map, so the previews put it on a colour like the map's. Clear of the system bars too, for
 * when a preview runs on a device.
 */
@Composable
private fun OnMap(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .background(Color(0xFF2E4A7D))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(bottom = 16.dp)
    ) {
        content()
    }
}

private fun previewProfile(elevations: List<Double>, altitudeUnit: String) =
    ElevationUiModel(elevationList = elevations.toImmutableList(), altitudeUnit = altitudeUnit)

private const val FEET_PER_METRE = 3.28084

// Metres: every other point of the Play Store profile, from Las Palmas de Gran Canaria to Santa María de Guía
// (SRTM, public domain), as in the screenshots build's CannedElevation
private val STEEP_PROFILE = listOf(
    74, 76, 66, 27, 63, 41, 84, 68, 9, 64, 205, 193, 179, 60, 157, 216, 165, 199, 179, 200,
    231, 224, 213, 180, 152, 158, 194, 209, 143, 217, 192, 181, 101, 109, 182, 131, 173, 171, 215, 88,
    205, 166, 102, 309, 377, 286, 253, 296, 230, 203,
).map(Int::toDouble)
