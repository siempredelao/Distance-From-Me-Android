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

import androidx.lifecycle.ViewModel
import gc.david.dfm.about.R
import gc.david.dfm.about.domain.IsVideoTutorialEnabledUseCase
import gc.david.dfm.about.presentation.model.AboutUiState
import gc.david.dfm.support.android.presentation.AppVersionProvider
import gc.david.dfm.support.android.presentation.ResourceProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class AboutViewModel(
    private val isVideoTutorialEnabledUseCase: IsVideoTutorialEnabledUseCase,
    appVersionProvider: AppVersionProvider,
    resourceProvider: ResourceProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AboutUiState(
            versionName = appVersionProvider.versionName() ?: resourceProvider.get(R.string.version_unknown),
            showVideoTutorial = isVideoTutorialEnabledUseCase(),
        )
    )
    val uiState: StateFlow<AboutUiState> = _uiState.asStateFlow()

    fun onStart() {
        // Read again, because new values can be downloaded while the screen is in the background
        _uiState.update { it.copy(showVideoTutorial = isVideoTutorialEnabledUseCase()) }
    }
}
