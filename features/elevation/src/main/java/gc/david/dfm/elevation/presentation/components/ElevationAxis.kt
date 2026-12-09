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

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * The vertical axis of the elevation profile: from [min] to [max], with a labelled line every [step].
 *
 * The step is a round number (1, 2, 2.5 or 5 times a power of ten) and both ends are multiples of it, so the labels
 * read well.
 */
internal data class ElevationAxis(val min: Double, val max: Double, val step: Double) {

    val ticks: List<Double>
        get() {
            val count = ((max - min) / step).roundToLong().toInt()
            // Multiplied rather than added up, so the values don't drift away from the multiples
            return (0..count).map { index -> roundTo(min + index * step, step) }
        }

    fun labels(locale: Locale): List<String> {
        val format = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = decimals
        }
        return ticks.map(format::format)
    }

    private val decimals: Int
        get() = decimalsOf(step)

    companion object {

        /**
         * The axis for [elevations], with at most [maxTicks] labelled lines.
         *
         * A profile without slope gets a range around its height, so that its line is drawn in the middle.
         */
        fun of(elevations: List<Double>, maxTicks: Int = 5): ElevationAxis {
            require(maxTicks >= 2) { "An axis needs at least its two ends" }
            if (elevations.isEmpty()) return ElevationAxis(min = 0.0, max = 1.0, step = 1.0)

            var lowest = elevations.min()
            var highest = elevations.max()
            if (lowest == highest) {
                lowest -= 1
                highest += 1
            }

            var step = roundStep((highest - lowest) / (maxTicks - 1))
            while (true) {
                val min = roundTo(floor(lowest / step) * step, step)
                val max = roundTo(ceil(highest / step) * step, step)
                if (((max - min) / step).roundToLong() + 1 <= maxTicks) {
                    return ElevationAxis(min = min, max = max, step = step)
                }
                step = roundStep(step * 1.01)
            }
        }

        /** The smallest round step that is at least [raw]. */
        private fun roundStep(raw: Double): Double {
            val magnitude = 10.0.pow(floor(log10(raw)))
            val multiple = ROUND_MULTIPLES.first { it * magnitude >= raw * (1 - TOLERANCE) }
            // 2.5 × 0.1 is 0.25 here, not 0.25000000000000006, so that the labels get the right decimals
            return BigDecimal(multiple * magnitude).round(MathContext(SIGNIFICANT_DIGITS)).toDouble()
        }

        private fun decimalsOf(step: Double): Int =
            BigDecimal.valueOf(step).stripTrailingZeros().scale().coerceAtLeast(0)

        /** [value] without the floating point error left by the arithmetic, given that it is a multiple of [step]. */
        private fun roundTo(value: Double, step: Double): Double =
            BigDecimal.valueOf(value).setScale(decimalsOf(step), RoundingMode.HALF_UP).toDouble()

        private val ROUND_MULTIPLES = listOf(1.0, 2.0, 2.5, 5.0, 10.0)

        // So that a raw step of 0.30000000000000004 still counts as 0.3
        private const val TOLERANCE = 1e-9
        private const val SIGNIFICANT_DIGITS = 12
    }
}
