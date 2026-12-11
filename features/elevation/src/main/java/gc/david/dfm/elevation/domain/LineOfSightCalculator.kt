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
     * @return The result, or null when it can't be told: fewer than 2 samples, or a path with no length. When the
     * terrain is in the way it tells where, and how far the observer can see.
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

        // How far the line is above the terrain at each sample. The ends are where it starts and ends, so only what
        // is between them can be in the way
        val clearances = samples.indices.map { index -> sightLine[index] - samples[index] }
        val interior = 1 until lastIndex
        val firstBlocked = interior.firstOrNull { clearances[it] < 0.0 }
            ?: return LineOfSight.Clear(
                clearance = interior.minOfOrNull { clearances[it] }
                    ?: minOf(observerHeightInMetres, targetHeightInMetres),
                sightLine = sightLine
            )

        val blockedIndex = crossingBefore(firstBlocked, clearances)
        val reachIndex = farthestVisibleIndex(samples, totalDistanceInMetres, observerHeight)
        return LineOfSight.Blocked(
            blockedIndex = blockedIndex,
            blockedDistance = totalDistanceInMetres * blockedIndex / lastIndex,
            reachIndex = reachIndex,
            reachDistance = totalDistanceInMetres * reachIndex / lastIndex,
            sightLine = sightLine
        )
    }

    // Where the line goes under the terrain, between the last sample that it clears and the first one that it doesn't
    private fun crossingBefore(blockedIndex: Int, clearances: List<Double>): Double {
        var firstUnder = blockedIndex
        while (clearances[firstUnder - 1] < 0.0) firstUnder--
        val before = clearances[firstUnder - 1]
        val after = clearances[firstUnder]
        return firstUnder - 1 + before / (before - after)
    }

    // The farthest sample with no terrain between it and the observer's eyes: the horizon, as the slope at which the
    // ground is seen, keeps rising for what is seen, so a sample is hidden when an earlier one is seen higher
    private fun farthestVisibleIndex(samples: List<Double>, totalDistance: Double, observerHeight: Double): Int {
        val lastIndex = samples.lastIndex
        var steepestSlope = Double.NEGATIVE_INFINITY
        var reachIndex = 1
        for (index in 1..lastIndex) {
            val distance = totalDistance * index / lastIndex
            // The ground falls away from the observer's horizontal as the Earth curves
            val ground = samples[index] - distance * distance / (2 * EFFECTIVE_EARTH_RADIUS_IN_METRES)
            val slope = (ground - observerHeight) / distance
            if (slope >= steepestSlope) {
                steepestSlope = slope
                reachIndex = index
            }
        }
        return reachIndex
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
