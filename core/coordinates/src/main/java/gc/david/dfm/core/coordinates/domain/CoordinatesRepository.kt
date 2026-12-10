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

package gc.david.dfm.core.coordinates.domain

import gc.david.dfm.core.coordinates.domain.model.Coordinates
import kotlinx.coroutines.flow.StateFlow

interface CoordinatesRepository {

    fun observeDistance(): StateFlow<List<Coordinates>>

    /**
     * Whether the points are a closed shape, with a last leg back to the first point. Any change of the points
     * opens it again, except moving one of them with [replaceAt]: the shape is the same, with a corner elsewhere.
     */
    fun observeClosed(): StateFlow<Boolean>

    /**
     * Closes the shape, or opens it. It doesn't check that the points can make a shape: ask
     * [DistanceCalculator.canEnclose] first.
     */
    fun setClosed(closed: Boolean)

    fun append(coordinates: Coordinates)

    fun removeLast()

    /** Moves the point at [index] to [coordinates]. [index] must be one of the stored points. */
    fun replaceAt(index: Int, coordinates: Coordinates)

    fun replaceAll(coordinates: List<Coordinates>)

    fun clear()
}
