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

package gc.david.dfm.main.presentation

/**
 * Reads a decimal number as a person types it: digits with one point or comma as the separator, whatever the
 * locale, and nothing else. A thousands separator or a sign is not a number here, so "1,5" is one and a half and
 * "1.000,5" is nothing.
 */
fun parseDecimalOrNull(text: String): Double? {
    val trimmed = text.trim()
    if (!DECIMAL.matches(trimmed)) return null
    return trimmed.replace(',', '.').toDouble().takeIf { it.isFinite() }
}

/** The distance to project a point, which must be something to travel. */
fun parseProjectionDistanceOrNull(text: String): Double? = parseDecimalOrNull(text)?.takeIf { it > 0.0 }

/** The bearing to project a point, in degrees clockwise from north. 360 is north again. */
fun parseProjectionBearingOrNull(text: String): Double? = parseDecimalOrNull(text)?.takeIf { it in 0.0..360.0 }

private val DECIMAL = Regex("""\d+([.,]\d*)?|[.,]\d+""")
