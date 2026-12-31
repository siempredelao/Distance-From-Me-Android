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

import gc.david.dfm.appupdate.domain.CompleteAppUpdateUseCase
import gc.david.dfm.appupdate.domain.ObserveAppUpdateUseCase
import gc.david.dfm.appupdate.domain.RefuseAppUpdateUseCase
import gc.david.dfm.appupdate.domain.model.AppUpdateStatus
import gc.david.dfm.appupdate.presentation.model.AppUpdateUiState
import gc.david.dfm.support.test.CoroutineExtension
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException

class AppUpdateViewModelTest {

    @JvmField
    @RegisterExtension
    val coroutineExtension = CoroutineExtension()

    private val observeAppUpdateUseCase = mock<ObserveAppUpdateUseCase>()
    private val completeAppUpdateUseCase = mock<CompleteAppUpdateUseCase>()
    private val refuseAppUpdateUseCase = mock<RefuseAppUpdateUseCase>()

    private val viewModel =
        AppUpdateViewModel(observeAppUpdateUseCase, completeAppUpdateUseCase, refuseAppUpdateUseCase)

    @Test
    fun `offers an available update`() = runTest {
        givenStatus(AVAILABLE)

        viewModel.trackUpdate()

        assertEquals(AppUpdateUiState(offerUpdate = true), viewModel.uiState.value)
    }

    @Test
    fun `offers an update only once`() = runTest {
        givenStatus(AVAILABLE)
        viewModel.trackUpdate()

        viewModel.onOfferShown()
        viewModel.trackUpdate()

        assertEquals(AppUpdateUiState(), viewModel.uiState.value)
    }

    @Test
    fun `says a downloaded update is ready every time it is tracked`() = runTest {
        givenStatus(AppUpdateStatus.Downloaded)
        viewModel.trackUpdate()
        assertEquals(AppUpdateUiState(readyToInstall = true), viewModel.uiState.value)

        viewModel.onReadyShown()
        assertEquals(AppUpdateUiState(), viewModel.uiState.value)
        viewModel.trackUpdate()

        assertEquals(AppUpdateUiState(readyToInstall = true), viewModel.uiState.value)
    }

    @Test
    fun `shows nothing without an update or while it is downloading`() = runTest {
        listOf(AppUpdateStatus.NotAvailable, AppUpdateStatus.Downloading).forEach {
            givenStatus(AVAILABLE, it)

            viewModel.trackUpdate()

            assertEquals(AppUpdateUiState(), viewModel.uiState.value)
        }
    }

    @Test
    fun `shows nothing when the update can't be followed`() = runTest {
        whenever(observeAppUpdateUseCase()).thenReturn(flow { throw IOException("no Play") })

        viewModel.trackUpdate()

        assertEquals(AppUpdateUiState(), viewModel.uiState.value)
    }

    @Test
    fun `remembers a refusal`() {
        viewModel.onOfferRefused()

        verify(refuseAppUpdateUseCase).invoke()
    }

    @Test
    fun `installs the update on restart`() = runTest {
        viewModel.onRestartClick()

        verify(completeAppUpdateUseCase).invoke()
    }

    private fun givenStatus(vararg statuses: AppUpdateStatus) {
        whenever(observeAppUpdateUseCase()).thenReturn(flowOf(*statuses))
    }

    private companion object {

        val AVAILABLE = AppUpdateStatus.Available(stalenessDays = 5)
    }
}
