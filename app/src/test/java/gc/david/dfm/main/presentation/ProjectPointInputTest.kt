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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class ProjectPointInputTest {

    @ParameterizedTest
    @CsvSource(
        "3, 3.0",
        "3.5, 3.5",
        "'3,5', 3.5",
        "0, 0.0",
        "007, 7.0",
        "'.5', 0.5",
        "'  2.25  ', 2.25",
        "5., 5.0",
        "'5,', 5.0",
    )
    fun `parseDecimalOrNull reads a number written with a point or a comma`(text: String, expected: Double) {
        assertEquals(expected, parseDecimalOrNull(text))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", " ", "abc", "-3", "+3", "1.2.3", "1,2,3", "1.000,5", "1,000.5", "3 km", "1e3", "NaN", ".", ","])
    fun `parseDecimalOrNull rejects what is not a plain decimal number`(text: String) {
        assertNull(parseDecimalOrNull(text))
    }

    @Test
    fun `parseDecimalOrNull rejects a number too big for a double`() {
        assertNull(parseDecimalOrNull("9".repeat(400)))
    }

    @ParameterizedTest
    @CsvSource("3, 3.0", "0.001, 0.001", "'2,5', 2.5")
    fun `parseProjectionDistanceOrNull accepts a distance greater than zero`(text: String, expected: Double) {
        assertEquals(expected, parseProjectionDistanceOrNull(text))
    }

    @ParameterizedTest
    @ValueSource(strings = ["0", "0.0", "", "abc", "-1"])
    fun `parseProjectionDistanceOrNull rejects zero, nothing and what is not a number`(text: String) {
        assertNull(parseProjectionDistanceOrNull(text))
    }

    @ParameterizedTest
    @CsvSource("0, 0.0", "45, 45.0", "359.9, 359.9", "360, 360.0", "'90,5', 90.5")
    fun `parseProjectionBearingOrNull accepts a bearing from 0 to 360`(text: String, expected: Double) {
        assertEquals(expected, parseProjectionBearingOrNull(text))
    }

    @ParameterizedTest
    @ValueSource(strings = ["360.1", "361", "720", "-1", "", "north"])
    fun `parseProjectionBearingOrNull rejects what is outside 0 to 360 and what is not a number`(text: String) {
        assertNull(parseProjectionBearingOrNull(text))
    }
}
