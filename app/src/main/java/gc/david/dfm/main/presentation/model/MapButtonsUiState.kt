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

/** Which of the buttons over the map are shown. */
data class MapButtonsUiState(
    /** There is a point to undo. */
    val canUndo: Boolean = false,
    /** The points can be closed into a shape: there are enough of them and it isn't closed yet. */
    val canCloseShape: Boolean = false,
    /** A point can be projected from the last point, or from the device's location when that starts the path. */
    val canProjectPoint: Boolean = false,
    /** The device's location is known and may be shown. */
    val showMyLocation: Boolean = false
)
