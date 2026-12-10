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

package gc.david.dfm.showinfo.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import gc.david.dfm.core.address.domain.GetAddressNameByCoordinatesUseCase
import gc.david.dfm.core.address.domain.model.GeocodingResult
import gc.david.dfm.core.address.presentation.mapper.GeocodingErrorMessageMapper
import gc.david.dfm.core.coordinates.domain.CoordinatesRepository
import gc.david.dfm.core.coordinates.domain.DistanceCalculator
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.settings.domain.SettingsRepository
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.showinfo.R
import gc.david.dfm.showinfo.presentation.mapper.AddressFormatter
import gc.david.dfm.showinfo.presentation.mapper.ShareInfoMessageMapper
import gc.david.dfm.showinfo.presentation.model.MeasureUiModel
import gc.david.dfm.showinfo.presentation.model.SaveDialogData
import gc.david.dfm.showinfo.presentation.model.ShareIntentData
import gc.david.dfm.showinfo.presentation.model.ShowInfoUiState
import gc.david.dfm.support.android.domain.ConnectionManager
import gc.david.dfm.support.android.presentation.ResourceProvider
import gc.david.dfm.support.coroutines.logUnexpectedFailure
import gc.david.dfm.support.coroutines.suspendRunCatching
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ShowInfoViewModel(
    private val getAddressNameByCoordinatesUseCase: GetAddressNameByCoordinatesUseCase,
    private val resourceProvider: ResourceProvider,
    private val connectionManager: ConnectionManager,
    private val addressFormatter: AddressFormatter,
    private val coordinatesRepository: CoordinatesRepository,
    private val geocodingErrorMessageMapper: GeocodingErrorMessageMapper,
    private val shareInfoMessageMapper: ShareInfoMessageMapper,
    private val settingsRepository: SettingsRepository,
    private val unitFormatter: UnitFormatter,
    private val distanceCalculator: DistanceCalculator
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShowInfoUiState())
    val uiState: StateFlow<ShowInfoUiState> = _uiState.asStateFlow()
    private val unitSystem: UnitSystem
        get() = settingsRepository.getUnitSystemPreference()

    // Null until onStart finds a distance to show, for example after process death
    private var inputParams: InputParams? = null

    // Share needs to know which addresses were found: the UI state only has texts, which can also be errors
    private var lookedUpAddresses =
        LookedUpAddresses(
            origin = LookedUpAddress.NotResolved,
            destination = LookedUpAddress.NotResolved
        )

    fun onStart() {
        if (inputParams != null) return

        val positionsList = coordinatesRepository.observeDistance().value
        if (positionsList.isEmpty()) {
            _uiState.update { it.copy(shouldFinish = true) }
            return
        }

        val distanceInMetres = distanceCalculator.calculateTotalDistance(positionsList)
        val distance = unitFormatter.formatDistance(distanceInMetres, unitSystem)
        this.inputParams = InputParams(positionsList, distance)
        // The coordinates and the distance are known without a connection, so show them until the addresses are found
        // A closed shape tells its perimeter instead of a distance, which would only differ by the last leg
        val measure =
            if (coordinatesRepository.observeClosed().value) {
                MeasureUiModel.Shape(formatArea(positionsList), formatPerimeter(positionsList))
            } else {
                MeasureUiModel.Distance(formatDistance(distance))
            }
        _uiState.update {
            it.copy(
                originAddress = formatWithCoordinates(null, positionsList.first()),
                destinationAddress = formatWithCoordinates(null, positionsList.last()),
                measure = measure,
            )
        }

        load(positionsList)
    }

    private fun formatDistance(distance: String) = resourceProvider.get(R.string.info_distance_title, distance)

    private fun formatArea(positionsList: List<Coordinates>) =
        resourceProvider.get(
            R.string.info_area_title,
            unitFormatter.formatArea(distanceCalculator.calculateArea(positionsList), unitSystem)
        )

    private fun formatPerimeter(positionsList: List<Coordinates>) =
        resourceProvider.get(
            R.string.info_perimeter_title,
            unitFormatter.formatDistance(distanceCalculator.calculatePerimeter(positionsList), unitSystem)
        )

    fun onRefresh() {
        val params = inputParams ?: return
        load(params.positionsList)
    }

    private fun load(positionsList: List<Coordinates>) {
        if (!connectionManager.isOnline()) {
            _uiState.update {
                it.copy(userMessage = resourceProvider.get(R.string.toast_network_problems))
            }
            return
        }

        _uiState.update { it.copy(isLoading = true) }

        viewModelScope.launch {
            val originPosition = positionsList.first()
            val destinationPosition = positionsList.last()
            // Each lookup catches its own failure, so one failing doesn't cancel the other
            val originAddressDeferred = async {
                suspendRunCatching { getAddressNameByCoordinatesUseCase(originPosition) }
            }
            val destinationAddressDeferred = async {
                suspendRunCatching { getAddressNameByCoordinatesUseCase(destinationPosition) }
            }
            val (originAddressResult, destinationAddressResult) =
                originAddressDeferred.await() to destinationAddressDeferred.await()

            lookedUpAddresses = LookedUpAddresses(
                origin = originAddressResult.toLookedUpAddress(),
                destination = destinationAddressResult.toLookedUpAddress(),
            )
            _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    originAddress = resolveAddress(originAddressResult, originPosition),
                    destinationAddress = resolveAddress(destinationAddressResult, destinationPosition),
                )
            }
        }
    }

    /** The address, or why there is none, with the coordinates. */
    private fun resolveAddress(result: Result<GeocodingResult>, coordinates: Coordinates): String {
        val addressOrError = result.fold({ geocodingResult ->
            when (geocodingResult) {
                is GeocodingResult.Found -> geocodingResult.addresses.first().formattedAddress
                GeocodingResult.NoResults ->
                    resourceProvider.get(R.string.error_no_address_found_message)
                is GeocodingResult.Rejected -> geocodingErrorMessageMapper.map(geocodingResult.error)
            }
        }, { error ->
            logUnexpectedFailure(TAG, error)
            geocodingErrorMessageMapper.unexpectedFailureMessage()
        })

        return formatWithCoordinates(addressOrError, coordinates)
    }

    private fun formatWithCoordinates(text: String?, coordinates: Coordinates): String =
        addressFormatter.format(text, coordinates.latitude, coordinates.longitude)

    private fun Result<GeocodingResult>.toLookedUpAddress(): LookedUpAddress =
        when (val result = getOrNull()) {
            is GeocodingResult.Found -> LookedUpAddress.Resolved(result.addresses.first().formattedAddress)
            GeocodingResult.NoResults, is GeocodingResult.Rejected, null -> LookedUpAddress.NotResolved
        }

    private fun LookedUpAddress.toShareText(coordinates: Coordinates): String {
        val address = when (this) {
            is LookedUpAddress.Resolved -> formattedAddress
            LookedUpAddress.NotResolved -> null
        }
        return formatWithCoordinates(address, coordinates)
    }

    fun onShare() {
        val params = inputParams ?: return
        val subject = shareInfoMessageMapper.getSubject()
        val originAddress = lookedUpAddresses.origin.toShareText(params.positionsList.first())
        val destinationAddress = lookedUpAddresses.destination.toShareText(params.positionsList.last())
        val message =
            when (val measure = _uiState.value.measure) {
                is MeasureUiModel.Shape -> shareInfoMessageMapper.mapShapeMessage(
                    originAddress = originAddress,
                    destinationAddress = destinationAddress,
                    areaMessage = measure.areaMessage,
                    perimeterMessage = measure.perimeterMessage,
                )
                else -> shareInfoMessageMapper.mapDistanceMessage(
                    originAddress = originAddress,
                    destinationAddress = destinationAddress,
                    distance = params.distance,
                )
            }

        _uiState.update {
            it.copy(
                shareIntentData = ShareIntentData(
                    title = resourceProvider.get(R.string.action_bar_item_social_share_title),
                    subject = subject,
                    message = message,
                )
            )
        }
    }

    fun onShareDialogShown() {
        _uiState.update { it.copy(shareIntentData = null) }
    }

    fun onSave() {
        val params = inputParams ?: return
        _uiState.update { it.copy(showSaveDialog = SaveDialogData(params.positionsList, params.distance)) }
    }

    fun onSaveDialogDismissed() {
        _uiState.update { it.copy(showSaveDialog = null) }
    }

    fun onUserMessageShown() {
        _uiState.update { it.copy(userMessage = null) }
    }

    companion object {

        private const val TAG = "ShowInfoViewModel"
    }

    data class InputParams(val positionsList: List<Coordinates>, val distance: String)

    private data class LookedUpAddresses(
        val origin: LookedUpAddress,
        val destination: LookedUpAddress
    )

    private sealed interface LookedUpAddress {

        data class Resolved(val formattedAddress: String) : LookedUpAddress

        /** The lookup failed, found nothing, or hasn't finished. */
        data object NotResolved : LookedUpAddress
    }
}
