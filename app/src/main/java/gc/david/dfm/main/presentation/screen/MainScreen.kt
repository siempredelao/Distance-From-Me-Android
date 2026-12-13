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

package gc.david.dfm.main.presentation.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import gc.david.dfm.elevation.presentation.components.ElevationChart
import gc.david.dfm.main.presentation.components.LottieProgress
import gc.david.dfm.main.presentation.components.MainDialogs
import gc.david.dfm.main.presentation.components.MainRailHost
import gc.david.dfm.main.presentation.components.MapContent
import gc.david.dfm.main.presentation.components.MapFabColumn
import gc.david.dfm.main.presentation.components.TransparentSearchBar
import gc.david.dfm.main.presentation.components.rememberMainRailState
import gc.david.dfm.main.presentation.model.MainDialogsUiState
import gc.david.dfm.main.presentation.model.MapButtonsUiState
import gc.david.dfm.main.presentation.model.MapChartUiState
import gc.david.dfm.main.presentation.model.MapUiState
import gc.david.dfm.main.presentation.model.SideNavigationUiState
import gc.david.dfm.onboarding.domain.model.MapHint

/**
 * Main screen composable containing the map, navigation rail, search bar, and FABs.
 * This is the main UI for the app showing distances on a map.
 */
@Composable
fun MainScreen(
    mapState: MapUiState,
    sideNavigationState: SideNavigationUiState,
    snackbarHostState: SnackbarHostState,
    isLoading: Boolean,
    chart: MapChartUiState,
    buttons: MapButtonsUiState,
    dialogs: MainDialogsUiState,
    isMyLocationEnabled: Boolean,
    hint: MapHint?,
    actions: MainScreenActions,
    modifier: Modifier = Modifier,
) {
    val rail = rememberMainRailState()
    val besideRailModifier = rail.besideRailModifier()
    var isSearchActive by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            ) { data ->
                // Beside the action and the close button, long words break on small screens
                Snackbar(snackbarData = data, actionOnNewLine = true)
            }
        },
        contentWindowInsets = WindowInsets(0),
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Map as background
            MapContent(
                mapState = mapState,
                actions = actions.map,
                modifier = Modifier
                    .fillMaxSize()
                    .then(besideRailModifier),
                properties = MapProperties(
                    isMyLocationEnabled = isMyLocationEnabled,
                    mapType = MapType.HYBRID
                ),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    myLocationButtonEnabled = false,
                    mapToolbarEnabled = false
                )
            )

            // Top UI elements stacked vertically (Search Bar, which also shows the hint, + Elevation Chart)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .then(besideRailModifier)
            ) {
                TransparentSearchBar(
                    isSearchActive = isSearchActive,
                    onSearchActiveChange = { isSearchActive = it },
                    // A permanent rail has its own toggle
                    onMenuClick = if (rail.hasPermanentRail) null else rail::toggle,
                    onSearchQuery = actions.top.onSearchQuery,
                    hint = hint,
                    onHintClose = actions.top.onHintClose
                )

                ElevationChart(
                    isVisible = chart.isVisible,
                    elevationData = chart.elevation,
                    onClose = actions.top.onElevationChartClose,
                    onLineOfSightToggle = actions.top.onLineOfSightToggle
                )
            }

            MainRailHost(state = rail, sideNavigationState = sideNavigationState, actions = actions.rail)

            // Lottie Progress overlay
            LottieProgress(
                isLoading = isLoading,
                modifier = Modifier.align(Alignment.Center)
            )

            // Buttons at bottom right (offset when rail is visible)
            MapFabColumn(
                showChartButton = chart.showButton,
                buttons = buttons,
                actions = actions.buttons,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = -rail.fabOffsetX)
            )
        }

        MainDialogs(dialogs = dialogs, actions = actions.dialogs)
    }
}
