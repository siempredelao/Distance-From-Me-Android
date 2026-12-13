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


package gc.david.dfm.main.presentation.distances

import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.distances.domain.GetDistancesUseCase
import gc.david.dfm.core.distances.domain.GetPositionListUseCase
import gc.david.dfm.core.distances.domain.model.Distance
import gc.david.dfm.core.distances.domain.model.Position
import gc.david.dfm.core.distances.domain.model.PositionListResult
import gc.david.dfm.main.domain.GetStoredDistancesUseCase
import gc.david.dfm.main.domain.model.StoredDistances
import gc.david.dfm.main.presentation.mapper.LoadDistancesMapper
import gc.david.dfm.main.presentation.model.DistanceSelectionUiModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.Date

class StoredDistancesLoaderTest {

    private val getDistancesUseCase = mock<GetDistancesUseCase>()
    private val getStoredDistancesUseCase = mock<GetStoredDistancesUseCase>()
    private val getPositionListUseCase = mock<GetPositionListUseCase>()
    private val loadDistancesMapper = mock<LoadDistancesMapper>()
    private val loader = StoredDistancesLoader(
        getDistancesUseCase,
        getStoredDistancesUseCase,
        getPositionListUseCase,
        loadDistancesMapper
    )

    @Test
    fun `observeHasDistances follows the stored distances as they are saved and deleted`() = runTest {
        val stored = distancesOf(emptyList(), listOf(HOME), emptyList())
        whenever(getDistancesUseCase()).thenReturn(stored)

        assertEquals(listOf(false, true, false), loader.observeHasDistances().toList())
    }

    @Test
    fun `observeHasDistances ends without a value when the stored distances can't be read`() = runTest {
        whenever(getDistancesUseCase()).thenReturn(flow { throw IllegalStateException("Room cannot open the database") })

        assertEquals(emptyList<Boolean>(), loader.observeHasDistances().toList())
    }

    @Test
    fun `loadForSelection maps the stored distances for the dialog`() = runTest {
        val storedDistances = StoredDistances(listOf(HOME), StoredDistances.RateRequest.NotAvailable)
        val expected = persistentListOf<DistanceSelectionUiModel>(
            DistanceSelectionUiModel.Distance(id = 1L, name = "Home", distance = "3.2 km", date = "2026-01-01")
        )
        whenever(getStoredDistancesUseCase()).thenReturn(flowOf(storedDistances))
        whenever(loadDistancesMapper.map(storedDistances)).thenReturn(expected)

        assertEquals(listOf(expected), loader.loadForSelection().toList())
    }

    @Test
    fun `loadForSelection reads only once even if the distances change`() = runTest {
        val first = StoredDistances(listOf(HOME), StoredDistances.RateRequest.NotAvailable)
        val second = StoredDistances(emptyList(), StoredDistances.RateRequest.NotAvailable)
        whenever(getStoredDistancesUseCase()).thenReturn(flowOf(first, second))
        whenever(loadDistancesMapper.map(first)).thenReturn(persistentListOf())

        assertEquals(1, loader.loadForSelection().toList().size)
    }

    @Test
    fun `loadForSelection is empty when the stored distances can't be read`() = runTest {
        whenever(getStoredDistancesUseCase()).thenReturn(flow { throw IllegalStateException("Database error") })

        assertEquals(emptyList<Any>(), loader.loadForSelection().toList())
    }

    @Test
    fun `findPath returns the points of the distance`() = runTest {
        whenever(getPositionListUseCase(1L))
            .thenReturn(PositionListResult.Found(listOf(Position(0.0, 1.0), Position(0.0, 2.0))))

        assertEquals(listOf(Coordinates(0.0, 1.0), Coordinates(0.0, 2.0)), loader.findPath(1L))
    }

    @Test
    fun `findPath returns null for a distance with no positions`() = runTest {
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.NotFound)

        assertNull(loader.findPath(1L))
    }

    @Test
    fun `findPath lets a failure propagate`() = runTest {
        whenever(getPositionListUseCase(1L)).thenAnswer { throw IllegalStateException("Database error") }

        val failure = try {
            loader.findPath(1L)
            null
        } catch (e: IllegalStateException) {
            e
        }

        assertEquals("Database error", failure?.message)
    }

    private fun distancesOf(vararg lists: List<Distance>) = flowOf(*lists)

    private companion object {

        private val HOME = Distance(1L, "Home", "3.2 km", Date(0))
    }
}
