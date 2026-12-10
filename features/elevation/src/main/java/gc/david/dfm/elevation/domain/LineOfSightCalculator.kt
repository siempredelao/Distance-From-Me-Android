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

package gc.david.dfm.elevation.domain

import gc.david.dfm.elevation.domain.model.LineOfSight

/**
 * Tells whether the target can be seen from the observer, given the elevation profile of the path between them.
 *
 * The Earth is a sphere with an effective radius, so the standard refraction of the air is accounted for: light bends
 * a little towards the ground, which lets us see a bit beyond the geometric horizon.
 */
class LineOfSightCalculator {

    /**
     * @param samples The elevation in metres of evenly spaced points along the path, from the observer to the target.
     * @param totalDistanceInMetres The length of the path.
     * @param observerHeightInMetres The height of the eyes above the ground at the first sample.
     * @param targetHeightInMetres The height of what is looked at above the ground at the last sample.
     * @return The result, or null when it can't be told: fewer than 2 samples, or a path with no length.
     */
    fun calculate(
        samples: List<Double>,
        totalDistanceInMetres: Double,
        observerHeightInMetres: Double,
        targetHeightInMetres: Double
    ): LineOfSight? {
        if (samples.size < MIN_SAMPLES || totalDistanceInMetres <= 0.0) return null

        val observerHeight = samples.first() + observerHeightInMetres
        val targetHeight = samples.last() + targetHeightInMetres
        val lastIndex = samples.lastIndex
        val sightLine = samples.indices.map { index ->
            val fraction = index.toDouble() / lastIndex
            val straightLine = observerHeight + (targetHeight - observerHeight) * fraction
            straightLine - curvature(totalDistanceInMetres * fraction, totalDistanceInMetres)
        }

        // The ends are where the line starts and ends, so only what is between them can be in the way
        val clearances = (1 until lastIndex).map { index -> index to sightLine[index] - samples[index] }
        val deepest = clearances.minByOrNull { it.second }
            ?: return LineOfSight.Clear(minOf(observerHeightInMetres, targetHeightInMetres), sightLine)

        return if (deepest.second < 0.0) {
            LineOfSight.Blocked(
                obstacleIndex = deepest.first,
                obstacleDistance = totalDistanceInMetres * deepest.first / lastIndex,
                sightLine = sightLine
            )
        } else {
            LineOfSight.Clear(clearance = deepest.second, sightLine = sightLine)
        }
    }

    /** How much the Earth rises between the observer and the target, [distance] away from the observer. */
    private fun curvature(distance: Double, totalDistance: Double) =
        distance * (totalDistance - distance) / (2 * EFFECTIVE_EARTH_RADIUS_IN_METRES)

    private companion object {

        const val MIN_SAMPLES = 2

        // The mean radius of the Earth, the same that distances are measured with
        const val EARTH_RADIUS_IN_METRES = 6371000.0

        // The coefficient of the standard refraction of the air
        const val REFRACTION = 0.13

        const val EFFECTIVE_EARTH_RADIUS_IN_METRES = EARTH_RADIUS_IN_METRES / (1 - REFRACTION)
    }
}
