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

import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.flow.collectLatest

/**
 * Whether the navigation rail is expanded, and what follows from it. The scrim, the rail and the buttons' offset all
 * follow [transition], so they move together.
 *
 * @property hasPermanentRail From medium widths on, a collapsed rail stays beside the map and expands over it;
 * narrower windows show the rail only while it is expanded, over the map
 * @property transition It can be seeked, so the back gesture drives it by hand while the finger is down
 */
@Stable
class MainRailState internal constructor(
    private val expanded: MutableState<Boolean>,
    val hasPermanentRail: Boolean,
    internal val transition: Transition<Boolean>,
    private val buttonsOffset: State<Dp>
) {

    val isExpanded: Boolean get() = expanded.value

    /** How far the buttons at the bottom right move to stay clear of the rail. */
    val fabOffsetX: Dp get() = buttonsOffset.value

    fun toggle() {
        expanded.value = !expanded.value
    }

    fun collapse() {
        expanded.value = false
    }

    /** Keeps the map and the search bar clear of the collapsed rail and of the cutout beside it. */
    @Composable
    fun besideRailModifier(): Modifier =
        if (hasPermanentRail) {
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                .padding(start = CollapsedNavigationRailWidth)
        } else {
            Modifier
        }
}

/** The rail's state, kept through rotation and followed by the back gesture. */
@Composable
fun rememberMainRailState(): MainRailState {
    val hasPermanentRail = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val expanded = rememberSaveable { mutableStateOf(false) }
    val seekableState = remember { SeekableTransitionState(expanded.value) }
    val transition = rememberTransition(seekableState, label = "Rail")
    val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    val buttonsOffset = transition.animateDp(label = "FAB offset") { isExpanded ->
        // A permanent rail expands over the map's left edge, clear of the buttons on the right
        if (isExpanded && !hasPermanentRail) NavigationRailWidth else 0.dp
    }

    // Read in a flow, not in the composition, so a gesture's progress doesn't recompose the whole screen
    LaunchedEffect(seekableState, backState) {
        snapshotFlow {
            val gesture = backState.transitionState as? NavigationEventTransitionState.InProgress
            gesture?.latestEvent?.progress to expanded.value
        }.collectLatest { (progress, isExpanded) ->
            if (progress != null) {
                // Collapsing, as far as the finger has gone
                seekableState.seekTo(progress, targetState = false)
            } else {
                // Done, cancelled or just toggled: go to where the state says, from wherever the rail is
                seekableState.animateTo(isExpanded)
            }
        }
    }
    NavigationBackHandler(
        state = backState,
        isBackEnabled = expanded.value,
        onBackCompleted = { expanded.value = false }
    )

    return remember(hasPermanentRail, transition) {
        MainRailState(expanded, hasPermanentRail, transition, buttonsOffset)
    }
}
