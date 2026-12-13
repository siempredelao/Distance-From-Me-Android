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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import gc.david.dfm.R
import gc.david.dfm.designsystem.Spacing
import gc.david.dfm.main.presentation.parseProjectionBearingOrNull
import gc.david.dfm.main.presentation.parseProjectionDistanceOrNull

/**
 * Dialog that asks how far, in [distanceUnit], and in which direction to go from the last point, to add a point there.
 * What is typed stays through a rotation. A value that doesn't make sense shows its error when the user confirms,
 * and the dialog stays open until both do.
 */
@Composable
fun ProjectPointDialog(
    distanceUnit: String,
    onConfirm: (distance: Double, bearingInDegrees: Double) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var distanceText by rememberSaveable { mutableStateOf("") }
    var bearingText by rememberSaveable { mutableStateOf("") }
    var hasTriedToConfirm by rememberSaveable { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    val distance = parseProjectionDistanceOrNull(distanceText)
    val bearing = parseProjectionBearingOrNull(bearingText)
    val confirm = {
        if (distance != null && bearing != null) {
            onConfirm(distance, bearing)
        } else {
            hasTriedToConfirm = true
        }
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_project_point_title)) },
        text = {
            // In a window that is short, as a phone in landscape with its keyboard open, the fields scroll. The
            // buttons can still be hidden by the keyboard, whose Done key confirms too.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { distanceText = it },
                    label = { Text(stringResource(R.string.dialog_project_point_distance_label, distanceUnit)) },
                    isError = hasTriedToConfirm && distance == null,
                    supportingText = {
                        if (hasTriedToConfirm && distance == null) {
                            Text(stringResource(R.string.dialog_project_point_distance_error))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                OutlinedTextField(
                    value = bearingText,
                    onValueChange = { bearingText = it },
                    label = { Text(stringResource(R.string.dialog_project_point_bearing_label)) },
                    isError = hasTriedToConfirm && bearing == null,
                    supportingText = {
                        val hasError = hasTriedToConfirm && bearing == null
                        Text(
                            stringResource(
                                if (hasError) {
                                    R.string.dialog_project_point_bearing_error
                                } else {
                                    R.string.dialog_project_point_bearing_supporting
                                }
                            )
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.xs)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { confirm() }) {
                Text(stringResource(R.string.dialog_project_point_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_project_point_cancel))
            }
        },
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
private fun ProjectPointDialogPreview() {
    ProjectPointDialog(distanceUnit = "km", onConfirm = { _, _ -> }, onDismiss = {})
}
