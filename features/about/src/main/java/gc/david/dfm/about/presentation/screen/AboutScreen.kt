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

package gc.david.dfm.about.presentation.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import gc.david.dfm.about.R
import gc.david.dfm.about.presentation.model.AboutUiState
import gc.david.dfm.designsystem.ContentMaxWidth
import gc.david.dfm.designsystem.DfmTheme
import gc.david.dfm.designsystem.Spacing
import gc.david.dfm.designsystem.plus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    uiState: AboutUiState,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenEmail: () -> Unit,
    onOpenSourceLicenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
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
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .wrapContentWidth()
                .widthIn(max = ContentMaxWidth)
                .consumeWindowInsets(innerPadding),
            contentPadding = innerPadding + PaddingValues(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                HeaderSection()
            }
            item {
                InfoCard(
                    title = stringResource(R.string.greeting_title),
                    text = stringResource(R.string.greeting_message),
                )
            }
            item {
                InfoCard(
                    title = stringResource(R.string.version_title),
                    text = uiState.versionName,
                )
            }
            item {
                InfoCard(
                    title = stringResource(R.string.whats_new_title),
                    text = stringResource(R.string.whats_new_message),
                )
            }
            item {
                LinksCard(
                    showVideoTutorial = uiState.showVideoTutorial,
                    onOpenLink = onOpenLink,
                    onOpenSourceLicenses = onOpenSourceLicenses,
                )
            }
            item {
                InfoCard(
                    title = stringResource(R.string.translations_title),
                    text = stringResource(R.string.translations_message),
                    onClick = onOpenEmail,
                )
            }
        }
    }
}

@Composable
private fun HeaderSection() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(Spacing.l),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = gc.david.dfm.designsystem.R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth(0.35f)
                    .height(72.dp),
                contentScale = ContentScale.Fit,
            )

            Spacer(modifier = Modifier.height(Spacing.s))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun CommonCard(
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(Spacing.m)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    val cardContent: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            content()
        }
    }
    // The clickable Card overload clips the ripple to the shape and gives the card a button role
    if (onClick != null) {
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = shape, colors = colors, content = cardContent)
    } else {
        Card(modifier = Modifier.fillMaxWidth(), shape = shape, colors = colors, content = cardContent)
    }
}

@Composable
private fun InfoCard(title: String, text: String, onClick: (() -> Unit)? = null) {
    CommonCard(onClick = onClick) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

private const val GITHUB_PROFILE_URL = "https://github.com/siempredelao"
private const val GOOGLE_PLAY_URL = "https://play.google.com/store/apps/details?id=gc.david.dfm"
private const val PRIVACY_POLICY_URL =
    "https://github.com/siempredelao/Distance-From-Me-Android/blob/master/PRIVACY_POLICY.md"

@Composable
private fun LinksCard(
    showVideoTutorial: Boolean,
    onOpenLink: (String) -> Unit,
    onOpenSourceLicenses: () -> Unit,
) {
    CommonCard {
        Text(
            text = stringResource(R.string.links_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )

        LinkAction(
            label = stringResource(R.string.link_github),
            onClick = { onOpenLink(GITHUB_PROFILE_URL) },
        )

        if (showVideoTutorial) {
            // The label says the video's language, and each translation picks its video
            val videoTutorialUrl = stringResource(R.string.link_video_tutorial_url)
            LinkAction(
                label = stringResource(R.string.link_video_tutorial),
                onClick = { onOpenLink(videoTutorialUrl) },
            )
        }

        LinkAction(
            label = stringResource(R.string.link_google_play),
            onClick = { onOpenLink(GOOGLE_PLAY_URL) },
        )

        LinkAction(
            label = stringResource(R.string.link_open_source_licenses),
            onClick = onOpenSourceLicenses,
        )

        LinkAction(
            label = stringResource(R.string.link_privacy_policy),
            onClick = { onOpenLink(PRIVACY_POLICY_URL) },
        )
    }
}

@Composable
private fun LinkAction(
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@PreviewLightDark
@Composable
private fun AboutScreenPreview() {
    DfmTheme {
        AboutScreen(
            uiState = AboutUiState(versionName = "1.0.0", showVideoTutorial = false),
            onBack = {},
            onOpenLink = {},
            onOpenEmail = {},
            onOpenSourceLicenses = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AboutScreenWithVideoTutorialPreview() {
    DfmTheme {
        AboutScreen(
            uiState = AboutUiState(versionName = "1.0.0", showVideoTutorial = true),
            onBack = {},
            onOpenLink = {},
            onOpenEmail = {},
            onOpenSourceLicenses = {},
        )
    }
}
