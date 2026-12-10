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

import kotlinx.collections.immutable.persistentListOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ElevationUiModelTest {

    @Test
    fun `the lowest and highest points are the ends of the profile's range`() {
        val model = ElevationUiModel(persistentListOf(74.0, 9.0, 377.0, 193.0), "m")

        assertEquals(9.0, model.lowest)
        assertEquals(377.0, model.highest)
    }

    @Test
    fun `a profile below sea level keeps its negative points`() {
        val model = ElevationUiModel(persistentListOf(-430.0, -390.0, -250.0), "m")

        assertEquals(-430.0, model.lowest)
        assertEquals(-250.0, model.highest)
    }

    @Test
    fun `a single sample is both the lowest and the highest point`() {
        val model = ElevationUiModel(persistentListOf(12.0), "m")

        assertEquals(12.0, model.lowest)
        assertEquals(12.0, model.highest)
    }

    @Test
    fun `a profile without samples has no lowest or highest point`() {
        val model = ElevationUiModel(persistentListOf(), "m")

        assertNull(model.lowest)
        assertNull(model.highest)
    }

    @Test
    fun `the chart plots the profile alone when there is no line of sight`() {
        val model = ElevationUiModel(persistentListOf(74.0, 9.0, 377.0), "m")

        assertEquals(persistentListOf(74.0, 9.0, 377.0), model.plottedValues)
    }

    @Test
    fun `the chart plots the line of sight with the profile, so that its range fits both`() {
        val sightLine = persistentListOf(75.7, 420.0, -60.0)
        val model = ElevationUiModel(
            persistentListOf(74.0, 9.0, 377.0),
            "m",
            LineOfSightUiModel.Clear(sightLine),
            isLineOfSightShown = true
        )

        assertEquals(persistentListOf(74.0, 9.0, 377.0, 75.7, 420.0, -60.0), model.plottedValues)
        // The range of the profile itself, for what is read out, doesn't include it
        assertEquals(9.0, model.lowest)
        assertEquals(377.0, model.highest)
    }

    @Test
    fun `a line of sight that is not shown isn't plotted, but is still there to show`() {
        val clear = LineOfSightUiModel.Clear(persistentListOf(75.7, 420.0, -60.0))
        val model = ElevationUiModel(persistentListOf(74.0, 9.0, 377.0), "m", clear)

        assertEquals(persistentListOf(74.0, 9.0, 377.0), model.plottedValues)
        assertNull(model.shownLineOfSight)
        assertEquals(clear, model.lineOfSight)
        assertEquals(clear, model.copy(isLineOfSightShown = true).shownLineOfSight)
    }
}
