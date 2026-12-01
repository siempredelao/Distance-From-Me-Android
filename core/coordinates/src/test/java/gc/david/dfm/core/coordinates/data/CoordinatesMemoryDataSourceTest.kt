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

package gc.david.dfm.core.coordinates.data

import gc.david.dfm.core.coordinates.domain.model.Coordinates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CoordinatesMemoryDataSourceTest {

    private val dataSource = CoordinatesMemoryDataSource()

    @Test
    fun `removeLast drops only the last point`() {
        dataSource.append(MADRID)
        dataSource.append(LONDON)

        dataSource.removeLast()

        assertEquals(listOf(MADRID), dataSource.observe().value)
    }

    @Test
    fun `removeLast keeps an empty list empty`() {

        dataSource.removeLast()

        assertEquals(emptyList<Coordinates>(), dataSource.observe().value)
    }

    @Test
    fun `replaceAll puts the new points in place of the old ones`() {
        dataSource.append(MADRID)

        dataSource.replaceAll(listOf(LONDON, PARIS))

        assertEquals(listOf(LONDON, PARIS), dataSource.observe().value)
    }

    @Test
    fun `replaceAll keeps its own copy of the points`() {
        val points = mutableListOf(MADRID)

        dataSource.replaceAll(points)
        points += LONDON

        assertEquals(listOf(MADRID), dataSource.observe().value)
    }

    private companion object {

        val MADRID = Coordinates(40.4168, -3.7038)
        val LONDON = Coordinates(51.5074, -0.1278)
        val PARIS = Coordinates(48.8566, 2.3522)
    }
}
