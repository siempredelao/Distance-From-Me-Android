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

import gc.david.dfm.core.coordinates.domain.CoordinatesRepository
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import kotlinx.coroutines.flow.StateFlow

class BaseCoordinatesRepository(
    private val memoryDataSource: CoordinatesMemoryDataSource
) : CoordinatesRepository {

    override fun observeDistance(): StateFlow<List<Coordinates>> = memoryDataSource.observe()

    override fun observeClosed(): StateFlow<Boolean> = memoryDataSource.observeClosed()

    override fun setClosed(closed: Boolean) = memoryDataSource.setClosed(closed)

    override fun append(coordinates: Coordinates) = memoryDataSource.append(coordinates)

    override fun removeLast() = memoryDataSource.removeLast()

    override fun replaceAt(index: Int, coordinates: Coordinates) =
        memoryDataSource.replaceAt(index, coordinates)

    override fun replaceAll(coordinates: List<Coordinates>) =
        memoryDataSource.replaceAll(coordinates)

    override fun clear() = memoryDataSource.clear()
}
