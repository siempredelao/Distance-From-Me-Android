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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import gc.david.dfm.elevation.presentation.model.LineOfSightUiModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

@Composable
fun ElevationChart(
    isVisible: Boolean,
    elevationData: ElevationUiModel?,
    onClose: () -> Unit,
    onLineOfSightToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The data goes away together with the chart, and the chart that goes away keeps showing its last profile
    AnimatedContent(
        targetState = elevationData.takeIf { isVisible },
        // Only opening and closing animate: a new profile while the chart is open replaces the old one at once
        contentKey = { it != null },
        transitionSpec = {
            expandVertically(expandFrom = Alignment.Top) togetherWith
                shrinkVertically(shrinkTowards = Alignment.Top) using null
        },
        modifier = modifier,
        label = "ElevationChart"
    ) { shownData ->
        shownData?.let { data ->
            ElevationProfile(
                elevation = data,
                onClose = onClose,
                onLineOfSightToggle = onLineOfSightToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    // A path with a line of sight has a switch for it, which is clear of the labels of the axis, and
                    // the lines that tell the result: all take room from the profile, shown or not
                    .height(HEIGHT + STATUS_LINE_HEIGHT * (data.lineOfSight?.statusLineCount() ?: 0))
                    .padding(2.dp)
            )
        }
    }
}

@Composable
private fun ElevationProfile(
    elevation: ElevationUiModel,
    onClose: () -> Unit,
    onLineOfSightToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(ChartBackground)
            .padding(2.dp)
    ) {
        val statusLines = elevation.shownLineOfSight?.statusLines()
        ProfileLine(
            elevation = elevation,
            lineOfSightText = statusLines?.joinToString(". ") { it.text },
            modifier = Modifier.fillMaxSize()
        )
        Column(modifier = Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.elevation_chart_title, elevation.altitudeUnit),
                style = TitleStyle
            )
            if (statusLines != null) {
                // The description of the profile tells it already, so a screen reader doesn't read it twice
                Column(
                    // The map under the chart can be any colour, so the text has its own dark background
                    modifier = Modifier
                        .background(StatusBackground, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp)
                        .clearAndSetSemantics { },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    statusLines.forEach { Text(text = it.text, style = TitleStyle.copy(color = it.color)) }
                }
            }
        }
        // Only a path with a line of sight to show has the switch to show it
        if (elevation.lineOfSight != null) {
            LineOfSightSwitch(
                isOn = elevation.isLineOfSightShown,
                color = elevation.lineOfSight.color(),
                onToggle = onLineOfSightToggle,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }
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

/** Like the button that closes the chart, 48dp with its icon in the corner, for the line of sight. */
@Composable
private fun LineOfSightSwitch(isOn: Boolean, color: Color, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .toggleable(value = isOn, role = Role.Switch, onValueChange = { onToggle() }),
        contentAlignment = Alignment.TopStart
    ) {
        Icon(
            imageVector = if (isOn) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            contentDescription = stringResource(R.string.elevation_line_of_sight_switch),
            tint = if (isOn) color else Color.White.copy(alpha = SWITCH_OFF_ALPHA),
            modifier = Modifier.size(25.dp)
        )
    }
}

/**
 * The profile as a line over the horizontal lines of its axis, labelled on the left, below the title. Like the chart
 * it replaces, it has no labels for the distance: the samples are evenly spread along the path.
 */
