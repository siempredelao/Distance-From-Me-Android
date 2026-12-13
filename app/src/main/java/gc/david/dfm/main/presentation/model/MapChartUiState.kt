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

package gc.david.dfm.main.presentation.model

import gc.david.dfm.elevation.presentation.model.ElevationUiModel

/**
 * The elevation chart over the map and the button that opens it.
 *
 * @property elevation The profile to draw, or null while there is none
 * @property isVisible Whether the chart is on the screen
 * @property showButton Whether the button that opens the chart is shown
 */
data class MapChartUiState(
    val elevation: ElevationUiModel? = null,
    val isVisible: Boolean = false,
    val showButton: Boolean = false
)
