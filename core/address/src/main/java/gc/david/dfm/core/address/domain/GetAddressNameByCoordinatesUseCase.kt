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

package gc.david.dfm.core.address.domain

import gc.david.dfm.core.address.domain.model.GeocodingError
import gc.david.dfm.core.address.domain.model.GeocodingResult
import gc.david.dfm.core.address.domain.model.limitedTo
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.geocoding.domain.IsGoogleApiEnabledUseCase

class GetAddressNameByCoordinatesUseCase(
    private val repository: AddressRepository,
    private val isGoogleApiEnabled: IsGoogleApiEnabledUseCase,
) {

    suspend operator fun invoke(coordinates: Coordinates): GeocodingResult =
        if (isGoogleApiEnabled()) {
            repository.getNameByCoordinates(coordinates).limitedTo(MAX_BY_COORD)
        } else {
            GeocodingResult.Rejected(GeocodingError.KILL_SWITCHED)
        }

    companion object {

        private const val MAX_BY_COORD = 1
    }
}
