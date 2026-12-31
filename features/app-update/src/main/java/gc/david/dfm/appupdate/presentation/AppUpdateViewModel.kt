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

package gc.david.dfm.appupdate.presentation

import androidx.lifecycle.ViewModel
import gc.david.dfm.appupdate.domain.CompleteAppUpdateUseCase
import gc.david.dfm.appupdate.domain.ObserveAppUpdateUseCase
import gc.david.dfm.appupdate.domain.RefuseAppUpdateUseCase
import gc.david.dfm.appupdate.domain.model.AppUpdateStatus
import gc.david.dfm.appupdate.presentation.model.AppUpdateUiState
import gc.david.dfm.support.coroutines.launchCatching
import gc.david.dfm.support.coroutines.logUnexpectedFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import timber.log.Timber

class AppUpdateViewModel(
    private val observeAppUpdateUseCase: ObserveAppUpdateUseCase,
    private val completeAppUpdateUseCase: CompleteAppUpdateUseCase,
    private val refuseAppUpdateUseCase: RefuseAppUpdateUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private var isOffered = false

    /** Follows the update until cancelled, so it has to be called while the screen is visible. */
    suspend fun trackUpdate() {
        observeAppUpdateUseCase()
            // Expected without Play or without a connection, so the exception isn't reported
            .catch { Timber.tag(TAG).w("Couldn't follow the update: %s", it) }
            .collect { status ->
                _uiState.value = AppUpdateUiState(
                    offerUpdate = status is AppUpdateStatus.Available && !isOffered,
                    readyToInstall = status == AppUpdateStatus.Downloaded,
                )
            }
    }

    fun onOfferShown() {
        isOffered = true
        _uiState.update { it.copy(offerUpdate = false) }
    }

    fun onOfferRefused() {
        refuseAppUpdateUseCase()
    }

    fun onReadyShown() {
        _uiState.update { it.copy(readyToInstall = false) }
    }

    fun onRestartClick() {
        launchCatching(onError = { logUnexpectedFailure(TAG, it) }) {
            completeAppUpdateUseCase()
        }
    }

    private companion object {

        const val TAG = "AppUpdateViewModel"
    }
}
