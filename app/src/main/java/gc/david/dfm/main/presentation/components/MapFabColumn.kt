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

package gc.david.dfm.main.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pentagon
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import gc.david.dfm.R
import gc.david.dfm.main.presentation.model.MapButtonsUiState

/**
 * The buttons at the bottom right of the map, clear of the navigation bar and, in landscape, of the display cutout.
 * [showChartButton] adds the one that opens the elevation chart. The buttons are the small kind in a window that is
 * not tall enough for all of them, as a phone in landscape.
 */
@Composable
fun MapFabColumn(
    showChartButton: Boolean,
    buttons: MapButtonsUiState,
    actions: ButtonActions,
    modifier: Modifier = Modifier,
) {
    val isLowWindow = !currentWindowAdaptiveInfoV2().windowSizeClass
        .isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

    Column(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
            .padding(16.dp),
        // Between the buttons only, so that the lowest one keeps its place when the other is hidden.
        // Undo sits below the chart button: the chart's profile arrives late and must not push up the
        // button that is tapped again and again while a path is drawn
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (showChartButton) {
            MapFab(
                icon = Icons.AutoMirrored.Filled.ShowChart,
                description = stringResource(R.string.fab_show_chart_description),
                isSmall = isLowWindow,
                onClick = actions.onShowChartClick
            )
        }

        if (buttons.canCloseShape) {
            MapFab(
                icon = Icons.Default.Pentagon,
                description = stringResource(R.string.fab_close_shape_description),
                isSmall = isLowWindow,
                onClick = actions.onCloseShapeClick
            )
        }

        if (buttons.canProjectPoint) {
            MapFab(
                icon = Icons.Default.AddLocationAlt,
                description = stringResource(R.string.fab_project_point_description),
                isSmall = isLowWindow,
                onClick = actions.onProjectPointClick
            )
        }

        if (buttons.canUndo) {
            MapFab(
                icon = Icons.AutoMirrored.Filled.Undo,
                description = stringResource(R.string.fab_undo_description),
                isSmall = isLowWindow,
                onClick = actions.onUndoClick
            )
        }

        if (buttons.showMyLocation) {
            MapFab(
                icon = Icons.Default.MyLocation,
                description = stringResource(R.string.fab_my_location_description),
                isSmall = isLowWindow,
                onClick = actions.onMyLocationClick
            )
        }
    }
}

/** One of the map's buttons, which is the small kind when the window is [isSmall]. */
@Composable
private fun MapFab(
    icon: ImageVector,
    description: String,
    isSmall: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = { Icon(imageVector = icon, contentDescription = description) }
    if (isSmall) {
        SmallFloatingActionButton(onClick = onClick, modifier = modifier, content = content)
    } else {
        FloatingActionButton(onClick = onClick, modifier = modifier, content = content)
    }
}
