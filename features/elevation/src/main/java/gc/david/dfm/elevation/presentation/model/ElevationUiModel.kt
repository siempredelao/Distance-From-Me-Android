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

package gc.david.dfm.elevation.presentation.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

data class ElevationUiModel(
    val elevationList: ImmutableList<Double>,
    val altitudeUnit: String,
    /** Set for a path of two points, which has an observer and a target. */
    val lineOfSight: LineOfSightUiModel? = null,
    /** Whether the user wants the line of sight on the chart. It is off until they turn it on. */
    val isLineOfSightShown: Boolean = false
) {

    /** The line of sight to draw: the one there is, while the user wants it. */
    val shownLineOfSight: LineOfSightUiModel? = lineOfSight.takeIf { isLineOfSightShown }

    /** The lowest point of the profile, or null if it has none. */
    val lowest: Double? = elevationList.minOrNull()

    /** The highest point of the profile, or null if it has none. */
    val highest: Double? = elevationList.maxOrNull()

    /** Everything the chart has to fit: the profile and, if it is shown, the line of sight. */
    val plottedValues: ImmutableList<Double> =
        (elevationList + shownLineOfSight?.sightLine.orEmpty()).toImmutableList()
}