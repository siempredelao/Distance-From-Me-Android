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

/** Whether the target can be seen from the observer, ready to draw on the profile. */
sealed class LineOfSightUiModel {

    /** The height of the line of sight at each sample of the profile, in its altitude unit. */
    abstract val sightLine: ImmutableList<Double>

    data class Clear(override val sightLine: ImmutableList<Double>) : LineOfSightUiModel()

    /** The terrain cuts the line at the sample [obstacleIndex], which is [obstacleDistance] from the observer. */
    data class Blocked(
        val obstacleDistance: String,
        val obstacleIndex: Int,
        override val sightLine: ImmutableList<Double>
    ) : LineOfSightUiModel()
}
