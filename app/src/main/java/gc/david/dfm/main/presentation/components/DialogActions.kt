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

package gc.david.dfm.main.presentation.components

import androidx.compose.runtime.Immutable
import gc.david.dfm.address.presentation.model.AddressUiModel

/** What the user does in the dialogs that [MainDialogs] shows. */
@Immutable
data class DialogActions(
    val onDistanceSelected: (id: Long, name: String) -> Unit,
    val onRateAppClick: () -> Unit,
    val onDistanceSelectionDismiss: () -> Unit,
    val onAddressSelected: (AddressUiModel) -> Unit,
    val onAddressSuggestionsDismiss: () -> Unit,
    val onProjectPoint: (distance: Double, bearingInDegrees: Double) -> Unit,
    val onProjectPointDismiss: () -> Unit
)
