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

package gc.david.dfm.core.address.data

import gc.david.dfm.core.address.data.mapper.AddressCollectionEntityDataMapper
import gc.david.dfm.core.address.domain.AddressRepository
import gc.david.dfm.core.address.domain.model.GeocodingResult
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import timber.log.Timber

class BaseAddressRepository(
    private val remoteDataSource: AddressRemoteDataSource,
    private val mapper: AddressCollectionEntityDataMapper,
) : AddressRepository {

    override suspend fun getNameByCoordinates(coordinates: Coordinates): GeocodingResult =
        mapper.transform(remoteDataSource.getNameByCoordinates(coordinates)).alsoReportRejection()

    override suspend fun getCoordinatesByName(name: String): GeocodingResult =
        mapper.transform(remoteDataSource.getCoordinatesByName(name)).alsoReportRejection()

    private fun GeocodingResult.alsoReportRejection(): GeocodingResult = also {
        if (this is GeocodingResult.Rejected) {
            Timber.tag(TAG).e(GeocodingRejectedException(error))
        }
    }

    private companion object {

        const val TAG = "AddressRepository"
    }
}