@Composable
private fun ProfileLine(elevation: ElevationUiModel, lineOfSightText: String?, modifier: Modifier = Modifier) {
    val elevations = elevation.elevationList
    val lineOfSight = elevation.shownLineOfSight
    val locale = LocalConfiguration.current.locales[0]
    val textMeasurer = rememberTextMeasurer()
    // The line is only a drawing, so a screen reader gets its lowest and highest point instead
    val description = ElevationRange.of(elevation.lowest, elevation.highest, locale)?.let {
        stringResource(R.string.elevation_chart_description, it.lowest, it.highest, elevation.altitudeUnit)
    }?.let { range -> lineOfSightText?.let { "$range. $it" } ?: range }

    Spacer(
        modifier = modifier.semantics { description?.let { contentDescription = it } }.drawWithCache {
            val titleHeight = textMeasurer.measure("0", TitleStyle).size.height
            val labelHeight = textMeasurer.measure("0", LabelStyle).size.height
            // A path with a line of sight has its status under the title, in as many lines as it needs, even when empty
            val top = (1 + (elevation.lineOfSight?.statusLineCount() ?: 0)) * titleHeight.toFloat()
            // The lowest label is centred on the bottom line, so half of it hangs below
            val bottom = size.height - labelHeight / 2f
            // As many lines as fit without their labels overlapping
            val maxTicks = ((bottom - top) / labelHeight).toInt().plus(1).coerceIn(2, 5)

            // The axis has to fit the line of sight too, which can go above the highest point or below the lowest
            val axis = ElevationAxis.of(elevation.plottedValues, maxTicks)
            val labels = axis.labels(locale).map { textMeasurer.measure(it, LabelStyle) }
            val left = labels.maxOf { it.size.width } + 4.dp.toPx()
            val right = size.width
            fun yOf(elevation: Double): Float =
                bottom - ((elevation - axis.min) / (axis.max - axis.min)).toFloat() * (bottom - top)

            val lineWidth = 2.5.dp.toPx()
            val path = Path()
            val stepWidth = (right - left) / (elevations.size - 1).coerceAtLeast(1)
            // A position is a number of samples along the profile, which can fall between two of them
            fun xOf(position: Double): Float = left + position.toFloat() * stepWidth
            elevations.forEachIndexed { index, elevation ->
                val x = xOf(index.toDouble())
                if (index == 0) path.moveTo(x, yOf(elevation)) else path.lineTo(x, yOf(elevation))
            }
            // The line of sight in the two colours that tell what is seen: up to where it goes under the terrain,
            // and from there
            val sightPaths = lineOfSight?.let { sight ->
                fun sightPath(from: Double, to: Double) = Path().apply {
                    moveTo(xOf(from), yOf(sight.sightLine.valueAt(from)))
                    for (index in floor(from).toInt() + 1 until ceil(to).toInt()) {
                        lineTo(xOf(index.toDouble()), yOf(sight.sightLine[index]))
                    }
                    lineTo(xOf(to), yOf(sight.sightLine.valueAt(to)))
                }
                val last = sight.sightLine.lastIndex.toDouble()
                when (sight) {
                    is LineOfSightUiModel.Clear -> listOf(sightPath(0.0, last) to ClearSightColor)
                    is LineOfSightUiModel.Blocked -> listOf(
                        sightPath(0.0, sight.blockedIndex) to ClearSightColor,
                        sightPath(sight.blockedIndex, last) to BlockedSightColor
                    )
                }
            }.orEmpty()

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

                // The map under the chart can be any colour, so what is drawn over it has a dark halo
                val dash = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH_GAP.toPx()))
                sightPaths.forEach { (sightPath, _) ->
                    drawPath(
                        sightPath,
                        HaloColor,
                        style = Stroke(width = (SIGHT_LINE_WIDTH + HALO_WIDTH * 2).toPx(), pathEffect = dash)
                    )
                }
                sightPaths.forEach { (sightPath, color) ->
                    drawPath(sightPath, color, style = Stroke(width = SIGHT_LINE_WIDTH.toPx(), pathEffect = dash))
                }
                if (lineOfSight is LineOfSightUiModel.Blocked) {
                    // Where the line goes under the terrain, on the line
                    val blocked = Offset(
                        xOf(lineOfSight.blockedIndex),
                        yOf(lineOfSight.sightLine.valueAt(lineOfSight.blockedIndex))
                    )
                    drawCircle(HaloColor, radius = (OBSTACLE_RADIUS + HALO_WIDTH).toPx(), center = blocked)
                    drawCircle(BlockedSightColor, radius = OBSTACLE_RADIUS.toPx(), center = blocked)
                    // The farthest ground that is seen, on the terrain
                    val reach = Offset(
                        xOf(lineOfSight.reachIndex.toDouble()),
                        yOf(elevations[lineOfSight.reachIndex])
                    )
                    drawCircle(HaloColor, radius = (OBSTACLE_RADIUS + HALO_WIDTH).toPx(), center = reach)
                    drawCircle(ReachColor, radius = OBSTACLE_RADIUS.toPx(), center = reach)
                }
            }
        }
    )
}

/** The height of the line between two samples, at a [position] that can fall between them. */
private fun List<Double>.valueAt(position: Double): Double {
    val index = position.toInt().coerceAtMost(lastIndex - 1)
    return this[index] + (this[index + 1] - this[index]) * (position - index)
}

private class StatusLine(val text: String, val color: Color)

/** What the line of sight says about the view, one line each: the result, and when blocked, how far it reaches. */
@Composable
private fun LineOfSightUiModel.statusLines() =
    when (this) {
        is LineOfSightUiModel.Clear -> listOf(
            StatusLine(stringResource(R.string.elevation_line_of_sight_clear), ClearSightColor)
        )
        is LineOfSightUiModel.Blocked -> listOf(
            StatusLine(stringResource(R.string.elevation_line_of_sight_blocked, blockedDistance), BlockedSightColor),
            StatusLine(stringResource(R.string.elevation_line_of_sight_reach, reachDistance), ReachColor)
        )
    }

private fun LineOfSightUiModel.color() =
    when (this) {
        is LineOfSightUiModel.Clear -> ClearSightColor
        is LineOfSightUiModel.Blocked -> BlockedSightColor
    }

private fun LineOfSightUiModel.statusLineCount() =
    when (this) {
        is LineOfSightUiModel.Clear -> 1
        is LineOfSightUiModel.Blocked -> 2
    }

