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

package gc.david.dfm.showinfo.presentation.model

import gc.david.dfm.core.coordinates.domain.model.Coordinates

data class ShowInfoUiState(
    val originAddress: String = "",
    val destinationAddress: String = "",
    // Null until onStart finds a distance to show
    val measure: MeasureUiModel? = null,
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val shareIntentData: ShareIntentData? = null,
    val showSaveDialog: SaveDialogData? = null,
    val shouldFinish: Boolean = false,
)

data class ShareIntentData(
    val title: String,
    val subject: String,
    val message: String,
)

data class SaveDialogData(
    val positionsList: List<Coordinates>,
    val distance: String
)
