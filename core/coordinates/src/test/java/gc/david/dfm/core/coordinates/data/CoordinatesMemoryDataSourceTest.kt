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
import org.junit.jupiter.api.Assertions.assertThrows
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

    @Test
    fun `replaceAt moves one point and keeps the others in place`() {
        dataSource.replaceAll(listOf(MADRID, LONDON, PARIS))

        dataSource.replaceAt(1, NEW_YORK)

        assertEquals(listOf(MADRID, NEW_YORK, PARIS), dataSource.observe().value)
    }

    @Test
    fun `replaceAt can move the first and the last point`() {
        dataSource.replaceAll(listOf(MADRID, LONDON, PARIS))

        dataSource.replaceAt(0, NEW_YORK)
        dataSource.replaceAt(2, NEW_YORK)

        assertEquals(listOf(NEW_YORK, LONDON, NEW_YORK), dataSource.observe().value)
    }

    @Test
    fun `replaceAt does not change the list that a collector already has`() {
        dataSource.replaceAll(listOf(MADRID, LONDON))
        val before = dataSource.observe().value

        dataSource.replaceAt(0, PARIS)

        assertEquals(listOf(MADRID, LONDON), before)
    }

    @Test
    fun `replaceAt refuses a point that is not there and keeps the points`() {
        dataSource.replaceAll(listOf(MADRID, LONDON))

        assertThrows(IllegalArgumentException::class.java) { dataSource.replaceAt(2, PARIS) }
        assertThrows(IllegalArgumentException::class.java) { dataSource.replaceAt(-1, PARIS) }

        assertEquals(listOf(MADRID, LONDON), dataSource.observe().value)
    }

    private companion object {

        val MADRID = Coordinates(40.4168, -3.7038)
        val LONDON = Coordinates(51.5074, -0.1278)
        val PARIS = Coordinates(48.8566, 2.3522)
        val NEW_YORK = Coordinates(40.7128, -74.0060)
    }
}
