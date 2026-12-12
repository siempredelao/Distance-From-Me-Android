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

package gc.david.dfm.main.presentation.model

import gc.david.dfm.address.presentation.model.AddressUiModel
import kotlinx.collections.immutable.ImmutableList

/**
 * The dialogs over the map. A dialog is open while its model is not null.
 *
 * @property projectPoint The dialog that asks for a distance and a bearing
 * @property distancesToLoad The saved distances to choose from
 * @property addressSuggestions The addresses that a search found, when it found several
 */
data class MainDialogsUiState(
    val projectPoint: ProjectPointDialogUiModel? = null,
    val distancesToLoad: ImmutableList<DistanceSelectionUiModel>? = null,
    val addressSuggestions: ImmutableList<AddressUiModel>? = null
)
