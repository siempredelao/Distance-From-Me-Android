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

package gc.david.dfm.elevation.presentation.components

import java.text.NumberFormat
import java.util.Locale

/**
 * The lowest and highest point of a profile, written for [locale]: what a screen reader says about a chart it can't
 * see. The values have at most one decimal, enough for a near-flat profile in metres and not noise for a steep one.
 *
 * The points come from the UI model; the text is made here, in the composable, because the locale can change while the
 * ViewModel lives on.
 */
internal data class ElevationRange(val lowest: String, val highest: String) {

    companion object {

        /** The range from [lowest] to [highest], or null if the profile has no points. */
        fun of(lowest: Double?, highest: Double?, locale: Locale): ElevationRange? {
            if (lowest == null || highest == null) return null

            val format = NumberFormat.getNumberInstance(locale).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 1
            }
            return ElevationRange(lowest = format.format(lowest), highest = format.format(highest))
        }
    }
}
