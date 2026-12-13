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
package gc.david.dfm.about.presentation

import gc.david.dfm.about.R
import gc.david.dfm.about.domain.IsVideoTutorialEnabledUseCase
import gc.david.dfm.about.presentation.model.AboutUiState
import gc.david.dfm.support.android.presentation.AppVersionProvider
import gc.david.dfm.support.android.presentation.ResourceProvider
import gc.david.dfm.support.test.CoroutineExtension
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class AboutViewModelTest {

    @JvmField
    @RegisterExtension
    val coroutineExtension = CoroutineExtension()

    private val isVideoTutorialEnabledUseCase = mock<IsVideoTutorialEnabledUseCase>()
    private val appVersionProvider = mock<AppVersionProvider>()
    private val resourceProvider = mock<ResourceProvider>()

    private fun createViewModel() =
        AboutViewModel(isVideoTutorialEnabledUseCase, appVersionProvider, resourceProvider)

    @Test
    fun `shows the version name and hides the video tutorial`() {
        whenever(appVersionProvider.versionName()).thenReturn("1.2.3")
        whenever(isVideoTutorialEnabledUseCase()).thenReturn(false)

        val viewModel = createViewModel()

        assertEquals(AboutUiState("1.2.3", showVideoTutorial = false), viewModel.uiState.value)
    }

    @Test
    fun `shows the video tutorial when it is enabled`() {
        whenever(appVersionProvider.versionName()).thenReturn("1.2.3")
        whenever(isVideoTutorialEnabledUseCase()).thenReturn(true)

        val viewModel = createViewModel()

        assertEquals(AboutUiState("1.2.3", showVideoTutorial = true), viewModel.uiState.value)
    }

    @Test
    fun `says the version is unknown when the app has none`() {
        whenever(appVersionProvider.versionName()).thenReturn(null)
        whenever(resourceProvider.get(R.string.version_unknown)).thenReturn("Unknown")

        val viewModel = createViewModel()

        assertEquals("Unknown", viewModel.uiState.value.versionName)
    }

    @Test
    fun `reads the gate again on start`() {
        whenever(appVersionProvider.versionName()).thenReturn("1.2.3")
        whenever(isVideoTutorialEnabledUseCase()).thenReturn(false, true)
        val viewModel = createViewModel()

        viewModel.onStart()

        assertEquals(AboutUiState("1.2.3", showVideoTutorial = true), viewModel.uiState.value)
    }
}
