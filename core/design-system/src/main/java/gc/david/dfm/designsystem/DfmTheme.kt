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

package gc.david.dfm.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DfmLightColorScheme = lightColorScheme(
    primary = DfmGreen,
    onPrimary = DfmOnPrimary,
    primaryContainer = DfmGreenLight,
    onPrimaryContainer = DfmGreenDark,
    secondary = DfmAccent,
    background = DfmBackground,
    onBackground = DfmOnBackground,
    surface = DfmSurface,
    onSurface = DfmOnSurface,
)

// The brand green stays the primary colour, so the green top bars look the same in both modes; no dynamic colour
private val DfmDarkColorScheme = darkColorScheme(
    primary = DfmGreen,
    onPrimary = DfmOnPrimary,
    primaryContainer = DfmGreenDark,
    onPrimaryContainer = DfmGreenLight,
    secondary = DfmAccent,
    background = DfmBackgroundDark,
    onBackground = DfmOnBackgroundDark,
    surface = DfmSurfaceDark,
    onSurface = DfmOnSurfaceDark,
)

@Composable
fun DfmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DfmDarkColorScheme else DfmLightColorScheme,
        typography = DfmTypography,
        content = content,
    )
}
