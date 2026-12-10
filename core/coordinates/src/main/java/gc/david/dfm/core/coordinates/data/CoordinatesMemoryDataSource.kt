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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CoordinatesMemoryDataSource {

    private val _coordinates = MutableStateFlow<List<Coordinates>>(emptyList())
    private val _isClosed = MutableStateFlow(false)

    fun observe(): StateFlow<List<Coordinates>> = _coordinates.asStateFlow()

    fun observeClosed(): StateFlow<Boolean> = _isClosed.asStateFlow()

    fun setClosed(closed: Boolean) {
        _isClosed.value = closed
    }

    fun append(coordinates: Coordinates) {
        _coordinates.update { it + coordinates }
        _isClosed.value = false
    }

    fun removeLast() {
        _coordinates.update { it.dropLast(1) }
        _isClosed.value = false
    }

    fun replaceAt(index: Int, coordinates: Coordinates) {
        _coordinates.update { points ->
            require(index in points.indices) { "No point at $index, there are ${points.size}" }
            points.toMutableList().also { it[index] = coordinates }
        }
    }

    fun replaceAll(coordinates: List<Coordinates>) {
        // A copy, so a caller's mutable list can't change the points behind the flow's back
        _coordinates.value = coordinates.toList()
        _isClosed.value = false
    }

    fun clear() {
        _coordinates.update { emptyList() }
        _isClosed.value = false
    }
}