private val HEIGHT = 100.dp
private val STATUS_LINE_HEIGHT = 24.dp
private val SIGHT_LINE_WIDTH = 3.dp
private val HALO_WIDTH = 1.5.dp
private val DASH = 8.dp
private val DASH_GAP = 5.dp
private val OBSTACLE_RADIUS = 4.dp
private const val SWITCH_OFF_ALPHA = 0.85f

private val ChartBackground = Color(0x66191919)
private val LineColor = Color(0xFF00FA9A)
// The line of sight is dashed and a different green from the profile, so the two can be told apart
private val ClearSightColor = Color(0xFFD4FF8A)
private val BlockedSightColor = Color(0xFFFF5252)
// The farthest ground that is seen is white, like the text that tells how far it is
private val ReachColor = Color.White
private val HaloColor = Color.Black.copy(alpha = 0.7f)
private val GridColor = Color.White.copy(alpha = 0.6f)
private val StatusBackground = Color.Black.copy(alpha = 0.6f)
private val TitleStyle = TextStyle(color = Color.White, fontSize = 15.sp)
private val LabelStyle = TextStyle(color = Color.White, fontSize = 15.sp)

@Preview(name = "Steep, metres", widthDp = 411)
@Composable
private fun ElevationChartSteepPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(STEEP_PROFILE, "m"),
            onClose = {},
            onLineOfSightToggle = {}
        )
    }
}

@Preview(name = "Steep, feet", widthDp = 411)
@Composable
private fun ElevationChartFeetPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(STEEP_PROFILE.map { it * FEET_PER_METRE }, "ft"),
            onClose = {},
            onLineOfSightToggle = {}
        )
    }
}

@Preview(name = "Clear line of sight", widthDp = 411)
@Composable
private fun ElevationChartClearLineOfSightPreview() {
    // A valley between two ends at the same height
    val valley = List(40) { 60.0 - 40.0 * sin(PI * it / 39) }
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(valley, "m", LineOfSightUiModel.Clear(straightSightLine(valley))),
            onClose = {},
            onLineOfSightToggle = {}
        )
    }
}

@Preview(name = "Blocked line of sight", widthDp = 411)
@Composable
private fun ElevationChartBlockedLineOfSightPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(
                STEEP_PROFILE,
                "m",
                LineOfSightUiModel.Blocked(
                    blockedDistance = "1.2 km",
                    blockedIndex = 6.4,
                    reachDistance = "5.4 km",
                    reachIndex = STEEP_PROFILE.indexOf(STEEP_PROFILE.max()),
                    sightLine = straightSightLine(STEEP_PROFILE)
                )
            ),
            onClose = {},
            onLineOfSightToggle = {}
        )
    }
}

@Preview(name = "Line of sight, off", widthDp = 411)
@Composable
private fun ElevationChartLineOfSightOffPreview() {
    val valley = List(40) { 60.0 - 40.0 * sin(PI * it / 39) }
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(
                valley,
                "m",
                LineOfSightUiModel.Clear(straightSightLine(valley)),
                isLineOfSightShown = false
            ),
            onClose = {},
            onLineOfSightToggle = {}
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
            onClose = {},
            onLineOfSightToggle = {}
        )
    }
}

@Preview(name = "Without slope", widthDp = 411)
@Composable
private fun ElevationChartConstantPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(List(40) { 12.0 }, "m"),
            onClose = {},
            onLineOfSightToggle = {}
        )
    }
}

@Preview(name = "Below sea level, narrow", widthDp = 320)
@Composable
private fun ElevationChartBelowSeaLevelPreview() {
    OnMap {
        ElevationChart(
            isVisible = true,
            elevationData = previewProfile(STEEP_PROFILE.map { -it - 20 }, "m"),
            onClose = {},
            onLineOfSightToggle = {}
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

private fun previewProfile(
    elevations: List<Double>,
    altitudeUnit: String,
    lineOfSight: LineOfSightUiModel? = null,
    isLineOfSightShown: Boolean = lineOfSight != null
) = ElevationUiModel(
    elevationList = elevations.toImmutableList(),
    altitudeUnit = altitudeUnit,
    lineOfSight = lineOfSight,
    isLineOfSightShown = isLineOfSightShown
)

// The straight line from eyes at 1.7 m over the first sample to the ground at the last one, without the curvature
private fun straightSightLine(elevations: List<Double>) =
    elevations.indices.map { index ->
        val start = elevations.first() + 1.7
        start + (elevations.last() - start) * index / elevations.lastIndex
    }.toImmutableList()

private const val FEET_PER_METRE = 3.28084

// Metres: every other point of the Play Store profile, from Las Palmas de Gran Canaria to Santa María de Guía
// (SRTM, public domain), as in the screenshots build's CannedElevation
private val STEEP_PROFILE = listOf(
    74, 76, 66, 27, 63, 41, 84, 68, 9, 64, 205, 193, 179, 60, 157, 216, 165, 199, 179, 200,
    231, 224, 213, 180, 152, 158, 194, 209, 143, 217, 192, 181, 101, 109, 182, 131, 173, 171, 215, 88,
    205, 166, 102, 309, 377, 286, 253, 296, 230, 203,
).map(Int::toDouble)
