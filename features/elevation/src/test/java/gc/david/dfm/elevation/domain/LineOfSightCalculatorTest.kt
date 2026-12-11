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
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LineOfSightCalculatorTest {

    private val calculator = LineOfSightCalculator()

    @Test
    fun `flat terrain over a short distance is clear`() {
        val result = calculator.calculate(flat(11), 1_000.0, OBSERVER_HEIGHT, TARGET_HEIGHT)

        val clear = result as LineOfSight.Clear
        // The closest the line gets is at the last sample before the target
        assertEquals(0.16385, clear.clearance, TOLERANCE)
    }

    @Test
    fun `a hill between the two blocks the line, and the observer sees up to it`() {
        val samples = flat(11).toMutableList().also { it[5] = 150.0 }

        val result = calculator.calculate(samples, 10_000.0, OBSERVER_HEIGHT, TARGET_HEIGHT)

        val blocked = result as LineOfSight.Blocked
        // The line goes under the ground before the hill, as the hill rises over its sample before
        assertEquals(2.52318, blocked.blockedIndex, TOLERANCE)
        assertEquals(2_523.18090, blocked.blockedDistance, TOLERANCE)
        assertEquals(5, blocked.reachIndex)
        assertEquals(5_000.0, blocked.reachDistance, TOLERANCE)
    }

    @Test
    fun `the line is blocked where the terrain first gets above it, between two samples`() {
        // The line is at about 110 m: the third sample is 10 m above it, so the crossing is halfway to it
        val samples = flat(11).toMutableList().also { it[3] = 120.0 }

        val result = calculator.calculate(samples, 1_000.0, 10.0, 10.0)

        val blocked = result as LineOfSight.Blocked
        assertEquals(2.49937, blocked.blockedIndex, TOLERANCE)
        assertEquals(249.93685, blocked.blockedDistance, TOLERANCE)
    }

    @Test
    fun `the first place where the line is blocked is the one that counts, not the deepest`() {
        val samples = flat(11).toMutableList().also {
            it[3] = 120.0
            it[7] = 140.0
        }

        val result = calculator.calculate(samples, 1_000.0, 10.0, 10.0)

        val blocked = result as LineOfSight.Blocked
        assertEquals(2.49937, blocked.blockedIndex, TOLERANCE)
        // And the observer sees as far as the last of them that isn't hidden by an earlier one
        assertEquals(7, blocked.reachIndex)
    }

    @Test
    fun `the observer sees the ground again past a hill when it rises over the hill's horizon`() {
        val samples = listOf(100.0, 100.0, 100.0, 150.0, 100.0, 100.0, 100.0, 100.0, 100.0, 400.0, 100.0)

        val result = calculator.calculate(samples, 10_000.0, 10.0, TARGET_HEIGHT)

        val blocked = result as LineOfSight.Blocked
        assertEquals(2.13454, blocked.blockedIndex, TOLERANCE)
        // The ridge at 9 is seen over the hill at 3, but the ground after it isn't
        assertEquals(9, blocked.reachIndex)
        assertEquals(9_000.0, blocked.reachDistance, TOLERANCE)
    }

    @Test
    fun `the curvature of the Earth blocks flat terrain over a long distance, and the horizon is where it reaches`() {
        val result = calculator.calculate(flat(11), 10_000.0, OBSERVER_HEIGHT, TARGET_HEIGHT)

        // Eyes at 1.7 m see about 5 km: past that, the ground itself gets in the way
        val blocked = result as LineOfSight.Blocked
        assertEquals(2.52318, blocked.blockedIndex, TOLERANCE)
        assertEquals(5, blocked.reachIndex)
        assertEquals(5_000.0, blocked.reachDistance, TOLERANCE)
    }

    @Test
    fun `greater heights clear the curvature of the Earth`() {
        val result = calculator.calculate(flat(11), 20_000.0, 100.0, 100.0)

        // The middle is the closest: the line is 100 m up, and the Earth rises 6.83 m there
        val clear = result as LineOfSight.Clear
        assertEquals(93.17219, clear.clearance, TOLERANCE)
    }

    @Test
    fun `the line of sight starts and ends at the heights above the ground and bends with the Earth`() {
        val result = calculator.calculate(listOf(10.0, 20.0, 30.0), 2_000.0, OBSERVER_HEIGHT, TARGET_HEIGHT)

        // From 11.7 to 30 in a straight line it would be 20.85 in the middle, and the Earth rises 0.0683 there
        assertEquals(listOf(11.7, 20.78172, 30.0), result!!.sightLine.map { it.round() })
    }

    @Test
    fun `a blocked line carries the line of sight too`() {
        val samples = flat(11).toMutableList().also { it[5] = 150.0 }

        val result = calculator.calculate(samples, 10_000.0, OBSERVER_HEIGHT, TARGET_HEIGHT)

        assertEquals(samples.size, result!!.sightLine.size)
        assertTrue(result.sightLine[5] < samples[5])
    }

    @Test
    fun `two samples have nothing between them, so the lower height is the clearance`() {
        val result = calculator.calculate(listOf(100.0, 100.0), 500.0, OBSERVER_HEIGHT, TARGET_HEIGHT)

        assertEquals(LineOfSight.Clear(clearance = 0.0, sightLine = listOf(101.7, 100.0)), result)
    }

    @Test
    fun `fewer than two samples tell nothing`() {
        assertNull(calculator.calculate(emptyList(), 1_000.0, OBSERVER_HEIGHT, TARGET_HEIGHT))
        assertNull(calculator.calculate(listOf(100.0), 1_000.0, OBSERVER_HEIGHT, TARGET_HEIGHT))
    }

    @Test
    fun `a path with no length tells nothing`() {
        assertNull(calculator.calculate(flat(11), 0.0, OBSERVER_HEIGHT, TARGET_HEIGHT))
    }

    private fun flat(count: Int) = List(count) { 100.0 }

    private fun Double.round() = Math.round(this * ROUNDING) / ROUNDING

    private companion object {

        const val OBSERVER_HEIGHT = 1.7
        const val TARGET_HEIGHT = 0.0
        const val TOLERANCE = 1e-4
        const val ROUNDING = 1e5
    }
}
