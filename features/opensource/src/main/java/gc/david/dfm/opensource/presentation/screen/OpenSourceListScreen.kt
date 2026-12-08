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

package gc.david.dfm.opensource.presentation.screen

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import gc.david.dfm.designsystem.ContentMaxWidth
import gc.david.dfm.designsystem.DfmTheme
import gc.david.dfm.designsystem.Spacing
import gc.david.dfm.designsystem.plus
import gc.david.dfm.opensource.R
import gc.david.dfm.opensource.presentation.model.OpenSourceLibraryUiModel
import gc.david.dfm.opensource.presentation.model.OpenSourceUiState
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.OpenSourceListScreen(
    uiState: OpenSourceUiState,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onLibraryClick: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.opensource_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.opensource_navigate_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (uiState) {
            is OpenSourceUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is OpenSourceUiState.Content -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .wrapContentWidth()
                        .widthIn(max = ContentMaxWidth)
                        .consumeWindowInsets(innerPadding),
                    contentPadding = innerPadding + PaddingValues(Spacing.m),
                ) {
                    itemsIndexed(uiState.libraries) { index, library ->
                        OpenSourceLibraryCard(
                            library = library,
                            index = index,
                            animatedVisibilityScope = animatedVisibilityScope,
                            onClick = { onLibraryClick(index) },
                        )
                    }
                }
            }

            is OpenSourceUiState.Error -> {
                LaunchedEffect(uiState.message) {
                    snackbarHostState.showSnackbar(uiState.message)
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.OpenSourceLibraryCard(
    library: OpenSourceLibraryUiModel,
    index: Int,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.s),
        shape = RoundedCornerShape(Spacing.xs),
        // The clickable Card drops to 0dp when pressed by default; keep the shadow while it ripples
        elevation = CardDefaults.cardElevation(
            defaultElevation = Spacing.xs,
            pressedElevation = Spacing.xs,
            focusedElevation = Spacing.xs,
            hoveredElevation = Spacing.xs,
        ),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = Spacing.m,
                vertical = Spacing.l,
            ),
        ) {
            Text(
                text = library.name,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.sharedElement(
                    rememberSharedContentState(key = "name_$index"),
                    animatedVisibilityScope = animatedVisibilityScope,
                ),
            )
            Text(
                text = library.version,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = Spacing.s),
            )
            Text(
                text = library.description,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = Spacing.m),
            )
            Text(
                text = library.licenseTitle,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.m)
                    .sharedElement(
                        rememberSharedContentState(key = "license_$index"),
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun OpenSourceListScreenLoadingPreview() {
    DfmTheme {
        androidx.compose.animation.SharedTransitionLayout {
            androidx.compose.animation.AnimatedVisibility(visible = true) {
                OpenSourceListScreen(
                    uiState = OpenSourceUiState.Loading,
                    animatedVisibilityScope = this,
                    onLibraryClick = {},
                    onBack = {},
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun OpenSourceListScreenContentPreview() {
    DfmTheme {
        androidx.compose.animation.SharedTransitionLayout {
            androidx.compose.animation.AnimatedVisibility(visible = true) {
                OpenSourceListScreen(
                    uiState = OpenSourceUiState.Content(
                        libraries = persistentListOf(
                            OpenSourceLibraryUiModel(
                                name = "Kotlin",
                                description = "The Kotlin Programming Language",
                                author = "JetBrains",
                                version = "1.9.0",
                                link = "https://kotlinlang.org/",
                                licenseTitle = "Apache License 2.0",
                                licenseDescription = "Licensed under the Apache License, Version 2.0",
                                year = "2024"
                            ),
                            OpenSourceLibraryUiModel(
                                name = "Compose",
                                description = "Android's modern toolkit for building native UI",
                                author = "Google",
                                version = "1.5.0",
                                link = "https://developer.android.com/jetpack/compose",
                                licenseTitle = "Apache License 2.0",
                                licenseDescription = "Licensed under the Apache License, Version 2.0",
                                year = "2024"
                            ),
                        )
                    ),
                    animatedVisibilityScope = this,
                    onLibraryClick = {},
                    onBack = {},
                )
            }
        }
    }
}
