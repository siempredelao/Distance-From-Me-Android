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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import gc.david.dfm.main.presentation.model.SideNavigationItemId
import gc.david.dfm.main.presentation.model.SideNavigationUiState

/**
 * The scrim over the map and the navigation rail on top of it, in the box of the screen. A permanent rail stays
 * beside the map and expands over it; otherwise the rail slides in from the left while it is expanded.
 */
@Composable
fun BoxScope.MainRailHost(
    state: MainRailState,
    sideNavigationState: SideNavigationUiState,
    actions: RailActions,
) {
    val railTransition = state.transition

    // This is just a scrim overlay that appears when the navigation rail is visible.
    // It swallows pointer events and captures clicks to close the rail.
    // Therefore, the map becomes unclickable.
    railTransition.AnimatedVisibility(
        visible = { it },
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(1f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DrawerDefaults.scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = state::collapse
                )
        )
    }

    // Navigation rail, on top of the scrim
    val onItemClick = { itemId: SideNavigationItemId ->
        actions.onItemClick(itemId)
        state.collapse()
    }
    if (state.hasPermanentRail) {
        MainNavigationRail(
            railTransition = railTransition,
            collapses = true,
            sideNavigationState = sideNavigationState,
            onItemClick = onItemClick,
            onToggle = state::toggle,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .zIndex(2f)
        )
    } else {
        // Slides in from the left while expanded
        railTransition.AnimatedVisibility(
            visible = { it },
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .zIndex(2f)
        ) {
            MainNavigationRail(
                railTransition = railTransition,
                collapses = false,
                sideNavigationState = sideNavigationState,
                onItemClick = onItemClick,
                onToggle = state::toggle
            )
        }
    }
}

/**
 * The navigation rail, following [railTransition]. A rail that [collapses] animates between its collapsed and
 * expanded widths; otherwise it is always expanded. Its width is read here so each animation frame only
 * recomposes the rail.
 */
@Composable
private fun MainNavigationRail(
    railTransition: Transition<Boolean>,
    collapses: Boolean,
    sideNavigationState: SideNavigationUiState,
    onItemClick: (SideNavigationItemId) -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A finished animation goes back to its first value if the transition's duration changes later, so it is made
    // again, from the state the rail is in, each time the transition starts or ends
    val isSettled by remember(railTransition) {
        derivedStateOf { railTransition.currentState == railTransition.targetState }
    }
    val width by key(isSettled) {
        railTransition.animateDp(label = "Rail width") { expanded ->
            if (expanded || !collapses) NavigationRailWidth else CollapsedNavigationRailWidth
        }
    }
    // Labels appear once the rail is nearly expanded, so they don't wrap, and go as soon as it starts collapsing
    val showsLabels = !collapses || (railTransition.targetState && width >= NavigationRailWidth * 0.9f)
    AppNavigationRail(
        selectedItemId = sideNavigationState.selectedItemId,
        onItemClick = onItemClick,
        isExpanded = showsLabels,
        onToggle = onToggle,
        width = width,
        showLoadMenuItem = sideNavigationState.showLoadMenuItem,
        showDebugOptions = sideNavigationState.showDebugOptions,
        modifier = modifier
    )
}
