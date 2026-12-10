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

package gc.david.dfm.elevation.domain.model

/**
 * Whether the target can be seen from the observer along a path, given the terrain between them.
 *
 * Distances and heights are in metres.
 */
sealed interface LineOfSight {

    /**
     * The height of the line of sight above sea level at each sample of the path. It is the straight line from the
     * observer to the target, lowered by the curvature of the Earth, so it can be compared with the terrain as it is.
     */
    val sightLine: List<Double>

    /** Nothing is in the way. [clearance] is how far the line is above the terrain where it is the closest. */
    data class Clear(val clearance: Double, override val sightLine: List<Double>) : LineOfSight

    /**
     * The terrain gets in the way. The obstacle is the sample that cuts the line the deepest, at [obstacleIndex] and
     * [obstacleDistance] from the observer.
     */
    data class Blocked(
        val obstacleIndex: Int,
        val obstacleDistance: Double,
        override val sightLine: List<Double>
    ) : LineOfSight
}
