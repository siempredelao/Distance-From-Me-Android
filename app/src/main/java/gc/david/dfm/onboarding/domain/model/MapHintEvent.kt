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

package gc.david.dfm.onboarding.domain.model

/**
 * What the user does that may leave a hint with nothing more to teach.
 */
sealed interface MapHintEvent {

    data class HintClosed(val hint: MapHint) : MapHintEvent

    /** A tap on the map. [situation] is the one the user tapped on, before the tap changed it. */
    data class MapTapped(val situation: MapSituation) : MapHintEvent

    /** A long press on the map. [situation] is the one the user pressed on, before the press changed it. */
    data class MapLongPressed(val situation: MapSituation) : MapHintEvent

    data object DetailsOpened : MapHintEvent

    /** The user dropped a point somewhere else, wherever the path was. */
    data object PointMoved : MapHintEvent

    /** The user switched the line of sight on the elevation chart on or off. */
    data object LineOfSightSwitched : MapHintEvent
}
