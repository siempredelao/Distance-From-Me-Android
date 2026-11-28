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

package gc.david.dfm.elevation.presentation.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.util.Locale

class ElevationAxisTest {

    @Test
    fun `a steep profile gets steps of a hundred from zero`() {
        val axis = ElevationAxis.of(listOf(74.0, 9.0, 377.0, 193.0))

        assertEquals(ElevationAxis(min = 0.0, max = 400.0, step = 100.0), axis)
        assertEquals(listOf(0.0, 100.0, 200.0, 300.0, 400.0), axis.ticks)
    }

    @Test
    fun `the axis ends at the first round value above the highest point`() {
        // The steep profile in feet: GraphView went up to 2,000
        val axis = ElevationAxis.of(listOf(29.5, 1237.0, 650.0))

        assertEquals(ElevationAxis(min = 0.0, max = 1500.0, step = 500.0), axis)
    }

    @Test
    fun `a near-flat profile gets steps below its own size`() {
        val axis = ElevationAxis.of(listOf(3.0, 3.4, 5.4, 4.2))

        assertEquals(ElevationAxis(min = 3.0, max = 6.0, step = 1.0), axis)
    }

    @Test
    fun `a profile without slope is drawn in the middle of its axis`() {
        val axis = ElevationAxis.of(listOf(12.0, 12.0, 12.0))

        assertEquals(ElevationAxis(min = 11.0, max = 13.0, step = 0.5), axis)
        assertEquals(listOf(11.0, 11.5, 12.0, 12.5, 13.0), axis.ticks)
    }

    @Test
    fun `a single sample is treated as a profile without slope`() {
        val axis = ElevationAxis.of(listOf(0.0))

        assertEquals(ElevationAxis(min = -1.0, max = 1.0, step = 0.5), axis)
    }

    @Test
    fun `a profile below sea level keeps its negative values`() {
        val axis = ElevationAxis.of(listOf(-430.0, -390.0, -250.0))

        assertEquals(ElevationAxis(min = -450.0, max = -250.0, step = 50.0), axis)
    }

    @Test
    fun `a profile that crosses sea level has a line at zero`() {
        val axis = ElevationAxis.of(listOf(-3.0, 8.0))

        assertTrue(0.0 in axis.ticks) { "No line at zero in ${axis.ticks}" }
    }

    @Test
    fun `an empty profile gets an axis from zero to one`() {
        assertEquals(ElevationAxis(min = 0.0, max = 1.0, step = 1.0), ElevationAxis.of(emptyList()))
    }

    @ParameterizedTest(name = "{0} to {1} gets a step of {2}")
    @CsvSource(
        "0, 0.4, 0.1",
        "0, 0.9, 0.25",
        "0, 1.6, 0.5",
        "0, 7, 2",
        "0, 9, 2.5",
        "0, 33, 10",
        "100, 4900, 2000",
        "1000, 1003, 1",
    )
    fun `the step is a round number`(lowest: Double, highest: Double, step: Double) {
        assertEquals(step, ElevationAxis.of(listOf(lowest, highest)).step)
    }

    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource(
        "0, 377",
        "9, 377",
        "0.1, 0.35",
        "-7, 2963",
        "38.37, 40.37",
        "1000, 1003",
        "0, 1",
        "0, 99999",
    )
    fun `the axis covers the profile with at most five lines`(lowest: Double, highest: Double) {
        val axis = ElevationAxis.of(listOf(lowest, highest))

        assertTrue(axis.min <= lowest && axis.max >= highest) { "$axis doesn't cover $lowest to $highest" }
        assertTrue(axis.ticks.size in 2..5) { "${axis.ticks} has ${axis.ticks.size} lines" }
    }

    @Test
    fun `the lines take as many lines as asked for at most`() {
        val axis = ElevationAxis.of(listOf(0.0, 377.0), maxTicks = 3)

        assertEquals(ElevationAxis(min = 0.0, max = 400.0, step = 200.0), axis)
    }

    @Test
    fun `an axis needs at least two lines`() {
        assertThrows<IllegalArgumentException> { ElevationAxis.of(listOf(0.0, 1.0), maxTicks = 1) }
    }

    @Test
    fun `the ticks have no floating point error`() {
        val axis = ElevationAxis(min = 0.1, max = 0.4, step = 0.1)

        assertEquals(listOf(0.1, 0.2, 0.3, 0.4), axis.ticks)
    }

    @Test
    fun `the labels have the decimals of the step only`() {
        val axis = ElevationAxis(min = 11.0, max = 13.0, step = 0.5)

        assertEquals(listOf("11", "11.5", "12", "12.5", "13"), axis.labels(Locale.US))
    }

    @Test
    fun `the labels follow the locale`() {
        assertEquals(
            listOf("0", "500", "1.000", "1.500"),
            ElevationAxis(min = 0.0, max = 1500.0, step = 500.0).labels(Locale.GERMANY)
        )
        assertEquals(
            listOf("38", "38,25", "38,5"),
            ElevationAxis(min = 38.0, max = 38.5, step = 0.25).labels(Locale.GERMANY)
        )
    }

    @Test
    fun `a whole number step has no decimals in its labels`() {
        assertEquals(listOf("0", "100", "200"), ElevationAxis(min = 0.0, max = 200.0, step = 100.0).labels(Locale.US))
    }
}
