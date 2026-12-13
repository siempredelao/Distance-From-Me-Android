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

package gc.david.dfm.core.units.domain

import gc.david.dfm.core.units.domain.model.UnitSystem

/**
 * Pure domain logic for unit conversions between metric and imperial systems.
 * Contains conversion logic without any formatting or presentation concerns.
 */
class UnitConverter {

    /**
     * Converts distance in meters to the appropriate unit based on the unit system.
     * Returns raw values without formatting.
     *
     * @param metres Distance in meters.
     * @param system Unit system to convert to.
     * @return Pair of (converted value, unit symbol).
     */
    fun convertDistance(metres: Double, system: UnitSystem): Pair<Double, String> {
        return when (system) {
            UnitSystem.IMPERIAL if metres >= MILE_IN_METRES -> (metres / MILE_IN_METRES) to "mi"
            UnitSystem.IMPERIAL -> (metres * YARDS_PER_METRE) to "yd"
            UnitSystem.METRIC if metres >= KILOMETRE_IN_METRES -> (metres / KILOMETRE_IN_METRES) to "km"
            UnitSystem.METRIC -> metres to "m"
        }
    }

    /**
     * Converts an area in square meters to the appropriate unit based on the unit system, so that it reads well:
     * - Metric: square metres below a hectare (10,000 m²), hectares up to a square kilometre, and square kilometres
     *   from there.
     * - Imperial: square feet below an acre, acres up to a square mile, and square miles from there.
     * Returns raw values without formatting.
     *
     * @param squareMetres Area in square meters.
     * @param system Unit system to convert to.
     * @return Pair of (converted value, unit symbol).
     */
    fun convertArea(squareMetres: Double, system: UnitSystem): Pair<Double, String> {
        return when (system) {
            UnitSystem.IMPERIAL -> convertImperialArea(squareMetres)
            UnitSystem.METRIC -> convertMetricArea(squareMetres)
        }
    }

    private fun convertImperialArea(squareMetres: Double): Pair<Double, String> {
        return when {
            squareMetres >= SQUARE_MILE_IN_SQUARE_METRES -> (squareMetres / SQUARE_MILE_IN_SQUARE_METRES) to "mi²"
            squareMetres >= ACRE_IN_SQUARE_METRES -> (squareMetres / ACRE_IN_SQUARE_METRES) to "ac"
            else -> (squareMetres / SQUARE_FOOT_IN_SQUARE_METRES) to "ft²"
        }
    }

    private fun convertMetricArea(squareMetres: Double): Pair<Double, String> {
        return when {
            squareMetres >= SQUARE_KILOMETRE_IN_SQUARE_METRES ->
                (squareMetres / SQUARE_KILOMETRE_IN_SQUARE_METRES) to "km²"
            squareMetres >= HECTARE_IN_SQUARE_METRES -> (squareMetres / HECTARE_IN_SQUARE_METRES) to "ha"
            else -> squareMetres to "m²"
        }
    }

    /**
     * Converts a distance given in the large unit of the system to meters: kilometres in the metric system and miles
     * in the imperial one, which are the units a long trip is told in.
     *
     * @param value Distance in kilometres or miles.
     * @param system Unit system the value is in.
     * @return Distance in meters.
     */
    fun toMetres(value: Double, system: UnitSystem): Double {
        return when (system) {
            UnitSystem.IMPERIAL -> value * MILE_IN_METRES
            UnitSystem.METRIC -> value * KILOMETRE_IN_METRES
        }
    }

    /**
     * Gets the symbol of the large distance unit of the system, the one [toMetres] takes.
     *
     * @param system Unit system.
     * @return Unit symbol ("km" or "mi").
     */
    fun getLargeDistanceUnit(system: UnitSystem): String {
        return when (system) {
            UnitSystem.IMPERIAL -> "mi"
            UnitSystem.METRIC -> "km"
        }
    }

    /**
     * Converts altitude in meters to the appropriate unit.
     * Returns raw value without formatting.
     *
     * @param metres Altitude in meters.
     * @param system Unit system to convert to.
     * @return Converted altitude value.
     */
    fun convertAltitude(metres: Double, system: UnitSystem): Double {
        return when (system) {
            UnitSystem.IMPERIAL -> metres / FEET_IN_METRES
            UnitSystem.METRIC -> metres
        }
    }

    /**
     * Gets the altitude unit symbol for the given unit system.
     *
     * @param system Unit system.
     * @return Unit symbol ("ft" or "m").
     */
    fun getAltitudeUnit(system: UnitSystem): String {
        return when (system) {
            UnitSystem.IMPERIAL -> "ft"
            UnitSystem.METRIC -> "m"
        }
    }

    private companion object {

        const val MILE_IN_METRES = 1609.344
        const val KILOMETRE_IN_METRES = 1000.0
        const val YARDS_PER_METRE = 1.093613298337708
        const val FEET_IN_METRES = 0.3048

        // The international foot, mile and acre are exact multiples of the metre
        const val SQUARE_FOOT_IN_SQUARE_METRES = FEET_IN_METRES * FEET_IN_METRES
        const val ACRE_IN_SQUARE_METRES = 4046.8564224
        const val SQUARE_MILE_IN_SQUARE_METRES = MILE_IN_METRES * MILE_IN_METRES
        const val HECTARE_IN_SQUARE_METRES = 10000.0
        const val SQUARE_KILOMETRE_IN_SQUARE_METRES = KILOMETRE_IN_METRES * KILOMETRE_IN_METRES
    }
}
