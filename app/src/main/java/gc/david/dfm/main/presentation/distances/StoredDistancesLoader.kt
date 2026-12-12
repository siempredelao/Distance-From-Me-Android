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
import gc.david.dfm.core.distances.domain.model.PositionListResult
import gc.david.dfm.main.domain.GetStoredDistancesUseCase
import gc.david.dfm.main.presentation.mapper.LoadDistancesMapper
import gc.david.dfm.main.presentation.model.DistanceSelectionUiModel
import gc.david.dfm.support.coroutines.logUnexpectedFailure
import gc.david.dfm.toCoordinates
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import timber.log.Timber

/** What the map screen reads from the distances that the user saved: whether there are any, the list and a path. */
class StoredDistancesLoader(
    private val getDistancesUseCase: GetDistancesUseCase,
    private val getStoredDistancesUseCase: GetStoredDistancesUseCase,
    private val getPositionListUseCase: GetPositionListUseCase,
    private val loadDistancesMapper: LoadDistancesMapper
) {

    /**
     * Whether there are distances to load, as they are saved and deleted. A database that can't be read ends the
     * flow without a value, instead of crashing the app.
     */
    fun observeHasDistances(): Flow<Boolean> =
        getDistancesUseCase()
            .map { it.isNotEmpty() }
            .catch { logUnexpectedFailure(TAG, it) }

    /** The distances for the user to choose from, read once. A failure leaves the flow empty. */
    fun loadForSelection(): Flow<ImmutableList<DistanceSelectionUiModel>> =
        getStoredDistancesUseCase()
            .map(loadDistancesMapper::map)
            .catch { Timber.tag(TAG).e(it) }
            .take(1)

    /**
     * The points of the distance [id], or null when it has none. Failures propagate: the caller decides what to do
     * with them.
     */
    suspend fun findPath(id: Long): List<Coordinates>? =
        when (val result = getPositionListUseCase(id)) {
            is PositionListResult.Found -> result.positions.toCoordinates()

            PositionListResult.NotFound -> {
                Timber.tag(TAG).w("Distance $id has no positions")
                null
            }
        }

    private companion object {

        private const val TAG = "StoredDistancesLoader"
    }
}
