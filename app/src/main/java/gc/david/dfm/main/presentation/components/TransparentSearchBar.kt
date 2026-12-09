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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import gc.david.dfm.R
import gc.david.dfm.designsystem.DfmOnSurface
import gc.david.dfm.onboarding.domain.model.MapHint
import gc.david.dfm.onboarding.presentation.components.MapHintPill
import gc.david.dfm.onboarding.presentation.textRes

/**
 * Transparent search bar with gradient background for readability.
 * Default: menu and search icons, with the [hint] in a pill as the title. Active: back to collapse and an outlined search
 * field, which takes the title's place, so the two are never on screen together. The caller keeps [isSearchActive].
 * Without [onMenuClick] there is no menu icon, for layouts where the navigation rail is always on screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransparentSearchBar(
    isSearchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    onMenuClick: (() -> Unit)?,
    onSearchQuery: (String) -> Unit,
    hint: MapHint?,
    onHintClose: (MapHint) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchText by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    BackHandler(enabled = isSearchActive) {
        onSearchActiveChange(false)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black,
                        Color.Black.copy(alpha = 0.3F)
                    )
                )
            ),
        contentAlignment = Alignment.TopStart
    ) {
        CenterAlignedTopAppBar(
            title = {
                if (isSearchActive) {
                    LaunchedEffect(Unit) {
                        focusRequester.requestFocus()
                    }
                    // The title is centred in the bar, so the field takes the whole slot to stay at its start
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            placeholder = {
                                Text(stringResource(R.string.action_bar_search_hint))
                            },
                            singleLine = true,
                            trailingIcon = {
                                if (searchText.isNotEmpty()) {
                                    IconButton(onClick = { searchText = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.search_bar_clear)
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (searchText.isNotBlank()) {
                                        onSearchQuery(searchText)
                                        onSearchActiveChange(false)
                                        searchText = ""
                                    }
                                }
                            ),
                            // The field stays white over the map in dark mode too, so its text, hint and icon keep the
                            // light theme's dark colours instead of the dark theme's light ones
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = DfmOnSurface,
                                unfocusedTextColor = DfmOnSurface,
                                focusedPlaceholderColor = SearchFieldHintColor,
                                unfocusedPlaceholderColor = SearchFieldHintColor,
                                focusedTrailingIconColor = SearchFieldHintColor,
                                unfocusedTrailingIconColor = SearchFieldHintColor,
                                focusedContainerColor = Color.White.copy(alpha = 0.9f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.8f)
                            ),
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .focusRequester(focusRequester)
                        )
                    }
                } else {
                    HintTitle(hint = hint, onClose = onHintClose)
                }
            },
            navigationIcon = {
                if (isSearchActive) {
                    IconButton(onClick = { onSearchActiveChange(false) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.search_bar_close),
                            tint = Color.White
                        )
                    }
                } else if (onMenuClick != null) {
                    IconButton(onClick = onMenuClick) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = stringResource(R.string.search_bar_open_menu),
                            tint = Color.White
                        )
                    }
                }
            },
            actions = {
                if (!isSearchActive) {
                    IconButton(onClick = { onSearchActiveChange(true) }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.action_bar_search_title),
                            tint = Color.White
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White
            )
        )
    }
}

@Composable
private fun HintTitle(hint: MapHint?, onClose: (MapHint) -> Unit) {
    // The title that goes away keeps showing its hint until it is gone
    AnimatedContent(
        targetState = hint,
        // Only appearing and going away animate: a hint that turns into another one swaps at once
        contentKey = { it != null },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "MapHint"
    ) { shownHint ->
        shownHint?.let {
            MapHintPill(
                text = stringResource(it.textRes),
                // A hint that has to be done once can be closed; one that only waits for something can't
                onClose = if (it.isShownOnce) ({ onClose(it) }) else null
            )
        }
    }
}

// Material's onSurfaceVariant in a light scheme, which light mode already uses for the hint and the clear icon
private val SearchFieldHintColor = Color(0xFF49454F)

@Preview(showBackground = true)
@Composable
private fun TransparentSearchBarPreview() {
    TransparentSearchBar(
        isSearchActive = false,
        onSearchActiveChange = {},
        onMenuClick = {},
        onSearchQuery = {},
        hint = null,
        onHintClose = {}
    )
}

@Preview(showBackground = true)
@Composable
private fun TransparentSearchBarWithHintPreview() {
    TransparentSearchBar(
        isSearchActive = false,
        onSearchActiveChange = {},
        onMenuClick = {},
        onSearchQuery = {},
        hint = MapHint.OPEN_DETAILS,
        onHintClose = {}
    )
}

@Preview(showBackground = true)
@Composable
private fun TransparentSearchBarActivePreview() {
    TransparentSearchBar(
        isSearchActive = true,
        onSearchActiveChange = {},
        onMenuClick = {},
        onSearchQuery = {},
        hint = MapHint.OPEN_DETAILS,
        onHintClose = {}
    )
}
